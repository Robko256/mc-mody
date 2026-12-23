package sk.realms.governance.net;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import sk.realms.governance.core.Citizen;
import sk.realms.governance.core.Constitution;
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
    public int cost, radius, population;
    /** Odhad súhlasu v % pre čakajúce návrhy. */
    public Map<Integer, Integer> estimates = new HashMap<>();
    /** Hráč v tomto štáte: pobyt, občianstvo, strana, hlas. */
    public Citizen me = new Citizen();
    /** Smie hráč podať návrh; inak dôvod. */
    public Realm.Refusal propose = Realm.Refusal.NONE;
    /** Prieskum v %: strany a uchádzači o hlavu štátu. */
    public Map<Integer, Integer> poll = new LinkedHashMap<>(), headPoll = new LinkedHashMap<>();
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
    public String message = "";
    public boolean ok;

    /** Hráč známy štátu; zákazy a dlh voči štátu vidí každý. */
    public record Who(String id, String name, long officeBan, long businessBan, long debt) {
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
