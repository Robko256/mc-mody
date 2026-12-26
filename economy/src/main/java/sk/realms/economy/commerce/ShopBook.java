package sk.realms.economy.commerce;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import sk.realms.economy.commerce.Commerce.Refusal;
import sk.realms.economy.commerce.Commerce.Result;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyRegistry;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.Employment;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.npc.Appeal;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.npc.NpcRules;
import sk.realms.economy.npc.Sector;
import sk.realms.economy.npc.Storefront;

/**
 * Predajne hráčov. Jedna firma = jedna predajňa s ľubovoľným počtom pultov (viac pultov = bližšie k ľuďom), spoločným
 * tovarom a cenami. Domácnosti nakupujú raz za deň v dávke NPC ekonomiky; tu sa pripraví ponuka a spracuje výsledok.
 */
public final class ShopBook {
    public static final int MAX_PRODUCTS = 6;
    public static final int MAX_STOCK = 2_304;
    public static final long MAX_PRICE = 1_000_000_000L;
    public static final int HISTORY = 28;
    static final double START_NAME = 0.3;

    /** Tovar na pulte. */
    public static final class Line {
        public String item = "";
        public long price;
        public int stock;
        /** Firma si sama dokupuje na trhovisku do tohto počtu kusov (0 = nie). */
        public int refill;
        /** Kusy z veľkoobchodu: predajú sa len obyvateľom, hráč ich z pultu nevezme (inak by ich lacno predával na trhovisku). */
        public int bulk;
        /** Včerajšok: predané kusy, bežná cena v meste a počet ľudí, ktorí tovar chceli, no nedostali. */
        public int sold;
        public long usual;
        public int missed;
        /** Dnes naživo: predané kusy a ľudia, na ktorých sa nedostalo. */
        public int nowSold;
        public int nowMissed;
    }

    /** Dnešok naživo ({@link ShopLive}); pri dennej uzávierke prejde do čísel predajne. */
    public static final class Today {
        public int[] visitors = new int[3];
        public int[] bought = new int[3];
        public long revenue;
        public int items;
        public int leftPrice;
        public int leftStock;
        public int leftQueue;
        /** Koľko dennej potreby už ľudia za pultom predali. */
        public int served;
    }

    /** Vlastný plagát: o koľko zdvihne dosah reklamy a koľko dní visí. */
    public static final double POSTER_REACH = 0.25;
    public static final int POSTER_DAYS = 7;

    public static final class Shop {
        public String company = "";
        public Set<String> places = new LinkedHashSet<>();
        public List<Line> lines = new ArrayList<>();
        public int materials;
        public int equipment;
        public int advert;
        /** Dobré meno, dostupnosť a dosah reklamy (0 až 1); menia sa postupne. */
        public double name = START_NAME;
        public double stocked = 0.6;
        public double reach;
        /** Deň, do ktorého visí vlastný plagát predajne. */
        public long posterUntil;
        /** Tabuľa, na ktorej plagát visí (kľúč miesta). */
        public String posterAt = "";
        /** Posledný deň: koľko ľudí prišlo a koľko kúpilo podľa tried, tržba a náklady. */
        public int[] visitors = new int[3];
        public int[] bought = new int[3];
        public long revenue;
        public long materialsCost;
        public long refillCost;
        public long wages;
        public long running;
        public int soldItems;
        /** Prečo odišli bez nákupu: drahé, vypredané. */
        public int leftPrice;
        public int leftStock;
        /** Zmena dobrého mena za posledný deň. */
        public double nameChange;
        public long lastDay = -1;
        public List<Long> profits = new ArrayList<>();
        public Today now = new Today();
        /** Predaj hráčom od poslednej dávky. */
        public long playerRevenue;
        public int playerItems;

        public Line line(String item) {
            for (Line l : lines) if (l.item.equals(item)) return l;
            return null;
        }

        public int stock() { return lines.stream().mapToInt(l -> l.stock).sum(); }

        public long profit() { return revenue - materialsCost - refillCost - wages - running; }
    }

    public Map<String, Shop> shops = new LinkedHashMap<>();
    /** Dobré meno NPC firiem. */
    public Map<String, Double> npcNames = new LinkedHashMap<>();

