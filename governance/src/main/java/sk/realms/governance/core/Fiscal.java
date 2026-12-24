package sk.realms.governance.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToLongFunction;
import java.util.stream.Collectors;
import sk.realms.economy.api.CompanyApi;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.core.Transaction;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyFlow;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.NpcEconomy;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.npc.Sector;

/**
 * Dane a výdavky štátu raz za herný deň. Základ dane sa číta z účtovnej knihy Economy, takže sa zdaní len to, čo sa naozaj zaplatilo,
 * a každé euro len raz ({@link State#taxCursor}). Peniaze sa iba presúvajú, nikdy nevznikajú.
 */
public final class Fiscal {
    /** Koľko dní štát eviduje a z koľkých dní sa ráta príjem pre rozpočet. */
    public static final int DAYS = 56, AVERAGE = 7;
    /** Po koľkých dňoch vec preberá exekútor, o koľko % dlh narastie a kedy prídu zákazy. */
    public static final int BAILIFF_DAYS = 7, BAILIFF_FEE = 10, BAN_AFTER = 14, BAN_DAYS = 28;
    /** Firma NPC nikdy nezaplatí naraz viac než tento podiel svojich peňazí, inak by ju daň zabila za deň. */
    private static final int FIRM_LIMIT = 50;
    /** Hodnota pozemku na zdanenie za 7 dní v € pri základnej mzde 240 €: firma, jej zamestnanec, domácnosť strednej triedy a bohatá domácnosť. */
    private static final int LAND_FIRM = 200, LAND_WORKER = 30, LAND_MIDDLE = 40, LAND_RICH = 200;
    private static final Set<TxType> INCOME = EnumSet.of(TxType.WAGE, TxType.MANAGER_PAY, TxType.DIVIDEND, TxType.INTEREST, TxType.COMPANY_WITHDRAWAL),
            SALES = EnumSet.of(TxType.NPC_SALES, TxType.SHOP_SALE, TxType.MARKET_TRADE, TxType.PRESS_SALE, TxType.CARD_PAYMENT, TxType.FOREIGN_TRADE);

    /** Ekonomika mesta; {@code city} = štátu patrí mesto a smie ho zdaňovať. */
    public record Env(Ledger ledger, NpcEconomy npc, CompanyApi companies, long day, boolean city, List<Town> towns, int cityPeople) {
        public Env(Ledger ledger, NpcEconomy npc, CompanyApi companies, long day) { this(ledger, npc, companies, day, true); }

        public Env(Ledger ledger, NpcEconomy npc, CompanyApi companies, long day, boolean city) { this(ledger, npc, companies, day, city, List.of(), 0); }

        int townPeople() { return towns.stream().mapToInt(Town::people).sum(); }

        long balance(String account) { return ledger.hasAccount(account) ? ledger.balance(account) : 0; }

        boolean pay(TxType type, List<Leg> legs, String memo) { return !legs.isEmpty() && ledger.post(type, legs, memo, null, day, day * 24_000L).ok(); }

        /** Firma hráča na tomto účte. */
        Company playerCompany(String account) {
            if (!account.startsWith(Company.ACCOUNT_PREFIX)) return null;
            return companies.company(account.substring(Company.ACCOUNT_PREFIX.length())).filter(c -> c.ownerKind() == OwnerKind.PLAYER).orElse(null);
        }
    }

    /** Sídlo hráča na území štátu: pokladnica a počet ľudí. Dostáva diel rozpočtu podľa počtu ľudí. */
    public record Town(String treasury, int people) {
    }

    /** Poslané sídlam (účet → suma) od posledného vyzdvihnutia; sídlo si to zapíše do rozpočtu. Neukladá sa. */
    public static final java.util.Map<String, Long> GRANTS = new java.util.concurrent.ConcurrentHashMap<>();

    private Fiscal() {
    }

    // ------------------------------------------------------------------ sadzby

    /** Skutočná sadzba dane z príjmu pre triedu domácností; hráči platia ako stredná trieda. */
    public static int income(State s, HouseholdClass c) {
        int rate = s.tax(Tax.INCOME);
        // Výsady šľachty: bohatí platia polovicu.
        if (c == HouseholdClass.RICH && s.law(Law.NOBILITY) == 2) rate /= 2;
        if (s.law(Law.SCALE) == 0) return rate;
        return switch (c) {
            case POOR -> rate / 2;
            case MIDDLE -> rate;
            case RICH -> rate * 3 / 2;
        };
    }

