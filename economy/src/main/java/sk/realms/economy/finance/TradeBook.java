package sk.realms.economy.finance;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sk.realms.economy.core.CommercialBank;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.finance.Finance.Refusal;
import sk.realms.economy.finance.Finance.Result;

/**
 * Obchod s dvoma cudzími mestami (docs/economy/31). Zásielka je dátový záznam a príde o pár dní; tovar ide zo skladu
 * trhoviska a dovoz sa doň vracia. Cena v cudzom meste klesá, čím viac doň vozíš, a pomaly sa vracia.
 */
public final class TradeBook {
    public static final int BANK_FEE_BPS = 100;
    public static final int PREPAID_PCT = 95;
    static final String CARRIERS = "household:city:none_cautious";

    /** Mestá: cena voči bežnej cene doma v % (poradie ako {@link MarketGood#DEFAULTS}). */
    public enum City {
        PORT(3, new int[]{100, 150, 150, 150, 175, 200, 140, 67, 142, 167, 80, 130, 90}),
        HIGH(4, new int[]{250, 133, 200, 200, 75, 100, 88, 167, 67, 67, 180, 70, 110});

        public final int days;
        private final int[] pct;

        City(int days, int[] pct) {
            this.days = days;
            this.pct = pct;
        }

        int pct(String good) {
            for (int i = 0; i < MarketGood.DEFAULTS.size(); i++) if (MarketGood.DEFAULTS.get(i).id().equals(good)) return pct[i];
            return 100;
        }

