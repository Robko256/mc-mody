package sk.realms.economy.finance;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyCategory;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.Employment;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.finance.Finance.Refusal;
import sk.realms.economy.finance.Finance.Result;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.NpcFirm;

/**
 * Holding: dcéry, najatí manažéri a presuny peňazí (docs/economy/31). Dcéra hráča ostáva jeho firmou (majiteľom je
 * hráč), holding ju len riadi; firma z burzy je dcérou, kým holding drží aspoň 51 % akcií.
 */
public final class HoldingBook {
    public static final int EXPAND = 0, PROFIT = 1, GROW = 2, HOLD = 3;
    public static final int OWN_SALE = 1, OWN_PEOPLE = 2, OWN_DIVIDENDS = 4, OWN_LOANS = 8;
    /** Týždenný plat manažéra podľa úrovne 1–5 a koľko z práce ľudí premení na tovar (v %). */
    public static final long[] SALARY = {300, 560, 1_050, 1_750, 2_800};
    public static final int[] SKILL = {100, 112, 125, 140, 160};
    /** Hodnota práce jedného NPC robotníka za deň pri úrovni 1 (stotiny eura) a jeho mzda. */
    static final long WORK_VALUE = 39_000;
    /** Manažér dcéry najíma ľudí bez vzdelania za bežnú mzdu mesta. */
    static long wage(Ctx c) { return c.companies().marketWage(0); }
    /** Akú časť peňazí domácností za deň firma s takým manažérom predá (v stotinách percenta). */
    static final int[] DEMAND_BPS = {15, 19, 25, 34, 46};
    public static final int MAX_DAUGHTERS = 8;
    public static final long CONTROL = Listing.SHARES * 51 / 100;

    /** Spôsoby presunu: služby, majetok pod cenu, pôžička so zástavou. Strop v % hotovosti dcéry a váha podozrenia. */
    public static final int[] SIPHON_MAX = {25, 35, 10};
    public static final int[] SIPHON_WEIGHT = {100, 70, 40};
    static final int DECAY = 10;

    public static final class Group {
        public Map<String, Daughter> daughters = new LinkedHashMap<>();
        public long lastWeekProfit;
    }

    public static final class Daughter {
        /** 0 = vedie majiteľ sám. */
        public int manager;
        public int goal = PROFIT;
        public int own;
        public int suspicion;
        /** Presunuté za posledné týždne (index 0 = tento týždeň), najviac 4. */
        public List<Long> siphoned = new ArrayList<>(List.of(0L));
        /** Účet dcéry na začiatku týždňa a jej výsledok za posledný týždeň (na obrazovku a strom). */
        public long weekIncome;
        public long weekCosts;
        public long lastProfit;
        public long lastDividend;
        /** Koľko by si mesto od firmy kúpilo za deň (€). */
        public long demand;
        public String note = "";

        public long siphonedTotal() { return siphoned.stream().mapToLong(Long::longValue).sum(); }
    }

    public Map<String, Group> groups = new LinkedHashMap<>();

    /** Prezrel nedávno účty dcéry audítor? Presun potom vyjde najavo skôr. */
    private transient java.util.function.Predicate<String> audited;

    public void setAudited(java.util.function.Predicate<String> f) { audited = f; }

    public Group group(String holdingId) { return groups.computeIfAbsent(holdingId, k -> new Group()); }

    // ---------------------------------------------------------------- skupina

    public static Company holding(Ctx c, String holdingId, String owner) {
        Company h = c.companies().company(holdingId).orElse(null);
        return h != null && h.active() && h.type() == CompanyType.HOLDING && h.ownedBy(OwnerKind.PLAYER, owner) ? h : null;
    }

    /** Podiel holdingu v dcére (v % × 10, teda 0–1000 akcií). Firma mimo burzy patrí hráčovi celá. */
    public long share(Ctx c, String holdingId, String companyId) {
        Listing l = c.invest().listings.get(companyId);
        if (l == null) return Listing.SHARES;
        return c.invest().shares(c.investCtx(), l, Company.accountId(holdingId));
    }

