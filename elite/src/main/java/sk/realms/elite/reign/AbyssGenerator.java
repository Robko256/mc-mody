package sk.realms.elite.reign;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * Dva malé svety amokov. Mesiac Red Moona je červená pláň, ktorá sa po 192 blokoch opakuje, takže z nej niet kam dôjsť. Brucho Devourera
 * je uzavretá modrá jaskyňa s kyselinou, plťami a napoly potopenými domami.
 */
public final class AbyssGenerator extends ChunkGenerator {
    public static final MapCodec<AbyssGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource), Codec.BOOL.fieldOf("moon").forGetter(g -> g.moon)).apply(i, AbyssGenerator::new));
    /** Po koľkých blokoch sa mesiac opakuje; polomery brucha a hladina kyseliny. */
    public static final int TILE = 192, WIDE = 46, HIGH = 30, MIDDLE = 66, ACID = 56;
    /** Domy v bruchu: x, z a výška hrebeňa strechy. */
    public static final int[][] HOUSES = {{-26, -8, 68}, {22, -16, 66}, {8, 27, 67}};
    private static final double TURN = Math.PI * 2 / TILE;
    private static final int[][] CRATERS = {{20, 34, 11}, {-46, 12, 15}, {60, -40, 18}, {-24, -58, 13}, {-80, -30, 9}, {84, 50, 12}, {6, -22, 6}, {-60, 70, 16}, {34, 80, 9}};
    private final boolean moon;

    public AbyssGenerator(BiomeSource biomes, boolean moon) {
        super(biomes);
        this.moon = moon;
    }

    @Override protected MapCodec<? extends ChunkGenerator> codec() { return CODEC; }

    private static int wrap(int v) { return Math.floorMod(v + TILE / 2, TILE) - TILE / 2; }

    private static double hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177 + 91;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFFFF) / (double) 0x1000000;
    }

    /** Najvyšší pevný blok mesiaca. */
    public static int ground(int x, int z) {
        x = wrap(x);
        z = wrap(z);
        double h = 64 + Math.sin(x * TURN * 2) * 1.6 + Math.cos(z * TURN * 3) * 1.4 + Math.sin((x + z) * TURN * 5) * 0.9;
        for (int[] c : CRATERS) {
            double d = Math.hypot(wrap(x - c[0]), wrap(z - c[1])) / c[2];
            if (d < 1) h -= (1 - d * d) * c[2] * 0.36;
            else if (d < 1.3) h += (1.3 - d) * 6;
        }
        return Mth.floor(h);
    }

    private static BlockState moon(int x, int y, int z) {
        int top = ground(x, z);
        // Hviezdy sú ďaleké svetlá nad hlavou, vesmír hry sa tu nekreslí.
        if (y > top) return (y > 132 && y < 156 && hash(wrap(x), y, wrap(z)) > 0.9992 ? Blocks.SEA_LANTERN : Blocks.AIR).defaultBlockState();
        if (y < 40) return Blocks.BEDROCK.defaultBlockState();
        x = wrap(x);
        z = wrap(z);
        double n = hash(x >> 1, y >> 1, z >> 1);
        if (y < top - 3) return Blocks.NETHERRACK.defaultBlockState();
        return (n > 0.86 ? Blocks.ORANGE_TERRACOTTA : n > 0.3 ? Blocks.RED_CONCRETE_POWDER : Blocks.RED_TERRACOTTA).defaultBlockState();
    }

    private static final BlockState AIR = Blocks.AIR.defaultBlockState(), PLANK = Blocks.DARK_OAK_PLANKS.defaultBlockState();

    private static BlockState belly(int x, int y, int z) {
        double wall = Math.sqrt((x * x + z * z) / (double) (WIDE * WIDE) + (y - MIDDLE) * (double) (y - MIDDLE) / (HIGH * HIGH)) + (hash(x >> 2, y >> 2, z >> 2) - 0.5) * 0.08;
        if (wall > 1.16) return Blocks.BEDROCK.defaultBlockState();
        if (wall > 1 || y < 48) {
            // Oči v stene: zlatý kruh, lazuritová dúhovka.
            double turn = Math.atan2(z, x) * 7 / Math.PI;
            double a = (turn - Math.floor(turn) - 0.5) * 7, b = (y - 74 - Math.floorMod((int) Math.floor(turn) * 5, 9)) / 1.4, eye = Math.hypot(a * 1.6, b);
            if (wall < 1.1 && y > ACID + 5) {
                if (eye < 1) return Blocks.BLACK_CONCRETE.defaultBlockState();
                if (eye < 2.4) return Blocks.LAPIS_BLOCK.defaultBlockState();
                if (eye < 3.4) return Blocks.GOLD_BLOCK.defaultBlockState();
            }
            double n = hash(x >> 1, y >> 1, z >> 1);
            return (n > 0.93 && y > ACID ? Blocks.SEA_LANTERN : n > 0.5 ? Blocks.BLUE_CONCRETE : Blocks.BLUE_TERRACOTTA).defaultBlockState();
        }
        // Hlavná plť s plachtou a cesta z menších ku každému domu.
        if (y == ACID + 1 && Math.abs(x) <= 5 && Math.abs(z) <= 4) return hash(x, 0, z >> 1) > 0.12 ? (z % 3 == 0 ? Blocks.SPRUCE_PLANKS : Blocks.DARK_OAK_PLANKS).defaultBlockState() : Blocks.SPRUCE_SLAB.defaultBlockState();
        if (x == -5 && z == 0 && y > ACID + 1 && y < ACID + 9) return Blocks.DARK_OAK_FENCE.defaultBlockState();
        if (x >= -4 && x <= -1 && z == 0 && y > ACID + 4 && y < ACID + 8) return Blocks.WHITE_WOOL.defaultBlockState();
        if (x == 5 && z == 4 && y == ACID + 2) return Blocks.LANTERN.defaultBlockState();
        for (int[] h : HOUSES) {
            BlockState s = house(x - h[0], y - h[2], z - h[1]);
            if (s != null) return s;
            for (int i = 1; i < 6 && y == ACID + 1; i++) {
                double t = 0.16 + i * 0.13;
                int px = (int) Math.round(h[0] * t + (i % 2 == 0 ? 1.4 : -1.4)), pz = (int) Math.round(h[1] * t + (i % 2 == 0 ? -1.4 : 1.4));
                if (x >= px && x <= px + 1 && z >= pz && z <= pz + 1) return Blocks.SPRUCE_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, i % 3 == 0 ? SlabType.TOP : SlabType.BOTTOM);
            }
        }
        return y <= ACID ? Acid.BLOCK.get().defaultBlockState() : AIR;
    }

    /** Dom, z ktorého trčí strecha a kus steny; {@code y} = 0 je hrebeň. */
    private static @org.jspecify.annotations.Nullable BlockState house(int x, int y, int z) {
        int ax = Math.abs(x), az = Math.abs(z);
        if (az > 6 || ax > 6 || y > 0 || y < -13) return null;
        if (y >= -6) {
            if (ax == -y) return y == 0 ? Blocks.DARK_OAK_SLAB.defaultBlockState() : Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, x > 0 ? net.minecraft.core.Direction.WEST : net.minecraft.core.Direction.EAST);
            if (ax < -y && az == 5) return Blocks.WHITE_TERRACOTTA.defaultBlockState();
            return null;
        }
        if (ax > 5 || az > 5) return null;
        if (ax == 5 && az == 5) return Blocks.DARK_OAK_LOG.defaultBlockState();
        if (ax == 5 || az == 5) return y >= -9 && y <= -8 && (ax == 5 ? az : ax) % 3 == 1 ? Blocks.YELLOW_STAINED_GLASS.defaultBlockState() : Blocks.WHITE_TERRACOTTA.defaultBlockState();
        return y == -7 ? PLANK : y < -10 ? null : AIR;
    }

    private BlockState at(int x, int y, int z) { return moon ? moon(x, y, z) : belly(x, y, z); }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean far = !moon && (Math.abs(x0 + 8) > WIDE + 24 || Math.abs(z0 + 8) > WIDE + 24);
        if (!far) for (int x = x0; x < x0 + 16; x++) for (int z = z0; z < z0 + 16; z++) for (int y = 36; y < (moon ? 156 : 110); y++) {
            BlockState s = at(x, y, z);
            if (s.isAir()) continue;
            chunk.setBlockState(pos.set(x, y, z), s, 0);
        }
        Heightmap.primeHeightmaps(chunk, java.util.EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
        return CompletableFuture.completedFuture(chunk);
    }

    @Override public void applyCarvers(WorldGenRegion region, long seed, RandomState random, BiomeManager biomes, StructureManager structures, ChunkAccess chunk) { }
    @Override public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState random, ChunkAccess chunk) { }
    @Override public void spawnOriginalMobs(WorldGenRegion region) { }
    @Override public int getGenDepth() { return 256; }
    @Override public int getSeaLevel() { return 0; }
    @Override public int getMinY() { return 0; }
    @Override public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) { return moon ? ground(x, z) + 1 : ACID + 1; }
    @Override public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) { return new NoiseColumn(0, new BlockState[] {AIR}); }
    @Override public void addDebugScreenInfo(List<String> result, RandomState random, BlockPos feet) { }
}
