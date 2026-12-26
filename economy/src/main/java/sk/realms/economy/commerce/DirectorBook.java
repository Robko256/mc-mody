package sk.realms.economy.commerce;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sk.realms.economy.commerce.Commerce.Refusal;
import sk.realms.economy.commerce.Commerce.Result;
import sk.realms.economy.commerce.ShopBook.Line;
import sk.realms.economy.commerce.ShopBook.Shop;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.Employment;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.invest.Fund;
import sk.realms.economy.invest.FundType;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.npc.BankProducts;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.world.CompanyService;

/**
 * Riaditelia podnikov (docs/economy/60): majiteľ povie cieľ, riaditeľ robí to isté, čo by v okne podniku, banky alebo fondov robil
 * hráč. Väčší výdavok si vypýta ({@link Wish}), o probléme povie; zvyšok beží bez majiteľa. Berie si desatinu zo zisku.
 */
public final class DirectorBook {
    public enum Goal { EARN, GROW, CRUSH }

    /** Čo riaditeľ sám nespraví, lebo to stojí väčšie peniaze alebo mení podnik. */
    public enum Wish { NONE, EQUIPMENT, TERMINAL, FUND }

    /** Desatina zo zisku. */
    public static final int CUT_PCT = 10;
    /** Najviac toľko ľudí najme sám. */
    private static final int MAX_STAFF = 20;
    /** O toľko percent denne najviac posunie cenu, aby sa zákazníci stihli prispôsobiť. */
    private static final int PRICE_STEP_PCT = 8;

    public static final class Director {
        public String name = "";
        public Goal goal = Goal.EARN;
        public long since;
        public Wish wish = Wish.NONE;
        public long wishCost;
        /** Koľko dní po sebe podnik prerába. */
        public int losing;
        /** Komu konkuruje (UUID hráča): ceny drží pod jeho cenami. Prázdne = nikomu. */
        public String against = "";
        /** Hráč ho už aspoň raz za deň predbehol v počte zákazníkov. */
        public boolean beaten;
    }

    /** Konkurent zlacnil tovar pod cenu hráča. */
    public record Cut(String company, String item, long from, long to) { }

    /** Riaditeľ podľa id podniku. */
    public Map<String, Director> directors = new LinkedHashMap<>();

    public Director of(String company) { return directors.get(company); }

    public Director hire(String company, String name, Goal goal, long day) {
        Director d = new Director();
        d.name = name;
        d.goal = goal;
        d.since = day;
        directors.put(company, d);
        return d;
    }

    /** Ranná práca riaditeľov po uzávierke včerajška. */
    void onNewDay(Finance.Ctx c, CommerceRules r, CommerceState s) {
        directors.keySet().removeIf(id -> c.companies().company(id).filter(Company::active).isEmpty());
        for (Map.Entry<String, Director> e : directors.entrySet()) {
            Company co = c.companies().company(e.getKey()).orElseThrow();
            Director d = e.getValue();
            Shop shop = s.shops.shops.get(co.id());
            if (shop != null && ShopBook.active(c, shop)) {
                if (!d.against.isEmpty() && outsold(c, s, shop, d.against)) d.beaten = true;
                shop(c, r, s, co, shop, d);
                continue;
            }
            if (c.day() % 7 != 0) continue;
            long week = week(c, s, co.id());
            d.losing = week < 0 ? d.losing + 7 : 0;
            cut(c, co, week);
            switch (co.type()) {
                case BANK -> bank(c, co, d);
                case INVESTMENT_COMPANY -> funds(c, co, d);
                case MARKETPLACE -> {
                    PlaceBook.Place place = s.places.places.get(co.id());
                    if (place != null) s.places.fee(place, c.marketRules().feeBps() * switch (d.goal) { case EARN -> 100; case GROW -> 60; case CRUSH -> 20; } / 100);
                }
                default -> { }
            }
        }
    }

    /** Zisk podniku za posledný týždeň. */
    public static long week(Finance.Ctx c, CommerceState s, String company) {
        Shop shop = s.shops.shops.get(company);
        if (shop != null && !shop.places.isEmpty()) return shop.profits.stream().skip(Math.max(0, shop.profits.size() - 7)).mapToLong(Long::longValue).sum();
        var last = c.companies().lastReport(company);
        var now = c.companies().currentPeriod(company, c.day());
        return last.isPresent() ? last.get().profit() : now == null ? 0 : now.profit();
    }