    /** Kto predáva reklamu; bez vydavateľstiev mesto (plagáty a vyvolávač). */
    public interface AdDesk { boolean pay(Finance.Ctx c, String from, long amount); }

    public transient AdDesk ads;

    /** Dnešné ponuky (len počas dávky). */
    private transient Map<Storefront, Line> today = new LinkedHashMap<>();
    private transient Map<Storefront, Shop> owners = new HashMap<>();
    private transient Map<Shop, Storefront.Till> tills = new HashMap<>();

    // ---------------------------------------------------------------- čo firma smie predávať

    /** Potreba, ktorú firma tohto typu smie v predajni kryť; prázdne = predajňu mať nemôže. */
    public static List<Sector> sectors(CompanyType type) {
        return switch (type) {
            case SHOP, DEPARTMENT_STORE -> List.of(Sector.FOOD, Sector.CRAFTS);
            case BAKERY, BREWERY, TAVERN, RESTAURANT, FARM, FISHERY -> List.of(Sector.FOOD);
            case WORKSHOP, TAILOR, FORESTRY, MINING -> List.of(Sector.CRAFTS);
            default -> List.of();
        };
    }

    public static boolean sells(CompanyType type, ShopProduct p) { return p != null && sectors(type).contains(p.sector()); }

    /** Predajňa firmy podľa miesta pultu; {@code null}, ak pult ešte nikomu nepatrí. */
    public Shop at(String place) {
        for (Shop s : shops.values()) if (s.places.contains(place)) return s;
        return null;
    }

    // ---------------------------------------------------------------- akcie majiteľa

    public Result open(Finance.Ctx c, String companyId, String place) {
        Company co = c.companies().company(companyId).orElse(null);
        if (co == null || !co.active()) return Result.no(Refusal.NOT_FOUND);
        if (sectors(co.type()).isEmpty()) return Result.no(Refusal.WRONG_COMPANY);
        if (at(place) != null) return Result.no(Refusal.ALREADY);
        Shop s = shops.computeIfAbsent(companyId, k -> new Shop());
        s.company = companyId;
        s.places.add(place);
        return Result.ok(0);
    }

    public void closePlace(String place) { for (Shop s : shops.values()) s.places.remove(place); }

    /** Uloží kusy na pult (volajúci ich v tom istom kroku vzal hráčovi). */
    public Result put(Finance.Ctx c, CommerceRules r, Shop s, String item, int n) {
        Company co = c.companies().company(s.company).orElse(null);
        if (co == null || !co.active()) return Result.no(Refusal.NOT_FOUND);
        ShopProduct p = r.product(item);
        if (!sells(co.type(), p)) return Result.no(Refusal.NOT_SOLD_HERE);
        Line l = s.line(item);
        if (l == null) {
            if (s.lines.size() >= MAX_PRODUCTS) return Result.no(Refusal.TOO_MANY);
            l = new Line();
            l.item = item;
            l.usual = usualPrice(p, c.npc().sectorPrice(p.sector()));
            l.price = l.usual;
            s.lines.add(l);
        }
        if (n < 0 || n > MAX_STOCK - l.stock) return Result.no(Refusal.NO_SPACE);
        l.stock += n;
        return Result.ok(n);
    }

    /** Vezme z pultu najviac {@code n} kusov; prázdny tovar bez dokupovania zmizne z ponuky. */
    public int take(Shop s, String item, int n) {
        Line l = s.line(item);
        if (l == null || n <= 0) return 0;
        int out = Math.max(0, Math.min(n, l.stock - l.bulk));
        l.stock -= out;
        return out;
    }

    public Result remove(Shop s, String item) {
        Line l = s.line(item);
        if (l == null) return Result.no(Refusal.NOT_FOUND);
        if (l.stock > 0) return Result.no(Refusal.NOT_ALLOWED);
        s.lines.remove(l);
        return Result.ok(0);
    }

    public Result price(Shop s, String item, long price) {
        Line l = s.line(item);
        if (l == null) return Result.no(Refusal.NOT_FOUND);
        if (price <= 0 || price > MAX_PRICE) return Result.no(Refusal.AMOUNT);
        l.price = price;
        return Result.ok(price);
    }

