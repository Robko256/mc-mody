package sk.realms.economy.capital;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import sk.realms.economy.capital.Capital.Refusal;
import sk.realms.economy.capital.Capital.Result;
import sk.realms.economy.capital.FundBook.BigFund;
import sk.realms.economy.core.TxType;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.finance.TradeBook;
import sk.realms.economy.power.Words;

/**
 * Private equity: slabé firmy, ich skrytý problém a kroky majiteľa (docs/economy/35). Každá firma má jeden pravý problém a všetky stopy
 * naň sedia. Výsledok kroku ukáže až ďalší výkaz, cenu firmy až jej predaj.
 */
public final class EquityBook {
    public enum Problem { LEADER, BRANCH, TOOLS, PEOPLE, THEFT, NAME }

    /** Kroky v poradí problémov, ktoré riešia; posledné dva neriešia nič. */
    public enum Step {
        LEADER(4_500), BRANCH(2_400), TOOLS(9_000), WAGES(2_700), LOCKS(1_800), ADVERT(3_600), CHEAPER(0), SELL(0);

        final long cost;

        Step(long cost) { this.cost = cost; }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** Čím sa firma živí; určuje slová v stopách (látka, tkáči, krosná). */
    public enum Trade { WEAVER, WAREHOUSE, SMITHY, POTTERY, BREWERY, MILL }

    public static final int NAMES = 12, PROBES = 3, MAX_FIRMS = 4, OFFERS = 4;
    /** Preverenie: ľudia, sklad, účtovné knihy. */
    public static final long[] PROBE_COST = {450, 600, 900};

    public record Done(int step, long day, long cost) {
    }

    /** Výkaz za 7 dní: tržby, výsledok a zmena tržieb oproti minulému. */
    public record Report(long day, long revenue, long profit) {
    }

    public static final class Firm {
        public long id;
        public int name;
        public Trade trade = Trade.WEAVER;
        public Problem problem = Problem.LEADER;
        /** Za koľko ju majiteľ ponúka, a cena, ktorú by mala zdravá firma. */
        public long price;
        public long base;
        double health = 0.35;
        public List<Long> revenue = new ArrayList<>();
        public int stockDays;
        public int left;
        /** Odkryté stopy (bity 0–2: ľudia, sklad, knihy). */
        public int probes;
        public long until;

        public String fund = "";
        public long bought = -1;
        public long paid;
        /** Peniaze minuté na kroky a súčet výsledkov, kým bola vo fonde. */
        public long spent;
        public long earned;
        public long nextReport;
        public List<Report> reports = new ArrayList<>();
        public List<Integer> options = new ArrayList<>();
        public List<Done> done = new ArrayList<>();
        /** Rozhodnuté, čaká sa na výkaz. */
        public boolean waiting;
        public boolean forSale;
        public long soldDay = -1;
        public long soldFor;

        public String word() { return Words.key("capital.firm." + name); }
        public boolean solved() { return done.stream().anyMatch(d -> d.step == problem.ordinal()); }
        public boolean owned() { return bought >= 0 && soldDay < 0; }

        /** Zmena tržieb za posledné štyri výkazy v %. */
        public int trend() {
            if (revenue.size() < 2) return 0;
            long a = revenue.get(Math.max(0, revenue.size() - 4)), b = revenue.getLast();
            return a <= 0 ? 0 : (int) Math.round((b - a) * 100.0 / a);
        }

        /** Čo by za firmu dal kupec; hráč to nikdy nevidí. */
        long worth() { return Math.round(base * (0.45 + 0.6 * health)); }

        public long stepCost(int step) { long c = Step.values()[step].cost; return c == 0 ? 0 : Capital.round(c * base / 120_000.0, 50); }
        public long probeCost(int i) { return Capital.round(sk.realms.economy.core.PriceLevel.live(PROBE_COST[i]) * base / 120_000.0, 10); }
    }

    public long nextId = 1;
    /** Firmy na predaj, vo fondoch aj predané (tie kvôli vysvetleniu). */
    public List<Firm> firms = new ArrayList<>();

    public Firm get(long id) { return Capital.find(firms, f -> f.id == id); }

    public List<Firm> offers() { return firms.stream().filter(f -> f.bought < 0).toList(); }

    public List<Firm> of(String fund) { return firms.stream().filter(f -> f.fund.equals(fund)).toList(); }

    long cost(BigFund b) { return firms.stream().filter(f -> f.owned() && f.fund.equals(b.id)).mapToLong(f -> f.paid).sum(); }

    // ---------------------------------------------------------------- ponuka

