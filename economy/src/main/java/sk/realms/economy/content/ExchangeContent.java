package sk.realms.economy.content;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.menu.ExchangeMenu;
import sk.realms.economy.net.ExchangeRequest;
import sk.realms.economy.net.ExchangeSnapshot;

/** Obsah burzy a fondov (Fáza 2, míľnik 1): kurzová tabuľa, maklérska kniha, ich menu a pakety. */
public final class ExchangeContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsEconomy.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsEconomy.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsEconomy.MODID);

    public static final DeferredBlock<ExchangeBlock> EXCHANGE = BLOCKS.registerBlock("exchange",
            ExchangeBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(3.0F, 6.0F).sound(SoundType.WOOD).noOcclusion().lightLevel(s -> 7));
    public static final DeferredItem<BlockItem> EXCHANGE_ITEM = ITEMS.registerSimpleBlockItem(EXCHANGE);
    public static final DeferredHolder<MenuType<?>, MenuType<ExchangeMenu>> EXCHANGE_MENU = MENUS.register("exchange",
            () -> new MenuType<>(ExchangeMenu::new, FeatureFlags.VANILLA_SET));

    /** To isté okno otvorené z knihy: klient podľa typu vie, že ide o obchod cez makléra. */
    public static final DeferredHolder<MenuType<?>, MenuType<ExchangeMenu>> BROKER_MENU = MENUS.register("broker_book",
            () -> new MenuType<>(ExchangeMenu::remote, FeatureFlags.VANILLA_SET));
    /** Fondy hráča na jednom okne (docs/economy/59). */
    public static final DeferredHolder<MenuType<?>, MenuType<ExchangeMenu>> FUND_DESK_MENU = MENUS.register("fund_desk",
            () -> new MenuType<>((id, inventory) -> ExchangeMenu.desk(id, inventory, ""), FeatureFlags.VANILLA_SET));
    public static final DeferredItem<BrokerBookItem> BROKER_BOOK = ITEMS.registerItem("broker_book", BrokerBookItem::new, p -> p.stacksTo(1));
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RealmsEconomy.MODID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ExchangeBlockEntity>> EXCHANGE_BE =
            BLOCK_ENTITIES.register("exchange", () -> new BlockEntityType<>(ExchangeBlockEntity::new, java.util.Set.of(EXCHANGE.get())));

    private ExchangeContent() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, event -> {
            if (event.getTabKey() == EconomyContent.TAB.getKey()) {
                event.accept(EXCHANGE_ITEM.get());
                event.accept(BROKER_BOOK.get());
            }
        });
        modBus.addListener(RegisterPayloadHandlersEvent.class, ExchangeContent::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(ExchangeSnapshot.TYPE, ExchangeSnapshot.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof ExchangeMenu menu && menu.containerId == payload.containerId()) {
                menu.setView(payload.view());
                sk.realms.economy.client.EconomyClientHooks.exchangeUpdated();
            }
        });
        registrar.playToServer(ExchangeRequest.TYPE, ExchangeRequest.STREAM_CODEC, (payload, context) -> {
            if (!payload.valid() || !(context.player() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
            if (sp.containerMenu instanceof ExchangeMenu menu && menu.containerId == payload.containerId()) menu.handle(sp, payload);
        });
    }
}