    public Result refill(Finance.Ctx c, Shop s, String item, long to) {
        Line l = s.line(item);
        if (l == null) return Result.no(Refusal.NOT_FOUND);
        if (to > 0 && c.marketRules().good(item) == null) return Result.no(Refusal.NOT_SOLD_HERE);
        if (to < 0 || to > MAX_STOCK) return Result.no(Refusal.AMOUNT);
        l.refill = (int) to;
        return Result.ok(to);
    }

    public Result materials(CommerceRules r, Shop s, int level) {
        if (level < 0 || level >= r.materialsBps().size()) return Result.no(Refusal.AMOUNT);
        s.materials = level;
        return Result.ok(0);
    }

    public Result advert(CommerceRules r, Shop s, int level) {
        if (level < 0 || level >= r.advertCost().size()) return Result.no(Refusal.AMOUNT);
        s.advert = level;
        return Result.ok(0);
    }

    /** Lepšie vybavenie: jednorazová platba remeselným firmám mesta. */
    public Result upgrade(Finance.Ctx c, CommerceRules r, Shop s) {
        if (s.equipment >= r.equipmentCost().size()) return Result.no(Refusal.HIGHEST);
        long cost = r.equipmentCost().get(s.equipment);
        if (c.ledger().balance(Company.accountId(s.company)) < cost) return Result.no(Refusal.COMPANY_FUNDS);
        paySector(c, s, Sector.CRAFTS, cost, "equipment");
        s.equipment++;
        return Result.ok(cost);
    }

    /** Nákup hráča pri pulte; tovar mu vydá volajúci. */
    public Result buy(Finance.Ctx c, Shop s, String account, String item, int n) {
        Line l = s.line(item);
        if (l == null || n <= 0) return Result.no(Refusal.AMOUNT);
        if (!active(c, s)) return Result.no(Refusal.NOT_FOUND);
        if (l.stock - l.bulk < n) return Result.no(Refusal.NO_GOODS);
        long cost = l.price * n;
        if (!c.pay(TxType.SHOP_SALE, account, Company.accountId(s.company), cost, "shop " + item + " x" + n)) return Result.no(Refusal.FUNDS);
        l.stock -= n;
        s.playerRevenue += cost;
        s.playerItems += n;
        return Result.ok(cost);
    }

    // ---------------------------------------------------------------- vlastnosti

    /** Bežná cena kusu v meste v celých eurách. */
    public static long usualPrice(ShopProduct p, long unitPriceCenti) {
        return Math.max(1, Math.round(unitPriceCenti * p.unit() / 10_000.0));
    }

    public static int workers(CompanyRegistry companies, String company) {
        int n = 0;
        for (Employment e : companies.employees(company)) if (!e.accountant()) n += e.headcount();
        return n;
    }

    /** Zručnosť predavačov podľa mzdy: robotník, vyučený, majster. Bez zamestnancov predáva majiteľ. */
    public static double skill(NpcRules npc, CompanyRegistry companies, String company) {
        double sum = 0;
        int n = 0;
        for (Employment e : companies.employees(company)) {
            if (e.accountant()) continue;
            sum += skill(companies, e) * e.headcount();
            n += e.headcount();
        }
        return n == 0 ? 0.45 : sum / n;
    }

    private static final double[] LEVEL_SKILL = {0.40, 0.70, 0.90, 1.0};

    /**
     * Zručnosť ľudí jedného záznamu. NPC ľudia so zvoleným stupňom: zručnosť stupňa, upravená o to, či firma platí
     * pod bežnou mzdou mesta alebo nad ňou (lepšie platení sa viac snažia, najviac +10 %). Inak sa odhadne zo mzdy.
     */
    static double skill(CompanyRegistry companies, Employment e) {
        double wage = e.dailyWage();
        if (e.npc() && e.level() >= 0) {
            int level = Math.min(LEVEL_SKILL.length - 1, e.level());
            double ratio = wage / Math.max(1.0, companies.marketWage(level));
            return Math.min(1, LEVEL_SKILL[level] * Math.max(0.5, Math.min(1.1, ratio)));
        }
        long low = companies.marketWage(0), mid = companies.marketWage(1), high = companies.marketWage(3);
        if (wage < low) return 0.4 * wage / low;
        if (wage < mid) return 0.4 + 0.3 * (wage - low) / Math.max(1, mid - low);
        return Math.min(1, 0.7 + 0.3 * (wage - mid) / Math.max(1, high - mid));
    }