        public String account() { return "trade:" + name().toLowerCase(java.util.Locale.ROOT); }
        public String translationKey() { return "realms_economy.trade.city." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final int TRAVELLING = 0, DELIVERED = 1, LOST = 2;

    public static final class Shipment {
        public long id;
        public String company = "";
        public String owner = "";
        public int city;
        public boolean export;
        public String good = "";
        public long units;
        /** Hodnota nákladu: pri vývoze cena, ktorú mesto zaplatí; pri dovoze zaplatená cena. */
        public long money;
        public boolean insured;
        public boolean prepaid;
        public long departed;
        public long arrives;
        public boolean delayed;
        /** Mýto zaplatené za skratku. */
        public long toll;
        /** Koľko dní mala cesta trvať pri odchode. */
        public int road;
        /** Osud sa rozhodne pri odchode, hráč ho uvidí až v deň príchodu. */
        public boolean doomed;
        public int status;
    }

    /** Udalosť na trhu: {@code good} prázdne = búrka na ceste. */
    public static final class News {
        public int city;
        public String good = "";
        public int pct = 100;
        public long until;
    }

    /** Čo zásielka stojí a prinesie; čísla vidí hráč pred odoslaním. */
    public record Quote(long goods, long freight, long bank, long insurance, long duty, int days) {
        /** Čistý príjem z vývozu (bez nákupnej ceny tovaru). */
        public long exportNet() { return goods - freight - bank - insurance - duty; }
        /** Celková cena dovozu. */
        public long importCost() { return goods + freight + insurance + duty; }
    }

    /** Nová cesta alebo most do mesta (infraštruktúrny fond): o koľko dní skráti cestu a aké je mýto. */
    public interface Roads {
        Roads NONE = new Roads() { };

        default int saves(City city) { return 0; }
        default long toll(City city) { return 0; }
        /** Voz prešiel a zaplatil. */
        default void used(City city, String payer, long toll) { }
    }

    /** Clá a embargá medzi štátmi; dodáva ich Governance. Clo z vývozu patrí cudziemu mestu, z dovozu účtu {@link #account()}. */
    public interface Customs {
        Customs NONE = new Customs() { };

        /** Clo v stotinách %. */
        default int dutyBps(City city, boolean export) { return 0; }
        default boolean closed(City city) { return false; }
        /** Komu patrí clo z dovozu; prázdne = nikomu, clo sa nevyberá. */
        default String account() { return ""; }
    }

    private transient Customs customs = Customs.NONE;

    public void setCustoms(Customs c) { customs = c == null ? Customs.NONE : c; }

    public Customs customs() { return customs == null ? Customs.NONE : customs; }

    public int dutyBps(City city, boolean export) { return export || !customs().account().isEmpty() ? Math.max(0, customs().dutyBps(city, export)) : 0; }

    private transient Roads roads = Roads.NONE;

    public void setRoads(Roads r) { roads = r == null ? Roads.NONE : r; }

    public Roads roads() { return roads == null ? Roads.NONE : roads; }

    public int days(City city) { return Math.max(1, city.days - roads().saves(city)); }

    public long nextId = 1;
    public List<Shipment> shipments = new ArrayList<>();
    public List<News> news = new ArrayList<>();
    /** Tlak dodávok na cenu: {@code mesto:tovar} → podiel (0,2 = o 20 % nižšia cena, záporný = vyššia). */
    public Map<String, Double> pressure = new LinkedHashMap<>();
    public Map<String, Double> drift = new LinkedHashMap<>();

    // ---------------------------------------------------------------- ceny

    private static String key(City city, String good) { return city.ordinal() + ":" + good; }

    public double pressureOf(City city, String good) { return pressure.getOrDefault(key(city, good), 0.0); }

    public double factor(Ctx c, City city, String good) {
        double f = city.pct(good) / 100.0 * (1 + drift.getOrDefault(key(city, good), 0.0));
        for (News n : news) if (n.city == city.ordinal() && n.good.equals(good)) f *= n.pct / 100.0;
        // Obchodná bilancia: komu mesto dlhuje veľa, od toho kupuje lacnejšie.
        double balance = -c.ledger().balance(city.account()) / 1_200_000.0;
        return f * (1 - Math.max(-0.25, Math.min(0.25, balance)));
    }

    /** Orientačná cena za kus v celých eurách. */
    public long price(Ctx c, City city, String good) {
        MarketGood g = c.marketRules().good(good);
        if (g == null) return 0;
        return unitPrice(g.basePrice(), factor(c, city, good), pressureOf(city, good));
    }

    public static long unitPrice(long base, double factor, double pressure) { return Math.max(1, Math.round(base * factor * (1 - pressure) / 100)); }

    /** Cena celého nákladu: každý ďalší kus cenu trochu posunie, preto sa ráta priemer. */
    static long total(long base, double factor, double pressure, long target, long units, boolean export) {
        double half = units / (8.0 * target);
        double avg = export ? Math.max(0.3, 1 - pressure - half) : Math.min(3, 1 - pressure + half);
        return Math.max(1, Math.round(base * factor * avg * units / 100));
    }

    public Quote quote(Ctx c, City city, String good, long units, boolean export, boolean insured, boolean prepaid) {
        MarketGood g = c.marketRules().good(good);
        if (g == null) return new Quote(0, 0, 0, 0, 0, days(city));
        return quote(g.basePrice(), factor(c, city, good), pressureOf(city, good), g.targetStock(), units, export, insured, prepaid,
                c.rules().freightBps(), c.rules().cargoInsuranceBps(), dutyBps(city, export), days(city) + (storm(city) ? 1 : 0));
    }

    /** Ten istý výpočet používa obrazovka na predbežné čísla. */
    public static Quote quote(long base, double factor, double pressure, long target, long units, boolean export, boolean insured, boolean prepaid,
                              int freightBps, int insuranceBps, int dutyBps, int days) {
        if (units <= 0) return new Quote(0, 0, 0, 0, 0, days);
        long value = total(base, factor, pressure, target, units, export);
        if (export && prepaid) value = value * PREPAID_PCT / 100;
        return new Quote(value, Finance.ceil(value * freightBps, 10_000), export && !prepaid ? Finance.ceil(value * BANK_FEE_BPS, 10_000) : 0,
                insured ? Finance.ceil(value * insuranceBps, 10_000) : 0, Finance.ceil(value * dutyBps, 10_000), days);
    }

    public boolean storm(City city) { return news.stream().anyMatch(n -> n.city == city.ordinal() && n.good.isEmpty()); }

    // ---------------------------------------------------------------- zásielky

    public Result send(Ctx c, String owner, String companyId, City city, String good, long units, boolean export, boolean insured, boolean prepaid) {
        Company co = c.companies().company(companyId).orElse(null);
        if (co == null || !co.active() || !co.ownedBy(OwnerKind.PLAYER, owner)) return Result.no(Refusal.NOT_OWNER);
        if (c.marketRules().good(good) == null) return Result.no(Refusal.NOT_FOUND);
        if (customs().closed(city)) return Result.no(Refusal.BORDER_CLOSED);
        if (units <= 0 || units > 2_304) return Result.no(Refusal.AMOUNT);
        if (travelling(owner).size() >= 6) return Result.no(Refusal.TOO_MANY);
        if (export && c.economy().market().warehouseOf(owner, good) < units) return Result.no(Refusal.NO_GOODS);
        if (export && prepaid) insured = false; // vopred zaplatený náklad je už starosť mesta
        Quote q = quote(c, city, good, units, export, insured, prepaid);
        long toll = roads().toll(city);
        long now = toll + q.freight() + q.insurance() + q.duty() + (export ? 0 : q.goods()) - (export && prepaid ? q.goods() : 0);
        if (c.ledger().balance(co.accountId()) < now) return Result.no(Refusal.COMPANY_FUNDS);
        c.ledger().openCreditAccount(city.account(), "", "trade." + city.name().toLowerCase(java.util.Locale.ROOT), c.day());
        if (export && prepaid) c.pay(TxType.FOREIGN_TRADE, city.account(), co.accountId(), q.goods(), good + " x" + units);
        if (!export) c.pay(TxType.FOREIGN_TRADE, co.accountId(), city.account(), q.goods(), good + " x" + units);
        c.ledger().openAccount(CARRIERS, sk.realms.economy.core.AccountKind.HOUSEHOLD, "", "household.city.none_cautious", c.day());
        c.pay(TxType.FREIGHT, co.accountId(), CARRIERS, q.freight(), city.name());
        if (q.duty() > 0) c.pay(TxType.CUSTOMS, co.accountId(), export ? city.account() : customs().account(), q.duty(), city.name());
        if (toll > 0) roads().used(city, co.accountId(), toll);
        InsuranceBook.ensureAccounts(c);
        c.pay(TxType.INSURANCE_PREMIUM, co.accountId(), InsuranceBook.CITY_ACCOUNT, q.insurance(), "cargo");
        if (export) c.economy().market().takeFromWarehouse(owner, good, units);
        Shipment s = new Shipment();
        s.id = nextId++;
        s.company = companyId;
        s.owner = owner;
        s.city = city.ordinal();
        s.export = export;
        s.good = good;
        s.units = units;
        s.money = q.goods();
        s.insured = insured;
        s.prepaid = export && prepaid;
        s.departed = c.day();
        s.delayed = storm(city) || c.random().nextInt(100) < 8;
        s.doomed = c.random().nextInt(10_000) < c.rules().lossBps() * (storm(city) ? 5 / 2.0 : 1);
        s.road = days(city);
        s.arrives = c.day() + s.road + (storm(city) ? 1 : 0);
        shipments.add(s);
        push(c, city, good, units, export);
        s.toll = toll;
        return Result.ok(export ? q.exportNet() - toll : q.importCost() + toll);
    }

    /** Predaj v meste cenu zníži, nákup zvýši. */
    public void push(Ctx c, City city, String good, long units, boolean sold) {
        MarketGood g = c.marketRules().good(good);
        if (g == null) return;
        double move = units / (4.0 * g.targetStock());
        pressure.merge(key(city, good), sold ? move : -move, Double::sum);
        pressure.computeIfPresent(key(city, good), (k, v) -> Math.max(-1.5, Math.min(0.7, v)));
    }

    public List<Shipment> travelling(String owner) {
        return shipments.stream().filter(s -> s.status == TRAVELLING && s.owner.equals(owner)).toList();
    }

    void onNewDay(Ctx c) {
        for (Shipment s : shipments) {
            if (s.status != TRAVELLING || c.day() < s.arrives) continue;
            if (s.delayed && !storm(City.values()[s.city]) && c.day() == s.arrives && s.arrives - s.departed == (s.road > 0 ? s.road : City.values()[s.city].days)) {
                s.arrives++; // meškanie sa hráč dozvie až v deň, keď mal voz prísť
                continue;
            }
            arrive(c, s);
        }
        shipments.removeIf(s -> s.status != TRAVELLING && s.arrives + 7 <= c.day());
        pressure.replaceAll((k, v) -> v * 0.88);
        pressure.values().removeIf(v -> Math.abs(v) < 0.005);
        news.removeIf(n -> n.until <= c.day());
        for (City city : City.values()) {
            for (MarketGood g : c.marketRules().goods()) {
                String k = key(city, g.id());
                double v = drift.getOrDefault(k, 0.0) * 0.93 + c.random().nextGaussian() * 0.025;
                drift.put(k, Math.max(-0.2, Math.min(0.2, v)));
            }
        }
        if (c.day() > 1 && news.size() < 2 && c.random().nextInt(9) == 0) happen(c);
    }

    private void happen(Ctx c) {
        News n = new News();
        City city = City.values()[c.random().nextInt(City.values().length)];
        n.city = city.ordinal();
        int kind = c.random().nextInt(3);
        if (kind == 0) {
            n.until = c.day() + 3;
        } else {
            List<MarketGood> goods = c.marketRules().goods();
            n.good = goods.get(c.random().nextInt(goods.size())).id();
            n.pct = kind == 1 ? 160 : 60;
            n.until = c.day() + 7;
        }
        news.add(n);
        c.publicEvent(kind == 0 ? "trade_storm" : kind == 1 ? "trade_shortage" : "trade_glut", city.account(), 0,
                Map.of("city", city.translationKey(), "good", n.good));
    }

    private void arrive(Ctx c, Shipment s) {
        City city = City.values()[s.city];
        String account = Company.accountId(s.company);
        if (!c.ledger().hasAccount(account) || c.companies().company(s.company).filter(Company::active).isEmpty()) account = "player:" + s.owner;
        if (s.doomed) {
            s.status = LOST;
            if (s.insured) c.pay(TxType.INSURANCE_CLAIM, InsuranceBook.CITY_ACCOUNT, account, s.money, "cargo " + s.id);
            return;
        }
        s.status = DELIVERED;
        if (!s.export) {
            c.economy().market().addToWarehouse(s.owner, s.good, s.units);
        } else if (!s.prepaid && c.pay(TxType.FOREIGN_TRADE, city.account(), account, s.money, s.good + " x" + s.units)) {
            c.pay(TxType.FEE, account, "bank:" + CommercialBank.CITY_BANK, Math.min(Finance.ceil(s.money * BANK_FEE_BPS, 10_000), c.ledger().balance(account)), "trade " + s.id);
        }
    }
}
