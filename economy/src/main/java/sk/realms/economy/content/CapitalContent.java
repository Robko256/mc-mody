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
import sk.realms.economy.menu.CapitalMenu;
import sk.realms.economy.net.CapitalRequest;
import sk.realms.economy.net.CapitalSnapshot;

/** Obsah míľnika 5: presýpacie hodiny, váhy, mýtna závora, úradný stôl, pečať na dverách a dlhopis. */
public final class CapitalContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsEconomy.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsEconomy.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsEconomy.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RealmsEconomy.MODID);
    private static final List<DeferredItem<BlockItem>> TAB = new ArrayList<>();

    public static final DeferredBlock<CapitalPanel.Hourglass> HOURGLASS = furniture("fund_hourglass", CapitalPanel.Hourglass::new);
    public static final DeferredBlock<CapitalPanel.Scales> SCALES = furniture("fund_scales", CapitalPanel.Scales::new);
    public static final DeferredBlock<CapitalPanel.Toll> TOLL_GATE = furniture("toll_gate", CapitalPanel.Toll::new);
    public static final DeferredBlock<CapitalPanel.Desk> OFFICE_DESK = furniture("office_desk", CapitalPanel.Desk::new);
    /** Pečať na dverách dlžníka; nemá predmet, vešia a sníma ju exekútor. */
    public static final DeferredBlock<SealBlock> BAILIFF_SEAL = BLOCKS.registerBlock("bailiff_seal", SealBlock::new,
            p -> p.mapColor(MapColor.COLOR_RED).strength(0.2F).sound(SoundType.WOOL).noCollision().noOcclusion().noLootTable().pushReaction(PushReaction.DESTROY));

    public static final DeferredItem<net.minecraft.world.item.Item> BOND = ITEMS.registerSimpleItem("bond", p -> p.stacksTo(16));

    public static final Map<CapitalMenu.Kind, DeferredHolder<MenuType<?>, MenuType<CapitalMenu>>> MENU = new EnumMap<>(CapitalMenu.Kind.class);

    static {
        for (CapitalMenu.Kind k : CapitalMenu.Kind.values()) {
            MENU.put(k, MENUS.register("capital_" + k.key(), () -> new MenuType<>((id, inv) -> new CapitalMenu(id, k), FeatureFlags.VANILLA_SET)));
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CapitalBlockEntity>> CAPITAL_BE = BLOCK_ENTITIES.register("capital",
            () -> new BlockEntityType<>(CapitalBlockEntity::new, Set.of(HOURGLASS.get(), SCALES.get(), TOLL_GATE.get(), OFFICE_DESK.get())));

    private CapitalContent() {
    }

    private static <B extends Block> DeferredBlock<B> furniture(String name, Function<BlockBehaviour.Properties, B> factory) {
        DeferredBlock<B> b = BLOCKS.registerBlock(name, factory,
                p -> p.mapColor(MapColor.WOOD).strength(2.5F, 6.0F).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK));
        TAB.add(ITEMS.registerSimpleBlockItem(b));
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
        modBus.addListener(RegisterPayloadHandlersEvent.class, CapitalContent::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(CapitalSnapshot.TYPE, CapitalSnapshot.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof CapitalMenu menu && menu.containerId == payload.containerId()) {
                menu.setView(payload.view());
                sk.realms.economy.client.EconomyClientHooks.capitalUpdated();
            }
        });
        registrar.playToServer(CapitalRequest.TYPE, CapitalRequest.STREAM_CODEC, (payload, context) -> {
            if (!payload.valid() || !(context.player() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
            if (sp.containerMenu instanceof CapitalMenu menu && menu.containerId == payload.containerId()) menu.handle(sp, payload);
        });
    }
}
