package sk.realms.economy.invest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.TradeBook;
import sk.realms.economy.npc.Temperament;

/**
 * Pobočky investičných spoločností v cudzích mestách a vlastné peniaze spoločnosti (docs/economy/42). Cudzie mesto je jeden
 * účet: jeho ľudia vkladajú do fondov spoločnosti podľa výnosu po poplatkoch a peniaze prichádzajú zvonka, nie z domácej mzdy.
 */
public final class BranchBook {
    public static final int MAX_LEVEL = 3;
    /** Otvorenie alebo rozšírenie na daný stupeň, týždenná prevádzka a koľko peňazí klientov pobočka zvládne (mzda 240 €). */
    private static final long[] COST = {0, 6_000, 12_000, 24_000}, UPKEEP = {0, 200, 450, 900},
            CAPACITY = {0, 400_000, 1_000_000, 2_000_000};
    /** Úspory, ktoré ľudia cudzieho mesta dajú do fondov, a ich rozdelenie podľa druhu fondu. */
    private static final long SAVINGS = 2_500_000;
    private static final int[] TYPE_PCT = {15, 25, 30, 20, 10};
    /** O koľko (bps za 28 dní) viac veria cudzinci svojej miestnej spoločnosti. */
    private static final double HOME_TRUST = 60, SENSITIVITY = 100;
    /** Za týždeň sa presunie najviac desatina rozdielu: dôvera sa buduje roky. */
    private static final int WEEKLY_STEP = 10;
    /** Priemerné úspory jednej domácnosti vo fonde (počet klientov na obrazovke). */
    private static final long PER_CLIENT = 12_000;

    public static final class Branch {
        public String company = "";
        public int city;
        public int level;
        public long opened;
    }

    public List<Branch> branches = new ArrayList<>();
    /** Do ktorého svojho fondu spoločnosť ukladá voľné peniaze: firma → poradie druhu fondu. */
    public Map<String, Integer> own = new LinkedHashMap<>();

    public static long cost(int level) { return PriceLevel.live(COST[level]); }

    public static long upkeep(int level) { return PriceLevel.live(UPKEEP[level]); }

    public static long capacity(int level) { return PriceLevel.live(CAPACITY[level]); }

    public int level(String company, int city) {
        Branch b = get(company, city);
        return b == null ? 0 : b.level;
    }

    private Branch get(String company, int city) {
        for (Branch b : branches) if (b.company.equals(company) && b.city == city) return b;
        return null;
    }

    /** Peniaze ľudí z mesta vo fondoch spoločnosti. */
    public static long deposits(InvestMarket m, String company, int city) {
        long sum = 0;
        for (Fund f : m.funds.values()) if (f.companyId.equals(company)) sum += f.value(account(city));
        return sum;
    }

    public static int clients(long value) { return value <= 0 ? 0 : (int) Math.max(1, value / PriceLevel.live(PER_CLIENT)); }

    static String account(int city) { return TradeBook.City.values()[city].account(); }

    private static InvestMarket.Refusal check(InvestMarket.Ctx c, String owner, String company) {
        Company co = c.companies().company(company).orElse(null);
        if (co == null || !co.ownedBy(OwnerKind.PLAYER, owner)) return InvestMarket.Refusal.NOT_OWNER;
        return InvestMarket.canBroker(co) ? InvestMarket.Refusal.NONE : InvestMarket.Refusal.NOT_INVESTMENT_COMPANY;
    }

    /** Otvorí pobočku alebo ju rozšíri o stupeň; platí účet spoločnosti. */
    public InvestMarket.Result open(InvestMarket.Ctx c, String owner, String company, int city) {
        InvestMarket.Refusal r = check(c, owner, company);
        if (r != InvestMarket.Refusal.NONE) return InvestMarket.Result.no(r);
        if (city < 0 || city >= TradeBook.City.values().length) return InvestMarket.Result.no(InvestMarket.Refusal.NOT_FOUND);
        int level = level(company, city) + 1;
        if (level > MAX_LEVEL) return InvestMarket.Result.no(InvestMarket.Refusal.ALREADY);
        ensure(c, city);
        if (!pay(c, company, city, cost(level))) return InvestMarket.Result.no(InvestMarket.Refusal.COMPANY_FUNDS);
        Branch b = get(company, city);
        if (b == null) {
            b = new Branch();
            b.company = company;
            b.city = city;
            b.opened = c.day();
            branches.add(b);
        }
        b.level = level;
        return InvestMarket.Result.ok(cost(level));
    }

