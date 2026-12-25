package sk.realms.elite.dimen;

import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.content.EliteContent;

/** Brána, priestorová kotva, Astroláb a okno Dimenzionistu. */
public final class DimenContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsElite.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsElite.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsElite.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RealmsElite.MODID);

    /** Stred brány. Nedá sa rozbiť ani posunúť, patrí záznamu v {@link Dimen}. */
    public static final DeferredBlock<GateBlock> GATE = BLOCKS.registerBlock("gate", GateBlock::new,
            p -> p.mapColor(MapColor.COLOR_BLUE).strength(-1, 3_600_000).noOcclusion().noCollision().noLootTable().lightLevel(s -> 12).sound(SoundType.AMETHYST).pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<AnchorBlock> ANCHOR = BLOCKS.registerBlock("anchor", AnchorBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(6, 30).noOcclusion().requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> ANCHOR_ITEM = ITEMS.registerSimpleBlockItem(ANCHOR);
    public static final DeferredItem<AstrolabeItem> ASTROLABE = ITEMS.registerItem("astrolabe", AstrolabeItem::new, p -> p.stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredHolder<MenuType<?>, MenuType<DimenMenu>> MENU = MENUS.register("dimensionist", () -> new MenuType<>((id, inv) -> new DimenMenu(id), FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GateBlockEntity>> GATE_BE = BLOCK_ENTITIES.register("gate", () -> new BlockEntityType<>(GateBlockEntity::new, Set.of(GATE.get())));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AnchorBlock.Body>> ANCHOR_BE = BLOCK_ENTITIES.register("anchor", () -> new BlockEntityType<>(AnchorBlock.Body::new, Set.of(ANCHOR.get())));

    private DimenContent() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (e.getTabKey() == EliteContent.TAB.getKey()) e.accept(ANCHOR_ITEM.get());
        });
    }
}
