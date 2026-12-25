package sk.realms.economy.content;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.menu.BuildingMenu;
import sk.realms.economy.menu.PinMenu;
import sk.realms.economy.menu.StorageMenu;
import sk.realms.economy.net.BuildingRequest;
import sk.realms.economy.net.BuildingSnapshot;

/** Prevádzka budov: PIN zámok, klávesnica, sklad v regáloch, správa budovy a návštevníci. */
public final class BuildingContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsEconomy.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsEconomy.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsEconomy.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RealmsEconomy.MODID);
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(RealmsEconomy.MODID);

    public static final DeferredBlock<PinLockBlock> PIN_LOCK = BLOCKS.registerBlock("pin_lock", PinLockBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(3F, 1200F).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> PIN_LOCK_ITEM = ITEMS.registerSimpleBlockItem(PIN_LOCK);

    /** Trezorové dvere 3 × 3 (docs/economy/54). */
    public static final DeferredBlock<VaultDoorBlock> VAULT_DOOR = BLOCKS.registerBlock("vault_door", VaultDoorBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(8F, 1200F).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> VAULT_DOOR_ITEM = ITEMS.registerSimpleBlockItem(VAULT_DOOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VaultEntity>> VAULT_BE = BLOCK_ENTITIES.register("vault_door", () -> new BlockEntityType<>(VaultEntity::new, java.util.Set.of(VAULT_DOOR.get())));

    /** Posuvné dvere 3 × 3 z troch krídel (docs/economy/55); sú aj vchodom Centrálnej banky. */
    public static final DeferredBlock<SlidingDoorBlock> SLIDING_DOOR = BLOCKS.registerBlock("sliding_door", SlidingDoorBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(3F).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> SLIDING_DOOR_ITEM = ITEMS.registerSimpleBlockItem(SLIDING_DOOR);
    /** Tie isté dvere vysoké dva bloky: vchody budov podnikov. */
    public static final DeferredBlock<SlidingDoorBlock> SLIDING_DOOR_LOW = BLOCKS.registerBlock("sliding_door_low", p -> new SlidingDoorBlock(p, 2),
            p -> p.mapColor(MapColor.WOOD).strength(3F).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> SLIDING_DOOR_LOW_ITEM = ITEMS.registerSimpleBlockItem(SLIDING_DOOR_LOW);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SlidingDoorEntity>> SLIDING_BE = BLOCK_ENTITIES.register("sliding_door", () -> new BlockEntityType<>(SlidingDoorEntity::new, java.util.Set.of(SLIDING_DOOR.get(), SLIDING_DOOR_LOW.get())));

    public static final DeferredHolder<MenuType<?>, MenuType<PinMenu>> PIN_MENU = MENUS.register("pin", () -> new MenuType<>((id, inv) -> new PinMenu(id), FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<MenuType<?>, MenuType<StorageMenu>> STORAGE_MENU = MENUS.register("storage", () -> new MenuType<>(StorageMenu::new, FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<MenuType<?>, MenuType<BuildingMenu>> BUILDING_MENU = MENUS.register("building", () -> new MenuType<>((id, inv) -> new BuildingMenu(id), FeatureFlags.VANILLA_SET));

    public static final DeferredHolder<EntityType<?>, EntityType<VenueVisitor>> VISITOR = ENTITIES.registerEntityType("venue_visitor", VenueVisitor::new,
            MobCategory.MISC, b -> b.sized(.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(6).updateInterval(2).noSummon());

    public static final DeferredHolder<EntityType<?>, EntityType<StaffPerson>> STAFF = ENTITIES.registerEntityType("staff", StaffPerson::new,
            MobCategory.MISC, b -> b.sized(.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(8).updateInterval(3).noSummon());

    private BuildingContent() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener(EntityAttributeCreationEvent.class, e -> {
            e.put(VISITOR.get(), Villager.createAttributes().build());
            e.put(STAFF.get(), Villager.createAttributes().build());
        });
        modBus.addListener(RegisterPayloadHandlersEvent.class, e -> {
            var registrar = e.registrar("1");
            registrar.playToClient(BuildingSnapshot.TYPE, BuildingSnapshot.STREAM_CODEC, (payload, context) -> {
                if (context.player().containerMenu instanceof BuildingMenu menu && menu.containerId == payload.containerId()) {
                    menu.setView(payload.view());
                    sk.realms.economy.client.BuildingScreen.updated();
                }
            });
            registrar.playToServer(BuildingRequest.TYPE, BuildingRequest.STREAM_CODEC, (payload, context) -> {
                if (context.player() instanceof ServerPlayer sp && sp.containerMenu instanceof BuildingMenu menu && menu.containerId == payload.containerId()) menu.handle(sp, payload);
            });
        });
    }
}
