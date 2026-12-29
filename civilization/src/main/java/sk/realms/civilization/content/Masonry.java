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
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Celé stavebné bloky podľa zoznamov {@code data/realms_civilization/bloky/*.txt}: riadok je „druh meno látka [light=N] [of=základ]“.
 * Zoznam, textúry, modely aj preklady robia nástroje v tools/art/civ (bloky_oxford.py, bloky_korun.py); tu sa len zaregistrujú.
 */
public final class Masonry {
    private static final List<String> LISTS = List.of("oxford", "korun");
    private static final Map<String, DeferredBlock<Block>> ALL = new LinkedHashMap<>();

    private Masonry() { }

    static List<DeferredItem<BlockItem>> register(DeferredRegister.Blocks blocks, DeferredRegister.Items items) {
        for (String list : LISTS) for (String line : read(list)) {
            String[] a = line.split(" ");
            Map<String, String> more = new LinkedHashMap<>();
            for (int i = 3; i < a.length; i++) more.put(a[i].split("=")[0], a[i].split("=")[1]);
            int light = Integer.parseInt(more.getOrDefault("light", "0"));
            ALL.put(a[1], blocks.registerBlock(a[1], p -> make(a[0], p, more.get("of")), p -> stuff(a[2], a[0], p).lightLevel(s -> light)));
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
        if (kind.equals("hang")) return p.noOcclusion().noCollision().strength(0.4F).forceSolidOff();
        return kind.equals("door") ? p.noOcclusion().pushReaction(PushReaction.DESTROY) : p;
    }

    private static Block make(String kind, Properties p, String of) {
        return switch (kind) {
            case "cube" -> new Block(p);
            case "pillar" -> new RotatedPillarBlock(p);
            case "stairs" -> new StairBlock(get(of).defaultBlockState(), p);
            case "slab" -> new SlabBlock(p);
            case "wall" -> new WallBlock(p);
            case "glass" -> new TransparentBlock(p);
            case "facing" -> new Faced(p);
            case "door" -> new DoorBlock(BlockSetType.OAK, p);
            case "leaves" -> new Leaves(p);
            case "window" -> new Facade.Joined(p, Facade.Form.PANE, true);
            case "smoke" -> new Chimney(p.noOcclusion());
            case "hang" -> new Facade(p, Facade.Form.HANG);
            case "clock" -> new Facade.Clock(p, false, Facade.Form.WALL);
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

    /** Hlavica komína: zľahka sa z nej dymí. */
    static final class Chimney extends Block {
        Chimney(Properties p) { super(p); }

        @Override
        public void animateTick(BlockState s, Level level, BlockPos at, RandomSource random) {
            if (random.nextInt(4) == 0) level.addAlwaysVisibleParticle(net.minecraft.core.particles.ParticleTypes.CAMPFIRE_COSY_SMOKE, true, at.getX() + 0.5 + (random.nextDouble() - 0.5) / 4, at.getY() + 1.05, at.getZ() + 0.5 + (random.nextDouble() - 0.5) / 4, 0, 0.04, 0);
        }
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
