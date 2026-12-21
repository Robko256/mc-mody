package sk.realms.economy.world;

import net.minecraft.server.MinecraftServer;
import sk.realms.economy.config.NpcConfig;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.npc.NpcEconomy;

/** Denná dávka NPC ekonomiky na serveri: raz za herný deň, po dennej dávke centrálnej a Mestskej banky. */
public final class NpcService {
    private NpcService() {
    }

    public static NpcEconomy city(MinecraftServer server) {
        return NpcSavedData.get(server).state().city();
    }

    static void tick(MinecraftServer server, EconomySavedData economy, long day) {
        if (!NpcConfig.enabled()) return;
        NpcSavedData npc = NpcSavedData.get(server);
        NpcEconomy city = npc.state().city();
        if (city.lastProcessedDay() >= day) return;
        EconomyState state = economy.state();
        city.advanceTo(state.ledger(), state.events(), NpcConfig.rules(), day);
        npc.setDirty();
        economy.setDirty();
    }
}