    public static double quality(CommerceRules r, Shop s, double skill) {
        double top = Math.max(1, r.materialsBps().size() - 1);
        double kit = Math.max(1, r.equipmentCost().size());
        return 0.4 * (0.35 + 0.65 * s.materials / top) + 0.35 * skill + 0.25 * (0.3 + 0.7 * s.equipment / kit);
    }

    /** Blízkosť podľa počtu pultov. */
    public static double near(Shop s) {
        int n = s.places.size();
        return n == 0 ? 0 : Math.min(1, 0.4 + 0.18 * (n - 1));
    }

    public static Appeal.Traits traits(NpcRules npc, CommerceRules r, CompanyRegistry companies, Shop s) {
        return new Appeal.Traits(quality(r, s, skill(npc, companies, s.company)), s.name, s.stocked, near(s), 0.15 + 0.85 * s.reach);
    }

    public static int serves(CommerceRules r, CompanyRegistry companies, Shop s) {
        return s.places.isEmpty() ? 0 : r.serveOwner() + r.serveWorker() * workers(companies, s.company);
    }

    /** To isté so zručnosťou: lepšie platený predavač obslúži viac ľudí (robotník o niečo menej, majster o tretinu viac). */
    public static int serves(CommerceRules r, NpcRules npc, CompanyRegistry companies, Shop s) {
        if (s.places.isEmpty()) return 0;
        int n = workers(companies, s.company);
        double pace = n == 0 ? 1 : (100 - r.skillServePct() / 2.0 + r.skillServePct() * skill(npc, companies, s.company)) / 100.0;
        return r.serveOwner() + (int) Math.round(r.serveWorker() * n * pace);
    }

    /** Veľkosť predajne v pracovníkoch mestskej firmy, na jeden tovar. */
    static double size(Finance.Ctx c, CommerceRules r, Shop s, Sector sector) {
        long goods = s.lines.stream().filter(l -> l.price > 0 && r.product(l.item) != null).count();
        return serves(r, c.npcRules(), c.companies(), s) / (double) Math.max(1, goods) * r.serveUnit() / c.npcRules().productivity[sector.ordinal()];
    }

    static boolean active(Finance.Ctx c, Shop s) {
        return !s.places.isEmpty() && c.companies().company(s.company).map(Company::active).orElse(false);
    }

    // ---------------------------------------------------------------- denná dávka

    /** Ponuka predajní pre jeden sektor; volá NPC ekonomika. */
    List<Storefront> fronts(Finance.Ctx c, CommerceRules r, Sector sector, long unitPrice) {
        List<Storefront> out = new ArrayList<>();
        for (Shop s : shops.values()) {
            if (!active(c, s)) continue;
            int serves = serves(r, c.npcRules(), c.companies(), s);
            Storefront.Till till = tills.computeIfAbsent(s, k -> new Storefront.Till(Math.max(0, serves * r.serveUnit() - s.now.served)));
            Appeal.Traits t = traits(c.npcRules(), r, c.companies(), s);
            for (Line l : s.lines) {
                ShopProduct p = r.product(l.item);
                // Keď sa naraz dobieha viac dní, na pult sa pozerá len raz.
                if (p == null || p.sector() != sector || today.containsValue(l)) continue;
                l.usual = usualPrice(p, unitPrice);
                // Predavači sa delia medzi tovary, takže viac tovarov nezväčší predajňu, len ponuku.
                double size = size(c, r, s, sector);
                Storefront f = new Storefront(Company.accountId(s.company), t, p.unit(), l.price, l.stock, till, size);
                today.put(f, l);
                owners.put(f, s);
                out.add(f);
            }
        }
        return out;
    }

    void begin() {
        today = new LinkedHashMap<>();
        owners = new HashMap<>();
        tills = new HashMap<>();
    }

