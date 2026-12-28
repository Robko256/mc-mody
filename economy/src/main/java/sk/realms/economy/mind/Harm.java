package sk.realms.economy.mind;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * Kedy sa dá človeku REALMS ublížiť: len keď to niekto chcel, teda hráč alebo tvor, ktorý koná za neho. Pád, oheň, voda a túlavé príšery
 * ľudí nezrania, aby mesto nezmizlo samo.
 */
public final class Harm {
    private static final List<Predicate<Entity>> HANDS = new ArrayList<>();
    private static int willed;

    private Harm() {
    }

    /** Iný mod povie, ktoré tvory konajú za hráča (vojaci, svorka, amoky). */
    public static void add(Predicate<Entity> hand) { HANDS.add(hand); }

    /** Rana bez útočníka (kliatba, blesk), ktorú však niekto chcel. */
    public static void will(Runnable blow) {
        willed++;
        try {
            blow.run();
        } finally {
            willed--;
        }
    }

    public static boolean meant(DamageSource source) { return willed > 0 || hand(source.getEntity()) || hand(source.getDirectEntity()); }

    private static boolean hand(@Nullable Entity e) { return e != null && (e instanceof Player || HANDS.stream().anyMatch(h -> h.test(e))); }
}
