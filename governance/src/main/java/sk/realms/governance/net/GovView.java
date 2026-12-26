package sk.realms.governance.net;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import sk.realms.governance.core.Canvass;
import sk.realms.governance.core.Citizen;
import sk.realms.governance.core.Constitution;
import sk.realms.governance.core.Deal;
import sk.realms.governance.core.Flag;
import sk.realms.governance.core.Politics;
import sk.realms.governance.core.Realm;
import sk.realms.governance.core.State;
import sk.realms.governance.menu.Place;

/** Čo vidí okno štátu. Bez štátu je to sprievodca založením. */
public final class GovView {
    public Place place = Place.DESK;
    public @Nullable State state;
    /** Hráč je hlava štátu a smie meniť; inak len číta. */
    public boolean head;
    /** Hráč je zakladateľ v suverénnom režime a smie presadiť návrh. */
    public boolean sovereign;
    public long day, treasury, funds;
    /** Vklad pri založení zaplatí pokladnica osady hráča ({@code funds} je jej zostatok). */
    public boolean purse;
    public int cost, radius, population;
    /** Štátny dom: 0 = nemá, 1 = stavia sa, 2 = stojí; cena stavby. */
    public int seat;
    public long seatCost;
    /** Odhad súhlasu v % pre čakajúce návrhy. */
    public Map<Integer, Integer> estimates = new HashMap<>();
    /** Hráč v tomto štáte: pobyt, občianstvo, strana, hlas. */
    public Citizen me = new Citizen();
    /** Smie hráč podať návrh; inak dôvod. */
    public Realm.Refusal propose = Realm.Refusal.NONE;
    /** Prieskum v %: strany a uchádzači o hlavu štátu. */
    public Map<Integer, Integer> poll = new LinkedHashMap<>(), headPoll = new LinkedHashMap<>();
    /** Vlastné zásahy do najbližších volieb a dnešné ceny ďalších. */
    public List<Canvass.Act> acts = new ArrayList<>();
    public Canvass.@Nullable Prices prices;
    /** Uchádzači o hlavu štátu, ak ju volia občania alebo rada. */
    public List<Politics.Runner> runners = new ArrayList<>();
    /** Počet hráčov v stranách. */
    public Map<Integer, Integer> members = new HashMap<>();
    /** Ľudia, ktorých štát pozná (bez hráča samého), pre súd a milosť. */
    public List<Who> people = new ArrayList<>();
    /** Koľko % peňazí mesta leží v pokladnici; −1 = štát nemá mesto. */
    public int hoard = -1;
    /** Smie zakladateľ zapnúť Political Imperator. */
    public boolean imperator;
    /** Zákulisie: čo sa dá pri čakajúcich návrhoch kúpiť, sudca vo vlastnom spore, vlastné firmy a známe prípady. */
    public Map<Integer, Offer> offers = new HashMap<>();
    public Map<Integer, Long> judges = new HashMap<>();
    public List<Firm> firms = new ArrayList<>();
    public List<Case> cases = new ArrayList<>();
    /** Hráč rozhoduje o štátnych výdavkoch, má prístup k pokladnici. */
    public boolean spends, keys;
    public long probeCost, probeWait;
    /** Svet: krajiny, vlastný spolok, akcie, fondy a dlhopisy štátu. */
    public List<Land> lands = new ArrayList<>();
    public sk.realms.governance.core.@Nullable League league;
    public List<Share> shares = new ArrayList<>();
    public List<Trust> trusts = new ArrayList<>();
    public List<Bond> bonds = new ArrayList<>();
    /** Koľko dní štát nesmie znárodňovať. */
    public long seizeWait;
    /** Stabilita: otvorená kríza, odhalené a vlastné sprisahania, obrana proti prevratu v %. */
    public @Nullable Calm crisis;
    public List<Scheme> schemes = new ArrayList<>();
    public int defence;
    /** Tajná služba, len pre hlavu štátu a kancelára; šance a ceny v poradí úloh. */
    public sk.realms.governance.core.@Nullable Agency agency;
    public List<Integer> chances = new ArrayList<>();
    public List<Long> costs = new ArrayList<>();
    public List<Band> gangs = new ArrayList<>();
    /** Cena založenia služby a rodu; sumy, z ktorých sa počíta podpora prevratu a sláva hostiny. */
    public long agencyCost, houseCost, plotUnit = 1, feastUnit = 1;
    /** Mapa, vojsko a vojna; len v okne s mapou. */
    public @Nullable Chart chart;
    public String message = "";
    public boolean ok;

    /** Hráč známy štátu; zákazy a dlh voči štátu vidí každý. */
    public record Who(String id, String name, long officeBan, long businessBan, long debt) {
    }