    public Result attach(Ctx c, String holdingId, String owner, String companyId) {
        if (holding(c, holdingId, owner) == null) return Result.no(Refusal.NOT_OWNER);
        Group g = group(holdingId);
        if (groups.values().stream().anyMatch(x -> x.daughters.containsKey(companyId))) return Result.no(Refusal.ALREADY);
        if (g.daughters.size() >= MAX_DAUGHTERS) return Result.no(Refusal.TOO_MANY);
        if (c.invest().listings.containsKey(companyId)) {
            // Akcie, ktoré má hráč na sebe, prejdú do holdingu; vlastníkom ostáva ten istý človek.
            // Najprv sa overí kontrola; pri odmietnutí ostanú akcie tam, kde boli.
            Listing l = c.invest().listings.get(companyId);
            if (share(c, holdingId, companyId) + c.invest().shares(c.investCtx(), l, "player:" + owner) < CONTROL) return Result.no(Refusal.NO_SHARES);
            c.invest().transfer(c.investCtx(), companyId, "player:" + owner, Company.accountId(holdingId), Listing.SHARES);
        } else {
            Company d = c.companies().company(companyId).orElse(null);
            if (d == null || !d.active() || !d.ownedBy(OwnerKind.PLAYER, owner)) return Result.no(Refusal.NOT_OWNER);
            if (d.type() == CompanyType.HOLDING) return Result.no(Refusal.NOT_ALLOWED);
        }
        g.daughters.put(companyId, new Daughter());
        return Result.ok(0);
    }

    public Result detach(Ctx c, String holdingId, String owner, String companyId) {
        if (holding(c, holdingId, owner) == null) return Result.no(Refusal.NOT_OWNER);
        Daughter d = group(holdingId).daughters.get(companyId);
        if (d == null) return Result.no(Refusal.NOT_FOUND);
        if (d.suspicion > 0) return Result.no(Refusal.NOT_ALLOWED); // z podozrenia sa nedá utiecť predajom
        group(holdingId).daughters.remove(companyId);
        return Result.ok(0);
    }

    /** Dá sa do firmy najať manažér? Banky, poisťovne a NPC firmy z burzy majú vlastné vedenie. */
    public static boolean manageable(Ctx c, String companyId) {
        return c.npc().firm(companyId) == null
                && c.companies().company(companyId).filter(x -> x.active() && x.ownerKind() == OwnerKind.PLAYER
                && x.type().category() != CompanyCategory.FINANCE && x.type() != CompanyType.HOLDING).isPresent();
    }

    public Result manage(Ctx c, String holdingId, String owner, String companyId, int level, int goal, int own) {
        if (holding(c, holdingId, owner) == null) return Result.no(Refusal.NOT_OWNER);
        Daughter d = group(holdingId).daughters.get(companyId);
        if (d == null) return Result.no(Refusal.NOT_FOUND);
        if (level > 0 && !manageable(c, companyId)) return Result.no(Refusal.MANAGER);
        d.manager = Math.max(0, Math.min(5, level));
        d.goal = Math.max(0, Math.min(HOLD, goal));
        d.own = own & 15;
        d.note = "";
        return Result.ok(level > 0 ? sk.realms.economy.core.PriceLevel.live(SALARY[d.manager - 1]) : 0);
    }

    /** Peniaze v skupine: dole vklad do dcéry, hore dividenda. Firma z burzy vypláca dividendu všetkým vlastníkom. */
    public Result move(Ctx c, String holdingId, String owner, String companyId, long amount, boolean up) {
        if (holding(c, holdingId, owner) == null) return Result.no(Refusal.NOT_OWNER);
        if (!group(holdingId).daughters.containsKey(companyId)) return Result.no(Refusal.NOT_FOUND);
        if (amount <= 0) return Result.no(Refusal.AMOUNT);
        String h = Company.accountId(holdingId);
        String d = account(c, companyId);
        if (!up) return c.pay(TxType.COMPANY_CAPITAL, h, d, amount, "group") ? Result.ok(amount) : Result.no(Refusal.COMPANY_FUNDS);
        return dividend(c, holdingId, owner, companyId, amount);
    }

    private Result dividend(Ctx c, String holdingId, String owner, String companyId, long amount) {
        if (c.npc().firm(companyId) != null) return Result.no(Refusal.NOT_ALLOWED); // dividendu určuje jej predstavenstvo
        if (amount > free(c, companyId)) return Result.no(Refusal.COMPANY_FUNDS);
        if (c.invest().listings.containsKey(companyId)) {
            var r = c.invest().dividend(c.investCtx(), owner, companyId, amount);
            return r.ok() ? Result.ok(amount * share(c, holdingId, companyId) / Listing.SHARES) : Result.no(Refusal.COMPANY_FUNDS);
        }
        return c.pay(TxType.DIVIDEND, account(c, companyId), Company.accountId(holdingId), amount, "group") ? Result.ok(amount) : Result.no(Refusal.COMPANY_FUNDS);
    }

