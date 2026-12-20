package sk.realms.economy.net;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import sk.realms.economy.menu.BankMenu;
import sk.realms.economy.menu.CounterMenu;
import sk.realms.economy.menu.TerminalMenu;

/** Sieťové payloady Economy. Klient smie posielať len vanilla kliknutia na tlačidlá menu. */
public final class EconomyNetwork {
    private EconomyNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(CounterSnapshot.TYPE, CounterSnapshot.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof CounterMenu menu && menu.containerId == payload.containerId()) {
                menu.applySnapshot(payload);
            }
        });
        registrar.playToClient(BankSnapshot.TYPE, BankSnapshot.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof BankMenu menu && menu.containerId == payload.containerId()) {
                menu.applySnapshot(payload);
            }
        });
        registrar.playToClient(TerminalSnapshot.TYPE, TerminalSnapshot.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof TerminalMenu menu && menu.containerId == payload.containerId()) {
                menu.applySnapshot(payload);
            }
        });
    }
}
