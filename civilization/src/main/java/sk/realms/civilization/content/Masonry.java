package sk.realms.civilization.content;

import com.mojang.serialization.MapCodec;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Celé stavebné bloky podľa zoznamov {@code data/realms_civilization/bloky/*.txt}: riadok je „druh meno látka [light=N] [of=základ] [box=obrys] [open=1]“.
 * Zoznam, textúry, modely aj preklady robia nástroje v tools/art/civ (bloky_oxford.py); tu sa len zaregistrujú.
 */
public final class Masonry {
    private static final List<String> LISTS = List.of("oxford");
    private static final Map<String, DeferredBlock<Block>> ALL = new LinkedHashMap<>();

    private Masonry() { }

    static List<DeferredItem<BlockItem>> register(DeferredRegister.Blocks blocks, DeferredRegister.Items items) {
        for (String list : LISTS) for (String line : read(list)) {
            String[] a = line.split(" ");
            Map<String, String> more = new LinkedHashMap<>();
            for (int i = 3; i < a.length; i++) more.put(a[i].split("=")[0], a[i].split("=")[1]);
            int light = Integer.parseInt(more.getOrDefault("light", "0"));
            ALL.put(a[1], blocks.registerBlock(a[1], p -> make(a[0], p, more), p -> more.containsKey("open") ? stuff(a[2], a[0], p).lightLevel(s -> light).noCollision() : stuff(a[2], a[0], p).lightLevel(s -> light)));
        }
        return ALL.values().stream().map(b -> items.registerSimpleBlockItem(b)).toList();
    }

    public static Block get(String name) { return ALL.get(name).get(); }

    private static List<String> read(String list) {
        try (InputStream in = Masonry.class.getResourceAsStream("/data/realms_civilization/bloky/" + list + ".txt")) {
            if (in == null) throw new IllegalStateException("Chýba zoznam blokov " + list);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.isBlank()).toList();
        } catch (IOException e) {
            throw new IllegalStateException("Zoznam blokov " + list, e);
        }
    }

    private static Properties stuff(String stuff, String kind, Properties p) {
        p = switch (stuff) {
            case "stone" -> p.strength(1.8F, 6).requiresCorrectToolForDrops().sound(SoundType.STONE).mapColor(MapColor.STONE);
            case "wood" -> p.strength(2, 3).sound(SoundType.WOOD).mapColor(MapColor.WOOD).ignitedByLava();
            case "dirt" -> p.strength(0.6F).sound(SoundType.GRASS).mapColor(MapColor.DIRT);
            case "glass" -> p.strength(0.6F).sound(SoundType.GLASS).noOcclusion().isValidSpawn((s, l, at, t) -> false).isRedstoneConductor((s, l, at) -> false).isSuffocating((s, l, at) -> false).isViewBlocking((s, l, at) -> false);
            case "leaves" -> p.strength(0.2F).sound(SoundType.AZALEA_LEAVES).noOcclusion().randomTicks().mapColor(MapColor.COLOR_ORANGE).pushReaction(PushReaction.DESTROY).isSuffocating((s, l, at) -> false).isViewBlocking((s, l, at) -> false);
            default -> throw new IllegalStateException("Neznáma látka " + stuff);
        };
        if (List.of("seat", "bench", "piece", "board").contains(kind)) return p.noOcclusion();
        return kind.equals("door") ? p.noOcclusion().pushReaction(PushReaction.DESTROY) : p;
    }

    private static Block make(String kind, Properties p, Map<String, String> more) {
        return switch (kind) {
            case "cube" -> new Block(p);
            case "pillar" -> new RotatedPillarBlock(p);
            case "stairs" -> new StairBlock(get(more.get("of")).defaultBlockState(), p);
            case "slab" -> new SlabBlock(p);
            case "wall" -> new WallBlock(p);
            case "glass" -> new TransparentBlock(p);
            case "facing" -> new Faced(p);
            case "seat" -> new Furniture.Seat(p, true);
            case "bench" -> new Furniture.Seat(p, false);
            case "board" -> new Blackboard(p);
            case "piece" -> new Piece(p, java.util.Arrays.stream(more.get("box").split(",")).mapToDouble(Double::parseDouble).toArray());
            case "door" -> new DoorBlock(BlockSetType.OAK, p);
            case "leaves" -> new Leaves(p);
            default -> throw new IllegalStateException("Neznámy druh bloku " + kind);
        };
    }

    /** Kocka s predkom: diel okna, ružice alebo erbu. Predok sa otočí k tomu, kto stavia. */
    static final class Faced extends HorizontalDirectionalBlock {
        static final MapCodec<Faced> CODEC = simpleCodec(Faced::new);

        Faced(Properties p) { super(p); }

        @Override
        protected MapCodec<Faced> codec() { return CODEC; }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()); }
    }

    /** Kus nábytku s vlastným modelom; obrys je jeden kváder zo zoznamu ({@code box=x0,y0,z0,x1,y1,z1}, predok na severe). */
    static final class Piece extends Furniture {
        private final double[] box;

        Piece(Properties p, double[] box) {
            super(p);
            this.box = box;
        }

        @Override
        protected MapCodec<Piece> codec() { return simpleCodec(p -> new Piece(p, box)); }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) { return turned(s.getValue(FACING), box[0], box[1], box[2], box[3], box[4], box[5]); }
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
}