    public static int profit(State s) { return s.constitution.model == Model.COMMUNISM ? Math.max(Model.STATE_PROFIT, s.tax(Tax.PROFIT)) : s.tax(Tax.PROFIT); }

    /** Sadzba dane z predaja, ktorú firma premietne do ceny, v bázických bodoch. */
    public static int salesBps(State s, Sector sector) { return !sector.consumer() || sector == Sector.FOOD && s.law(Law.FOOD) == 1 ? 0 : s.tax(Tax.SALES) * 100; }

    /** Koľko % dane NPC zatajia: rastie so sadzbou, klesá so strážami a s dobrou náladou. */
    public static int evasion(State s, int rate) {
        if (rate == 0) return 0;
        return Politics.clamp(2 + Math.max(0, rate - 10) * 8 / 10 + (50 - s.mood) / 5 + s.constitution.model.evasion + Mob.smuggling(s) - guard(s), 0, 70);
    }

    /** O koľko % stráže a výbercovia znížia podvody. */
    public static int guard(State s) { return (int) Math.min(25, 2.5 * share(s, Spend.ORDER)); }

    /** Výdavok ako % zárobkov domácností za posledné dni. */
    static double share(State s, Spend x) {
        long out = 0, earned = 0;
        for (FiscalDay d : last(s)) {
            out += d.out[x.ordinal()];
            earned += d.earned;
        }
        return earned == 0 ? 0 : 100.0 * out / earned;
    }

    static List<FiscalDay> last(State s) { return s.fiscal.subList(Math.max(0, s.fiscal.size() - AVERAGE), s.fiscal.size()); }

    /** Priemerný denný príjem štátu, z ktorého sa delí rozpočet. */
    public static long daily(State s) {
        List<FiscalDay> days = last(s);
        long sum = 0;
        for (FiscalDay d : days) sum += d.taxes() + d.other + Math.max(0, d.abroad);
        // Prvý týždeň sa delí celým týždňom, lebo daň zo zisku a z pozemkov prichádza raz za 7 dní.
        return days.isEmpty() ? 0 : sum / AVERAGE;
    }

    /** O koľko bodov dane zhoršujú náladu. */
    public static int pain(State s) {
        double p = income(s, HouseholdClass.POOR) * .16 + income(s, HouseholdClass.MIDDLE) * .16 + income(s, HouseholdClass.RICH) * .06
                + s.tax(Tax.SALES) * (s.law(Law.FOOD) == 1 ? .18 : .3) + s.tax(Tax.LAND) * .1 + s.tax(Tax.PROFIT) * .06;
        return (int) Math.min(45, Math.round(p * s.constitution.model.pain / 100));
    }

    /** O koľko bodov náladu zlepšujú služby štátu; každé ďalšie euro pomôže menej. */
    public static int joy(State s) {
        double all = share(s, Spend.WELFARE) * 1.2 + share(s, Spend.SERVICES) * 1.5 + share(s, Spend.WORKS) + share(s, Spend.ORDER) * .8 + share(s, Spend.SUPPORT) * .3;
        return (int) Math.min(30, Math.round(4 * Math.sqrt(all) * s.constitution.model.joy / 100));
    }

    /** Koľko % peňazí mesta leží v pokladnici štátu. */
    public static int hoard(Env e, State s) {
        long own = e.balance(s.account()), all = own + e.npc.householdMoney(e.ledger) + e.npc.activeFirms().stream().mapToLong(f -> e.balance(f.accountId())).sum();
        return all <= 0 ? 0 : (int) (100 * own / all);
    }

    // ------------------------------------------------------------------ deň

    /** Vyberie dane z nových pohybov v knihe, vymáha dlhy a rozdelí rozpočet. */
    static void day(State s, Env e) {
        long next = e.ledger.nextTxId();
        if (!e.ledger.hasAccount(s.account())) return;
        if (s.budget.isEmpty()) for (Spend x : Spend.values()) s.budget.put(x, x.start);
        if (s.taxCursor == 0) {
            s.taxCursor = next;
            return;
        }
        FiscalDay d = new FiscalDay();
        d.day = e.day;
        debts(s, e, d);
        if (e.city) collect(s, e, d);
        s.taxCursor = e.ledger.nextTxId();
        s.fiscal.add(d);
        if (s.fiscal.size() > DAYS) s.fiscal.removeFirst();
        if (e.city || e.townPeople() > 0) spend(s, e, d);
        s.taxCursor = e.ledger.nextTxId();
    }