    /** Po nákupoch domácností: sklad, suroviny, reklama, nájom, dokúpenie, dobré meno. */
    void onNewDay(Finance.Ctx c, CommerceRules r) {
        for (Shop s : shops.values()) {
            Today live = s.now;
            s.now = new Today();
            s.visitors = live.visitors;
            s.bought = live.bought;
            s.revenue = s.playerRevenue + live.revenue;
            s.soldItems = s.playerItems + live.items;
            s.playerRevenue = 0;
            s.playerItems = 0;
            s.materialsCost = s.refillCost = s.wages = s.running = 0;
            s.leftPrice = live.leftPrice;
            s.leftStock = live.leftStock + live.leftQueue;
            for (Line l : s.lines) {
                l.sold = l.nowSold;
                l.missed = l.nowMissed;
                l.nowSold = l.nowMissed = 0;
                s.materialsCost += material(r, s, l, l.sold);
            }
        }
        for (Map.Entry<Storefront, Line> e : today.entrySet()) {
            Storefront f = e.getKey();
            Line l = e.getValue();
            Shop s = owners.get(f);
            int missed = 0;
            l.sold += f.sold();
            l.stock -= f.sold();
            l.bulk = Math.max(0, l.bulk - f.sold());
            s.soldItems += f.sold();
            s.revenue += f.sold() * f.price;
            for (int k = 0; k < 3; k++) {
                s.visitors[k] += f.visitors[k];
                s.bought[k] += f.bought[k];
                missed += f.wanted[k] - f.bought[k];
                s.leftPrice += f.visitors[k] - f.wanted[k];
            }
            l.missed += missed;
            s.leftStock += missed;
            // Lepšie suroviny platí firma z každého predaného kusu.
            s.materialsCost += material(r, s, l, f.sold());
        }
        for (Shop s : shops.values()) if (active(c, s)) close(c, r, s);
        begin();
        npcReputation(c);
    }

    private static long material(CommerceRules r, Shop s, Line l, int n) {
        return Math.round(n * l.usual * r.materialsBps().get(Math.min(s.materials, r.materialsBps().size() - 1)) / 10_000.0);
    }

    private void close(Finance.Ctx c, CommerceRules r, Shop s) {
        String account = Company.accountId(s.company);
        s.lastDay = c.day();
        if (s.materialsCost > 0) {
            s.materialsCost = Math.min(s.materialsCost, c.ledger().balance(account));
            Company co = c.companies().company(s.company).orElseThrow();
            paySector(c, s, sectors(co.type()).getFirst(), s.materialsCost, "materials");
        }
        for (Employment e : c.companies().employees(s.company)) s.wages += e.dailyCost();
        long rent = r.shopRent() * s.places.size() + s.revenue * r.rentBps() / 10_000;
        long ad = r.advertCost().get(Math.min(s.advert, r.advertCost().size() - 1));
        if (c.pay(TxType.SHOP_COST, account, c.cityTreasury(), rent, "shop rent")) s.running += rent;
        boolean advertised = ad > 0 && (ads == null ? c.pay(TxType.SHOP_COST, account, c.cityTreasury(), ad, "shop advert") : ads.pay(c, account, ad));
        if (advertised) s.running += ad;
        double target = advertised ? s.advert / (double) (r.advertCost().size() - 1) : 0;
        // Vlastný plagát na tabuli (docs/economy/49): kým visí, pozná predajňu viac ľudí.
        if (s.posterUntil > c.day()) target = Math.min(1, target + POSTER_REACH);
        s.reach += (target - s.reach) * 0.25;
        for (Line l : s.lines) refillLine(c, r, s, l, account);

        int wanted = s.leftStock + s.bought[0] + s.bought[1] + s.bought[2];
        double served = s.lines.stream().allMatch(l -> l.stock == 0) ? 0 : wanted == 0 ? s.stocked : 1 - s.leftStock / (double) wanted;
        s.stocked += (served - s.stocked) * 0.3;
        double before = s.name;
        s.name = nextName(s, quality(r, s, skill(c.npcRules(), c.companies(), s.company)), wanted);
        s.nameChange = s.name - before;
        s.profits.add(s.profit());
        while (s.profits.size() > HISTORY) s.profits.removeFirst();
    }

    /** Meno rastie pomaly a padá rýchlo; rozhoduje, či ľudia za svoje peniaze dostali, čo čakali. */
    private static double nextName(Shop s, double quality, int wanted) {
        int sold = s.bought[0] + s.bought[1] + s.bought[2];
        if (wanted == 0 && sold == 0) return s.name + (START_NAME - s.name) * 0.02;
        double over = 0;
        for (Line l : s.lines) if (l.sold > 0 && l.usual > 0) over += l.sold * (l.price / (double) l.usual - 1);
        return moveName(s.name, quality, sold == 0 ? 0 : over / Math.max(1, sold), wanted == 0 ? 0 : s.leftStock / (double) wanted);
    }

