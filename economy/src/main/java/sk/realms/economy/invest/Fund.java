package sk.realms.economy.invest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Fond ako dátový záznam. Podiel klienta je v tisícinách, hodnota podielu (NAV) v desaťtisícinách eura.
 * Peniaze klientov sú na účte {@code fund:<id>}, oddelené od majetku spoločnosti.
 */
public final class Fund {
    public static final long NAV_START = 1_000_000L; // 100 €

    /** Podiel klienta: počet (v tisícinách) a koľko za ne zaplatil (pre poplatok z výnosu). */
    public static final class Holding {
        public long units;
        public long cost;
        /** Výnos chodí na účet; inak ostáva vo fonde a rastie s ním. */
        public boolean payout;
        /** Posledný denný výnos v eurách (aj záporný) pre obrazovku. */
        public long dayGain;
    }

    public String id;
    /** Investičná spoločnosť v registri; prázdne = Mestská investičná (NPC). */
    public String companyId = "";
    /** Koľko fond požičal v dlhopisoch firiem a mesta: účet fondu + požičané = majetok podielnikov. */
    public long lent;
    public FundType type;
    public long nav = NAV_START;
    public List<Long> history = new ArrayList<>();
    public Map<String, Holding> holders = new LinkedHashMap<>();
    /** Poplatky: vstupný a výstupný %, správa za herný rok, podiel z výnosu. */
    /** Bežný ročný poplatok za správu podľa typu fondu: peňažný najmenej, akciový najviac. */
    public static final int[] MANAGE_DEFAULT = {30, 80, 150, 200, 180};

    public int entryBps = 100;
    public int manageBps = 100;
    /** Nazbieraný poplatok za správu, ktorý ešte nedal celé euro. */
    public double feeOwed;
    public int perfBps = 1_000;
    public int exitBps = 0;
    /** Dlhopisový: podiel mestských dlhopisov. Zmiešaný: dlhopisy (mix), akcie (mixStocks), zvyšok suroviny. Akciový: domáce firmy. */
    public int mix = 50;
    public int mixStocks = 30;
    /** Zmiešaný: polovica majetku v peňažnom trhu. */
    public boolean hedge;
    /** Akciový: kopíruje celú burzu (ignoruje pravidlo a ručný výber). */
    public boolean wholeMarket = true;
    /** Akciový, pravidlo: sektor (−1 = všetky), typ (−1 = všetky), koľko najlepších (0 = všetky). */
    public int sector = -1;
    public int style = -1;
    public int top = 0;
    /** Akciový, ručný výber (má prednosť pred pravidlom, keď nie je prázdny). */
    public Set<String> picks = new LinkedHashSet<>();

    /**
     * Zloženie podľa majiteľa v % (docs/economy/59): kľúč je druh majetku ({@link #CASH}, {@link #CITY_BONDS}, {@link #FIRM_BONDS},
     * {@link #MARKET}, {@link #WORLD}, {@link #GOODS}, {@link #HOUSES}) alebo firma z burzy. Čo chýba do 100 %, leží v hotovosti.
     * Prázdne = fond spred 26. 12., riadi sa ešte poľami vyššie.
     */
    public Map<String, Integer> parts = new LinkedHashMap<>();

    public static final String CASH = "cash", CITY_BONDS = "city_bonds", FIRM_BONDS = "firm_bonds", MARKET = "market", WORLD = "world", GOODS = "goods", HOUSES = "houses";
    public static final List<String> KINDS = List.of(CITY_BONDS, FIRM_BONDS, MARKET, WORLD, GOODS, HOUSES);

    /** Viac vecí by sa nedalo prehľadne ukázať. */
    public static final int MAX_PARTS = 9;

    /** S čím fond začína. */
    public static Map<String, Integer> start(FundType t) {
        Map<String, Integer> m = new LinkedHashMap<>();
        switch (t) {
            case MONEY -> m.put(CITY_BONDS, 10);
            case BOND -> { m.put(CITY_BONDS, 60); m.put(FIRM_BONDS, 40); }
            case MIXED -> { m.put(CITY_BONDS, 25); m.put(FIRM_BONDS, 15); m.put(MARKET, 40); m.put(GOODS, 10); }
            case EQUITY -> { m.put(MARKET, 80); m.put(WORLD, 20); }
            case REAL_ESTATE -> { m.put(HOUSES, 80); m.put(CITY_BONDS, 10); }
        }
        return m;
    }

    public int part(String key) { return key.equals(CASH) ? 100 - parts.values().stream().mapToInt(Integer::intValue).sum() : parts.getOrDefault(key, 0); }

    /** Nastaví podiel; viac, než je voľná hotovosť, sa nedá, 0 vec vyradí. */
    public void part(String key, int pct) {
        int room = part(CASH) + part(key), n = Math.max(0, Math.min(room, pct));
        if (n == 0) parts.remove(key);
        else parts.put(key, n);
    }

    /** Zloženie fondu spred 26. 12. podľa jeho vtedajších nastavení. */
    public void upgrade(java.util.function.Predicate<String> listed) {
        if (!parts.isEmpty()) return;
        switch (type) {
            case BOND -> { part(CITY_BONDS, mix); part(FIRM_BONDS, 100 - mix); }
            case MIXED -> {
                int half = hedge ? 2 : 1;
                part(CITY_BONDS, mix * 60 / 100 / half);
                part(FIRM_BONDS, mix * 40 / 100 / half);
                part(MARKET, mixStocks / half);
                part(GOODS, (100 - mix - mixStocks) / half);
            }
            case EQUITY -> {
                List<String> chosen = wholeMarket ? List.of() : picks.stream().filter(listed).limit(8).toList();
                if (chosen.isEmpty()) part(MARKET, mix);
                for (String id : chosen) part(id, mix / chosen.size());
                part(WORLD, 100 - mix);
            }
            default -> parts.putAll(start(type));
        }
        if (parts.isEmpty()) parts.putAll(start(type));
    }

    /** Koľko klientov mal fond na konci posledných dní (najviac osem), pre nových a odídených za týždeň. */
    public List<Integer> people = new ArrayList<>();

    public Fund() {
    }

    public Fund(String id, String companyId, FundType type) {
        this.id = id;
        this.companyId = companyId == null ? "" : companyId;
        this.manageBps = MANAGE_DEFAULT[type.ordinal()];
        this.type = type;
        if (type == FundType.MIXED) {
            mix = 40;
            mixStocks = 50;
        }
        if (type == FundType.EQUITY) mix = 80;
    }

    public String accountId() { return "fund:" + id; }

    public long value(String account) {
        Holding h = holders.get(account);
        return h == null ? 0 : (h.units * nav + 5_000_000L) / 10_000_000L;
    }

    /** Najviac, koľko smie fond požičať: {@code pct} % jeho dlhopisovej časti (zmiešaný fond so zaistením má polovicu). */
    public long lendable(int pct) {
        if (!parts.isEmpty()) return assets() * (part(CITY_BONDS) + part(FIRM_BONDS)) / 100 * pct / 100;
        int part = switch (type) {
            case BOND -> 100;
            case MIXED -> hedge ? mix / 2 : mix;
            default -> 0;
        };
        return part == 0 ? 0 : assets() * part / 100 * pct / 100;
    }

    public long assets() {
        long sum = 0;
        for (String account : holders.keySet()) sum += value(account);
        return sum;
    }
}
