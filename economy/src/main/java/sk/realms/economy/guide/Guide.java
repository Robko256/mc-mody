package sk.realms.economy.guide;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Sprievodca REALMS: kapitoly a kroky, ktoré hráča vedú hrou. Každý mod pridá svoje kapitoly pri štarte ({@link #add}).
 * Krok vie sám zistiť, či ho hráč už splnil (pozrie sa do stavu sveta), takže sprievodca nič neukladá a nedá sa rozbiť.
 * Texty sú v jazykových súboroch: {@code <kapitola>} názov kapitoly, {@code <kapitola>.<krok>} názov kroku, {@code .text} ako na to.
 */
public final class Guide {
    /** Stav kroku pre obrazovku. */
    public static final int INFO = 0, TODO = 1, DONE = 2;

    /** @param done ako sa pozná splnenie; {@code null} = krok je len rada bez odškrtnutia */
    public record Step(String key, @Nullable Predicate<ServerPlayer> done) {
    }

    /** @param key celý kľúč prekladu názvu kapitoly, kroky sú pod ním */
    public record Chapter(String key, List<Step> steps) {
    }

    private static final List<Chapter> CHAPTERS = new CopyOnWriteArrayList<>();

    private Guide() {
    }

    public static void add(Chapter chapter) {
        CHAPTERS.removeIf(c -> c.key().equals(chapter.key()));
        CHAPTERS.add(chapter);
    }

    public static List<Chapter> chapters() { return List.copyOf(CHAPTERS); }

    public static Step step(String key, Predicate<ServerPlayer> done) { return new Step(key, done); }

    public static Step tip(String key) { return new Step(key, null); }

    public static int state(Step s, ServerPlayer p) {
        if (s.done() == null) return INFO;
        try {
            return s.done().test(p) ? DONE : TODO;
        } catch (RuntimeException e) {
            return TODO; // chyba v cudzom kroku nesmie zavrieť celú knihu
        }
    }

    /** Kľúč prvého nesplneného kroku (kapitola.krok); {@code null}, keď je všetko hotové. */
    public static @Nullable String next(ServerPlayer p) {
        for (Chapter c : CHAPTERS) for (Step s : c.steps()) if (state(s, p) == TODO) return c.key() + "." + s.key();
        return null;
    }
}
