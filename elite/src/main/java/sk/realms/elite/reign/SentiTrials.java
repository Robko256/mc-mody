package sk.realms.elite.reign;

import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.core.Reign.Servant;

/** Skratky pre herné testy a snímky z hry: sekundy, dni a držanie ľudí bez čakania. V hre ich nič nevolá. */
public final class SentiTrials {
    private SentiTrials() {
    }

    public static void fill(MinecraftServer server, Servant s, int people) {
        Amok.Here c = Amok.Here.of(server, s);
        int n = 0;
        for (UUID id : sk.realms.economy.mind.Folk.all(server).keySet()) {
            if (n >= people) return;
            if (c.hold(id) == null) continue;
            s.note(id.toString()).n = n++ * 12;
        }
    }

    public static boolean visit(MinecraftServer server, Servant s, ServerPlayer sp) { return Abyss.enter(Amok.Here.of(server, s), sp, true); }

    public static void seconds(MinecraftServer server, Servant s, int n) { for (int i = 0; i < n; i++) Sentis.second(server, s, Minds.day(server)); }

    public static void days(MinecraftServer server, Servant s, int n) { for (int i = 0; i < n; i++) Amok.of(s).day(Amok.Here.of(server, s)); }

    public static boolean hold(MinecraftServer server, Servant s, UUID who) { return Amok.Here.of(server, s).hold(who) != null; }

    public static void free(MinecraftServer server, Servant s, UUID who) { Amok.Here.of(server, s).free(s.note(who.toString())); }

    public static void erase(MinecraftServer server, Servant s) { AmoksAbyss.RedMoon.erase(Amok.Here.of(server, s), null); }

    public static boolean swallow(MinecraftServer server, Servant s, ServerPlayer sp) { return Abyss.enter(Amok.Here.of(server, s), sp, false); }

    public static boolean inside(ServerPlayer sp) { return Abyss.inside(sp.level()); }

    /** Kto amokovi práve velí. */
    public static @Nullable ServerPlayer holder(MinecraftServer server, Servant s) {
        Sentis.holders(server);
        return ReignService.master(server, s);
    }
}
