package sk.realms.economy.power;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.EventVisibility;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.finance.FinanceState;
import sk.realms.economy.finance.Loan;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.npc.Sector;
import sk.realms.economy.power.Power.Refusal;
import sk.realms.economy.power.Power.Result;

/**
 * Magnáti mesta (docs/economy/34). Sú to najbohatší obyvatelia: peniaze a akcie prevzali od bohatých domácností, nič sa netlačí.
 * Každý deň hra za každého hodí kockou; čo spraví, závisí od povahy, peňazí a príležitosti. Môže urobiť dva ťahy za deň alebo
 * dva týždne nič.
 */
public final class MagnateBook {
    public enum Nature { AGGRESSIVE, FINANCIER, TRADER }

    public enum Move { BUY, RIVAL, WAR, BID, OFFER, LOAN, SELL }

    /** Čo hráč magnátovi navrhne. */
    public static final int JOINT = 0, BORROW = 1, PACT = 2;
    public static final long PACT_FEE = 6_000;
    public static final int LOAN_DAYS = 14, LOAN_BPS = 1_000;

    public static final class Magnate {
        /** Kľúč mena {@code realms_economy.magnate.<id>}. */
        public String id = "";
        public Nature nature = Nature.TRADER;
        public boolean active = true;
        public long since;
        /** Vzťah k hráčom (UUID → −100 až 100) a dokedy im sľúbil pomoc pri obrane. */
        public Map<String, Integer> relation = new LinkedHashMap<>();
        public Map<String, Long> pact = new LinkedHashMap<>();
        /** Posledná ponuka hráča, najviac jedna za deň. */
        public Map<String, Long> asked = new LinkedHashMap<>();
        /** Posledný ťah pre rebríček: druh správy a jej slová. */
        public String lastType = "";
        public List<String> lastArgs = new ArrayList<>();
        public long lastDay = -1;

        public String account() { return "magnate:" + id; }
        public String word() { return Words.key("magnate." + id); }
        public int relation(String player) { return relation.getOrDefault(player, 0); }
        void like(String player, int d) { relation.merge(player, d, (a, b) -> Math.max(-100, Math.min(100, a + b))); }
    }

    /** Naplánovaný ťah: deň, herná hodina a druh. */
    public static final class Planned {
        public String magnate = "";
        public long day;
        public int hour;
        public Move move = Move.BUY;
        /** Ťah určil operátor, takže sa stane, aj keby sa mu nechcelo. */
        public boolean forced;
    }

    /** Cenová vojna: firma predáva pod cenou. */
    public record War(int cutBps, long until, String magnate) {
    }

    /** Verejná ponuka na prevzatie: rovnaká cena všetkým. */
    public static final class Bid {
        public String listing = "";
        public String bidder = "";
        /** Cena za akciu v centoch. */
        public long price;
        public long start;
        public long end;
        /** Koľko akcií mu domácnosti a fondy zatiaľ sľúbili. */
        public long tendered;
        public String ally = "";
        /** 1 = operátor rozhodol, že vyhrá, −1 = že prehrá. */
        public int forced;
    }

    /** Ponuka na odkúpenie firmy mimo burzy; prichádza s kočom. */
    public static final class Offer {
        public String magnate = "";
        public String company = "";
        public String owner = "";
        public long price;
        public long until;
        public boolean visited;
    }

    /** Súkromná pôžička magnáta hráčovi. */
    public static final class Debt {
        public String magnate = "";
        public String player = "";
        public String account = "";
        public long amount;
        public long due;
        public boolean late;
    }

    public List<Magnate> magnates = new ArrayList<>();
    public List<Planned> planned = new ArrayList<>();
    public Map<String, War> wars = new LinkedHashMap<>();
    public Map<String, Bid> bids = new LinkedHashMap<>();
    public List<Offer> offers = new ArrayList<>();
    public List<Debt> debts = new ArrayList<>();
    /** Kedy príde nový magnát namiesto skrachovaného. */
    public List<Long> arrivals = new ArrayList<>();
    public int nextName;
    /** Hráči, ktorí už povinnú ponuku dali ({@code účet|firma}). */
    public java.util.Set<String> obliged = new java.util.LinkedHashSet<>();

    private static final String[] NEWCOMERS = {"sirotka", "hedviga", "vagner", "rozalia", "drozd"};

    public Magnate get(String id) {
        for (Magnate m : magnates) if (m.id.equals(id)) return m;
        return null;
    }

    public Magnate byAccount(String account) { return account.startsWith("magnate:") ? get(account.substring(8)) : null; }

    public List<Magnate> active() {
        List<Magnate> out = new ArrayList<>();
        for (Magnate m : magnates) if (m.active) out.add(m);
        return out;
    }

    // ---------------------------------------------------------------- majetok

    /** Akcie účtu aj s tými, ktoré dal do zálohy. */
    public static long holds(Finance.Ctx c, FinanceState f, Listing l, String account) {
        long n = c.invest().shares(c.investCtx(), l, account);
        for (Loan x : f.credit.sharePledgesOf(account)) if (x.open() && x.pledge.equals(l.id)) n += x.pledgeUnits;
        return n;
    }

    public static long shareValue(Finance.Ctx c, FinanceState f, String account) {
        long sum = 0;
        for (Listing l : c.invest().listings.values()) sum += holds(c, f, l, account) * l.price;
        return sum / 100;
    }

