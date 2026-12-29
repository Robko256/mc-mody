package sk.realms.world.content;

import com.mojang.serialization.MapCodec;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.world.RealmsWorld;

/** Všetky bloky národov. Zoznam, vzhľad aj preklady robí tools/art/world/bloky.py; tu sa len zaregistrujú podľa druhu. */
public final class Blocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsWorld.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsWorld.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RealmsWorld.MODID);
    private static final Map<String, DeferredBlock<Block>> ALL = new LinkedHashMap<>();

    static {
        for (String line : RealmsWorld.list("bloky.txt")) {
            String[] a = line.split(" ");
            Map<String, String> more = new LinkedHashMap<>();
            for (int i = 3; i < a.length; i++) more.put(a[i].split("=")[0], a[i].split("=")[1]);
            String kind = a[0], stuff = a[2];
            int light = Integer.parseInt(more.getOrDefault("light", "0"));
            DeferredBlock<Block> b = BLOCKS.registerBlock(a[1], p -> make(kind, p, more.get("of")), p -> {
                p = switch (stuff) {
                    case "stone" -> p.strength(1.8F, 6).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(MapColor.STONE);
                    case "wood" -> p.strength(2, 3).sound(SoundType.WOOD).mapColor(MapColor.WOOD).ignitedByLava();
                    case "dirt" -> p.strength(0.6F).sound(SoundType.GRASS).mapColor(MapColor.DIRT);
                    case "glass" -> p.strength(0.4F).sound(SoundType.GLASS).noOcclusion().isValidSpawn((s, l, q, t) -> false).isSuffocating((s, l, q) -> false).isViewBlocking((s, l, q) -> false);
                    case "leaves" -> p.strength(0.2F).sound(SoundType.AZALEA_LEAVES).noOcclusion().randomTicks().mapColor(MapColor.PLANT).pushReaction(PushReaction.DESTROY).isSuffocating((s, l, q) -> false).isViewBlocking((s, l, q) -> false);
                    default -> p.noCollision().instabreak().replaceable().sound(SoundType.GRASS).mapColor(MapColor.PLANT).pushReaction(PushReaction.DESTROY);
                };
                return light > 0 ? p.lightLevel(s -> light) : p;
            });
            ALL.put(a[1], b);
            ITEMS.registerSimpleBlockItem(b);
        }
    }

    private Blocks() {
    }

    private static Block make(String kind, Properties p, String of) {
        return switch (kind) {
            case "pillar" -> new RotatedPillarBlock(p);
            case "stairs" -> new StairBlock(get(of).defaultBlockState(), p);
            case "slab" -> new SlabBlock(p);
            case "wall" -> new WallBlock(p);
            case "glass" -> new TransparentBlock(p);
            case "leaves" -> new Leaves(p);
            case "plant" -> new Plant(p);
            case "chest" -> new Chest(p.noOcclusion());
            default -> new Block(p);
        };
    }

    public static Block get(String name) { return ALL.get(name).get(); }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TABS.register("world", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup." + RealmsWorld.MODID)).icon(() -> get("dwarf_lamp").asItem().getDefaultInstance())
                .displayItems((params, out) -> ALL.values().forEach(b -> out.accept(b.get()))).build());
        TABS.register(modBus);
        modBus.addListener(BlockEntityTypeAddBlocksEvent.class, e -> ALL.values().forEach(b -> { if (b.get() instanceof Chest) e.modify(BlockEntityType.BARREL, b.get()); }));
    }

    /** Lístie bez padajúcich častíc. */
    static final class Leaves extends LeavesBlock {
        static final MapCodec<Leaves> CODEC = simpleCodec(Leaves::new);

        Leaves(Properties p) { super(0, p); }

        @Override
        public MapCodec<Leaves> codec() { return CODEC; }

        @Override
        protected void spawnFallingLeavesParticle(Level level, BlockPos pos, RandomSource random) { }
    }

    /** Truhla národa: úložisko ako sud hry, len s vlastným tvarom; predok sa otáča k tomu, kto ju položil. */
    static final class Chest extends BarrelBlock {
        private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);

        Chest(Properties p) { super(p); }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()); }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }
    }

    static final class Plant extends VegetationBlock {
        static final MapCodec<Plant> CODEC = simpleCodec(Plant::new);

        Plant(Properties p) { super(p); }

        @Override
        protected MapCodec<Plant> codec() { return CODEC; }
    }
}
