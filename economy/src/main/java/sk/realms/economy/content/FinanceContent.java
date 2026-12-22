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
import net.minecraft.world.item.Item;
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
import sk.realms.economy.menu.FinanceMenu;
import sk.realms.economy.net.FinanceRequest;
import sk.realms.economy.net.FinanceSnapshot;

/** Obsah míľnika 2: poisťovňa, holding, úverový register a obchodná stanica. */
public final class FinanceContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsEconomy.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsEconomy.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsEconomy.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RealmsEconomy.MODID);
    private static final List<DeferredItem<? extends Item>> TAB = new ArrayList<>();

    public static final DeferredBlock<FinancePanel.Table> INSURANCE_TABLE = furniture("insurance_table", FinancePanel.Table::new);
    public static final DeferredBlock<FinancePanel.Tree> HOLDING_TREE = furniture("holding_tree", FinancePanel.Tree::new);
    public static final DeferredBlock<FinancePanel.Portrait> HOLDING_PORTRAIT = furniture("holding_portrait", FinancePanel.Portrait::new);
    public static final DeferredBlock<FinancePanel.Cabinet> CREDIT_REGISTER = furniture("credit_register", FinancePanel.Cabinet::new);
    public static final DeferredBlock<FinancePanel.TradeBoard> TRADE_BOARD = furniture("trade_board", FinancePanel.TradeBoard::new);
    public static final DeferredBlock<FinancePanel.Cart> TRADE_CART = furniture("trade_cart", FinancePanel.Cart::new);
    public static final DeferredBlock<FinancePanel.Signpost> TRADE_SIGNPOST = furniture("trade_signpost", FinancePanel.Signpost::new);
    public static final DeferredBlock<FinanceWallBlock.Plaque> INSURANCE_PLAQUE = furniture("insurance_plaque", FinanceWallBlock.Plaque::new);
    /** List vešia a sníma len hra; do inventára chodí ako predmet. */
    public static final DeferredBlock<FinanceWallBlock.Letter> REMINDER_LETTER = BLOCKS.registerBlock("reminder_letter", FinanceWallBlock.Letter::new,
            p -> p.mapColor(MapColor.SAND).instabreak().sound(SoundType.WOOL).noOcclusion().noCollision().noLootTable().pushReaction(PushReaction.DESTROY));
    /** Výstražná páska okolo škody; po oprave zmizne sama. */
    public static final DeferredBlock<HazardTapeBlock> HAZARD_TAPE = BLOCKS.registerBlock("hazard_tape", HazardTapeBlock::new,
            p -> p.mapColor(MapColor.COLOR_RED).instabreak().sound(SoundType.WOOL).noOcclusion().noCollision().noLootTable().pushReaction(PushReaction.DESTROY));

    /** Lešenie, materiál a trosky pri oprave domu: stavia aj odprace ich hra, nič z nich nepadne. */
    public static final DeferredBlock<RepairPropBlock> REPAIR_PROP = BLOCKS.registerBlock("repair_prop", RepairPropBlock::new,
            p -> p.mapColor(MapColor.WOOD).instabreak().sound(SoundType.SCAFFOLDING).noOcclusion().noCollision().noLootTable().pushReaction(PushReaction.DESTROY));

    public static final DeferredItem<FinanceItem.Notebook> SURVEY_NOTEBOOK = tab(ITEMS.registerItem("survey_notebook", FinanceItem.Notebook::new, p -> p.stacksTo(1)));
    public static final DeferredItem<FinanceItem> INSURANCE_POLICY = paper("insurance_policy", FinanceMenu.Kind.INSURANCE);
    public static final DeferredItem<FinanceItem> WAYBILL = paper("waybill", FinanceMenu.Kind.TRADE);
    public static final List<DeferredItem<FinanceItem>> REMINDERS = List.of(paper("reminder_1", FinanceMenu.Kind.LOANS),
            paper("reminder_2", FinanceMenu.Kind.LOANS), paper("reminder_3", FinanceMenu.Kind.LOANS));

    public static final Map<FinanceMenu.Kind, DeferredHolder<MenuType<?>, MenuType<FinanceMenu>>> MENU = new EnumMap<>(FinanceMenu.Kind.class);

    static {
        for (FinanceMenu.Kind k : FinanceMenu.Kind.values()) {
            MENU.put(k, MENUS.register("finance_" + k.key(), () -> new MenuType<>((id, inv) -> new FinanceMenu(id, k), FeatureFlags.VANILLA_SET)));
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FinanceBlockEntity>> FINANCE_BE = BLOCK_ENTITIES.register("finance",
            () -> new BlockEntityType<>(FinanceBlockEntity::new, Set.of(HOLDING_TREE.get(), TRADE_BOARD.get(), TRADE_CART.get(), INSURANCE_PLAQUE.get(), TRADE_SIGNPOST.get())));

    private FinanceContent() {
    }

    private static <T extends Item> DeferredItem<T> tab(DeferredItem<T> item) {
        TAB.add(item);
        return item;
    }

    private static <B extends Block> DeferredBlock<B> furniture(String name, Function<BlockBehaviour.Properties, B> factory) {
        DeferredBlock<B> b = BLOCKS.registerBlock(name, factory,
                p -> p.mapColor(MapColor.WOOD).strength(2.5F, 6.0F).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK));
        DeferredItem<BlockItem> item = ITEMS.registerSimpleBlockItem(b);
        TAB.add(item);
        return b;
    }

    private static DeferredItem<FinanceItem> paper(String name, FinanceMenu.Kind kind) {
        return tab(ITEMS.registerItem(name, p -> new FinanceItem(p, kind, "item.realms_economy." + (name.startsWith("reminder") ? "reminder" : name) + ".hint"), p -> p.stacksTo(1)));
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, event -> {
            if (event.getTabKey() == EconomyContent.TAB.getKey()) TAB.forEach(i -> event.accept(i.get()));
        });
        modBus.addListener(RegisterPayloadHandlersEvent.class, FinanceContent::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(FinanceSnapshot.TYPE, FinanceSnapshot.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof FinanceMenu menu && menu.containerId == payload.containerId()) {
                menu.setView(payload.view());
                sk.realms.economy.client.EconomyClientHooks.financeUpdated();
            }
        });
        registrar.playToClient(sk.realms.economy.net.SurveyOverlay.TYPE, sk.realms.economy.net.SurveyOverlay.STREAM_CODEC,
                (payload, context) -> sk.realms.economy.client.EconomyClientHooks.survey(payload.data()));
        registrar.playToServer(FinanceRequest.TYPE, FinanceRequest.STREAM_CODEC, (payload, context) -> {
            if (!payload.valid() || !(context.player() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
            if (sp.containerMenu instanceof FinanceMenu menu && menu.containerId == payload.containerId()) menu.handle(sp, payload);
        });
    }
}