    public static long wealth(Finance.Ctx c, FinanceState f, Magnate m) {
        return c.ledger().balance(m.account()) + shareValue(c, f, m.account()) - f.credit.debt(m.account());
    }

    // ---------------------------------------------------------------- príchod

    private void ensure(Finance.Ctx c) {
        if (!c.npc().seeded() || c.invest().listings.isEmpty()) return;
        if (magnates.isEmpty()) {
            arrive(c, "kral", Nature.AGGRESSIVE, 0.14, Map.of("zelezne_vrchy", 450, "kovacsky_cech", 330));
            arrive(c, "zlata", Nature.FINANCIER, 0.14, Map.of("modra_nit", 280, "pristavne_sklady", 300));
            arrive(c, "dunaj", Nature.TRADER, 0.12, Map.of("rybarske_cechy", 260, "zlaty_klas", 200));
        }
        while (!arrivals.isEmpty() && arrivals.getFirst() <= c.day()) {
            arrivals.removeFirst();
            Nature n = Nature.values()[c.random().nextInt(3)];
            Magnate m = arrive(c, NEWCOMERS[nextName++ % NEWCOMERS.length], n, 0.12, Map.of());
            if (m != null) tell(c, m, "magnate_new", 2, "", 0, m.word());
        }
    }

    private Magnate arrive(Finance.Ctx c, String id, Nature nature, double part, Map<String, Integer> stakes) {
        if (get(id) != null) magnates.remove(get(id));
        Magnate m = new Magnate();
        m.id = id;
        m.nature = nature;
        m.since = c.day();
        c.ledger().openAccount(m.account(), AccountKind.HOUSEHOLD, "", "realms_economy.magnate." + id, c.day());
        for (HouseholdGroup g : c.npc().groupsOf(HouseholdClass.RICH)) {
            c.pay(TxType.TRANSFER, g.accountId(), m.account(), Math.round(Math.max(0, c.ledger().balance(g.accountId())) * part), "magnate " + id);
        }
        for (var e : stakes.entrySet()) {
            Listing l = c.invest().listings.get(e.getKey());
            NpcFirm f = c.npc().firm(e.getKey());
            if (l == null || f == null) continue;
            long left = e.getValue();
            for (String holder : new ArrayList<>(f.owners().keySet())) {
                if (left > 0 && holder.startsWith("household:")) left -= c.invest().transfer(c.investCtx(), l.id, holder, m.account(), left);
            }
        }
        magnates.add(m);
        return m;
    }

    // ---------------------------------------------------------------- denná dávka

    void onNewDay(Finance.Ctx c, PowerRules r, PowerState all) {
        // Ťahy, na ktoré včera nedošlo (hra bola vypnutá), sa dokončia.
        for (Planned p : List.copyOf(planned)) if (p.day < c.day()) run(c, r, all, p);
        ensure(c);
        wars.values().removeIf(w -> w.until() < c.day());
        offers.removeIf(o -> o.until < c.day() || c.companies().company(o.company).map(x -> !x.active() || !x.owner().equals(o.owner)).orElse(true));
        watch(c, r, all.finance());
        for (Bid b : List.copyOf(bids.values())) bidDay(c, r, all, b);
        collect(c, all);
        for (Magnate m : active()) {
            live(c, r, all, m);
            if (!m.active) continue;
            for (int i = 0; i < 2; i++) {
                if (c.random().nextInt(10_000) >= chance(c, r, all, m)) continue;
                Move move = choose(c, all, m);
                if (move != null) plan(m, c.day(), c.random().nextInt(20) + 2, move, false);
            }
        }
    }

    public Planned plan(Magnate m, long day, int hour, Move move, boolean forced) {
        Planned p = new Planned();
        p.magnate = m.id;
        p.day = day;
        p.hour = hour;
        p.move = move;
        p.forced = forced;
        planned.add(p);
        return p;
    }

    /** Šanca na jeden ťah za deň podľa povahy, peňazí a toho, či sa niečo ponúka. */
    int chance(Finance.Ctx c, PowerRules r, PowerState all, Magnate m) {
        double nature = switch (m.nature) { case AGGRESSIVE -> 1.4; case FINANCIER -> 0.9; case TRADER -> 1.1; };
        long cash = c.ledger().balance(m.account());
        double money = cash < 9_000 ? 0.4 : cash < 45_000 ? 0.9 : 1.2;
        boolean cheap = c.invest().listings.values().stream().anyMatch(l -> !l.halted && l.price * 100 < l.value * 85);
        return (int) (r.moveBps() * nature * money * (cheap ? 1.4 : 1));
    }

    private Move choose(Finance.Ctx c, PowerState all, Magnate m) {
        int[] w = switch (m.nature) {
            case AGGRESSIVE -> new int[]{34, 12, 22, 14, 10, 8};
            case FINANCIER -> new int[]{50, 4, 4, 12, 14, 16};
            case TRADER -> new int[]{28, 24, 18, 4, 18, 8};
        };
        long cash = c.ledger().balance(m.account());
        if (cash < 12_000) w = new int[]{5, 0, 15, 0, 0, 40};
        int sum = 0;
        for (int x : w) sum += x;
        int roll = c.random().nextInt(sum);
        for (int i = 0; i < w.length; i++) if ((roll -= w[i]) < 0) return Move.values()[i];
        return null;
    }

