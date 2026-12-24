package sk.realms.economy.api;

import java.util.function.Function;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;

/**
 * Sídlo mesta Economy. Mesto je v Economy len čísla (domácnosti, firmy, banky); mod s osadami mu tadiaľto dá meno a
 * skutočných ľudí. Najstaršia osada sveta je mesto, domácnosti Economy sú jeho okolie (rozhodnutie Q5-A, docs/civilization/27).
 */
public final class CityApi {
    /** {@code people} = skutoční obyvatelia osady. */
    public record Seat(String name, int people) {
    }

    private static @Nullable Function<MinecraftServer, Seat> source;

    private CityApi() {
    }

    public static void setSeat(@Nullable Function<MinecraftServer, Seat> s) { source = s; }

    /** Sídlo mesta, alebo {@code null}, kým žiadna osada nestojí. */
    public static @Nullable Seat seat(MinecraftServer server) {
        try {
            return source == null ? null : source.apply(server);
        } catch (RuntimeException bad) {
            return null;
        }
    }
}