    /** Čo sa dá z dcéry vybrať, aby neklesla pod povinné rezervy (banka, poisťovňa). */
    public long free(Ctx c, String companyId) {
        long floor = c.companies().company(companyId).filter(x -> x.ownerKind() == OwnerKind.PLAYER).map(c.companies()::withdrawFloor).orElse(0L);
        return Math.max(0, c.ledger().balance(account(c, companyId)) - floor);
    }

    public static String account(Ctx c, String companyId) {
        NpcFirm f = c.npc().firm(companyId);
        return f != null ? f.accountId() : Company.accountId(companyId);
    }

    // ---------------------------------------------------------------- presuny (tunelovanie)

    /** Má dcéra niekoho, koho presun poškodí? (iní vlastníci alebo veritelia) */
    public boolean outsiders(Ctx c, FinanceState s, String holdingId, String companyId) {
        NpcFirm f = c.npc().firm(companyId);
        if (f != null && f.loan() > 0) return true;
        return share(c, holdingId, companyId) < Listing.SHARES || s.credit.debt(Company.accountId(companyId)) > 0;
    }

    public long siphonMax(Ctx c, String companyId, int method) { return free(c, companyId) * SIPHON_MAX[method] / 100; }

    /** O koľko presun zvýši podozrenie. */
    public int suspicionOf(Ctx c, FinanceState s, String holdingId, String companyId, int method, long amount) {
        if (!outsiders(c, s, holdingId, companyId)) return 0;
        long cash = Math.max(1, c.ledger().balance(account(c, companyId)));
        return (int) Math.min(100, Math.max(1, amount * SIPHON_WEIGHT[method] / cash));
    }

    /** Šanca kontroly za týždeň v %. */
    public static int auditChance(FinanceRules r, int suspicion) { return Math.min(95, Math.min(100, suspicion) * r.auditFactorPct() / 100); }

    public Result siphon(Ctx c, FinanceState s, String holdingId, String owner, String companyId, int method, long amount) {
        if (holding(c, holdingId, owner) == null) return Result.no(Refusal.NOT_OWNER);
        Daughter d = group(holdingId).daughters.get(companyId);
        if (d == null || method < 0 || method > 2) return Result.no(Refusal.NOT_FOUND);
        if (amount <= 0) return Result.no(Refusal.AMOUNT);
        if (amount > siphonMax(c, companyId, method)) return Result.no(Refusal.LIMIT);
        int add = suspicionOf(c, s, holdingId, companyId, method, amount);
        if (!c.pay(TxType.GROUP_TRANSFER, account(c, companyId), Company.accountId(holdingId), amount, "group " + method)) return Result.no(Refusal.COMPANY_FUNDS);
        d.suspicion = Math.min(100, d.suspicion + add);
        if (add > 0) d.siphoned.set(0, d.siphoned.getFirst() + amount);
        return Result.ok(amount);
    }

    private void audit(Ctx c, String holdingId, String companyId, Daughter d) {
        if (d.suspicion > 0 && d.siphonedTotal() > 0 && c.random().nextInt(100) < (audited != null && audited.test(companyId) ? Math.min(95, auditChance(c.rules(), d.suspicion) * 2) : auditChance(c.rules(), d.suspicion))) {
            Company h = c.companies().company(holdingId).orElse(null);
            long back = d.siphonedTotal();
            long fine = back * c.rules().finePct() / 100;
            String from = Company.accountId(holdingId);
            String person = h == null ? from : "player:" + h.owner();
            long returned = collect(c, from, person, account(c, companyId), back);
            long paid = collect(c, from, person, c.cityTreasury(), fine);
            c.publicEvent("holding_caught", from, returned + paid, Map.of("name", h == null ? "" : h.name(), "daughter", name(c, companyId), "fine", Long.toString(paid)));
            d.suspicion = 0;
            d.siphoned = new ArrayList<>(List.of(0L));
            d.note = "caught";
            return;
        }
        d.suspicion = Math.max(0, d.suspicion - DECAY);
        d.siphoned.addFirst(0L);
        while (d.siphoned.size() > 4) d.siphoned.removeLast();
    }