    /** Splátky rieši úverový register; tu zvyšok života: výdavky, nedostatok peňazí a krach. */
    private void live(Finance.Ctx c, PowerRules r, PowerState all, Magnate m) {
        long cash = c.ledger().balance(m.account());
        boolean seized = all.finance().credit.of(m.account()).stream().anyMatch(l -> l.status == Loan.RECOVERY);
        if (seized || wealth(c, all.finance(), m) < 9_000) {
            bankrupt(c, all, m);
            return;
        }
        long due = 0;
        for (Loan l : all.finance().credit.of(m.account())) if (l.open()) due += l.installment();
        if (due > 0 && cash < due * 2) sell(c, all, m, due * 3);
        if (c.day() % 7 == 0) {
            // Dom a hostiny platí remeselníkom, služobníctvu a stavbárom mzdy: peniaze sa vracajú domácnostiam (audit N2).
            long spend = cash * r.spendBps() / 10_000 + Math.max(0, cash - r.cashCap()) / 2;
            List<NpcFirm> crafts = c.npc().activeFirms().stream().filter(f -> f.sector() == Sector.CRAFTS).toList();
            for (NpcFirm f : crafts) {
                long part = Math.min(spend / 4, cash / 60) / crafts.size();
                if (part > 0 && c.pay(TxType.NPC_SALES, m.account(), f.accountId(), part, "magnate")) {
                    f.earn(part);
                    spend -= part;
                }
            }
            int people = 0;
            for (HouseholdGroup g : c.npc().groups()) if (g.householdClass() != HouseholdClass.RICH) people += g.households();
            if (people == 0) return;
            long budget = spend;
            for (HouseholdGroup g : c.npc().groups()) {
                long part = g.householdClass() == HouseholdClass.RICH ? 0 : budget * g.households() / people;
                if (part > 0) c.pay(TxType.WAGE, m.account(), g.accountId(), part, "magnate");
            }
        }
    }

    /** Vykoná ťahy, na ktoré prišla hodina. {@code tick} = čas dňa v tikoch. */
    public boolean due(Finance.Ctx c, PowerRules r, PowerState all, long tick) {
        boolean any = false;
        for (Planned p : List.copyOf(planned)) {
            if (p.day > c.day() || p.day == c.day() && p.hour * 1_000L > tick) continue;
            run(c, r, all, p);
            any = true;
        }
        return any;
    }

    private void run(Finance.Ctx c, PowerRules r, PowerState all, Planned p) {
        planned.remove(p);
        Magnate m = get(p.magnate);
        if (m == null || !m.active) return;
        boolean done = act(c, r, all, m, p.move);
        // Operátor chcel ťah: keď sa jeho druh nedá, spraví iný.
        if (!done && p.forced) for (Move x : Move.values()) if (x != p.move && act(c, r, all, m, x)) break;
    }

    boolean act(Finance.Ctx c, PowerRules r, PowerState all, Magnate m, Move move) {
        return switch (move) {
            case BUY -> buy(c, r, all, m);
            case RIVAL -> rival(c, all, m);
            case WAR -> war(c, all, m);
            case BID -> bid(c, r, all, m);
            case OFFER -> offer(c, all, m);
            case LOAN -> loan(c, all, m);
            case SELL -> sell(c, all, m, 15_000);
        };
    }

    void tell(Finance.Ctx c, Magnate m, String type, int strength, String target, int tone, String... args) {
        if (m != null) {
            m.lastType = type;
            m.lastArgs = new ArrayList<>(List.of(args));
            m.lastDay = c.day();
        }
        Map<String, String> d = new LinkedHashMap<>();
        for (int i = 0; i < args.length; i++) d.put("a" + i, args[i]);
        d.put("strength", Integer.toString(strength));
        d.put("target", target);
        d.put("tone", Integer.toString(tone));
        c.events().record(c.day(), "power_" + type, EventVisibility.PUBLIC, m == null ? "" : m.account(), 0, d);
    }

    // ---------------------------------------------------------------- ťahy

    private boolean buy(Finance.Ctx c, PowerRules r, PowerState all, Magnate m) {
        long cash = c.ledger().balance(m.account());
        Listing best = null;
        double top = 0;
        for (Listing l : c.invest().listings.values()) {
            if (l.halted || c.invest().shares(c.investCtx(), l, InvestMarket.MARKET_ACCOUNT) < 5) continue;
            long mine = holds(c, all.finance(), l, m.account());
            if (mine > 700) continue;
            double score = l.value / (double) Math.max(1, l.price) + c.random().nextDouble() * 0.5;
            if (m.nature == Nature.AGGRESSIVE) score += (mine > 0 ? 0.3 : 0) + (l.npc ? 0 : 0.35);
            if (m.nature == Nature.FINANCIER) score += l.dividend > 0 ? 0.25 : 0;
            if (bids.containsKey(l.id)) continue;
            if (score > top) {
                top = score;
                best = l;
            }
        }
        if (best == null) return false;
        long before = holds(c, all.finance(), best, m.account());
        long n = Math.min(Math.min(120, cash * 35 / Math.max(1, best.price)), c.invest().shares(c.investCtx(), best, InvestMarket.MARKET_ACCOUNT));
        if (n < 3 || !c.invest().buy(c.investCtx(), m.account(), best.id, n).ok()) return false;
        long now = before + n;
        tell(c, m, "magnate_buys", now >= 250 ? 2 : 1, "firm:" + best.id, 1, m.word(), Words.listing(c, best), Words.whole(now * 10));
        if (over(r, before, now)) start(c, r, m.account(), best, m);
        return true;
    }

