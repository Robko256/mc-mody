package sk.realms.governance.core;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Jeden štát. Peniaze tu nie sú: pokladnica je účet {@link #account()} v účtovnej knihe Economy. */
public final class State {
    public static final int MAX_NAME = 28, RECORDS = 200;

    /** Záznam v kronike štátu: kľúč textu a jeho údaje. */
    public record Entry(long day, String key, List<String> args) {
    }

    public UUID id = UUID.randomUUID();
    public String name = "";
    /** Hráč, ktorý štát založil, a hráč, ktorý je hlavou štátu (do prvých volieb ten istý). */
    public UUID founder = id, head = id;
    public String founderName = "", headName = "";
    public long founded;
    public int x, y, z, radius;
    /** Miesto súdu; kým sudcovský stolec nestojí, súd zasadá pri štátnom stole. */
    public @Nullable Integer courtX, courtY, courtZ;
    public Flag flag = new Flag();
    public Constitution constitution = new Constitution();
    public List<Constitution> past = new ArrayList<>();
    public List<Person> council = new ArrayList<>();
    /** Kedy sa rada naposledy obnovila (počet kresiel sa mení len pri obnove). */
    public long councilSince;
    public @Nullable Person chancellor, judge;
    /** Uchádzači o úrad kancelára a sudcu; menia sa raz za 7 dní. */
    public List<Person> chancellors = new ArrayList<>(), judges = new ArrayList<>();
    public long candidatesSince;
    public List<Motion> motions = new ArrayList<>();
    public int nextMotion = 1;
    public List<Entry> records = new ArrayList<>();
    public int population;
    /** Koľko NPC smie voliť podľa ústavy. */
    public int electorate;
    /** Obyvatelia v posledných dňoch: kto prišiel nedávno, ešte nie je občan. */
    public List<Integer> populations = new ArrayList<>();
    public Map<Law, Integer> laws = new EnumMap<>(Law.class);
    public List<Party> parties = new ArrayList<>();
    public int nextParty = 1;
    /** Vládna koalícia; prvá je strana kancelára. */
    public List<Integer> coalition = new ArrayList<>();
    public Map<UUID, Citizen> citizens = new HashMap<>();
    /** Deň najbližších volieb. */
    public long electionDay;
    /** Kolá, po ktorých sa na ďalší deň volí znova. */
    public boolean secondCouncil, secondHead;
    public List<Election> elections = new ArrayList<>();
    /** Hlava štátu, ak ňou nie je hráč. */
    public @Nullable Person headPerson;
    /** Bývalí politici, ktorí nemajú domov v osade ani v meste; ostávajú v adresári ľudí. */
    public List<Person> former = new ArrayList<>();
    /** Verejná mienka v %, jej vývoj a čo ju dnes ťahá hore alebo dole (v bodoch). */
    public int mood = 55, badDays;
    /** Ako náladu štátu mení život v osadách z Civilization. */
    public int towns;
    public List<Integer> moods = new ArrayList<>();
    public Map<String, Integer> moodWhy = new LinkedHashMap<>();
    /** Sadzby daní v % a rozdelenie výdavkov v % denného príjmu. */
    public Map<Tax, Integer> taxes = new EnumMap<>(Tax.class);
    public Map<Spend, Integer> budget = new EnumMap<>(Spend.class);
    public List<FiscalDay> fiscal = new ArrayList<>();
    /** Prvá transakcia, ktorú štát ešte nezdanil. */
    public long taxCursor;
    /** Zisk firiem od posledného týždňa: účet → suma. */
    public Map<String, Long> profits = new HashMap<>();
    /** Koľko % daní NPC tajili naposledy. */
    public int evasion;
    public List<Debt> debts = new ArrayList<>();
    public List<Suit> suits = new ArrayList<>();
    public int nextSuit = 1;
    /** Korupcia; klient dostane len vlastné obchody a to, čo je verejné. */
    public List<Deal> deals = new ArrayList<>();
    public int nextDeal = 1;
    /** Zásahy hráčov do najbližších volieb; klient dostane len vlastné. */
    public List<Canvass.Act> acts = new ArrayList<>();
    /** Škandály moci v náladách ľudí; denne slabnú. */
    public int scandal;
    public Imperator imperator = new Imperator();
    /** Zahraničie: clá podľa krajiny v %, krajiny so zavretou hranicou a vplyv vzťahov na náladu ľudí. */
    public Map<String, Integer> duties = new HashMap<>();
    public java.util.Set<String> embargo = new java.util.HashSet<>();
    public int abroad;
    /** Deň posledného znárodnenia; ďalšie smie prísť až po čase. */
    public long seized;
    /** Pokoj a krízy: napätie v %, jeho dôvody, krízy (posledná môže bežať), tajné prípravy prevratu. */
    public int unrest = 20;
    public Map<String, Integer> unrestWhy = new LinkedHashMap<>();
    public List<Crisis> crises = new ArrayList<>();
    public List<Plot> plots = new ArrayList<>();
    public int nextPlot = 1;
    public Agency agency = new Agency();
    public List<Gang> gangs = new ArrayList<>();
    public List<House> houses = new ArrayList<>();
    public int nextHouse = 1;
    /** Rod, z ktorého pochádza vládca NPC; 0 = žiadny. Deň posledného udeleného titulu. */
    public int reign;
    public long titled;
    /** Následky presadených návrhov na dôveru ľudí; postupne sa stráca. */
    public int distrust;
    /** Územie na mape už má; staršie štáty ho dostanú z polomeru pri prvej dávke. */
    public boolean landed;
    /** Deň posledného záberu voľnej zeme a koľko ich štát urobil. */
    public long claimed = -7;
    public int claims;
    /** Časti štátu mimo stredu; stred (0) samostatný záznam nemá. */
    public List<Province> provinces = new ArrayList<>();
    public int nextProvince = 1;
    /** Vplyv vojny na náladu a koľko % výroby pre ňu stojí. */
    public int war, ruin;

    public int tax(Tax t) { return Math.max(0, Math.min(Tax.MAX, taxes.getOrDefault(t, 0))); }

    public int duty(String land) { return Math.max(0, Math.min(Diplomacy.DUTY, duties.getOrDefault(land, 0))); }

    public int budget(Spend x) { return Math.max(0, Math.min(100, budget.getOrDefault(x, 0))); }

    /** O hlavu štátu sa súťaží; záruka vedenia (Political Imperator) súťaž vypne. */
    public boolean headContested() { return constitution.headContested() && !(imperator.on && imperator.guard); }

    public int law(Law l) { return Math.max(0, Math.min(l.order.length - 1, laws.getOrDefault(l, 0))); }

    public @Nullable Party party(int partyId) {
        for (Party p : parties) if (p.id == partyId) return p;
        return null;
    }

    public @Nullable Party ledBy(UUID player) {
        for (Party p : parties) if (player.equals(p.leader.player)) return p;
        return null;
    }

    public int seats(int partyId) { return (int) council.stream().filter(p -> p.party == partyId).count(); }

    public boolean chancellorIs(UUID player) { return chancellor != null && player.equals(chancellor.player); }

    public boolean isCitizen(UUID player) {
        Citizen c = citizens.get(player);
        return c != null && c.citizen();
    }

    /** Je hlavou štátu tento hráč. */
    public boolean isHead(UUID player) { return headPerson == null && head.equals(player); }

    public String account() { return "state:" + id; }

    /** Štvorec okolo štátneho stola, z ktorého štát pri založení dostal územie. */
    public boolean contains(int px, int pz) { return Math.abs(px - x) <= radius && Math.abs(pz - z) <= radius; }

    public boolean overlaps(int ox, int oz, int other) { return Math.abs(ox - x) <= radius + other && Math.abs(oz - z) <= radius + other; }

    public @Nullable Province province(int provinceId) {
        for (Province p : provinces) if (p.id == provinceId) return p;
        return null;
    }

    public @Nullable House house(int houseId) {
        for (House h : houses) if (h.id == houseId) return h;
        return null;
    }

    public @Nullable House houseOf(UUID player) {
        for (House h : houses) if (h.player.equals(player.toString())) return h;
        return null;
    }

    /** Dá sa vládca zosadiť? V suverénnom režime a so zárukou vedenia zakladateľ ostáva. */
    public boolean vulnerable() { return constitution.regime == Regime.SANDBOX && !(imperator.on && imperator.guard) || !head.equals(founder) || headPerson != null; }

    public @Nullable Motion motion(int motionId) {
        for (Motion m : motions) if (m.id == motionId) return m;
        return null;
    }

    public @Nullable Motion open(Motion.Kind kind) {
        for (Motion m : motions) if (m.kind == kind && m.status == Motion.Status.OPEN) return m;
        return null;
    }

    /** Presadiť sa dá otvorený návrh alebo zamietnutý, kým k tej istej veci neprišiel novší. Iné návrhy (aj od NPC) tomu nebránia. */
    public boolean forceable(Motion m) {
        if (m.status == Motion.Status.OPEN) return true;
        return m.status == Motion.Status.REJECTED && motions.stream().noneMatch(o -> o.id > m.id && o.kind == m.kind && o.law == m.law && o.tax == m.tax && o.treaty == m.treaty && o.other.equals(m.other));
    }

    public void record(long day, String key, String... args) {
        records.add(new Entry(day, key, List.of(args)));
        if (records.size() > RECORDS) records.removeFirst();
    }
}