    private static long cut(Finance.Ctx c, Company co, long profit) {
        long part = profit * CUT_PCT / 100;
        return part > 0 && c.pay(TxType.MANAGER_PAY, co.accountId(), c.npc().groups().getLast().accountId(), part, "director") ? part : 0;
    }

    // ---------------------------------------------------------------- podnik s pultom

    private void shop(Finance.Ctx c, CommerceRules r, CommerceState s, Company co, Shop shop, Director d) {
        long profit = shop.profits.isEmpty() ? 0 : shop.profits.getLast();
        d.losing = profit < 0 ? d.losing + 1 : 0;
        long part = cut(c, co, profit);
        if (part > 0) shop.profits.set(shop.profits.size() - 1, profit - part);
        long money = c.ledger().balance(co.accountId());
        staff(c, r, co, shop, d);
        List<Evening.Idea> ideas = Evening.yesterday(c, r, s.live, co, shop);
        for (Line l : List.copyOf(shop.lines)) {
            // Tovar, ktorý si majiteľ nosí sám, riaditeľ neobjednáva.
            if (l.refill > 0 && l.sold + l.missed > 0) l.refill = Math.min(ShopBook.MAX_STOCK, (l.sold + l.missed) * 11 / 10 + 2);
            price(c, r, s, shop, l, d);
        }
        long worth = Math.max(2, shop.revenue / 50);
        d.wish = Wish.NONE;
        for (Evening.Idea i : ideas) {
            boolean good = i.gain() >= worth;
            if (i.kind() == Evening.Kind.EQUIPMENT && d.wish == Wish.NONE && (good && i.gain() * 56 >= i.value() || d.goal != Goal.EARN && profit > 0)) wish(d, Wish.EQUIPMENT, i.value());
            if (i.kind() == Evening.Kind.TERMINAL && good) wish(d, Wish.TERMINAL, 0);
        }
        // Každý deň najviac jedna zmena, aby bolo vidieť, čo priniesla.
        for (Evening.Idea i : ideas) {
            boolean mine = i.kind() == Evening.Kind.ADD || i.kind() == Evening.Kind.MATERIALS || i.kind() == Evening.Kind.ADVERT;
            boolean push = d.goal == Goal.CRUSH && i.kind() != Evening.Kind.ADD || d.goal == Goal.GROW && i.kind() == Evening.Kind.ADVERT;
            if (!mine || i.gain() < worth && !(push && d.losing < 3 && money > shop.revenue)) continue;
            if (Evening.act(c, r, s.shops, s.live, shop, i).ok()) break;
        }
        // Keď sa tri dni prerába, reklama ide dole ako prvá.
        if (d.losing >= 3 && shop.advert > 0) s.shops.advert(r, shop, shop.advert - 1);
    }

    private static void wish(Director d, Wish w, long cost) {
        d.wish = w;
        d.wishCost = cost;
    }

    /** Najnižšia cena toho istého tovaru v podnikoch hráča; 0 = nepredáva ho. */
    public static long theirs(Finance.Ctx c, CommerceState s, String player, String item) {
        long best = 0;
        for (Shop x : s.shops.shops.values()) {
            Line l = x.line(item);
            if (l == null || l.price <= 0 || !ShopBook.active(c, x) || !c.companies().company(x.company).map(co -> co.ownedBy(OwnerKind.PLAYER, player)).orElse(false)) continue;
            if (best == 0 || l.price < best) best = l.price;
        }
        return best;
    }

    /** Konkurent si cez deň všimne ceny hráča a zlacní pod ne, nikdy však nie pod svoje náklady. */
    public List<Cut> react(Finance.Ctx c, CommerceRules r, CommerceState s) {
        List<Cut> out = new ArrayList<>();
        for (Map.Entry<String, Director> e : directors.entrySet()) {
            Shop shop = s.shops.shops.get(e.getKey());
            if (e.getValue().against.isEmpty() || shop == null || !ShopBook.active(c, shop)) continue;
            for (Line l : shop.lines) {
                long theirs = theirs(c, s, e.getValue().against, l.item);
                if (theirs <= 0 || l.price < theirs) continue;
                Forecast f = s.live.forecast(c, r, shop, l);
                if (f == null) continue;
                long to = Math.max((long) Math.ceil(f.cost) + 1, theirs - 1);
                if (to >= l.price) continue;
                out.add(new Cut(shop.company, l.item, l.price, to));
                l.price = to;
            }
        }
        return out;
    }