    static boolean over(PowerRules r, long before, long now) { return before * 10 <= r.offerBps() && now * 10 > r.offerBps() && now <= Listing.SHARES / 2; }

    private boolean rival(Finance.Ctx c, PowerState all, Magnate m) {
        long capital = Math.min(48_000, c.ledger().balance(m.account()) * 40 / 100);
        if (capital < c.npcRules().foundingCapital) return false;
        // Ide tam, kde zarába hráč; inak do odvetvia s najväčším ziskom.
        Sector best = null;
        String against = "";
        for (var s : all.shops().shops.values()) {
            Company co = c.companies().company(s.company).orElse(null);
            if (co != null && co.active() && !s.profits.isEmpty() && s.profits.getLast() > 0) {
                best = sk.realms.economy.commerce.ShopBook.sectors(co.type()).getFirst();
                against = co.name();
            }
        }
        if (best == null) {
            long top = 0;
            for (NpcFirm f : c.npc().activeFirms()) if (f.lastWeekProfit() > top) { top = f.lastWeekProfit(); best = f.sector(); }
        }
        if (best == null) return false;
        NpcFirm f = c.npc().found(c.ledger(), c.events(), c.npcRules(), c.day(), best, m.account(), capital, 0);
        if (f == null) return false;
        tell(c, m, "magnate_rival", against.isEmpty() ? 1 : 2, "", 0, m.word(), Words.firm(f), Words.key("npc.sector." + best.key()));
        return true;
    }

    private boolean war(Finance.Ctx c, PowerState all, Magnate m) {
        List<NpcFirm> mine = new ArrayList<>();
        for (NpcFirm f : c.npc().activeFirms()) {
            if (wars.containsKey(f.id())) continue;
            Listing l = c.invest().listings.get(f.id());
            long bps = l != null ? holds(c, all.finance(), l, m.account()) * 10 : f.owners().getOrDefault(m.account(), 0);
            if (bps >= 2_500) mine.add(f);
        }
        if (mine.isEmpty()) return false;
        NpcFirm f = mine.get(c.random().nextInt(mine.size()));
        int cut = 1_200 + c.random().nextInt(1_300);
        wars.put(f.id(), new War(cut, c.day() + 4 + c.random().nextInt(6), m.id));
        tell(c, m, "magnate_war", 2, "firm:" + f.id(), -1, m.word(), Words.firm(f), Words.whole(cut / 100 * 100L));
        return true;
    }

    /** Dobrovoľná ponuka: firma hráča, v ktorej už má podiel a ktorú majiteľ neovláda väčšinou. */
    private boolean bid(Finance.Ctx c, PowerRules r, PowerState all, Magnate m) {
        for (Listing l : c.invest().listings.values()) {
            if (l.halted || bids.containsKey(l.id)) continue;
            long mine = holds(c, all.finance(), l, m.account());
            if (mine < 80 || mine > 500 || ownerShares(c, all.finance(), l) > 500) continue;
            if (c.ledger().balance(m.account()) < (501 - mine) * l.price / 100 * 11 / 10) continue;
            return start(c, r, m.account(), l, m);
        }
        return false;
    }

    private boolean offer(Finance.Ctx c, PowerState all, Magnate m) {
        if (!offers.isEmpty() && offers.stream().anyMatch(o -> o.magnate.equals(m.id))) return false;
        List<Company> all2 = new ArrayList<>();
        for (Company co : c.companies().all()) if (co.active() && co.ownerKind() == OwnerKind.PLAYER && !c.companies().listed(co.id()) && worth(c, co) > 0) all2.add(co);
        if (all2.isEmpty()) return false;
        Company co = all2.get(c.random().nextInt(all2.size()));
        long price = worth(c, co) * (100 + c.random().nextInt(31)) / 100;
        if (price < 500 || c.ledger().balance(m.account()) < price) return false;
        Offer o = new Offer();
        o.magnate = m.id;
        o.company = co.id();
        o.owner = co.owner();
        o.price = price / 100 * 100;
        o.until = c.day() + 3;
        offers.add(o);
        return true;
    }

    /** Hodnota firmy mimo burzy: peniaze na účte a zisk za posledné výkazy. */
    public static long worth(Finance.Ctx c, Company co) {
        long profit = 0;
        for (long p : c.companies().profits(co.id())) profit += p;
        return Math.max(0, c.ledger().balance(co.accountId()) + Math.max(0, profit) * 3);
    }

