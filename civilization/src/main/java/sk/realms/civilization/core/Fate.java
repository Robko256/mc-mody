package sk.realms.civilization.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Vlastný život jedného obyvateľa (docs/civilization/40): po čom túži, komu dlhuje, kto je jeho priateľ, čo skrýva, čo má za sebou
 * a či sa práve vracia za tým, kto mu ublížil alebo pomohol. Uložený záznam; pravidlá sú v {@link Lives}.
 */
public final class Fate {
    /** O čo sa človek usiluje. */
    public enum Goal {
        HOME, LOVE, CRAFT, WEALTH, FRIENDS, PEACE, REVENGE, ESCAPE, OFFICE;

        public String key() { return "realms_civilization.life.goal." + name().toLowerCase(Locale.ROOT); }
    }

    /** Čo o sebe nehovorí. */
    public enum Hidden {
        NONE, THIEF, AFFAIR, GAMBLER, SMUGGLER, POET, CULTIST,
        /** Pátra po Elite; Elita si ho získala na svoju stranu (len keď je v hre mod Elite). */
        SEEKER, ACOLYTE;

        public String key() { return name().toLowerCase(Locale.ROOT); }

        /** Je na tom niečo zlé (dá sa nahlásiť a vydierať)? */
        public boolean guilty() { return this != NONE && this != POET && this != SEEKER && this != ACOLYTE; }
    }

    /** Čím sa stane ten, kto sa vracia: podľa povahy. */
    public enum Path {
        TRADER, FIGHTER, SCRIBE, POLITICIAN, THIEF, PATRON;

        public String key() { return name().toLowerCase(Locale.ROOT); }

        /** Odev, v ktorom sa vráti (povolanie v {@code client/people/Outfits}). */
        public String garb() {
            return switch (this) {
                case TRADER -> "magnate";
                case FIGHTER -> "gladiator";
                case SCRIBE -> "scholar";
                case POLITICIAN -> "steward";
                case THIEF -> "beggar";
                case PATRON -> "magnate";
            };
        }
    }

    /** Krok príbehu: kľúč pod {@code realms_civilization.life.step.} a koho sa týkal. */
    public static final class Step {
        public long day;
        public String key = "", who = "";
    }

    public static final class Debt {
        public String to = "", who = "";
        public long sum, due;
    }

    /** Návrat za hráčom: pád alebo vzostup (0), preč (1), späť v meste (2), vybavené (3). */
    public static final class Arc {
        public boolean foe;
        public Path path = Path.TRADER;
        /** Za kým sa vracia (ID a meno, ktoré o ňom pozná) a spomienka, z ktorej to vzniklo. */
        public String about = "", who = "", cause = "";
        public int stage;
        /** Deň ďalšieho kroku. */
        public long next;
        /** Koľkokrát už udrel; podnik, ktorý vedie. */
        public int strikes;
        public String company = "";
        /** Už sa s hráčom stretol; krivdu zdedil po rodičovi. */
        public boolean met, heir;

        public boolean live() { return stage < 3; }
    }

    public static final int STEPS = 14;

    public @Nullable Goal goal;
    public int progress;
    public long since;
    /** Koho sa cieľ týka. */
    public String with = "", name = "";
    /** Deň návratu; 0 = je doma. */
    public long back;
    public @Nullable Debt debt;
    /** Najbližší priateľ v osade. */
    public String friend = "";
    public Hidden hidden = Hidden.NONE;
    /** Tajomstvo vyšlo najavo, alebo ho hráč už vyriešil; hráči, ktorí ho poznajú. */
    public boolean exposed;
    /** Ako ďaleko je pátrač k odhaleniu Elity, 0 až 100. */
    public int trail;
    public List<String> known = new ArrayList<>();
    public long deed;
    public @Nullable Arc arc;
    /** Odev navyše (žobrák, boháč…), prázdne = podľa práce. */
    public String garb = "";
    /** Kedy mu naposledy pomohol hráč. */
    public long helped = -100;
    public List<Step> steps = new ArrayList<>();

    public void tell(long day, String key, String who) {
        Step s = new Step();
        s.day = day;
        s.key = key;
        s.who = who;
        steps.add(s);
        while (steps.size() > STEPS) steps.removeFirst();
    }

    public void aim(@Nullable Goal g, String with, String name, long day) {
        goal = g;
        this.with = with;
        this.name = name;
        progress = 0;
        since = day;
    }

    /** Koreň uloženia. */
    public static final class Book {
        public Map<String, Fate> fates = new HashMap<>();

        public @Nullable Fate of(UUID id) { return fates.get(id.toString()); }
    }
}