    private static void collect(State s, Env e, FiscalDay d) {
        String clearing = e.npc.clearingAccountId();
        Map<String, Long> income = new HashMap<>(), sales = new HashMap<>();
        for (Transaction t : e.ledger.recent(Long.MIN_VALUE)) {
            if (t.id() < s.taxCursor) break;
            for (Leg l : t.legs()) {
                if (t.type() == TxType.CUSTOMS && l.to().equals(s.account())) d.abroad += l.amount();
                boolean person = l.to().startsWith("household:") || l.to().startsWith("player:");
                if (person && !l.to().equals(clearing) && INCOME.contains(t.type())) income.merge(l.to(), l.amount(), Long::sum);
                boolean export = t.type() == TxType.FOREIGN_TRADE && s.constitution.model == Model.MERCANTILISM;
                if (l.to().startsWith(Company.ACCOUNT_PREFIX) && SALES.contains(t.type()) && !export) sales.merge(l.to(), l.amount(), Long::sum);
                for (boolean in : new boolean[]{true, false}) {
                    String account = in ? l.to() : l.from();
                    if (account.startsWith(Company.ACCOUNT_PREFIX) && CompanyFlow.classify(t.type(), in).affectsProfit()) s.profits.merge(account, in ? l.amount() : -l.amount(), Long::sum);
                }
            }
        }
        Map<String, HouseholdGroup> groups = e.npc.groups().stream().collect(Collectors.toMap(HouseholdGroup::accountId, g -> g));
        Map<String, NpcFirm> firms = e.npc.activeFirms().stream().collect(Collectors.toMap(NpcFirm::accountId, f -> f, (a, b) -> a));
        for (var x : income.entrySet()) if (groups.containsKey(x.getKey())) d.earned += x.getValue();
        // Koľko má ktorý účet zaplatiť podľa jednotlivých daní.
        Map<String, long[]> due = new LinkedHashMap<>();
        income.forEach((account, base) -> {
            HouseholdGroup g = groups.get(account);
            if (g != null || liable(s, account)) owe(due, account, Tax.INCOME, base * income(s, g == null ? HouseholdClass.MIDDLE : g.householdClass()));
        });
        sales.forEach((account, base) -> {
            NpcFirm f = firms.get(account);
            // Cena už daň obsahuje, preto sa z tržby odvedie len jej časť.
            int rate = f == null ? s.tax(Tax.SALES) : salesBps(s, f.sector()) / 100;
            owe(due, account, Tax.SALES, base * rate * 100 / (100 + rate));
        });
        if (Math.floorMod(e.day - s.founded, Realm.WEEK) == 0) {
            int land = s.tax(Tax.LAND) * s.constitution.model.land / 100;
            for (HouseholdGroup g : groups.values()) {
                int value = g.householdClass() == HouseholdClass.RICH ? LAND_RICH : g.householdClass() == HouseholdClass.MIDDLE ? LAND_MIDDLE : 0;
                owe(due, g.accountId(), Tax.LAND, PriceLevel.live(value) * g.households() * land);
            }
            for (Company c : e.companies.register(NpcEconomy.CITY)) {
                if (!c.active()) continue;
                NpcFirm f = firms.get(c.accountId());
                int workers = f != null ? f.workers() : e.companies.employees(c.id()).size();
                owe(due, c.accountId(), Tax.LAND, PriceLevel.live(LAND_FIRM + LAND_WORKER * workers) * land);
            }
            s.profits.forEach((account, won) -> { if (won > 0) owe(due, account, Tax.PROFIT, won * profit(s)); });
            s.profits.clear();
        }
        List<Leg> legs = new ArrayList<>();
        long evadedOf = 0, all = 0;
        for (var x : due.entrySet()) {
            String account = x.getKey();
            long[] owed = x.getValue();
            boolean npc = !account.startsWith("player:") && e.playerCompany(account) == null;
            long have = e.balance(account), limit = npc && !groups.containsKey(account) ? have * FIRM_LIMIT / 100 : have, paid = 0;
            for (Tax t : Tax.values()) {
                long want = owed[t.ordinal()];
                if (want == 0) continue;
                if (npc) {
                    long hidden = want * evasion(s, s.tax(t)) / 100;
                    d.evaded += hidden;
                    evadedOf += hidden;
                    all += want;
                    want -= hidden;
                }
                long now = Math.min(want, limit - paid);
                paid += now;
                d.in[t.ordinal()] += now;
                if (!npc && now < want) debt(s, account, s.account(), owner(e, account), want - now, e.day);
            }
            if (paid <= 0) continue;
            // Hráč má v histórii účtu vlastný riadok, NPC platia spolu.
            if (npc) legs.add(new Leg(account, s.account(), paid));
            else e.pay(TxType.TAX, List.of(new Leg(account, s.account(), paid)), "tax");
        }
        if (all > 0) s.evasion = (int) (100 * evadedOf / all);
        e.pay(TxType.TAX, legs, "tax");
    }

