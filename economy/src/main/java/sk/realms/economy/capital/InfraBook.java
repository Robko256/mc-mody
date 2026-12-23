package sk.realms.economy.capital;

import java.util.ArrayList;
import java.util.List;
import sk.realms.economy.capital.Capital.Refusal;
import sk.realms.economy.capital.Capital.Result;
import sk.realms.economy.capital.FundBook.BigFund;
import sk.realms.economy.core.TxType;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.finance.TradeBook;
import sk.realms.economy.finance.TradeBook.City;
import sk.realms.economy.power.Words;

/**
 * Stavby, ktoré zaplatí infraštruktúrny fond a splácajú vozy mýtom (docs/economy/35). Stavba je zatiaľ záznam: skráti cestu na mape
 * obchodu. Most vo svete príde s modom Civilization, mólo s modom Maritime.
 */
public final class InfraBook {
    public enum Project {
        BRIDGE(City.PORT, 120_000, 8, 300, 55), ROAD(City.HIGH, 165_000, 10, 350, 42), PIER(null, 0, 0, 0, 0);

        public final City city;
        public final long cost;
        public final int days;
        /** Údržba za 7 dní a vozy, ktoré tou cestou dnes za 7 dní prejdú. */
        public final long upkeep;
        public final int carts;

        Project(City city, long cost, int days, long upkeep, int carts) {
            this.city = city;
            this.cost = cost;
            this.days = days;
            this.upkeep = upkeep;
            this.carts = carts;
        }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
        public String word() { return Words.key("capital.project." + key()); }
    }

    public static final int IDLE = 0, RAISING = 1, BUILDING = 2, OPEN = 3, PAID_OFF = 4;
    public static final int[] TOLLS = {60, 120, 180};

    /** Týždeň prevádzky: koľko vozov prešlo, koľko išlo okolo a čo ostalo. */
    public record Week(long day, int used, int around, long toll, long upkeep, long paid) {
    }

    public static final class Site {
        public Project project = Project.BRIDGE;
        public int state = IDLE;
        public String fund = "";
        public long started = -1;
        public long opens = -1;
        public int toll = 120;
        /** Vozy za 7 dní; po otvorení pribúdajú, lebo cesta je kratšia. */
        public double traffic;
        public int used;
        public int around;
        public long income;
        /** Koľko už dostali investori a koľko mesto po splatení. */
        public long returned;
        public List<Week> weeks = new ArrayList<>();

        public boolean open() { return state >= OPEN; }
    }

    public List<Site> sites = new ArrayList<>();

    public InfraBook() {
        for (Project p : Project.values()) {
            Site s = new Site();
            s.project = p;
            s.traffic = p.carts;
            sites.add(s);
        }
    }

    public Site site(Project p) { return Capital.find(sites, s -> s.project == p); }

    /** Projekt, na ktorý fond práve vyberá. */
    public Site raising(BigFund f) { return Capital.find(sites, s -> s.state == RAISING && s.fund.equals(f.id)); }

    long missing(Ctx c, BigFund f) {
        Site s = raising(f);
        return s == null ? 0 : Math.max(0, s.project.cost - FundBook.cash(c, f));
    }

    /** Čo investorom zo stavieb ešte patrí v nákupnej cene. */
    long cost(BigFund f) {
        long sum = 0;
        for (Site s : sites) if (s.fund.equals(f.id) && (s.state == BUILDING || s.state == OPEN)) sum += Math.max(0, s.project.cost - s.returned);
        return sum;
    }

    public static long goal(CapitalRules r, Site s) { return s.project.cost * r.infraReturnPct() / 100; }

    public Result start(Ctx c, BigFund f, int project) {
        if (f.closed) return Result.no(Refusal.CLOSED);
        if (project < 0 || project >= Project.PIER.ordinal()) return Result.no(Refusal.LATER);
        Site s = site(Project.values()[project]);
        if (s.state != IDLE) return Result.no(Refusal.ALREADY);
        if (raising(f) != null) return Result.no(Refusal.BUSY);
        s.state = RAISING;
        s.fund = f.id;
        f.note(c.day(), "raising", s.project.word(), Words.money(s.project.cost));
        return Result.ok(s.project.cost);
    }

    public Result toll(BigFund f, int project, int toll) {
        if (project < 0 || project >= sites.size()) return Result.no(Refusal.NOT_FOUND);
        Site s = site(Project.values()[project]);
        if (s.state == PAID_OFF || !s.fund.equals(f.id)) return Result.no(Refusal.NOT_OWNER);
        s.toll = Math.max(TOLLS[0], Math.min(TOLLS[2], toll));
        return Result.ok(s.toll);
    }

    /** Aká časť vozov si za mýto kúpi kratšiu cestu; zvyšok ide okolo zadarmo. */
    static double share(int toll) { return Capital.clamp(1.17 - toll * 0.0115 / 3, 0.1, 1); }