    private boolean loan(Finance.Ctx c, PowerState all, Magnate m) {
        if (all.finance().credit.of(m.account()).stream().filter(Loan::open).count() >= 2) return false;
        Listing best = null;
        for (Listing l : c.invest().listings.values()) if (!l.halted && c.invest().shares(c.investCtx(), l, m.account()) >= 40 && (best == null || l.value > best.value)) best = l;
        if (best == null) return false;
        long units = c.invest().shares(c.investCtx(), best, m.account()) / 2;
        long value = all.finance().credit.collateralValue(c, Loan.SHARES, best.id, units);
        NpcBank from = null;
        for (NpcBank b : c.npc().banks()) if (b.active() && !b.isPlayer() && (from == null || b.loanRateBps() < from.loanRateBps())) from = b;
        if (from == null || value < 3_000) return false;
        long amount = Math.min(value, c.npc().loanRoom(c.ledger(), c.npcRules(), from)) / 100 * 100;
        if (amount < 3_000 || !all.finance().credit.take(c, m.account(), "", from.id(), amount, 8, Loan.SHARES, best.id, units).ok()) return false;
        tell(c, m, "magnate_loan", 2, "", 0, m.word(), Words.bank(from), Words.money(amount), Words.listing(c, best));
        return true;
    }

    private boolean sell(Finance.Ctx c, PowerState all, Magnate m, long need) {
        Listing best = null;
        long most = 0;
        for (Listing l : c.invest().listings.values()) {
            long n = l.halted ? 0 : c.invest().shares(c.investCtx(), l, m.account());
            if (n > most) {
                most = n;
                best = l;
            }
        }
        if (best == null) return false;
        long n = Math.min(most, Math.max(5, need * 100 / best.price));
        var got = c.invest().sell(c.investCtx(), m.account(), best.id, n);
        if (!got.ok()) return false;
        tell(c, m, "magnate_sells", 1, "firm:" + best.id, -1, m.word(), Words.listing(c, best), Words.money(got.amount()));
        return true;
    }

    /** Krach: akcie idú do dražby na burzu, veritelia dostanú prví, zvyšok sa vráti do mesta. */
    public void bankrupt(Finance.Ctx c, PowerState all, Magnate m) {
        m.active = false;
        long money = 0;
        for (Listing l : List.copyOf(c.invest().listings.values())) {
            long n = c.invest().shares(c.investCtx(), l, m.account());
            if (n <= 0) continue;
            long price = l.price * 70 / 100 * n / 100;
            c.pay(TxType.SHARE_TRADE, InvestMarket.MARKET_ACCOUNT, m.account(), price, "auction " + l.id);
            c.invest().transfer(c.investCtx(), l.id, m.account(), InvestMarket.MARKET_ACCOUNT, n);
            l.mood = Math.max(-0.5, l.mood - 0.2);
            money += price;
        }
        for (Loan l : all.finance().credit.of(m.account())) if (l.open()) all.finance().credit.repay(c, l.id, m.account(), Math.min(c.ledger().balance(m.account()), l.left + l.owedInterest));
        List<HouseholdGroup> rich = c.npc().groupsOf(HouseholdClass.RICH);
        for (HouseholdGroup g : rich) c.pay(TxType.TRANSFER, m.account(), g.accountId(), Math.max(0, c.ledger().balance(m.account())) / rich.size(), "estate");
        bids.values().removeIf(b -> b.bidder.equals(m.account()));
        offers.removeIf(o -> o.magnate.equals(m.id));
        planned.removeIf(p -> p.magnate.equals(m.id));
        arrivals.add(c.day() + 28 + c.random().nextInt(29));
        tell(c, m, "magnate_bankrupt", 3, "", 0, m.word(), Words.money(money));
    }

    // ---------------------------------------------------------------- prevzatie

    /** Majiteľ hráčskej firmy: jeho akcie. Pri mestskej firme nikto. */
    public static long ownerShares(Finance.Ctx c, FinanceState f, Listing l) {
        if (l.npc) return 0;
        Company co = c.companies().company(l.id).orElse(null);
        return co == null ? 0 : holds(c, f, l, ownerAccount(co)) + holdingShares(c, l, co);
    }

    private static long holdingShares(Finance.Ctx c, Listing l, Company co) {
        long n = 0;
        for (Company h : c.companies().ownedBy(co.ownerKind(), co.owner())) if (!h.id().equals(co.id())) n += l.holders.getOrDefault(h.accountId(), 0L);
        return n;
    }

    static String ownerAccount(Company co) { return co.ownerKind() == OwnerKind.PLAYER ? "player:" + co.owner() : co.owner().startsWith("magnate:") ? co.owner() : ""; }

    boolean start(Finance.Ctx c, PowerRules r, String bidder, Listing l, Magnate m) {
        if (bids.containsKey(l.id) || l.halted) return false;
        Bid b = new Bid();
        b.listing = l.id;
        b.bidder = bidder;
        b.price = Math.max(100, l.price * (112 + c.random().nextInt(14)) / 100 / 100 * 100);
        b.start = c.day();
        b.end = c.day() + r.offerDays();
        bids.put(l.id, b);
        tell(c, m, "takeover_bid", 3, "firm:" + l.id, 1, m == null ? Words.text(c.ledger().account(bidder).name()) : m.word(), Words.listing(c, l), Words.money(b.price / 100));
        return true;
    }

