package sk.realms.economy.guide;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Sprievodca REALMS: kapitoly (cesty) a kroky, ktoré hráča vedú hrou. Každý mod pridá svoje kapitoly pri štarte ({@link #add}).
 * Krok vie sám zistiť, či ho hráč už splnil (pozrie sa do stavu sveta). Keď ho hráč spravil inak, odškrtne si ho sám ({@link sk.realms.economy.world.GuideTrack#mark}).
 * Krok môže povedať, kde vo svete sa robí ({@link Step#at}) a ktoré okno ho vybaví ({@link Step#opens}); kapitola môže byť
 * zamknutá, kým hráč nespraví niečo skôr ({@link Chapter#after}). Zámok je len v sprievodcovi, mechaniky hry nezamyká.
 * Texty: {@code <kapitola>} názov, {@code .tab} krátky názov, {@code .lock} čo ju odomkne,
 * {@code <kapitola>.<krok>} názov kroku, {@code .text} ako na to, {@code .where} jedna veta, kde a čo.
 */
public final class Guide {
    /** Stav kroku pre obrazovku; {@link #MINE} = odškrtol ho hráč sám ({@link #look}). */
    public static final int INFO = 0, TODO = 1, DONE = 2, MINE = 3;

    /**
     * @param done ako sa pozná splnenie; {@code null} = krok je len rada bez odškrtnutia
     * @param where miesto vo svete, kam má hráč ísť; {@code null} alebo výsledok {@code null} = nikam
     * @param open otvorí okno, v ktorom sa krok robí, odkiaľkoľvek; {@code null} = treba ísť k bloku
     */
    public record Step(String key, @Nullable Predicate<ServerPlayer> done, @Nullable Function<ServerPlayer, @Nullable BlockPos> where, @Nullable Consumer<ServerPlayer> open) {
        public Step(String key, @Nullable Predicate<ServerPlayer> done) { this(key, done, null, null); }

        public Step at(Function<ServerPlayer, @Nullable BlockPos> place) { return new Step(key, done, place, open); }

        public Step opens(Consumer<ServerPlayer> window) { return new Step(key, done, where, window); }
    }

    /**
     * @param key celý kľúč prekladu názvu kapitoly, kroky sú pod ním
     * @param unlocked kedy sa kapitola hráčovi ponúkne; {@code null} = hneď
     */
    public record Chapter(String key, List<Step> steps, @Nullable Predicate<ServerPlayer> unlocked) {
        public Chapter(String key, List<Step> steps) { this(key, steps, null); }

        public Chapter after(Predicate<ServerPlayer> condition) { return new Chapter(key, steps, condition); }
    }

    private static final List<Chapter> CHAPTERS = new CopyOnWriteArrayList<>();

    private Guide() {
    }

    public static void add(Chapter chapter) {
        CHAPTERS.removeIf(c -> c.key().equals(chapter.key()));
        CHAPTERS.add(chapter);
    }

    public static List<Chapter> chapters() { return List.copyOf(CHAPTERS); }

    /** Tajné kapitoly (Elita): kým ich hráč nemá odomknuté, nevidí ich vôbec, ani ako zamknuté. */
    private static final java.util.Set<String> SECRET = java.util.concurrent.ConcurrentHashMap.newKeySet();

    public static void secret(String chapter) { SECRET.add(chapter); }

    /** Kapitoly, ktoré hráč smie vidieť. */
    public static List<Chapter> chapters(ServerPlayer p) {
        return CHAPTERS.stream().filter(c -> !SECRET.contains(c.key()) || unlocked(c, p)).toList();
    }

    public static @Nullable Chapter chapter(String key) {
        for (Chapter c : CHAPTERS) if (c.key().equals(key)) return c;
        return null;
    }

    public static Step step(String key, Predicate<ServerPlayer> done) { return new Step(key, done); }

    public static Step tip(String key) { return new Step(key, null); }

    /** Splnené = pozná to hra, alebo si to hráč odškrtol. */
    public static int state(Chapter c, Step s, ServerPlayer p) {
        int seen = seen(s, p);
        return seen == TODO && sk.realms.economy.world.GuideTrack.marked(p, c, s) ? DONE : seen;
    }

    /** Ako {@link #state}, ale rozlíši krok odškrtnutý hráčom. */
    public static int look(Chapter c, Step s, ServerPlayer p) {
        int seen = seen(s, p);
        return seen == TODO && sk.realms.economy.world.GuideTrack.marked(p, c, s) ? MINE : seen;
    }

    /** Čo hovorí svet, bez odškrtnutí hráča. */
    private static int seen(Step s, ServerPlayer p) {
        if (s.done() == null) return INFO;
        try {
            return s.done().test(p) ? DONE : TODO;
        } catch (RuntimeException e) {
            return TODO; // chyba v cudzom kroku nesmie zavrieť celú knihu
        }
    }

    /** Či sa kapitola hráčovi už ponúka. */
    public static boolean unlocked(Chapter c, ServerPlayer p) {
        try {
            return c.unlocked() == null || c.unlocked().test(p);
        } catch (RuntimeException e) {
            return true;
        }
    }

    /** Prvý nesplnený krok kapitoly; {@code null}, keď je hotová. */
    public static @Nullable Step next(Chapter c, ServerPlayer p) {
        for (Step s : c.steps()) if (state(c, s, p) == TODO) return s;
        return null;
    }

    /** Či hráč splnil všetky kroky kapitoly (na odomykanie ďalších). */
    public static boolean finished(String chapter, ServerPlayer p) {
        Chapter c = chapter(chapter);
        return c == null || next(c, p) == null;
    }

    /** Či hráč splnil daný krok. */
    public static boolean did(String chapter, String step, ServerPlayer p) {
        Chapter c = chapter(chapter);
        if (c == null) return true;
        for (Step s : c.steps()) if (s.key().equals(step)) return state(c, s, p) == DONE;
        return true;
    }
}