    /** Lobing: body za a proti. Úplatok: cena a stopa pre 1, 2, 3… najlacnejších ľudí; prázdne = nedá sa. */
    public record Offer(int yes, int no, boolean bought, List<Long> prices, List<Integer> trails) {
    }

    public record Firm(String id, String name) {
    }

    /** Korupčný prípad. Cudzí hráč nedostane sumy ani dôkazy skôr, než sa vec dostane na súd. */
    public record Case(int id, Deal.Kind kind, Deal.Status status, String by, String with, long amount, long gain, long day, int evidence, int days, int covers, boolean mine, long cover, long confess) {
    }

    /** Krajina očami nášho štátu; {@code wants} = dôvody a body pre každú zmluvu, {@code joins} pre náš spolok. {@code ends} = dni do konca vypovedanej zmluvy, −1 = bez výpovede. */
    public record Land(String key, String name, boolean nation, sk.realms.governance.core.Form form, String ruler, String flag, int people, int relation, Map<String, Integer> why,
                       int dutyOut, int dutyIn, boolean closed, String league, Map<String, Pact> pacts, Map<String, Integer> joins) {
    }

    public record Pact(boolean active, boolean offered, int ends, Map<String, Integer> wants) {
    }

    /** Firma na burze: cena akcie v centoch, akcie štátu a voľné na trhu, cena všetkých cudzích akcií v €. */
    public record Share(String id, String name, boolean npc, long price, long own, long free, long rest, long dividend) {
    }

    public record Trust(String id, String type, long value, long growth) {
    }

    public record Bond(long left, int rate, long due, int status) {
    }

    /** Možnosti štátu v kríze; {@code talkWait} a {@code payWait} = koľko dní treba počkať, {@code stopped} = o koľko % klesla výroba. */
    public record Calm(int talk, int crush, long pay, int stopped, long talkWait, long payWait, boolean crushed) {
    }

    public record Scheme(int id, String leader, String house, int support, int trace, boolean mine) {
    }

    /** Skupina podsvetia; patróna pozná len on sám. */
    public record Band(int id, String name, sk.realms.governance.core.Gang.Kind kind, int strength, long weekly, long taken, int raidChance, long raidCost, long raidWait, long patronCost, boolean mine) {
    }

    /**
     * Výrez politickej mapy {@link #W} × {@link #H} sektorov od sektora (x, z). {@code terrain} má jeden znak na sektor po riadkoch.
     * Vojsko cudzej krajiny vidí štát len vo vojne, ako spojenec alebo cez tajnú službu.
     */
    public static final class Chart {
        public static final int W = 44, H = 32;

        public int x, z;
        public String terrain = "";
        public List<Country> countries = new ArrayList<>();
        public List<Tile> tiles = new ArrayList<>();
        public List<Unit> units = new ArrayList<>();
        public List<sk.realms.governance.core.War> wars = new ArrayList<>();
        /** Vojna, v ktorej náš štát rozhoduje: stav, územie na odobratie a odhad súhlasu druhej strany podľa ponuky. */
        public int score, gains;
        public Map<String, Map<String, Integer>> peace = new LinkedHashMap<>();
        /** Vernosť provincií: kam smeruje a prečo; sektorov má provincia. */
        public Map<Integer, Map<String, Integer>> ties = new HashMap<>();
        public Map<Integer, Integer> sizes = new HashMap<>();
        public long claimCost, claimWait, upkeep;
        /** Výzbroj a denný plat jedného muža v poradí druhov vojska. */
        public List<Long> gear = new ArrayList<>(), wage = new ArrayList<>();
        public int men, limit;
    }

    /** Krajina na mape; {@code men} −1 = nevieme. {@code threat} a {@code truce} = o koľko dní zaútočí alebo skončí prímerie. */
    public record Country(String key, String name, int x, int z, int sectors, int men, int power, int relation, Realm.Refusal barred, long threat, long truce, long tribute) {
    }

    /** {@code owner} a {@code held} sú poradia krajín; {@code held} −1 = neobsadený. */
    public record Tile(int x, int z, int owner, int held, int province, boolean core) {
    }

    public record Unit(int id, int owner, sk.realms.governance.core.Corps.Kind kind, int men, int morale, int training, int power, int x, int z, int toX, int toZ) {
    }

    /** Návrh od hráča: pri založení celý, pri zmene ústavy alebo vlajky len jeho časť. */
    public static final class Draft {
        public String name = "";
        public @Nullable Constitution constitution;
        public @Nullable Flag flag;
        /** Strana: farba a program. */
        public int color, order, market;
    }
}
