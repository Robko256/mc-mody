package sk.realms.civilization.content;

import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.build.BuildOrder;
import sk.realms.civilization.menu.CivMenu;
import sk.realms.civilization.menu.Place;
import sk.realms.civilization.world.CitizenEntity;

/** Registrácia obsahu Civilization (radnica, sklad, kronika, obyvateľ, menu). */
public final class CivContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsCivilization.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsCivilization.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsCivilization.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RealmsCivilization.MODID);
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(RealmsCivilization.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RealmsCivilization.MODID);

    public static final DeferredBlock<TownHallBlock> TOWN_HALL = BLOCKS.registerBlock("town_hall", TownHallBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(3.0F, 6.0F).sound(SoundType.WOOD).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> TOWN_HALL_ITEM = ITEMS.registerSimpleBlockItem(TOWN_HALL, p -> p.stacksTo(1));
    public static final DeferredBlock<WarehouseBlock> WAREHOUSE = BLOCKS.registerBlock("warehouse", WarehouseBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(2.5F, 6.0F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> WAREHOUSE_ITEM = ITEMS.registerSimpleBlockItem(WAREHOUSE);
    public static final DeferredBlock<DeskBlock> DRAFTING_TABLE = BLOCKS.registerBlock("drafting_table", p -> new DeskBlock(p, Place.BUILDER, 16), p -> wooden(p));
    public static final DeferredItem<BlockItem> DRAFTING_TABLE_ITEM = ITEMS.registerSimpleBlockItem(DRAFTING_TABLE);
    public static final DeferredBlock<DeskBlock> HOME_BOOK = BLOCKS.registerBlock("home_book", p -> new DeskBlock(p, Place.HOME, 14), p -> wooden(p));
    public static final DeferredItem<BlockItem> HOME_BOOK_ITEM = ITEMS.registerSimpleBlockItem(HOME_BOOK);
    public static final DeferredBlock<ShelfBlock> STORAGE_SHELF = BLOCKS.registerBlock("storage_shelf", ShelfBlock::new, p -> wooden(p));
    public static final DeferredItem<BlockItem> STORAGE_SHELF_ITEM = ITEMS.registerSimpleBlockItem(STORAGE_SHELF);
    public static final DeferredBlock<SiteBoardBlock> SITE_BOARD = BLOCKS.registerBlock("site_board", SiteBoardBlock::new, p -> wooden(p).noLootTable());
    public static final DeferredItem<BuildingPlanItem> BUILDING_PLAN = ITEMS.registerItem("building_plan", BuildingPlanItem::new, p -> p.stacksTo(1));
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, RealmsCivilization.MODID);
    public static final DeferredHolder<net.minecraft.core.component.DataComponentType<?>, net.minecraft.core.component.DataComponentType<BuildOrder>> BUILD_ORDER =
            COMPONENTS.registerComponentType("build_order", b -> b.persistent(BuildOrder.CODEC).networkSynchronized(BuildOrder.STREAM_CODEC));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShelfBlockEntity>> SHELF_BE =
            BLOCK_ENTITIES.register("storage_shelf", () -> new BlockEntityType<>(ShelfBlockEntity::new, Set.of(STORAGE_SHELF.get())));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SiteBoardBlockEntity>> SITE_BOARD_BE =
            BLOCK_ENTITIES.register("site_board", () -> new BlockEntityType<>(SiteBoardBlockEntity::new, Set.of(SITE_BOARD.get())));
    public static final DeferredItem<ChronicleItem> CHRONICLE = ITEMS.registerItem("chronicle", ChronicleItem::new, p -> p.stacksTo(1));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WarehouseBlockEntity>> WAREHOUSE_BE =
            BLOCK_ENTITIES.register("warehouse", () -> new BlockEntityType<>(WarehouseBlockEntity::new, Set.of(WAREHOUSE.get())));

    public static final DeferredHolder<EntityType<?>, EntityType<CitizenEntity>> CITIZEN = ENTITIES.registerEntityType("citizen",
            CitizenEntity::new, MobCategory.MISC, b -> b.sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(10));

    public static final DeferredHolder<MenuType<?>, MenuType<CivMenu>> TOWN_HALL_MENU = MENUS.register("town_hall",
            () -> new MenuType<>(CivMenu::new, FeatureFlags.VANILLA_SET));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("civilization", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.realms_civilization.civilization"))
                    .icon(() -> TOWN_HALL_ITEM.get().getDefaultInstance())
                    .displayItems((params, output) -> {
                        output.accept(TOWN_HALL_ITEM.get());
                        output.accept(WAREHOUSE_ITEM.get());
                        output.accept(STORAGE_SHELF_ITEM.get());
                        output.accept(DRAFTING_TABLE_ITEM.get());
                        output.accept(HOME_BOOK_ITEM.get());
                        output.accept(CHRONICLE.get());
                    })
                    .build());

    private static net.minecraft.world.level.block.state.BlockBehaviour.Properties wooden(net.minecraft.world.level.block.state.BlockBehaviour.Properties p) {
        return p.mapColor(MapColor.WOOD).strength(2.5F, 6.0F).sound(SoundType.WOOD).noOcclusion();
    }

    private CivContent() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        TABS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> e.put(CITIZEN.get(), CitizenEntity.attributes().build()));
    }
}