    Firm create(Random rnd, long day) {
        Set<Integer> used = new java.util.HashSet<>();
        for (Firm f : firms) if (f.soldDay < 0) used.add(f.name);
        List<Integer> names = new ArrayList<>();
        for (int i = 0; i < NAMES; i++) if (!used.contains(i)) names.add(i);
        if (names.isEmpty()) return null;
        Firm f = new Firm();
        f.id = nextId++;
        f.name = names.get(rnd.nextInt(names.size()));
        f.trade = Trade.values()[f.name % Trade.values().length];
        List<Problem> problems = new ArrayList<>(EnumSet.allOf(Problem.class));
        // V ponuke nemajú všetky firmy ten istý problém.
        for (Firm o : offers()) if (problems.size() > 2) problems.remove(o.problem);
        f.problem = problems.get(rnd.nextInt(problems.size()));
        f.base = Capital.round(90_000 + rnd.nextInt(135_000), 1_000);
        f.health = 0.28 + rnd.nextDouble() * 0.14;
        f.price = Capital.round(f.worth() * (0.92 + rnd.nextDouble() * 0.2), 500);
        f.until = day + 10 + rnd.nextInt(8);
        int trend;
        switch (f.problem) {
            case LEADER -> { trend = -(25 + rnd.nextInt(16)); f.stockDays = 34 + rnd.nextInt(18); f.left = 26 + rnd.nextInt(18); }
            case BRANCH -> { trend = -(6 + rnd.nextInt(10)); f.stockDays = 14 + rnd.nextInt(8); f.left = rnd.nextInt(9); }
            case TOOLS -> { trend = -(12 + rnd.nextInt(10)); f.stockDays = 2 + rnd.nextInt(3); f.left = 8 + rnd.nextInt(10); }
            case PEOPLE -> { trend = -(16 + rnd.nextInt(11)); f.stockDays = 4 + rnd.nextInt(4); f.left = 48 + rnd.nextInt(20); }
            case THEFT -> { trend = rnd.nextInt(6); f.stockDays = 9 + rnd.nextInt(5); f.left = rnd.nextInt(8); }
            default -> { trend = -rnd.nextInt(5); f.stockDays = 22 + rnd.nextInt(9); f.left = rnd.nextInt(6); }
        }
        long last = weekly(f);
        double first = last / (1 + trend / 100.0);
        for (int i = 0; i < 4; i++) f.revenue.add(Math.round(first + (last - first) * i / 3.0));
        // Pravý krok a tri iné; poradie je stále, aby sa z neho nedalo hádať.
        List<Integer> wrong = new ArrayList<>();
        for (int i = 0; i <= Step.CHEAPER.ordinal(); i++) if (i != f.problem.ordinal()) wrong.add(i);
        Collections.shuffle(wrong, rnd);
        f.options.add(f.problem.ordinal());
        f.options.addAll(wrong.subList(0, 3));
        Collections.sort(f.options);
        firms.add(f);
        return f;
    }

    private static long weekly(Firm f) { return Math.round(f.base * 0.10 * (0.5 + 0.5 * f.health)); }

    // ---------------------------------------------------------------- akcie

    public Result probe(Ctx c, BigFund b, long id, int which) {
        Firm f = get(id);
        if (f == null || f.soldDay >= 0 || f.bought >= 0 && !f.fund.equals(b.id) || which < 0 || which >= PROBES) return Result.no(Refusal.NOT_FOUND);
        if ((f.probes >> which & 1) == 1) return Result.no(Refusal.ALREADY);
        long cost = f.probeCost(which);
        if (FundBook.cash(c, b) < cost) return Result.no(Refusal.FUND_FUNDS);
        Capital.give(c, Capital.WEALTHY, b.account(), cost, TxType.FUND_COST, "probe " + f.id);
        f.probes |= 1 << which;
        return Result.ok(cost);
    }

    public Result buy(Ctx c, CapitalRules r, BigFund b, long id) {
        Firm f = get(id);
        if (f == null || f.bought >= 0) return Result.no(Refusal.NOT_FOUND);
        if (b.closed) return Result.no(Refusal.CLOSED);
        if (b.ends - c.day() < 14) return Result.no(Refusal.LATER);
        if (of(b.id).stream().filter(Firm::owned).count() >= MAX_FIRMS) return Result.no(Refusal.TOO_MANY);
        if (FundBook.cash(c, b) < f.price) return Result.no(Refusal.FUND_FUNDS);
        Capital.give(c, Capital.RICH, b.account(), f.price, TxType.FUND_DEAL, "buy " + f.id);
        f.fund = b.id;
        f.bought = c.day();
        f.paid = f.price;
        f.nextReport = c.day() + 7;
        b.note(c.day(), "bought", f.word(), Words.money(f.price));
        return Result.ok(f.price);
    }