    /** Akcie, o ktorých rozhodujú domácnosti a fondy. */
    public static long free(Finance.Ctx c, Listing l) {
        if (!l.npc) return l.holders.getOrDefault(InvestMarket.MARKET_ACCOUNT, 0L);
        long n = 0;
        for (var e : c.npc().firm(l.id).owners().entrySet()) if (e.getKey().equals(InvestMarket.MARKET_ACCOUNT) || e.getKey().startsWith("household:")) n += e.getValue() / 10;
        return n;
    }

    /** Ako veľmi ľudia veria majiteľovi (0 až 0,5): zisk, dividenda, noviny. */
    static double trust(Finance.Ctx c, PowerState all, Listing l) {
        double t = 0;
        if (!l.profits.isEmpty() && l.profits.stream().mapToLong(Long::longValue).sum() > 0) t += 0.15;
        if (l.dividend > 0) t += Math.min(0.2, 0.08 + l.dividend * 100.0 / Listing.SHARES / Math.max(1, l.price) * 2);
        Company co = l.npc ? null : c.companies().company(l.id).orElse(null);
        if (co != null) for (PressBook.Paper p : all.press.papers.values()) {
            if (!p.city() && c.companies().company(p.company).map(x -> x.owner().equals(co.owner())).orElse(false)) t += 0.15 * PressBook.reachBps(c, p) / 10_000.0;
        }
        return Math.min(0.5, t);
    }

    static double accepting(Finance.Ctx c, PowerState all, Bid b, Listing l) {
        double premium = b.price / (double) Math.max(1, l.price) - 1;
        return Math.max(0.03, Math.min(0.97, 0.35 + 2.5 * premium - trust(c, all, l)));
    }

    private void bidDay(Finance.Ctx c, PowerRules r, PowerState all, Bid b) {
        Listing l = c.invest().listings.get(b.listing);
        if (l == null) {
            bids.remove(b.listing);
            return;
        }
        long left = Math.max(0, b.end - c.day());
        double progress = 1 - left / (double) Math.max(1, b.end - b.start);
        b.tendered = Math.round(free(c, l) * accepting(c, all, b, l) * progress);
        if (left == 0) finish(c, all, b, l);
    }

    private void finish(Finance.Ctx c, PowerState all, Bid b, Listing l) {
        bids.remove(b.listing);
        long mine = holds(c, all.finance(), l, b.bidder);
        long can = Math.min(free(c, l), Math.max(0, c.ledger().balance(b.bidder)) * 100 / b.price);
        long take = Math.min(b.tendered, can);
        if (b.forced > 0) take = Math.min(free(c, l), Math.max(take, 501 - mine));
        boolean win = b.forced > 0 ? mine + take > 500 : b.forced == 0 && mine + take > 500;
        Magnate m = byAccount(b.bidder);
        String who = m == null ? Words.text(c.ledger().account(b.bidder).name()) : m.word();
        if (!win) {
            tell(c, m, "takeover_lost", 2, "firm:" + l.id, 0, who, Words.listing(c, l));
            return;
        }
        if (b.forced > 0) PowerState.operatorMoney(c, b.bidder, Math.max(0, take * b.price / 100 + 1 - c.ledger().balance(b.bidder)));
        pull(c, l, b.bidder, take, b.price);
        control(c, l, b.bidder);
        tell(c, m, "takeover_won", 3, "firm:" + l.id, 0, who, Words.listing(c, l), Words.whole((mine + take) * 10));
    }

    /** Domácnosti a trh predajú kupujúcemu za jeho cenu. */
    private static void pull(Finance.Ctx c, Listing l, String to, long n, long price) {
        List<String> from = l.npc ? new ArrayList<>(c.npc().firm(l.id).owners().keySet()) : List.of(InvestMarket.MARKET_ACCOUNT);
        for (String h : from) {
            if (n <= 0 || !h.equals(InvestMarket.MARKET_ACCOUNT) && !h.startsWith("household:")) continue;
            long part = Math.min(n, c.invest().shares(c.investCtx(), l, h));
            if (part <= 0) continue;
            long cost = Power.ceil(part * price, 100);
            if (!c.pay(TxType.SHARE_TRADE, to, h, cost, "takeover " + l.id)) continue;
            c.invest().transfer(c.investCtx(), l.id, h, to, part);
            l.costs.merge(to, cost, Long::sum);
            if (!l.npc) c.invest().marketOutlay.merge(l.id, -cost, Long::sum);
            n -= part;
        }
    }

    /** Kto má väčšinu, firmu vedie. */
    private static void control(Finance.Ctx c, Listing l, String account) {
        if (l.npc) return;
        if (account.startsWith("player:")) c.companies().transfer(l.id, OwnerKind.PLAYER, account.substring(7));
        else c.companies().transfer(l.id, OwnerKind.NPC, account);
    }

