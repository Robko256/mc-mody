package sk.realms.governance.content;

import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.governance.RealmsGovernance;
import sk.realms.governance.menu.GovMenu;
import sk.realms.governance.menu.Place;
import sk.realms.governance.menu.Window;
import sk.realms.governance.world.SoldierEntity;

/** Bloky, predmety a okno modu Governance. */
public final class GovContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsGovernance.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsGovernance.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsGovernance.MODID);
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(RealmsGovernance.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RealmsGovernance.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RealmsGovernance.MODID);

    public static final DeferredBlock<GovBlock> STATE_DESK = furniture("state_desk", Place.DESK, Block.box(0, 0, 0, 16, 15, 16));
    public static final DeferredBlock<GovBlock> JUDGE_BENCH = furniture("judge_bench", Place.COURT, Block.box(0, 0, 0, 16, 18, 16));
    public static final DeferredBlock<GovBlock> CHARTER_STAND = furniture("charter_stand", Place.CHARTER, Block.box(1, 0, 1, 15, 16, 15));
    public static final DeferredBlock<GovBlock> BALLOT_BOX = furniture("ballot_box", Place.BALLOT, Block.box(1, 0, 1, 15, 15, 15));
    public static final DeferredBlock<GovBlock> TREASURY = furniture("treasury", Place.TREASURY, Block.box(0, 0, 1, 16, 15, 15));
    public static final DeferredBlock<GovBlock> ARCHIVE = furniture("archive", Place.ARCHIVE, Block.box(1, 0, 2, 15, 16, 16));
    public static final DeferredBlock<GovBlock> GLOBE = furniture("globe", Place.GLOBE, Block.box(2, 0, 2, 14, 16, 14));
    public static final DeferredBlock<GovBlock> ALARM_BELL = furniture("alarm_bell", Place.BELL, Block.box(1, 0, 3, 15, 16, 13));
    public static final DeferredBlock<GovBlock> MAP_TABLE = furniture("map_table", Place.MAP, Block.box(0, 0, 1, 16, 15, 15));
    public static final DeferredBlock<FlagBlock> STATE_FLAG = BLOCKS.registerBlock("state_flag", FlagBlock::new, GovContent::wooden);

    public static final DeferredItem<BlockItem> STATE_DESK_ITEM = ITEMS.registerSimpleBlockItem(STATE_DESK);
    public static final DeferredItem<BlockItem> JUDGE_BENCH_ITEM = ITEMS.registerSimpleBlockItem(JUDGE_BENCH);
    public static final DeferredItem<BlockItem> CHARTER_STAND_ITEM = ITEMS.registerSimpleBlockItem(CHARTER_STAND);
    public static final DeferredItem<BlockItem> BALLOT_BOX_ITEM = ITEMS.registerSimpleBlockItem(BALLOT_BOX);
    public static final DeferredItem<BlockItem> TREASURY_ITEM = ITEMS.registerSimpleBlockItem(TREASURY);
    public static final DeferredItem<BlockItem> ARCHIVE_ITEM = ITEMS.registerSimpleBlockItem(ARCHIVE);
    public static final DeferredItem<BlockItem> GLOBE_ITEM = ITEMS.registerSimpleBlockItem(GLOBE);
    public static final DeferredItem<BlockItem> ALARM_BELL_ITEM = ITEMS.registerSimpleBlockItem(ALARM_BELL);
    public static final DeferredItem<BlockItem> MAP_TABLE_ITEM = ITEMS.registerSimpleBlockItem(MAP_TABLE);
    public static final DeferredItem<BlockItem> STATE_FLAG_ITEM = ITEMS.registerSimpleBlockItem(STATE_FLAG);
    public static final DeferredItem<SealItem> STATE_SEAL = ITEMS.registerItem("state_seal", SealItem::new, p -> p.stacksTo(1));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FlagBlockEntity>> FLAG_BE =
            BLOCK_ENTITIES.register("state_flag", () -> new BlockEntityType<>(FlagBlockEntity::new, Set.of(STATE_FLAG.get())));
    public static final DeferredHolder<MenuType<?>, MenuType<GovMenu>> MENU = MENUS.register("state", () -> new MenuType<>((id, inv) -> new GovMenu(id, Window.STATE), FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<MenuType<?>, MenuType<GovMenu>> POLITICS = MENUS.register("politics", () -> new MenuType<>((id, inv) -> new GovMenu(id, Window.POLITICS), FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<MenuType<?>, MenuType<GovMenu>> FINANCE = MENUS.register("finance", () -> new MenuType<>((id, inv) -> new GovMenu(id, Window.FINANCE), FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<MenuType<?>, MenuType<GovMenu>> SHADOW = MENUS.register("shadow", () -> new MenuType<>((id, inv) -> new GovMenu(id, Window.SHADOW), FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<MenuType<?>, MenuType<GovMenu>> WORLD = MENUS.register("world", () -> new MenuType<>((id, inv) -> new GovMenu(id, Window.WORLD), FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<MenuType<?>, MenuType<GovMenu>> UNREST = MENUS.register("unrest", () -> new MenuType<>((id, inv) -> new GovMenu(id, Window.UNREST), FeatureFlags.VANILLA_SET));

    public static final DeferredHolder<MenuType<?>, MenuType<GovMenu>> MAP = MENUS.register("map", () -> new MenuType<>((id, inv) -> new GovMenu(id, Window.MAP), FeatureFlags.VANILLA_SET));

    public static final DeferredHolder<EntityType<?>, EntityType<SoldierEntity>> SOLDIER = ENTITIES.registerEntityType("soldier", SoldierEntity::new, MobCategory.MISC,
            b -> b.sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(8).noSave().noLootTable());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("governance", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.realms_governance.governance")).icon(() -> STATE_DESK_ITEM.get().getDefaultInstance())
            .displayItems((params, out) -> {
                out.accept(STATE_DESK_ITEM.get());
                out.accept(JUDGE_BENCH_ITEM.get());
                out.accept(CHARTER_STAND_ITEM.get());
                out.accept(BALLOT_BOX_ITEM.get());
                out.accept(TREASURY_ITEM.get());
                out.accept(ARCHIVE_ITEM.get());
                out.accept(GLOBE_ITEM.get());
                out.accept(ALARM_BELL_ITEM.get());
                out.accept(MAP_TABLE_ITEM.get());
                out.accept(STATE_FLAG_ITEM.get());
                out.accept(STATE_SEAL.get());
            }).build());

    private GovContent() {
    }

    private static BlockBehaviour.Properties wooden(BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.WOOD).strength(2.5F, 6.0F).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK);
    }

    private static DeferredBlock<GovBlock> furniture(String name, Place place, VoxelShape shape) { return BLOCKS.registerBlock(name, p -> new GovBlock(p, place, shape), GovContent::wooden); }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        sk.realms.economy.content.TabFill.register(modBus, RealmsGovernance.MODID, TAB.getKey(), i -> false);
        ENTITIES.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> e.put(SOLDIER.get(), SoldierEntity.attributes().build()));
    }
}
