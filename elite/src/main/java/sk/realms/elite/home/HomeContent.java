package sk.realms.elite.home;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.elite.RealmsElite;

/** Všetko, z čoho je dom Argosa: nábytok, závesy, kozub, obrazy, police s predmetmi a pohyblivé časti. */
public final class HomeContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsElite.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsElite.MODID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RealmsElite.MODID);
    private static final DeferredRegister.Entities BODIES = DeferredRegister.createEntities(RealmsElite.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsElite.MODID);

    public static final Map<Piece, DeferredBlock<Block>> PIECES = new EnumMap<>(Piece.class);

    static {
        for (Piece p : Piece.values()) PIECES.put(p, block(p.key(), x -> HomeBlock.create(p, x), x -> p.lit() ? wood(x).lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? p == Piece.PANEL ? 5 : 15 : 0) : wood(x)));
    }

    public static final DeferredBlock<Block> CURTAIN = block("curtain", CurtainBlock::new, p -> p.mapColor(MapColor.COLOR_BLACK).strength(0.4F).sound(SoundType.WOOL).noOcclusion().noCollision().pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<Block> FIRE = block("fire", HearthBlock::new, p -> wood(p).lightLevel(s -> 15));
    public static final DeferredBlock<Block> PICTURE = block("picture", PictureBlock::new, p -> wood(p).noCollision());
    public static final DeferredBlock<Block> RELICS = block("relics", RelicShelf::new, p -> wood(p).lightLevel(s -> 6));
    public static final DeferredBlock<Block> SEAL = block("seal", SealBlock::new, HomeContent::moving);
    public static final DeferredBlock<Block> GATE = motor(MotorBlock.Kind.GATE), WINDOW = motor(MotorBlock.Kind.WINDOW), LIFT_DOOR = motor(MotorBlock.Kind.LIFT_DOOR), LIFT = motor(MotorBlock.Kind.LIFT);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MotorEntity>> MOTOR = ENTITIES.register("home_motor", () -> new BlockEntityType<>(MotorEntity::new, Set.of(GATE.get(), WINDOW.get(), LIFT_DOOR.get(), LIFT.get())));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StoreEntity>> STORE = ENTITIES.register("home_store", () -> new BlockEntityType<>(StoreEntity::new, Set.of(PIECES.get(Piece.BOOKCASE).get(), PIECES.get(Piece.CABINET).get())));
    public static final DeferredHolder<EntityType<?>, EntityType<LiftCar>> CAR = BODIES.registerEntityType("home_lift_car", LiftCar::new, MobCategory.MISC, b -> b.sized(2.9F, 2.9F).clientTrackingRange(8).updateInterval(1).noSummon().fireImmune());
    public static final DeferredHolder<MenuType<?>, MenuType<LiftMenu>> LIFT_MENU = MENUS.register("home_lift", () -> new MenuType<>((id, inv) -> new LiftMenu(id, null), FeatureFlags.VANILLA_SET));

    /** Predmety, do ktorých idú amoky; poradie ako na policiach. */
    public static final Map<Relic, DeferredItem<RelicItem>> RELIC = new EnumMap<>(Relic.class);
    public static final List<DeferredItem<?>> SHOWN = new ArrayList<>();

    static {
        for (Relic r : Relic.values()) RELIC.put(r, ITEMS.registerItem("relic_" + r.key(), p -> new RelicItem(r, p), p -> p.stacksTo(1).rarity(Rarity.RARE)));
        for (Piece p : Piece.values()) SHOWN.add(ITEMS.registerSimpleBlockItem(PIECES.get(p)));
        for (DeferredBlock<Block> b : List.of(CURTAIN, FIRE, PICTURE)) SHOWN.add(ITEMS.registerSimpleBlockItem(b));
        SHOWN.addAll(RELIC.values());
    }

    private HomeContent() { }

    private static DeferredBlock<Block> block(String name, Function<Properties, ? extends Block> make, UnaryOperator<Properties> p) { return BLOCKS.registerBlock("home_" + name, make::apply, p); }

    private static DeferredBlock<Block> motor(MotorBlock.Kind k) { return block(k.name().toLowerCase(java.util.Locale.ROOT), p -> new MotorBlock(k, p), HomeContent::moving); }

    private static Properties wood(Properties p) { return p.mapColor(MapColor.COLOR_BLACK).strength(1.5F, 1200).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK); }

    private static Properties moving(Properties p) { return p.mapColor(MapColor.NONE).strength(-1, 3600000).noLootTable().noOcclusion().sound(SoundType.METAL).pushReaction(PushReaction.BLOCK); }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        BODIES.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent.class, e -> HomeNetwork.register(e.registrar("1")));
    }
}