    void onNewDay(Ctx c, CapitalRules r, CapitalState all) {
        for (Site s : sites) {
            BigFund f = s.fund.isEmpty() ? null : all.funds.get(s.fund);
            switch (s.state) {
                case RAISING -> {
                    if (f == null) s.state = IDLE;
                    else if (FundBook.cash(c, f) >= s.project.cost) {
                        Capital.give(c, Capital.WORKERS, f.account(), s.project.cost, TxType.FUND_COST, "build " + s.project.key());
                        s.state = BUILDING;
                        s.started = c.day();
                        s.opens = c.day() + s.project.days;
                        f.note(c.day(), "building", s.project.word());
                        Capital.news(c, "road_started", "city", 2, 1, s.project.word(), Words.money(s.project.cost));
                    }
                }
                case BUILDING -> {
                    if (c.day() < s.opens) continue;
                    s.state = OPEN;
                    if (f != null) f.note(c.day(), "opened", s.project.word());
                    Capital.news(c, "road_opened", "city", 3, 1, s.project.word(), Words.key("trade.city." + s.project.city.name().toLowerCase(java.util.Locale.ROOT)), Words.money(s.toll));
                }
                case OPEN, PAID_OFF -> run(c, r, s, f);
                default -> {
                }
            }
        }
    }

    private void run(Ctx c, CapitalRules r, Site s, BigFund f) {
        // Kratšia a lacná cesta priláka ďalších kupcov, drahá nie.
        s.traffic = Math.min(s.project.carts * 1.4, s.traffic + s.project.carts * 0.012 * share(s.toll));
        double today = s.traffic / 7 + c.random().nextGaussian() * 0.9;
        int carts = (int) Math.max(0, Math.floor(today + c.random().nextDouble())), pass = 0;
        for (int i = 0; i < carts; i++) if (c.random().nextDouble() < share(s.toll)) pass++;
        s.around += carts - pass;
        City city = s.project.city;
        c.ledger().openCreditAccount(city.account(), "", "trade." + city.name().toLowerCase(java.util.Locale.ROOT), c.day());
        if (pass > 0) pay(c, s, f, city.account(), (long) pass * s.toll, pass);
        if (c.day() % 7 != 0) return;
        String from = s.state == OPEN && f != null ? f.account() : c.cityTreasury();
        long have = s.state == OPEN && f != null ? f.pending : s.income;
        long upkeep = Capital.give(c, Capital.WORKERS, from, Math.min(s.project.upkeep, have), TxType.FUND_COST, "upkeep " + s.project.key());
        long rest = Math.max(0, have - upkeep), paid = 0;
        if (s.state == OPEN && f != null) {
            long due = Math.min(rest, goal(r, s) - s.returned), fee = due * f.manageBps / 10_000 * 2;
            f.pending = 0;
            c.pay(TxType.FUND_FEE, f.account(), FundBook.manager(c, f), fee, f.id);
            paid = FundBook.distribute(c, f, due - fee);
            // Čo prevyšuje dohodnutú sumu, patrí už mestu.
            if (rest > due) c.pay(TxType.TOLL, f.account(), c.cityTreasury(), rest - due, s.project.key());
            s.returned += due;
        }
        s.weeks.add(new Week(c.day(), s.used, s.around, s.income, upkeep, paid));
        while (s.weeks.size() > 12) s.weeks.removeFirst();
        s.used = s.around = 0;
        s.income = 0;
        if (s.state == OPEN && f != null && s.returned >= goal(r, s)) {
            s.state = PAID_OFF;
            f.note(c.day(), "paid_off", s.project.word());
            Capital.news(c, "road_paid", "city", 2, 1, s.project.word());
        }
    }

    private void pay(Ctx c, Site s, BigFund f, String payer, long toll, int carts) {
        boolean fund = s.state == OPEN && f != null;
        if (!c.pay(TxType.TOLL, payer, fund ? f.account() : c.cityTreasury(), toll, s.project.key())) return;
        if (fund) f.pending += toll;
        s.income += toll;
        s.used += carts;
    }

    /** Čo z otvorených ciest vidí obchod medzi mestami. */
    TradeBook.Roads roads(java.util.function.Supplier<Ctx> c, CapitalState all) {
        return new TradeBook.Roads() {
            private Site open(City city) { return Capital.find(sites, s -> s.open() && s.project.city == city); }
            @Override public int saves(City city) { return open(city) == null ? 0 : 1; }
            @Override public long toll(City city) { Site s = open(city); return s == null ? 0 : s.toll; }
            @Override public void used(City city, String payer, long toll) {
                Site s = open(city);
                if (s != null) pay(c.get(), s, all.funds.get(s.fund), payer, toll, 1);
            }
        };
    }
}
