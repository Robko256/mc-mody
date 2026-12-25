package sk.realms.religion.world;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.elite.necro.Necro;
import sk.realms.elite.necro.NecroService;
import sk.realms.religion.core.Cult;

/** Duše, ktoré kult prinesie Nekromantovi. Patria jeho pozícii, preto prídu, aj keď práve nehrá; z ľudí nikdy nevznikne vojak. */
final class Souls {
    private Souls() {
    }

    static void give(MinecraftServer server, int n) { NecroService.offer(server, n); }

    /** Zomrel človek, ktorý kultu zasvätil dušu: príde celá do klietky, a keď je plná, ako obyčajné. */
    static void arrive(MinecraftServer server, Cult c, String name) {
        boolean caged = NecroService.offer(server, sk.realms.economy.mind.Folk.name(name).getString());
        c.reap(caged ? 1 : Necro.RARE_WORTH);
        c.report(c.day, caged ? "soul" : "soul.full", name, Integer.toString(Necro.RARE_WORTH));
        ServerPlayer god = CultService.god(server, c);
        if (god != null) CultService.say(god, caged ? "report.soul" : "report.soul.full", sk.realms.economy.mind.Folk.name(name), Necro.RARE_WORTH);
    }
}
