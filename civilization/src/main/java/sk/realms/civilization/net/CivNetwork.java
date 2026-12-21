package sk.realms.civilization.net;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import sk.realms.civilization.menu.TownHallMenu;

/** Sieťové payloady Civilization. Klient posiela len kliknutia na tlačidlá menu a {@link RenameRequest}. */
public final class CivNetwork {
    private CivNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(TownHallSnapshot.TYPE, TownHallSnapshot.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof TownHallMenu menu && menu.containerId == payload.containerId()) {
                menu.applySnapshot(payload);
            }
        });
        registrar.playToServer(RenameRequest.TYPE, RenameRequest.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer sp && sp.containerMenu instanceof TownHallMenu menu
                    && menu.containerId == payload.containerId()) {
                menu.rename(sp, payload.name());
            }
        });
    }
}
