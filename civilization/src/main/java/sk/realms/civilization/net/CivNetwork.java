package sk.realms.civilization.net;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import sk.realms.civilization.menu.CivMenu;
import sk.realms.civilization.menu.FolkMenu;

/** Sieťové payloady Civilization: prehľad osady na klienta a akcie hráča na server. */
public final class CivNetwork {
    private CivNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("3");
        registrar.playToClient(CivSnapshot.TYPE, CivSnapshot.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof CivMenu menu && menu.containerId == payload.containerId()) menu.applySnapshot(payload);
        });
        registrar.playToClient(FolkSnapshot.TYPE, FolkSnapshot.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof FolkMenu menu && menu.containerId == payload.containerId()) {
                menu.setView(payload.view());
                sk.realms.civilization.client.FolkScreen.updated();
            }
        });
        registrar.playToServer(CivAction.TYPE, CivAction.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer sp && sp.containerMenu instanceof CivMenu menu && menu.containerId == payload.containerId()) menu.act(sp, payload);
        });
    }
}