    /** Zavrie pobočku; jej klienti si peniaze hneď vyberú. */
    public InvestMarket.Result close(InvestMarket m, InvestMarket.Ctx c, String owner, String company, int city) {
        InvestMarket.Refusal r = check(c, owner, company);
        if (r != InvestMarket.Refusal.NONE) return InvestMarket.Result.no(r);
        Branch b = get(company, city);
        if (b == null) return InvestMarket.Result.no(InvestMarket.Refusal.NOT_FOUND);
        leave(m, c, b);
        return InvestMarket.Result.ok(0);
    }

    /** Kam spoločnosť ukladá voľné peniaze (−1 = nikam, všetko sa hneď vráti na jej účet). */
    public InvestMarket.Result keep(InvestMarket m, InvestMarket.Ctx c, String owner, String company, int type) {
        InvestMarket.Refusal r = check(c, owner, company);
        if (r != InvestMarket.Refusal.NONE) return InvestMarket.Result.no(r);
        if (type >= FundType.values().length) return InvestMarket.Result.no(InvestMarket.Refusal.NOT_FOUND);
        if (type >= 0 && m.funds.get(company + "_" + FundType.values()[type].key()) == null) return InvestMarket.Result.no(InvestMarket.Refusal.NOT_FOUND);
        withdraw(m, c, company, Long.MAX_VALUE);
        if (type < 0) own.remove(company);
        else {
            own.put(company, type);
            store(m, c, company);
        }
        return InvestMarket.Result.ok(0);
    }

    /** Vlastné peniaze spoločnosti v jej fondoch. */
    public static long owned(InvestMarket m, String company) {
        long sum = 0;
        for (Fund f : m.funds.values()) if (f.companyId.equals(company)) sum += f.value(Company.accountId(company));
        return sum;
    }

    // ---------------------------------------------------------------- denná a týždenná dávka

    void onNewDay(InvestMarket m, InvestMarket.Ctx c) {
        for (Branch b : List.copyOf(branches)) if (!active(c, b.company)) leave(m, c, b);
        for (String company : List.copyOf(own.keySet())) {
            Company co = c.companies().company(company).orElse(null);
            if (co == null) {
                own.remove(company);
            } else if (!active(c, company)) {
                // Zrušená spoločnosť: jej peniaze z fondov patria majiteľovi.
                String to = c.ledger().hasAccount("player:" + co.owner()) ? "player:" + co.owner() : co.accountId();
                for (Fund f : m.funds.values()) {
                    Fund.Holding h = f.companyId.equals(company) ? f.holders.remove(co.accountId()) : null;
                    if (h == null) continue;
                    Fund.Holding mine = f.holders.computeIfAbsent(to, k -> new Fund.Holding());
                    mine.units += h.units;
                    mine.cost += h.cost;
                }
                own.remove(company);
            } else if (c.ledger().balance(co.accountId()) < co.capital() / 2) {
                withdraw(m, c, company, co.capital() - c.ledger().balance(co.accountId()));
            }
        }
    }

    void week(InvestMarket m, InvestMarket.Ctx c, boolean crisis) {
        for (Branch b : List.copyOf(branches)) {
            ensure(c, b.city);
            if (!pay(c, b.company, b.city, upkeep(b.level))) {
                // Bez peňazí na prevádzku pobočka končí.
                leave(m, c, b);
                continue;
            }
            clients(m, c, b, crisis);
        }
        for (String company : own.keySet()) store(m, c, company);
    }