    /** Predbehol včera hráč konkurenta? Porovnáva sa len s podnikmi, ktoré predávajú aspoň jednu rovnakú vec. */
    private static boolean outsold(Finance.Ctx c, CommerceState s, Shop rival, String player) {
        int his = rival.bought[0] + rival.bought[1] + rival.bought[2];
        for (Shop x : s.shops.shops.values()) {
            if (x.lines.stream().noneMatch(l -> rival.line(l.item) != null) || !c.companies().company(x.company).map(co -> co.ownedBy(OwnerKind.PLAYER, player)).orElse(false)) continue;
            if (x.bought[0] + x.bought[1] + x.bought[2] > his) return true;
        }
        return false;
    }

    private void price(Finance.Ctx c, CommerceRules r, CommerceState s, Shop shop, Line l, Director d) {
        Forecast f = s.live.forecast(c, r, shop, l);
        if (f == null || f.usual <= 0) return;
        long theirs = d.against.isEmpty() ? 0 : theirs(c, s, d.against, l.item);
        long goalPrice = theirs > 0 ? Math.max((long) Math.ceil(f.cost) + 1, Math.min(f.usual * 105 / 100, theirs - 1)) : switch (d.goal) {
            case EARN -> f.best();
            case GROW -> (f.usual + Math.max(f.usual, f.best())) / 2;
            case CRUSH -> Math.min(f.usual, Math.max((long) Math.ceil(f.cost) + 1, f.usual * 80 / 100));
        };
        long step = Math.max(1, l.price * PRICE_STEP_PCT / 100);
        l.price = Math.max(1, l.price + Math.max(-step, Math.min(step, goalPrice - l.price)));
    }

    private static void staff(Finance.Ctx c, CommerceRules r, Company co, Shop shop, Director d) {
        Employment had = null;
        for (Employment e : c.companies().employees(co.id())) if (CompanyService.NPC_WORKERS.equals(e.employeeId())) had = e;
        int have = had == null ? 0 : had.headcount(), level = had == null ? 0 : c.companies().levelOf(had);
        long wage = Math.max(c.companies().marketWage(level), had == null ? 0 : had.dailyWage());
        int bought = shop.bought[0] + shop.bought[1] + shop.bought[2], want = have;
        // Predavač sa oplatí, keď na ľuďoch, ktorých obslúži navyše, podnik po odrátaní tovaru zarobí viac než jeho mzdu.
        double left = Math.max(0, shop.revenue - shop.refillCost - shop.materialsCost - shop.revenue * r.rentBps() / 10_000.0);
        double worth = wage * switch (d.goal) { case EARN -> 1; case GROW -> 0.6; case CRUSH -> 0.4; };
        double brings = left * r.serveWorker() / Math.max(1.0, r.serveOwner() + r.serveWorker() * have);
        if (shop.leftQueue > 0 && d.losing == 0 && have < MAX_STAFF && c.companies().freeWorkers(level) > 0 && Math.min(brings, shop.leftQueue * left / Math.max(1, bought)) > worth) want++;
        else if (have > 0 && brings < (d.losing > 1 ? wage : worth * 0.8)) want--;
        if (want == have && had != null && wage == had.dailyWage() || want == 0 && had == null) return;
        if (want == 0) {
            c.companies().dismiss(co.id(), CompanyService.NPC_WORKERS, c.day());
            return;
        }
        String account = CompanyService.workersAccount(level);
        c.ledger().openAccount(account, sk.realms.economy.core.AccountKind.HOUSEHOLD, "", "npc.group." + account.substring(account.lastIndexOf(':') + 1), c.day());
        c.companies().employ(co.id(), new Employment(CompanyService.NPC_WORKERS, account, true, want, wage, had == null ? c.day() : had.hiredDay(), level), c.day());
    }

    // ---------------------------------------------------------------- banka a fondy

