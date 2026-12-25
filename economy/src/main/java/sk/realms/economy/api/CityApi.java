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
    public record Seat(String name, int people, net.minecraft.core.@Nullable BlockPos center) {
    }

    private static @Nullable Function<MinecraftServer, Seat> source;

    private CityApi() {
    }

    /** Kde v Overworlde mesto naozaj stojí: stred sídla, budovy podnikov a Centrálna banka. Sem chodia ľudia, ktorých kreslia iné mody. */
    public static java.util.List<net.minecraft.core.BlockPos> places(MinecraftServer server) {
        java.util.List<net.minecraft.core.BlockPos> out = new java.util.ArrayList<>(sk.realms.economy.world.VenueData.get(server).doneAt());
        var bank = sk.realms.economy.world.CentralBankData.get(server).at();
        if (bank != null) out.add(bank);
        Seat s = seat(server);
        if (s != null && s.center() != null) out.add(s.center());
        return out;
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