    /** Jedno rozhodnutie medzi dvoma výkazmi. */
    public Result decide(Ctx c, BigFund b, long id, int step) {
        Firm f = get(id);
        if (f == null || !f.owned() || !f.fund.equals(b.id)) return Result.no(Refusal.NOT_FOUND);
        if (f.waiting) return Result.no(Refusal.WAIT_REPORT);
        if (!f.options.contains(step)) return Result.no(Refusal.ALREADY);
        long cost = f.stepCost(step);
        if (FundBook.cash(c, b) < cost) return Result.no(Refusal.FUND_FUNDS);
        if (cost > 0) Capital.give(c, Capital.WEALTHY, b.account(), cost, TxType.FUND_COST, "step " + f.id);
        f.spent += cost;
        f.waiting = true;
        if (step == Step.SELL.ordinal()) {
            f.forSale = true;
        } else {
            f.done.add(new Done(step, c.day(), cost));
            f.options.remove(Integer.valueOf(step));
            if (!f.options.contains(Step.SELL.ordinal())) f.options.add(Step.SELL.ordinal());
        }
        b.note(c.day(), "step", f.word(), Words.key("capital.step." + Step.values()[step].key()));
        return Result.ok(cost);
    }

    // ---------------------------------------------------------------- denná dávka

    void onNewDay(Ctx c, CapitalState s) {
        firms.removeIf(f -> f.bought < 0 && c.day() >= f.until);
        firms.removeIf(f -> f.soldDay >= 0 && f.soldDay + 84 < c.day());
        while (offers().size() < 2 || offers().size() < OFFERS && c.random().nextInt(3) == 0) if (create(c.random(), c.day()) == null) break;
        for (Firm f : firms) {
            if (!f.owned()) continue;
            BigFund b = s.funds.get(f.fund);
            if (b == null) continue;
            if (f.forSale) sell(c, b, f);
            else if (c.day() >= f.nextReport) report(c, b, f);
        }
    }

    private void report(Ctx c, BigFund b, Firm f) {
        f.nextReport += 7;
        boolean solved = f.solved(), cheaper = f.done.stream().anyMatch(d -> d.step == Step.CHEAPER.ordinal());
        boolean mistake = !f.done.isEmpty() && f.waiting && f.done.getLast().step != f.problem.ordinal();
        f.health = Capital.clamp(f.health + (solved ? 0.15 : -0.05) - (mistake ? 0.03 : 0), 0.1, 1);
        double noise = 0.97 + c.random().nextDouble() * 0.06;
        long revenue = Math.round(weekly(f) * (cheaper ? 1.08 : 1) * noise);
        // Zlacnenie predá viac kusov, ale z každého ostane menej.
        long profit = Math.round(revenue * (-0.12 + 0.30 * f.health - (cheaper ? 0.08 : 0)));
        if (profit > 0) {
            profit = Capital.collect(c, Capital.EVERYONE, b.account(), profit, TxType.FUND_INCOME, "firm " + f.id);
        } else if (profit < 0) {
            long paid = Capital.give(c, Capital.WORKERS, b.account(), Math.min(-profit, FundBook.cash(c, b)), TxType.FUND_INCOME, "firm " + f.id);
            if (paid < -profit) f.health = Math.max(0.1, f.health - 0.05); // fond nemal na mzdy
            profit = -paid;
        }
        f.earned += profit;
        f.reports.add(new Report(c.day(), revenue, profit));
        f.revenue.add(revenue);
        while (f.revenue.size() > 8) f.revenue.removeFirst();
        if (solved) {
            f.stockDays += Integer.signum(12 - f.stockDays) * Math.min(Math.abs(12 - f.stockDays), 9);
            f.left = Math.max(2, f.left * 55 / 100);
        } else if (f.problem == Problem.LEADER) f.stockDays += 3;
        else if (f.problem == Problem.PEOPLE) f.left = Math.min(90, f.left + 4);
        f.waiting = false;
    }

    /** Kupec sa nájde do ďalšieho dňa: magnát, boháči z mesta alebo kupec z prístavu. */
    void sell(Ctx c, BigFund b, Firm f) {
        long price = Capital.round(f.worth() * (0.93 + c.random().nextDouble() * 0.14), 100);
        long got = Capital.money(c, Capital.RICH) > price * 4 ? Capital.collect(c, Capital.RICH, b.account(), price, TxType.FUND_DEAL, "sell " + f.id) : 0;
        if (got < price) {
            TradeBook.City port = TradeBook.City.PORT;
            c.ledger().openCreditAccount(port.account(), "", "trade.port", c.day());
            if (c.pay(TxType.FUND_DEAL, port.account(), b.account(), price - got, "sell " + f.id)) got = price;
        }
        f.soldDay = c.day();
        f.soldFor = got;
        f.forSale = false;
        b.note(c.day(), "sold", f.word(), Words.money(got));
        Capital.news(c, "firm_resold", "exchange", 1, got >= f.paid ? 1 : -1, f.word(), Words.money(f.paid), Words.money(got));
    }

    void sellAll(Ctx c, CapitalState s, BigFund b) { for (Firm f : of(b.id)) if (f.owned()) sell(c, b, f); }

    /** Vysvetlenie po predaji: 0 problém nevyriešený, 1 vyriešený neskoro (po viac než troch výkazoch), 2 vyriešený včas. */
    public static int verdict(Firm f) {
        for (Done d : f.done) if (d.step == f.problem.ordinal()) return d.day - f.bought > 21 ? 1 : 2;
        return 0;
    }
}