    /** Skúsi rozumné poplatky a úroky a nechá tie, ktoré podľa cieľa vyjdú najlepšie. */
    private static void bank(Finance.Ctx c, Company co, Director d) {
        NpcBank b = null;
        for (NpcBank x : c.npc().banks()) if (co.id().equals(x.companyId())) b = x;
        if (b == null || !b.active()) return;
        int rate = 0, loan = Integer.MAX_VALUE;
        for (NpcBank o : c.npc().banks()) if (o.active() && o != b) {
            rate = Math.max(rate, o.depositRateBps());
            loan = Math.min(loan, o.loanRateBps());
        }
        if (loan == Integer.MAX_VALUE) loan = b.products().loanRateBps();
        rate = Math.max(rate, 10);
        BankProducts p = b.products().with(2, 0).with(4, Math.max(5, d.goal == Goal.CRUSH ? loan * 70L / 100 : loan * 95L / 100));
        if (d.goal == Goal.CRUSH) {
            b.setProducts(p.with(0, 0).with(1, rate * 130L / 100));
            return;
        }
        long people = 0, savings = 0;
        for (HouseholdGroup g : c.npc().groups()) {
            people += g.households();
            savings += Math.max(0, c.ledger().balance(g.accountId()));
        }
        double each = savings / (double) Math.max(1, people);
        BankProducts best = null;
        double top = 0;
        for (long fee : new long[]{0, 1, 2, 3, 5, 8}) {
            for (int pct : new int[]{0, 25, 50, 75, 100, 125}) {
                BankProducts q = p.with(0, fee).with(1, rate * (long) pct / 100);
                int clients = c.npc().targetClients(c.ledger(), c.npcRules(), b.id(), q);
                // Peniaze klientov sa z väčšej časti požičajú ďalej.
                double one = fee + each * (q.loanRateBps() * 0.7 - q.savingsRateBps()) / 10_000;
                double value = d.goal == Goal.EARN ? clients * one : one <= 0 ? -1 : clients;
                if (best == null || value > top) {
                    best = q;
                    top = value;
                }
            }
        }
        b.setProducts(best);
    }

    private static void funds(Finance.Ctx c, Company co, Director d) {
        int have = 0;
        for (Fund f : c.invest().funds.values()) {
            if (!f.companyId.equals(co.id())) continue;
            have++;
            Fund city = c.invest().fund("city_" + f.type.key());
            int manage = city == null ? f.manageBps : city.manageBps;
            f.entryBps = d.goal == Goal.EARN ? 100 : 0;
            f.manageBps = manage * switch (d.goal) { case EARN -> 95; case GROW -> 70; case CRUSH -> 35; } / 100;
            f.perfBps = switch (d.goal) { case EARN -> 1_000; case GROW -> 500; case CRUSH -> 0; };
            f.exitBps = 0;
            InvestMarket.clamp(f);
        }
        d.wish = Wish.NONE;
        if (have < FundType.values().length && d.losing == 0) wish(d, Wish.FUND, 0);
    }

    /** Fond, ktorý spoločnosti ešte chýba; {@code null} = má všetky. */
    public static FundType missing(InvestMarket m, String company) {
        List<FundType> have = new ArrayList<>();
        for (Fund f : m.funds.values()) if (f.companyId.equals(company)) have.add(f.type);
        for (FundType t : FundType.values()) if (!have.contains(t)) return t;
        return null;
    }

    /** Majiteľ povolil, čo si riaditeľ vypýtal; terminál kupuje volajúci v banke. */
    public Result grant(Finance.Ctx c, CommerceRules r, CommerceState s, String company, String owner) {
        Director d = of(company);
        if (d == null) return Result.no(Refusal.NOT_FOUND);
        Result out = switch (d.wish) {
            case EQUIPMENT -> s.shops.upgrade(c, r, s.shops.shops.get(company));
            case FUND -> {
                FundType t = missing(c.invest(), company);
                yield t != null && c.invest().createFund(c.investCtx(), owner, company, t).ok() ? Result.ok(0) : Result.no(Refusal.NOT_ALLOWED);
            }
            default -> Result.no(Refusal.NOT_ALLOWED);
        };
        if (out.ok()) d.wish = Wish.NONE;
        return out;
    }

    /** Vedie podnik tohto typu naozaj, alebo len dáva pozor? */
    public static boolean runs(CompanyType t) { return !ShopBook.sectors(t).isEmpty() || t == CompanyType.BANK || t == CompanyType.INVESTMENT_COMPANY || t == CompanyType.MARKETPLACE; }
}