    /** Daň z príjmu platia občania a obyvatelia, ktorých štát pozná. */
    private static boolean liable(State s, String account) { return s.citizens.keySet().stream().anyMatch(id -> account.equals("player:" + id)); }

    private static void owe(Map<String, long[]> due, String account, Tax tax, long hundredths) {
        long v = Math.round(hundredths / 100.0);
        if (v > 0) due.computeIfAbsent(account, k -> new long[Tax.values().length])[tax.ordinal()] += v;
    }

    // ------------------------------------------------------------------ dlhy

    /** UUID hráča, ktorý za účet zodpovedá; prázdne pri NPC. */
    static String owner(Env e, String account) {
        if (account.startsWith("player:")) return account.substring(7);
        Company c = e.playerCompany(account);
        return c == null ? "" : c.owner();
    }

    static void debt(State s, String from, String to, String who, long amount, long day) {
        if (amount <= 0) return;
        for (Debt d : s.debts) {
            if (!d.from.equals(from) || !d.to.equals(to)) continue;
            d.left += amount;
            return;
        }
        Debt d = new Debt();
        d.from = from;
        d.to = to;
        d.who = who;
        d.left = amount;
        d.since = day;
        s.debts.add(d);
    }

    /** Dlh sa strháva z účtu; po týždni ho exekútor o 10 % zvýši a siahne aj na ostatné účty dlžníka, po dvoch prídu zákazy. */
    private static void debts(State s, Env e, FiscalDay day) {
        for (Debt d : List.copyOf(s.debts)) {
            if (!e.ledger.hasAccount(d.to)) {
                s.debts.remove(d);
                continue;
            }
            if (!d.bailiff && e.day - d.since >= BAILIFF_DAYS) {
                d.bailiff = true;
                d.left += Math.max(1, d.left * BAILIFF_FEE / 100);
                s.record(e.day, "bailiff", name(s, e, d.from), Long.toString(d.left));
            }
            List<String> from = new ArrayList<>(List.of(d.from));
            if (d.bailiff && !d.who.isEmpty()) {
                from.add("player:" + d.who);
                for (Company c : e.companies.ownedBy(OwnerKind.PLAYER, d.who)) from.add(c.accountId());
            }
            for (String account : from) {
                long part = Math.min(d.left, account.equals(d.to) ? 0 : e.balance(account));
                if (part <= 0 || !e.pay(TxType.FINE, List.of(new Leg(account, d.to, part)), "debt")) continue;
                d.left -= part;
                if (d.to.equals(s.account())) day.other += part;
            }
            if (d.left <= 0) s.debts.remove(d);
            else if (e.day - d.since >= BAN_AFTER && !d.who.isEmpty()) ban(s, d.who, e.day);
        }
    }

    private static void ban(State s, String who, long day) {
        s.citizens.forEach((id, c) -> {
            if (!id.toString().equals(who)) return;
            if (c.businessBan <= day) s.record(day, "banned", c.name);
            c.officeBan = c.businessBan = day + BAN_DAYS;
        });
    }

    static String name(State s, Env e, String account) {
        for (var c : s.citizens.entrySet()) if (account.equals("player:" + c.getKey())) return c.getValue().name;
        return e.companies.company(account.replace(Company.ACCOUNT_PREFIX, "")).map(Company::name).orElse("");
    }

    // ------------------------------------------------------------------ výdavky

    private static void spend(State s, Env e, FiscalDay d) {
        long base = daily(s);
        for (Spend x : Spend.values()) give(s, e, d, x, base * s.budget(x) / 100);
    }

