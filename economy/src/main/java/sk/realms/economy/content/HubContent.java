package sk.realms.economy.content;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.menu.HubMenu;
import sk.realms.economy.net.HubRequest;
import sk.realms.economy.net.HubSnapshot;
import sk.realms.economy.world.HubService;

/** Podnikateľský zápisník: menu a pakety. */
public final class HubContent {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsEconomy.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<HubMenu>> MENU = MENUS.register("hub", () -> new MenuType<>((id, inv) -> new HubMenu(id), FeatureFlags.VANILLA_SET));

    private HubContent() {
    }

    public static void register(IEventBus modBus) {
        MENUS.register(modBus);
        modBus.addListener(RegisterPayloadHandlersEvent.class, HubContent::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(HubSnapshot.TYPE, HubSnapshot.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof HubMenu menu && menu.containerId == payload.containerId()) {
                menu.setView(payload.view());
                sk.realms.economy.client.HubScreen.updated();
            }
        });
        registrar.playToServer(HubRequest.TYPE, HubRequest.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer sp) HubService.open(sp, payload.target(), payload.id());
        });
    }
}