    /** Zoberie sumu z holdingu a čo chýba, od jeho majiteľa. */
    private static long collect(Ctx c, String from, String person, String to, long amount) {
        long a = Math.min(amount, Math.max(0, c.ledger().balance(from)));
        if (a > 0) c.pay(TxType.FINE, from, to, a, "audit");
        long b = Math.min(amount - a, c.ledger().hasAccount(person) ? Math.max(0, c.ledger().balance(person)) : 0);
        if (b > 0) c.pay(TxType.FINE, person, to, b, "audit");
        return a + b;
    }

    public static String name(Ctx c, String companyId) {
        NpcFirm f = c.npc().firm(companyId);
        if (f != null) return f.nameKey();
        return c.companies().company(companyId).map(Company::name).orElse("");
    }

    // ---------------------------------------------------------------- manažér

    /** Čo firma daného typu vyrába; prázdne = služby domácnostiam. */
    static List<String> goods(CompanyType t) {
        return switch (t) {
            case FARM -> List.of("minecraft:wheat", "minecraft:carrot", "minecraft:potato", "minecraft:leather", "minecraft:white_wool");
            case FORESTRY -> List.of("minecraft:oak_log");
            case MINING -> List.of("minecraft:cobblestone", "minecraft:coal", "minecraft:iron_ingot", "minecraft:emerald");
            case WORKSHOP -> List.of("minecraft:iron_ingot", "minecraft:glass", "minecraft:bricks");
            case BAKERY -> List.of("minecraft:bread");
            case TAILOR -> List.of("minecraft:white_wool", "minecraft:leather");
            case CONSTRUCTION -> List.of("minecraft:bricks", "minecraft:glass", "minecraft:cobblestone");
            default -> List.of();
        };
    }

    public static int workers(Ctx c, String companyId) {
        int n = 0;
        for (Employment e : c.companies().employees(companyId)) if (e.npc() && !e.accountant()) n += e.headcount();
        return n;
    }

    /**
     * Deň práce. Robotníci vyrobia hodnotu podľa schopnosti manažéra a mesto ju kúpi: domácnosti minú u jednej firmy len
     * malú časť peňazí, o rovnaký typ firmy sa delia. Keď si predaj určuje majiteľ, tovar ide do jeho skladu na trhovisku.
     */
    private void work(Ctx c, Company co, Daughter d, int rivals) {
        int workers = workers(c, co.id());
        if (workers == 0) return;
        d.weekCosts += workers * wage(c);
        long made = workers * sk.realms.economy.core.PriceLevel.live(WORK_VALUE) * SKILL[d.manager - 1] / 100;
        List<String> goods = goods(co.type());
        if ((d.own & OWN_SALE) != 0 && !goods.isEmpty()) {
            for (String id : goods) {
                MarketGood g = c.marketRules().good(id);
                if (g == null) continue;
                long value = made / goods.size();
                long units = value / g.basePrice() + (c.random().nextInt((int) g.basePrice()) < value % g.basePrice() ? 1 : 0);
                c.economy().market().addToWarehouse(co.owner(), id, units);
            }
            return;
        }
        long money = c.npc().householdMoney(c.ledger());
        long demand = money * DEMAND_BPS[d.manager - 1] / 10_000 / Math.max(1, rivals);
        d.demand = demand;
        long sales = Math.min(made / 100, demand);
        for (HouseholdGroup g : c.npc().groups()) {
            long part = money <= 0 ? 0 : sales * Math.max(0, c.ledger().balance(g.accountId())) / money;
            if (part > 0 && c.pay(TxType.NPC_SALES, g.accountId(), co.accountId(), part, "sales")) d.weekIncome += part;
        }
    }