    /** Vyplatí sumu na daný účel tým, ktorým patrí; vráti, koľko sa naozaj minulo. */
    static long give(State s, Env e, FiscalDay d, Spend x, long amount) {
        long now = Math.min(amount, e.balance(s.account()));
        if (now <= 0) return 0;
        // Sídla na území štátu dostanú diel podľa počtu ľudí do svojej pokladnice (pomoc firmám je len vec mesta).
        long toTowns = 0;
        int townPeople = x == Spend.SUPPORT ? 0 : e.townPeople(), all = townPeople + (e.city ? Math.max(0, e.cityPeople) : 0);
        if (townPeople > 0 && all > 0) {
            List<Leg> grants = split(s, e.towns.stream().filter(t -> e.ledger.hasAccount(t.treasury())).toList(), Town::treasury, Town::people, now * townPeople / all);
            if (e.pay(TxType.STATE_SPENDING, grants, x.name().toLowerCase(java.util.Locale.ROOT))) {
                for (Leg l : grants) {
                    toTowns += l.amount();
                    GRANTS.merge(l.to(), l.amount(), Long::sum);
                }
                d.out[x.ordinal()] += toTowns;
                now -= toTowns;
            }
        }
        if (!e.city || now <= 0) return toTowns;
        List<Leg> legs = switch (x) {
            case WELFARE -> split(s, e.npc.groupsOf(HouseholdClass.POOR), HouseholdGroup::accountId, HouseholdGroup::households, now);
            case SERVICES, ORDER -> split(s, e.npc.groupsOf(HouseholdClass.MIDDLE), HouseholdGroup::accountId, HouseholdGroup::households, now);
            case WORKS -> split(s, e.npc.activeFirms().stream().filter(f -> f.sector() == Sector.CRAFTS).toList(), NpcFirm::accountId, NpcFirm::workers, now);
            case SUPPORT -> split(s, e.npc.activeFirms().stream().sorted(Comparator.comparingLong(f -> e.balance(f.accountId()))).limit(3).toList(), NpcFirm::accountId, f -> 1, now);
        };
        legs.removeIf(l -> !e.ledger.hasAccount(l.to()));
        long sum = legs.stream().mapToLong(Leg::amount).sum();
        if (!e.pay(TxType.STATE_SPENDING, legs, x.name().toLowerCase(java.util.Locale.ROOT))) return toTowns;
        d.out[x.ordinal()] += sum;
        return sum + toTowns;
    }

    /** Rozdelí celé eurá podľa váh; zvyšok po zaokrúhlení dostane posledný. */
    private static <T> List<Leg> split(State s, List<T> to, java.util.function.Function<T, String> account, ToLongFunction<T> weight, long amount) {
        List<Leg> out = new ArrayList<>();
        long total = to.stream().mapToLong(weight).sum(), done = 0, seen = 0;
        for (T t : to) {
            if (total <= 0) break;
            seen += weight.applyAsLong(t);
            long part = amount * seen / total - done;
            done += part;
            if (part > 0) out.add(new Leg(s.account(), account.apply(t), part));
        }
        return out;
    }

    /** Daň z príjmu za mzdy osady z Civilization; platí ju jej účet naraz. */
    public static long town(State s, Env e, String account, long wages, int collected) {
        long due = wages * income(s, HouseholdClass.MIDDLE) / 100, want = due * Math.max(0, Math.min(100, collected)) / 100, paid = Math.min(want, e.balance(account));
        if (due <= 0 || !e.ledger.hasAccount(s.account())) return 0;
        FiscalDay d = s.fiscal.isEmpty() ? today(s, e.day) : s.fiscal.getLast();
        d.evaded += due - want;
        if (paid <= 0 || !e.pay(TxType.TAX, List.of(new Leg(account, s.account(), paid)), "tax")) return 0;
        d.in[Tax.INCOME.ordinal()] += paid;
        return paid;
    }

    /** Dnešný záznam; ak deň ešte nebežal, založí nový. */
    static FiscalDay today(State s, long day) {
        if (s.fiscal.isEmpty() || s.fiscal.getLast().day != day) {
            FiscalDay d = new FiscalDay();
            d.day = day;
            s.fiscal.add(d);
        }
        return s.fiscal.getLast();
    }
}
