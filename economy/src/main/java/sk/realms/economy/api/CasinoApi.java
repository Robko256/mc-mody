package sk.realms.economy.api;

import net.minecraft.server.MinecraftServer;
import sk.realms.economy.casino.CasinoState;
import sk.realms.economy.world.CasinoService;

/** Kasíno pre ostatné mody: príchod a odchod Dare (docs/economy/59). Volá sa na vlákne servera. */
public final class CasinoApi {
    private CasinoApi() {
    }

    private static java.util.function.ToIntFunction<MinecraftServer> shame;

    /** Iný mod (cirkev) tadiaľto povie, o koľko percent menej hostí večer príde. */
    public static void setShame(java.util.function.ToIntFunction<MinecraftServer> source) { shame = source; }

    public static int shame(MinecraftServer server) { return shame == null ? 0 : Math.clamp(shame.applyAsInt(server), 0, 90); }

    /** Kasíno stojí a hrá sa v ňom. */
    public static boolean open(MinecraftServer server) { return CasinoService.state(server).founded; }

    /** Je Dare práve v kasíne? */
    public static boolean dare(MinecraftServer server) { return CasinoService.dare(server); }

    /**
     * Pošle Dareho do kasína ({@code true}: stávky sa zvýšia, prídu ľudia a otvorí sa ALL IN), alebo k zakladateľovi. Keď ešte nie je, týmto vznikne.
     * Vráti, či kasíno stojí.
     */
    public static boolean dare(MinecraftServer server, boolean home) { return CasinoService.dare(server, home ? CasinoState.HOME : CasinoState.WITH); }

    /** Dare je stvorený, nech je kdekoľvek. */
    public static boolean dareExists(MinecraftServer server) { return CasinoService.state(server).dare != CasinoState.NOWHERE; }
}