    /** Raz za 7 dní: plat, nábor alebo prepúšťanie, dividenda do holdingu a prípadný úver podľa cieľa. */
    private void decide(Ctx c, FinanceState s, String holdingId, Company co, Daughter d) {
        long salary = sk.realms.economy.core.PriceLevel.live(SALARY[d.manager - 1]);
        var rich = c.npc().groups().getLast();
        if (!c.pay(TxType.MANAGER_PAY, co.accountId(), rich.accountId(), Math.min(salary, Integer.MAX_VALUE), "manager")) {
            d.manager = 0;
            d.note = "manager_left";
            return;
        }
        d.weekCosts += salary;
        long profit = d.weekIncome - d.weekCosts;
        d.lastProfit = profit;
        int workers = workers(c, co.id());
        long cash = c.ledger().balance(co.accountId());
        d.note = "";
        if ((d.own & OWN_PEOPLE) == 0) {
            int step = d.goal == EXPAND ? 3 : d.goal == GROW ? 2 : 1;
            // Nový človek sa oplatí, len ak by jeho prácu mal kto kúpiť; keď ľudia vyrábajú nadarmo, manažér prepúšťa.
            long each = sk.realms.economy.core.PriceLevel.live(WORK_VALUE) * SKILL[d.manager - 1] / 10_000;
            boolean own = (d.own & OWN_SALE) != 0;
            boolean worth = workers == 0 || own || d.demand >= each * (workers + 1) * (d.goal == PROFIT ? 90 : 70) / 100;
            boolean idle = !own && d.demand * 100 < each * workers * 85;
            int next = workers;
            if (d.goal != HOLD || workers == 0) {
                if (worth && cash > (workers + step) * wage(c) * 7 * 2) next = Math.min(50, workers + step);
                else if (idle) next = Math.max(1, workers - 1);
            }
            if (next != workers) {
                hire(c, co, next);
                d.note = next > workers ? "hired" : "fired";
            }
        }
        if ((d.own & OWN_LOANS) == 0 && d.goal == EXPAND && cash < workers * wage(c) * 7 * 2) {
            long want = Math.min(15_000, s.credit.freeLimit(c, co.accountId()));
            if (want >= 500 && s.credit.take(c, co.accountId(), co.owner(), c.npc().banks().getFirst().id(), want, 8, Loan.NONE, "", 0).ok()) d.note = "loan";
        }
        if ((d.own & OWN_DIVIDENDS) == 0 && profit > 0) {
            int pct = switch (d.goal) { case EXPAND -> 0; case PROFIT -> 80; case GROW -> 30; default -> 100; };
            long reserve = workers * wage(c) * 7;
            long pay = Math.min(profit * pct / 100, Math.min(free(c, co.id()), cash) - reserve);
            d.lastDividend = pay > 0 && dividend(c, holdingId, co.owner(), co.id(), pay).ok() ? pay : 0;
        }
    }

    static void hire(Ctx c, Company co, int n) {
        String account = sk.realms.economy.world.CompanyService.NPC_WORKERS_ACCOUNT;
        c.companies().employ(co.id(), new Employment(sk.realms.economy.world.CompanyService.NPC_WORKERS, account, true, n, wage(c), c.day(), 0), c.day());
    }

    // ---------------------------------------------------------------- denná dávka

    void onNewDay(Ctx c, FinanceState s) {
        boolean week = c.day() % 7 == 0;
        groups.keySet().removeIf(id -> c.companies().company(id).filter(Company::active).isEmpty());
        Map<CompanyType, Integer> rivals = new java.util.EnumMap<>(CompanyType.class);
        for (Group g : groups.values()) {
            g.daughters.forEach((id, d) -> c.companies().company(id).filter(co -> d.manager > 0).ifPresent(co -> rivals.merge(co.type(), 1, Integer::sum)));
        }
        for (Map.Entry<String, Group> x : groups.entrySet()) {
            Group g = x.getValue();
            g.daughters.keySet().removeIf(id -> gone(c, x.getKey(), id));
            long total = 0;
            for (Map.Entry<String, Daughter> y : g.daughters.entrySet()) {
                Daughter d = y.getValue();
                Company co = c.companies().company(y.getKey()).orElse(null);
                if (d.manager > 0 && co != null) work(c, co, d, rivals.get(co.type()));
                if (!week) continue;
                NpcFirm f = c.npc().firm(y.getKey());
                if (d.manager > 0 && co != null) decide(c, s, x.getKey(), co, d);
                else if (f != null) d.lastProfit = f.lastWeekProfit();
                else d.lastProfit = c.companies().lastReport(y.getKey()).map(r -> r.revenue() - r.wages() - r.costs()).orElse(0L);
                d.weekIncome = d.weekCosts = 0;
                audit(c, x.getKey(), y.getKey(), d);
                total += d.lastProfit;
            }
            if (week) g.lastWeekProfit = total;
        }
    }

    private boolean gone(Ctx c, String holdingId, String companyId) {
        NpcFirm f = c.npc().firm(companyId);
        if (f != null) return !f.active() || share(c, holdingId, companyId) < CONTROL;
        Company co = c.companies().company(companyId).orElse(null);
        return co == null || !co.active() || c.invest().listings.containsKey(companyId) && share(c, holdingId, companyId) < CONTROL
                && !co.ownedBy(OwnerKind.PLAYER, c.companies().company(holdingId).map(Company::owner).orElse(""));
    }
}