    /**
     * Hráči kupujú na burze, cez makléra aj cez svoje firmy. Raz za deň sa preto porovná, čo držia spolu: nad hranicou musia
     * ponúknuť rovnakú cenu všetkým, nad polovicou firmu vedú.
     */
    private void watch(Finance.Ctx c, PowerRules r, FinanceState f) {
        List<String> players = new ArrayList<>();
        for (var a : c.ledger().accounts()) if (a.kind() == AccountKind.PLAYER) players.add(a.id());
        for (Listing l : List.copyOf(c.invest().listings.values())) {
            Company co = l.npc ? null : c.companies().company(l.id).orElse(null);
            // Firmy podľa majiteľa naraz; hľadať ich pre každého hráča zvlášť rástlo s druhou mocninou počtu firiem.
            Map<String, List<Company>> firms = new java.util.HashMap<>();
            for (Company x : c.companies().all()) if (x.ownerKind() == OwnerKind.PLAYER) firms.computeIfAbsent(x.owner(), k -> new ArrayList<>()).add(x);
            for (String p : players) {
                String key = p + "|" + l.id;
                long n = holds(c, f, l, p);
                for (Company h : firms.getOrDefault(p.substring(7), List.of())) if (!h.id().equals(l.id)) n += holds(c, f, l, h.accountId());
                boolean owner = co != null && ownerAccount(co).equals(p);
                if (owner || n * 10 <= r.offerBps()) {
                    obliged.remove(key);
                    continue;
                }
                if (co != null && n > Listing.SHARES / 2) control(c, l, p);
                else if (n <= Listing.SHARES / 2 && obliged.add(key)) start(c, r, p, l, null);
            }
        }
    }

    // ---------------------------------------------------------------- obrana

    /** Koľko akcií majiteľovi chýba na 50,1 %. */
    public static long missing(Finance.Ctx c, FinanceState f, Listing l) { return Math.max(0, 501 - ownerShares(c, f, l)); }

    public Result ally(Finance.Ctx c, PowerState all, String player, String listing) {
        Bid b = bids.get(listing);
        Listing l = c.invest().listings.get(listing);
        if (b == null || l == null) return Result.no(Refusal.NOT_FOUND);
        if (!b.ally.isEmpty()) return Result.no(Refusal.ALREADY);
        Magnate best = null;
        for (Magnate m : active()) {
            if (m.account().equals(b.bidder)) continue;
            if (best == null || help(m, player, c.day()) > help(best, player, c.day())) best = m;
        }
        if (best == null) return Result.no(Refusal.NO_ALLY);
        b.ally = best.id; // požiadať sa dá raz za ponuku, aj keď odmietne
        if (c.random().nextInt(100) >= help(best, player, c.day())) return Result.no(Refusal.REFUSED);
        long n = Math.min(Math.min(200, free(c, l)), c.ledger().balance(best.account()) * 60 / Math.max(1, l.price));
        if (n < 5 || !c.invest().buy(c.investCtx(), best.account(), l.id, n).ok()) return Result.no(Refusal.REFUSED);
        best.like(player, -5);
        tell(c, best, "takeover_ally", 2, "firm:" + l.id, 0, best.word(), Words.listing(c, l), Words.whole(n * 10));
        return Result.ok(n);
    }

    /** Šanca v %, že magnát pomôže. */
    public static int help(Magnate m, String player, long day) {
        if (m.pact.getOrDefault(player, -1L) >= day) return 100;
        return Math.max(5, Math.min(95, 30 + m.relation(player)));
    }

    /** Majiteľ prijme ponuku a predá svoje akcie hneď. */
    public Result accept(Finance.Ctx c, PowerState all, String account, String listing) {
        Bid b = bids.get(listing);
        Listing l = c.invest().listings.get(listing);
        if (b == null || l == null) return Result.no(Refusal.NOT_FOUND);
        long n = c.invest().shares(c.investCtx(), l, account);
        if (n <= 0) return Result.no(Refusal.NO_SHARES);
        long cost = n * b.price / 100;
        if (!c.pay(TxType.SHARE_TRADE, b.bidder, account, cost, "takeover " + l.id)) {
            // Magnát si na dohodnutý obchod požičia od bohatých priateľov, nikdy nie z ničoho.
            long miss = cost - c.ledger().balance(b.bidder);
            for (HouseholdGroup g : c.npc().groupsOf(HouseholdClass.RICH)) {
                long part = Math.min(miss, c.ledger().balance(g.accountId()) / 4);
                if (part > 0 && c.pay(TxType.TRANSFER, g.accountId(), b.bidder, part, "syndicate")) miss -= part;
            }
            if (!c.pay(TxType.SHARE_TRADE, b.bidder, account, cost, "takeover " + l.id)) return Result.no(Refusal.REFUSED);
        }
        c.invest().transfer(c.investCtx(), l.id, account, b.bidder, n);
        if (holds(c, all.finance(), l, b.bidder) > 500) {
            bids.remove(listing);
            control(c, l, b.bidder);
            Magnate m = byAccount(b.bidder);
            tell(c, m, "takeover_won", 3, "firm:" + l.id, 0, m == null ? Words.text(c.ledger().account(b.bidder).name()) : m.word(), Words.listing(c, l), Words.whole(holds(c, all.finance(), l, b.bidder) * 10));
        }
        return Result.ok(cost);
    }

    /** Odpoveď na ponuku s kočom: predať celú firmu mimo burzy. */
    public Result answer(Finance.Ctx c, String player, String account, String company, boolean yes) {
        Offer o = offers.stream().filter(x -> x.company.equals(company) && x.owner.equals(player)).findFirst().orElse(null);
        if (o == null) return Result.no(Refusal.NOT_FOUND);
        Magnate m = get(o.magnate);
        if (!yes) {
            offers.remove(o);
            m.like(player, -5);
            return Result.ok(0);
        }
        if (c.companies().listed(company)) return Result.no(Refusal.NOT_ALLOWED);
        if (!c.pay(TxType.TRANSFER, m.account(), account, o.price, "company " + company)) return Result.no(Refusal.REFUSED);
        offers.remove(o);
        c.companies().transfer(company, OwnerKind.NPC, m.account());
        m.like(player, 10);
        tell(c, m, "magnate_company", 2, "", 0, m.word(), Words.company(c, company), Words.money(o.price));
        return Result.ok(o.price);
    }