    static double moveName(double name, double quality, double over, double missed) {
        double target = Math.max(0, Math.min(1, 0.1 + 0.95 * quality - 0.5 * Math.max(0, over - Math.max(0, quality - 0.4)) - 0.35 * missed));
        return name + (target - name) * (target > name ? 0.05 : 0.15);
    }

    private void refillLine(Finance.Ctx c, CommerceRules r, Shop s, Line l, String account) {
        if (l.refill <= l.stock || c.marketRules().good(l.item) == null) return;
        ShopProduct p = r.product(l.item);
        if (p != null && r.wholesalePct() > 0 && l.usual > 0) {
            // Veľkoobchod: tovar dodajú mestskí výrobcovia sektora, peniaze idú im (a cez mzdy späť domácnostiam).
            long unit = Math.max(1, (l.usual * r.wholesalePct() + 99) / 100);
            long n = Math.min(l.refill - l.stock, c.ledger().balance(account) / unit);
            if (n <= 0) return;
            paySector(c, s, p.sector(), n * unit, "wholesale " + l.item);
            l.stock += (int) n;
            l.bulk += (int) n;
            s.refillCost += n * unit;
            return;
        }
        String owner = "shop:" + s.company;
        CityMarket market = c.economy().market();
        CityMarket.Result got = market.buyNow(c.economy().marketCtx(c.marketRules(), c.day(), c.time()), owner, account, l.item, l.refill - l.stock, Long.MAX_VALUE);
        if (!got.ok()) return;
        l.stock += (int) market.takeFromWarehouse(owner, l.item, got.units());
        s.refillCost += got.amount();
    }

    /** Platba mestským firmám sektora rovným dielom; bez firiem dostane peniaze mesto. */
    private static void paySector(Finance.Ctx c, Shop s, Sector sector, long amount, String memo) {
        List<NpcFirm> firms = new ArrayList<>();
        for (NpcFirm f : c.npc().activeFirms()) if (f.sector() == sector) firms.add(f);
        String from = Company.accountId(s.company);
        long left = amount;
        for (int i = 0; i < firms.size(); i++) {
            long part = left / (firms.size() - i);
            if (c.pay(TxType.SHOP_COST, from, firms.get(i).accountId(), part, memo)) firms.get(i).earn(part);
            left -= part;
        }
        if (firms.isEmpty()) c.pay(TxType.SHOP_COST, from, c.cityTreasury(), amount, memo);
    }

    private void npcReputation(Finance.Ctx c) {
        Set<String> active = new LinkedHashSet<>();
        for (NpcFirm f : c.npc().activeFirms()) {
            active.add(f.id());
            long avg = Math.max(1, c.npc().sectorPrice(f.sector()));
            double missed = f.demandToday() <= 0 ? 0 : Math.max(0, 1 - f.capacityToday() / (double) f.demandToday());
            double quality = sk.realms.economy.npc.ShopPort.NONE.traits(f).quality();
            npcNames.merge(f.id(), 0.5, (old, x) -> moveName(old, quality, f.priceCenti() / (double) avg - 1, missed));
        }
        npcNames.keySet().retainAll(active);
    }

    /** Priemer NPC firiem, ktoré predávajú to isté (porovnanie na obrazovke). */
    public static double[] others(List<NpcFirm> firms, List<Sector> sectors, sk.realms.economy.npc.ShopPort port) {
        double[] sum = new double[Appeal.TRAITS];
        int n = 0;
        for (NpcFirm f : firms) {
            if (!sectors.contains(f.sector())) continue;
            double[] v = port.traits(f).values();
            for (int i = 0; i < sum.length; i++) sum[i] += v[i];
            n++;
        }
        for (int i = 0; i < sum.length; i++) sum[i] /= Math.max(1, n);
        return sum;
    }

    /** Koľko % z ľudí triedy, ktorí prišli, aj kúpilo; −1 = nikto neprišiel. */
    public static int boughtPct(Shop s, HouseholdClass c) {
        int v = s.visitors[c.ordinal()];
        return v == 0 ? -1 : Math.min(100, s.bought[c.ordinal()] * 100 / v);
    }
}
