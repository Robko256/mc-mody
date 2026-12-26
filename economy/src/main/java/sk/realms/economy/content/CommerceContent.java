package sk.realms.economy.content;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.menu.CommerceMenu;
import sk.realms.economy.net.CommerceRequest;
import sk.realms.economy.net.CommerceSnapshot;

/** Obsah míľnika 3: pult predajne, brána trhoviska a zmluvný stôl. */
public final class CommerceContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsEconomy.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsEconomy.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsEconomy.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RealmsEconomy.MODID);
    private static final List<DeferredItem<BlockItem>> TAB = new ArrayList<>();

    public static final DeferredBlock<CommercePanel.Counter> SHOP_COUNTER = furniture("shop_counter", CommercePanel.Counter::new);
    public static final DeferredBlock<CommercePanel.Gate> MARKET_GATE = furniture("market_gate", CommercePanel.Gate::new);
    public static final DeferredBlock<CommercePanel.PriceBoard> PRICE_BOARD = furniture("price_board", CommercePanel.PriceBoard::new);
    public static final DeferredBlock<CommercePanel.DealTable> CONTRACT_TABLE = furniture("contract_table", CommercePanel.DealTable::new);

    public static final Map<CommerceMenu.Kind, DeferredHolder<MenuType<?>, MenuType<CommerceMenu>>> MENU = new EnumMap<>(CommerceMenu.Kind.class);

    static {
        for (CommerceMenu.Kind k : CommerceMenu.Kind.values()) {
            MENU.put(k, MENUS.register("commerce_" + k.key(), () -> new MenuType<>((id, inv) -> new CommerceMenu(id, k), FeatureFlags.VANILLA_SET)));
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CommerceBlockEntity>> COMMERCE_BE = BLOCK_ENTITIES.register("commerce",
            () -> new BlockEntityType<>(CommerceBlockEntity::new, Set.of(SHOP_COUNTER.get(), MARKET_GATE.get(), CONTRACT_TABLE.get(), PRICE_BOARD.get())));

    private CommerceContent() {
    }

    private static <B extends Block> DeferredBlock<B> furniture(String name, Function<BlockBehaviour.Properties, B> factory) {
        DeferredBlock<B> b = BLOCKS.registerBlock(name, factory,
                p -> p.mapColor(MapColor.WOOD).strength(2.5F, 6.0F).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK));
        DeferredItem<BlockItem> item = ITEMS.registerSimpleBlockItem(b);
        // Vyradený blok (docs/economy/60): v starých svetoch funguje, nový sa už nedá získať.
        if (!name.equals("contract_table")) TAB.add(item);
        return b;
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, event -> {
            if (event.getTabKey() == EconomyContent.TAB.getKey()) TAB.forEach(i -> event.accept(i.get()));
        });
        modBus.addListener(RegisterPayloadHandlersEvent.class, CommerceContent::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(CommerceSnapshot.TYPE, CommerceSnapshot.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof CommerceMenu menu && menu.containerId == payload.containerId()) {
                menu.setView(payload.view());
                sk.realms.economy.client.EconomyClientHooks.commerceUpdated();
            }
        });
        registrar.playToClient(sk.realms.economy.net.ShopVisits.TYPE, sk.realms.economy.net.ShopVisits.STREAM_CODEC, (payload, context) -> sk.realms.economy.client.ShopCrowd.accept(payload));
        registrar.playToServer(CommerceRequest.TYPE, CommerceRequest.STREAM_CODEC, (payload, context) -> {
            if (!payload.valid() || !(context.player() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
            if (sp.containerMenu instanceof CommerceMenu menu && menu.containerId == payload.containerId()) menu.handle(sp, payload);
        });
    }
}
