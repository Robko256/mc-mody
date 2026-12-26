package sk.realms.economy.content;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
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
import sk.realms.economy.menu.PowerMenu;
import sk.realms.economy.net.PowerRequest;
import sk.realms.economy.net.PowerSnapshot;

/** Obsah míľnika 4: lis, stánok s novinami, plagátová tabuľa, holubník, šachový stôl, noviny a cisárska pečať. */
public final class PowerContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsEconomy.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsEconomy.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsEconomy.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RealmsEconomy.MODID);
    private static final List<DeferredItem<BlockItem>> TAB = new ArrayList<>();

    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, RealmsEconomy.MODID);

    /** Vydanie v predmete ako JSON; predmet je kópia, stav sveta z neho nič nečíta. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> ISSUE = COMPONENTS.registerComponentType("issue",
            b -> b.persistent(sk.realms.economy.world.LongText.CODEC).networkSynchronized(ByteBufCodecs.stringUtf8(1 << 18)));

    public static final DeferredBlock<PowerPanel.Press> PRINTING_PRESS = furniture("printing_press", PowerPanel.Press::new);
    public static final DeferredBlock<PowerPanel.Stand> NEWS_STAND = furniture("news_stand", PowerPanel.Stand::new);
    public static final DeferredBlock<PowerPanel.Posters> POSTER_BOARD = furniture("poster_board", PowerPanel.Posters::new);
    public static final DeferredBlock<PowerPanel.Dovecote> DOVECOTE = furniture("dovecote", PowerPanel.Dovecote::new);
    public static final DeferredBlock<PowerPanel.Chess> CHESS_TABLE = furniture("chess_table", PowerPanel.Chess::new);

    public static final DeferredItem<PowerItems.Newspaper> NEWSPAPER = ITEMS.registerItem("newspaper", PowerItems.Newspaper::new, p -> p.stacksTo(16));
    public static final DeferredItem<net.minecraft.world.item.Item> PIGEON_MESSAGE = ITEMS.registerSimpleItem("pigeon_message", p -> p.stacksTo(1));
    /** Nie je v kreatívnej záložke ani nemá recept; dáva ju len príkaz {@code /pecat} operátorovi. */
    public static final DeferredItem<PowerItems.Seal> IMPERIAL_SEAL = ITEMS.registerItem("imperial_seal", PowerItems.Seal::new, p -> p.stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC));

    public static final Map<PowerMenu.Kind, DeferredHolder<MenuType<?>, MenuType<PowerMenu>>> MENU = new EnumMap<>(PowerMenu.Kind.class);

    static {
        for (PowerMenu.Kind k : PowerMenu.Kind.values()) {
            MENU.put(k, MENUS.register("power_" + k.key(), () -> new MenuType<>((id, inv) -> new PowerMenu(id, k), FeatureFlags.VANILLA_SET)));
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PowerBlockEntity>> POWER_BE = BLOCK_ENTITIES.register("power",
            () -> new BlockEntityType<>(PowerBlockEntity::new, Set.of(PRINTING_PRESS.get(), NEWS_STAND.get(), POSTER_BOARD.get(), DOVECOTE.get(), CHESS_TABLE.get())));

    private PowerContent() {
    }

    private static <B extends Block> DeferredBlock<B> furniture(String name, Function<BlockBehaviour.Properties, B> factory) {
        DeferredBlock<B> b = BLOCKS.registerBlock(name, factory,
                p -> p.mapColor(MapColor.WOOD).strength(2.5F, 6.0F).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK));
        DeferredItem<BlockItem> item = ITEMS.registerSimpleBlockItem(b);
        // Vyradený blok (docs/economy/60): v starých svetoch funguje, nový sa už nedá získať.
        if (!name.equals("chess_table")) TAB.add(item);
        return b;
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        COMPONENTS.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, event -> {
            if (event.getTabKey() == EconomyContent.TAB.getKey()) TAB.forEach(i -> event.accept(i.get()));
        });
        modBus.addListener(RegisterPayloadHandlersEvent.class, PowerContent::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(PowerSnapshot.TYPE, PowerSnapshot.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof PowerMenu menu && menu.containerId == payload.containerId()) {
                menu.setView(payload.view());
                sk.realms.economy.client.EconomyClientHooks.powerUpdated();
            }
        });
        registrar.playToServer(PowerRequest.TYPE, PowerRequest.STREAM_CODEC, (payload, context) -> {
            if (!payload.valid() || !(context.player() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
            if (sp.containerMenu instanceof PowerMenu menu && menu.containerId == payload.containerId()) menu.handle(sp, payload);
        });
    }
}
