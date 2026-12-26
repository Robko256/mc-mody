package sk.realms.economy.api;

import net.minecraft.server.MinecraftServer;
import sk.realms.economy.world.CasinoService;

/** Kasíno pre ostatné mody: príchod a odchod Dare (docs/economy/59). Volá sa na vlákne servera. */
public final class CasinoApi {
    private CasinoApi() {
    }

    /** Kasíno stojí a hrá sa v ňom. */
    public static boolean open(MinecraftServer server) { return CasinoService.state(server).founded; }

    /** Je Dare práve v kasíne? */
    public static boolean dare(MinecraftServer server) { return CasinoService.dare(server); }

    /** Dare príde na {@code days} herných dní (0 = odíde): stávky sa zvýšia a otvorí sa sekcia ALL IN. Vráti, či kasíno stojí. */
    public static boolean dare(MinecraftServer server, int days) { return CasinoService.dare(server, days); }
}
