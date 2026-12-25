package sk.realms.economy.net;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import sk.realms.economy.menu.BankMenu;
import sk.realms.economy.menu.BoardMenu;
import sk.realms.economy.menu.MarketMenu;
import sk.realms.economy.menu.CounterMenu;
import sk.realms.economy.menu.TerminalMenu;

/**
 * Sieťové payloady Economy. Klient posiela len vanilla kliknutia na tlačidlá menu a {@link AmountRequest}
 * (napísaná suma); obe server overí rovnako.
 */
public final class EconomyNetwork {
    private EconomyNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        sk.realms.economy.motion.Motion.register(registrar);
        registrar.playToClient(PriceLevelPayload.TYPE, PriceLevelPayload.STREAM_CODEC, (payload, context) -> sk.realms.economy.core.PriceLevel.set(payload.bps()));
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
        registrar.playToServer(AmountRequest.TYPE, AmountRequest.STREAM_CODEC, (payload, context) -> {
            if (!payload.valid() || !(context.player() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
            if (sp.containerMenu instanceof BankMenu menu && menu.containerId == payload.containerId()) {
                menu.typedAction(sp, payload.action(), payload.amount());
            } else if (sp.containerMenu instanceof TerminalMenu menu && menu.containerId == payload.containerId()
                    && payload.action() == AmountRequest.PRICE) {
                menu.typedPrice(sp, payload.amount());
            }
        });
        registrar.playToServer(PlayerBankRequest.TYPE, PlayerBankRequest.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof net.minecraft.server.level.ServerPlayer sp) sk.realms.economy.world.PlayerBankNet.handle(sp, payload);
        });
        registrar.playToClient(PlayerBankSnapshot.TYPE, PlayerBankSnapshot.STREAM_CODEC,
                (payload, context) -> sk.realms.economy.client.PlayerBankScreen.accept(payload));
        registrar.playToServer(CityRequest.TYPE, CityRequest.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof net.minecraft.server.level.ServerPlayer sp && sp.connection.hasChannel(CitySnapshot.TYPE)) {
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, sk.realms.economy.world.NpcService.snapshot(sp.level().getServer()));
            }
        });
        registrar.playToClient(CitySnapshot.TYPE, CitySnapshot.STREAM_CODEC, (payload, context) -> sk.realms.economy.client.CityScreen.accept(payload));
        registrar.playToClient(MarketSnapshot.TYPE, MarketSnapshot.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof MarketMenu menu && menu.containerId == payload.containerId()) {
                menu.applySnapshot(payload);
            }
        });
        registrar.playToClient(BoardSnapshot.TYPE, BoardSnapshot.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof BoardMenu menu && menu.containerId == payload.containerId()) {
                menu.applySnapshot(payload);
            }
        });
        registrar.playToServer(MarketRequest.TYPE, MarketRequest.STREAM_CODEC, (payload, context) -> {
            if (!payload.valid() || !(context.player() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
            if (sp.containerMenu instanceof MarketMenu menu && menu.containerId == payload.containerId()) menu.request(sp, payload);
        });
        registrar.playToClient(TerminalSnapshot.TYPE, TerminalSnapshot.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof TerminalMenu menu && menu.containerId == payload.containerId()) {
                menu.applySnapshot(payload);
            }
        });
    }
}