    private void clients(InvestMarket m, InvestMarket.Ctx c, Branch b, boolean crisis) {
        String account = account(b.city);
        double[] want = new double[TYPE_PCT.length];
        double sum = 0;
        for (FundType type : FundType.values()) {
            int t = type.ordinal();
            Fund mine = m.funds.get(b.company + "_" + type.key()), local = m.funds.get("city_" + type.key());
            if (mine == null || local == null) continue;
            // Miestna spoločnosť v cudzom meste ponúka to isté, čo Mestská investičná doma; konkurujú si aj pobočky hráčov.
            double all = Math.exp((NpcInvestors.score(m, local, Temperament.LOYAL) + HOME_TRUST) / SENSITIVITY);
            for (Branch o : branches) {
                Fund f = o.city == b.city ? m.funds.get(o.company + "_" + type.key()) : null;
                if (f != null) all += weight(m, f);
            }
            want[t] = PriceLevel.live(SAVINGS) * (crisis ? 0.7 : 1) * TYPE_PCT[t] / 100 * weight(m, mine) / all;
            sum += want[t];
        }
        double fit = sum <= 0 ? 0 : Math.min(1, capacity(b.level) / sum);
        for (FundType type : FundType.values()) {
            Fund f = m.funds.get(b.company + "_" + type.key());
            if (f == null) continue;
            long step = Math.round((want[type.ordinal()] * fit - f.value(account)) / WEEKLY_STEP);
            if (step >= InvestMarket.MIN_INVEST) deposit(m, c, account, f, step);
            else if (step <= -InvestMarket.MIN_INVEST) m.redeem(c, account, f.id, -step);
        }
    }

    private static double weight(InvestMarket m, Fund f) { return Math.exp(NpcInvestors.score(m, f, Temperament.LOYAL) / SENSITIVITY); }

    private static void deposit(InvestMarket m, InvestMarket.Ctx c, String account, Fund f, long amount) { m.put(c, account, f, amount); }

    private void leave(InvestMarket m, InvestMarket.Ctx c, Branch b) {
        ensure(c, b.city);
        for (Fund f : m.funds.values()) if (f.companyId.equals(b.company) && f.value(account(b.city)) > 0) m.redeem(c, account(b.city), f.id, 0);
        branches.remove(b);
    }

    /** Na účte ostane imanie, zvyšok ide do vybraného fondu. */
    private void store(InvestMarket m, InvestMarket.Ctx c, String company) {
        Company co = c.companies().company(company).orElse(null);
        Fund f = m.funds.get(company + "_" + FundType.values()[own.get(company)].key());
        if (co == null || f == null || !co.active()) return;
        long free = c.ledger().balance(co.accountId()) - co.capital();
        if (free >= InvestMarket.MIN_INVEST) m.put(c, co.accountId(), f, free);
    }

    private void withdraw(InvestMarket m, InvestMarket.Ctx c, String company, long amount) {
        String account = Company.accountId(company);
        for (Fund f : m.funds.values()) {
            long value = f.companyId.equals(company) ? f.value(account) : 0;
            if (value <= 0 || amount <= 0) continue;
            long part = Math.min(value, amount);
            if (m.redeem(c, account, f.id, part).ok()) amount -= part;
        }
    }

    private static boolean active(InvestMarket.Ctx c, String company) {
        return c.companies().company(company).filter(InvestMarket::canBroker).isPresent();
    }

    private static void ensure(InvestMarket.Ctx c, int city) {
        TradeBook.City k = TradeBook.City.values()[city];
        c.ledger().openCreditAccount(k.account(), "", "trade." + k.name().toLowerCase(java.util.Locale.ROOT), c.day());
    }

    private static boolean pay(InvestMarket.Ctx c, String company, int city, long amount) {
        String from = Company.accountId(company);
        return c.ledger().balance(from) >= amount
                && c.ledger().transfer(TxType.BRANCH_COST, from, account(city), amount, "branch " + city, "", c.day(), c.time()).ok();
    }
}
