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
import sk.realms.economy.menu.PersonMenu;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.PersonTalk;
import sk.realms.economy.mind.Townsfolk;
import sk.realms.economy.net.PersonRequest;
import sk.realms.economy.net.PersonSnapshot;

/** Karta človeka: menu, pakety a mešťania Economy v adresári ľudí. */
public final class PersonContent {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsEconomy.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<PersonMenu>> MENU = MENUS.register("person", () -> new MenuType<>((id, inv) -> new PersonMenu(id), FeatureFlags.VANILLA_SET));

    private PersonContent() {
    }

    public static void register(IEventBus modBus) {
        MENUS.register(modBus);
        modBus.addListener(RegisterPayloadHandlersEvent.class, PersonContent::registerPayloads);
        Folk.add(new Townsfolk());
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(PersonSnapshot.TYPE, PersonSnapshot.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof PersonMenu menu && menu.containerId == payload.containerId()) {
                menu.setView(payload.view());
                sk.realms.economy.client.PersonScreen.updated();
            }
        });
        registrar.playToServer(PersonRequest.TYPE, PersonRequest.STREAM_CODEC, (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer sp)) return;
            switch (payload.action()) {
                case PersonRequest.CARD -> PersonMenu.open(sp, payload.person());
                case PersonRequest.TALK -> PersonTalk.talk(sp, payload.person());
                case PersonRequest.BOOK -> {
                    Runnable book = PersonMenu.book(sp, payload.person());
                    if (book != null) book.run();
                }
                default -> {
                    if (payload.action() >= PersonRequest.CHOICE) PersonMenu.choose(sp, payload.person(), payload.action() - PersonRequest.CHOICE);
                }
            }
        });
    }
}
