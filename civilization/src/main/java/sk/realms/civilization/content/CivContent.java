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
import sk.realms.civilization.menu.TownHallMenu;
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
    public static final DeferredItem<ChronicleItem> CHRONICLE = ITEMS.registerItem("chronicle", ChronicleItem::new, p -> p.stacksTo(1));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WarehouseBlockEntity>> WAREHOUSE_BE =
            BLOCK_ENTITIES.register("warehouse", () -> new BlockEntityType<>(WarehouseBlockEntity::new, Set.of(WAREHOUSE.get())));

    public static final DeferredHolder<EntityType<?>, EntityType<CitizenEntity>> CITIZEN = ENTITIES.registerEntityType("citizen",
            CitizenEntity::new, MobCategory.MISC, b -> b.sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(10));

    public static final DeferredHolder<MenuType<?>, MenuType<TownHallMenu>> TOWN_HALL_MENU = MENUS.register("town_hall",
            () -> new MenuType<>(TownHallMenu::new, FeatureFlags.VANILLA_SET));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("civilization", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.realms_civilization.civilization"))
                    .icon(() -> TOWN_HALL_ITEM.get().getDefaultInstance())
                    .displayItems((params, output) -> {
                        output.accept(TOWN_HALL_ITEM.get());
                        output.accept(WAREHOUSE_ITEM.get());
                        output.accept(CHRONICLE.get());
                    })
                    .build());

    private CivContent() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        TABS.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> e.put(CITIZEN.get(), CitizenEntity.attributes().build()));
    }
}