    // ---------------------------------------------------------------- dohody s hráčom

    /** Najviac, čo magnát hráčovi požičia. */
    public static long lends(Finance.Ctx c, Magnate m, String player) {
        long cash = c.ledger().balance(m.account());
        return Math.max(0, cash * Math.max(5, 15 + m.relation(player) / 4) / 100 / 100 * 100);
    }

    public Result propose(Finance.Ctx c, PowerRules r, PowerState all, String magnate, String player, String account, int kind, String listing, long amount) {
        Magnate m = get(magnate);
        if (m == null || !m.active) return Result.no(Refusal.NOT_FOUND);
        if (m.asked.getOrDefault(player, -1L) >= c.day()) return Result.no(Refusal.TOO_EARLY);
        switch (kind) {
            case JOINT -> {
                Listing l = c.invest().listings.get(listing);
                if (l == null || l.halted) return Result.no(Refusal.NOT_FOUND);
                if (amount <= 0 || amount > 200) return Result.no(Refusal.AMOUNT);
                if (c.invest().shares(c.investCtx(), l, InvestMarket.MARKET_ACCOUNT) < amount * 2) return Result.no(Refusal.NO_SHARES);
                if (c.ledger().balance(account) < c.invest().buyCost(c.investCtx().rules(), l, amount)) return Result.no(Refusal.FUNDS);
                m.asked.put(player, c.day());
                boolean fair = l.price * 100 <= l.value * 115;
                if (c.random().nextInt(100) >= 45 + m.relation(player) / 2 + (fair ? 15 : -25)
                        || !c.invest().buy(c.investCtx(), m.account(), listing, amount).ok()) return Result.no(Refusal.REFUSED);
                var mine = c.invest().buy(c.investCtx(), account, listing, amount);
                m.like(player, 8);
                tell(c, m, "magnate_joint", 2, "firm:" + listing, 1, m.word(), Words.text(c.ledger().account(account).name()), Words.listing(c, l));
                return Result.ok(mine.amount());
            }
            case BORROW -> {
                if (amount <= 0 || debts.stream().anyMatch(d -> d.player.equals(player) && d.magnate.equals(magnate))) return Result.no(amount <= 0 ? Refusal.AMOUNT : Refusal.ALREADY);
                m.asked.put(player, c.day());
                if (amount > lends(c, m, player) || m.relation(player) < -20) return Result.no(Refusal.REFUSED);
                if (!c.pay(TxType.LOAN, m.account(), account, amount, "magnate loan")) return Result.no(Refusal.REFUSED);
                Debt d = new Debt();
                d.magnate = magnate;
                d.player = player;
                d.account = account;
                d.amount = amount + Power.ceil(amount * LOAN_BPS, 10_000);
                d.due = c.day() + LOAN_DAYS;
                debts.add(d);
                return Result.ok(amount);
            }
            case PACT -> {
                if (m.pact.getOrDefault(player, -1L) >= c.day()) return Result.no(Refusal.ALREADY);
                if (c.ledger().balance(account) < sk.realms.economy.core.PriceLevel.live(PACT_FEE)) return Result.no(Refusal.FUNDS);
                m.asked.put(player, c.day());
                if (m.relation(player) < -30) return Result.no(Refusal.REFUSED);
                c.pay(TxType.TRANSFER, account, m.account(), sk.realms.economy.core.PriceLevel.live(PACT_FEE), "pact");
                m.pact.put(player, c.day() + 28);
                m.like(player, 10);
                return Result.ok(sk.realms.economy.core.PriceLevel.live(PACT_FEE));
            }
            default -> {
                return Result.no(Refusal.NOT_ALLOWED);
            }
        }
    }

    public Debt debt(String magnate, String player) {
        for (Debt d : debts) if (d.magnate.equals(magnate) && d.player.equals(player)) return d;
        return null;
    }

    private void collect(Finance.Ctx c, PowerState all) {
        for (Debt d : List.copyOf(debts)) {
            Magnate m = get(d.magnate);
            if (c.day() < d.due || m == null) continue;
            long pay = Math.min(d.amount, Math.max(0, c.ledger().balance(d.account)));
            if (pay > 0 && c.pay(TxType.LOAN_REPAYMENT, d.account, m.account(), pay, "magnate loan")) d.amount -= pay;
            if (d.amount <= 0) {
                debts.remove(d);
                m.like(d.player, d.late ? 0 : 12);
            } else if (!d.late) {
                // Kto nezaplatí magnátovi, má nepriateľa: ide po jeho firmách.
                d.late = true;
                m.like(d.player, -60);
                plan(m, c.day(), 6, c.random().nextBoolean() ? Move.WAR : Move.RIVAL, true);
                tell(c, m, "magnate_unpaid", 2, "", 0, m.word(), Words.text(c.ledger().account(d.account).name()));
            }
        }
    }
}
