package sk.realms.civilization.core;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Príbeh jedného človeka, ktorému Supreme niečo vzal, aby to mohol dať hráčovi (docs/civilization/41). Uložený záznam; pravidlá sú tu,
 * svet má {@code world/TaleService}.
 */
public final class Tale {
    /** Jej dom stojí a nikto o ničom nevie; ide za hráčom; čaká ho pri stole; najedol sa; má kľúč; vie pravdu; rozhodol sa (dve cesty); príbeh sa nedohral. */
    public enum Stage {
        WAIT, COMING, INVITED, FED, KEY, TRUTH, RETURNED, TAKEN, LOST;

        /** Príbeh práve beží: človek drží svoje miesto v ňom, nie denný program. */
        public boolean live() { return this != WAIT && ordinal() < RETURNED.ordinal(); }

        public boolean over() { return this == RETURNED || this == TAKEN; }
    }

    /** Čo si hráč v dome všimol. */
    public enum Clue {
        CHAIR, MARKS, GRAVE, DOOR;

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** Koľko stôp stačí, aby sa mal na čo spýtať. */
    public static final int ENOUGH = 2;

    public Stage stage = Stage.WAIT;
    /** Koho sa príbeh týka a kto ho prežíva. */
    public String person = "", hero = "";
    public Set<Clue> clues = new HashSet<>();
    /** Miesta v dome ({@code BlockPos.asLong}) podľa toho, čo na nich je. */
    public Map<String, Long> spots = new HashMap<>();
    /** Deň rozhodnutia a deň, keď u nej hráč naposledy jedol. */
    public long day = -1, ate = -1;

    public boolean ready() { return stage == Stage.FED && clues.size() >= ENOUGH; }

    /** Zapíše stopu; {@code true} = práve sa ich nazbieralo dosť. */
    public boolean notice(Clue c) { return clues.add(c) && clues.size() == ENOUGH && stage == Stage.FED; }

    /** Izba je zamknutá, kým mu nedá kľúč; po rozhodnutí ostáva otvorená. */
    public boolean locked() { return stage.ordinal() < Stage.KEY.ordinal(); }

    /** Koreň uloženia. */
    public static final class Book {
        public Map<String, Tale> tales = new HashMap<>();

        public @Nullable Tale of(String key) { return tales.get(key); }
    }
}
