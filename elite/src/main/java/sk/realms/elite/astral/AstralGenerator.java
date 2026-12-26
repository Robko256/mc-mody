package sk.realms.elite.astral;

import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import sk.realms.elite.RealmsElite;

/**
 * Svet Astrálu: prázdno a v ňom ostrov zakladateľa zo súboru {@code astral/island.bin} (kreslí ho tools/art/elite/astral/world.py).
 * Kus sveta sa rozbalí, až keď ho hra naozaj potrebuje; po prvom uložení patrí svetu a zakladateľ ho môže prestavať.
 */
public final class AstralGenerator extends ChunkGenerator {
    public static final MapCodec<AstralGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(BiomeSource.CODEC.fieldOf("biome_source").forGetter(g -> g.biomeSource)).apply(i, AstralGenerator::new));

    /** Celý ostrov v pamäti ako zbalené kusy (asi 300 kB). */
    public record Island(BlockState[] palette, int minY, int height, Map<Long, byte[]> chunks) {
        private static final Map<String, Island> LOADED = new java.util.concurrent.ConcurrentHashMap<>();

        /** island = sídlo zakladateľa, meeting = miesto spojenia, island_1 a island_2 = sídlo pred prerobeniami, manor = prvý dom vo svete ľudí, dom = dom na kopci. */
        public static Island get(String name) { return LOADED.computeIfAbsent(name, Island::read); }

        private static Island read(String name) {
            try (InputStream raw = AstralGenerator.class.getResourceAsStream("/data/realms_elite/astral/" + name + ".bin"); DataInputStream in = new DataInputStream(raw)) {
                int text = in.readInt(), minY = in.readInt(), height = in.readInt(), count = in.readInt();
                var names = JsonParser.parseString(new String(in.readNBytes(text), StandardCharsets.UTF_8)).getAsJsonArray();
                BlockState[] palette = new BlockState[names.size()];
                for (int i = 0; i < palette.length; i++) palette[i] = parse(names.get(i).getAsString());
                long[] keys = new long[count];
                int[] sizes = new int[count];
                for (int i = 0; i < count; i++) {
                    keys[i] = ChunkPos.pack(in.readInt(), in.readInt());
                    sizes[i] = in.readInt();
                }
                Map<Long, byte[]> chunks = new HashMap<>();
                for (int i = 0; i < count; i++) chunks.put(keys[i], in.readNBytes(sizes[i]));
                return new Island(palette, minY, height, chunks);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        private static BlockState parse(String name) {
            try {
                return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, name, false).blockState();
            } catch (CommandSyntaxException e) {
                throw new IllegalStateException("Astrál: neznáma kocka " + name, e);
            }
        }

        /** Kocky chunku v poradí y, z, x po dvoch bajtoch; null = prázdno. */
        public byte[] chunk(int x, int z) {
            byte[] packed = chunks.get(ChunkPos.pack(x, z));
            if (packed == null) return null;
            byte[] out = new byte[height * 256 * 2];
            Inflater inflater = new Inflater();
            try {
                inflater.setInput(packed);
                for (int at = 0; at < out.length && !inflater.finished(); ) at += inflater.inflate(out, at, out.length - at);
            } catch (DataFormatException e) {
                throw new IllegalStateException(e);
            } finally {
                inflater.end();
            }
            return out;
        }
    }

    public AstralGenerator(BiomeSource biomes) { super(biomes); }

    private static net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome> biome(String name) { return net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME, net.minecraft.resources.Identifier.fromNamespaceAndPath(sk.realms.elite.RealmsElite.MODID, name)); }

    /** Vo viráriu je iné svetlo než na dvore: v dennej polovici deň, v nočnej noc. {@code true} = kus sveta ho obsahuje. */
    static boolean vivarium(ChunkAccess chunk, net.minecraft.core.RegistryAccess registries) {
        ChunkPos at = chunk.getPos();
        if (at.x() < 4 || at.x() > 5 || at.z() < -1 || at.z() > 2) return false;
        var all = registries.lookupOrThrow(net.minecraft.core.registries.Registries.BIOME);
        var day = all.getOrThrow(biome("vivarium_day"));
        var night = all.getOrThrow(biome("vivarium_night"));
        var was = new java.util.HashMap<Long, net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>>();
        for (int x = 0; x < 4; x++) for (int z = 0; z < 4; z++) for (int y = chunk.getMinY() >> 2; y <= chunk.getMaxY() >> 2; y++) was.put(BlockPos.asLong((at.getMinBlockX() >> 2) + x, y, (at.getMinBlockZ() >> 2) + z), chunk.getNoiseBiome((at.getMinBlockX() >> 2) + x, y, (at.getMinBlockZ() >> 2) + z));
        chunk.fillBiomesFromNoise((x, y, z, sampler) -> x >= 16 && x <= 22 && z >= -2 && z <= 8 && y >= 24 && y <= 31 ? z < 3 ? day : night : was.get(BlockPos.asLong(x, y, z)), net.minecraft.world.level.biome.Climate.empty());
        return true;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() { return CODEC; }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random, StructureManager structures, ChunkAccess chunk) {
        ChunkPos at = chunk.getPos();
        Island island = Island.get(at.x() >= Meeting.CHUNK / 2 ? "meeting" : "island");
        chunk.setData(AstralContent.ISLAND_VERSION, IslandUpgrade.VERSION);
        byte[] data = island.chunk(at.x() >= Meeting.CHUNK / 2 ? at.x() - Meeting.CHUNK : at.x(), at.z());
        if (data == null) return CompletableFuture.completedFuture(chunk);
        if (island == Island.get("island")) vivarium(chunk, structures.registryAccess());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < data.length; i += 2) {
            int id = (data[i] & 255) << 8 | data[i + 1] & 255;
            if (id == 0) continue;
            int n = i >> 1;
            BlockState state = island.palette[id];
            pos.set(at.getMinBlockX() + (n & 15), island.minY + (n >> 8), at.getMinBlockZ() + (n >> 4 & 15));
            chunk.setBlockState(pos, state, 0);
            // Ploty, múriky, mreže a rohy schodov sa napoja na susedov, až keď je okolie hotové.
            if (state.getBlock() instanceof WallBlock || state.getBlock() instanceof CrossCollisionBlock || state.getBlock() instanceof StairBlock) chunk.markPosForPostprocessing(pos);
            if (state.hasBlockEntity()) {
                CompoundTag tag = new CompoundTag();
                tag.putInt("x", pos.getX());
                tag.putInt("y", pos.getY());
                tag.putInt("z", pos.getZ());
                tag.putString("id", "DUMMY");
                chunk.setBlockEntityNbt(tag);
            }
        }
        Heightmap.primeHeightmaps(chunk, java.util.EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState random, BiomeManager biomes, StructureManager structures, ChunkAccess chunk) { }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structures, RandomState random, ChunkAccess chunk) { }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) { }

    @Override
    public int getGenDepth() { return 256; }

    @Override
    public int getSeaLevel() { return 0; }

    @Override
    public int getMinY() { return 0; }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) { return 0; }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) { return new NoiseColumn(0, new BlockState[] {Blocks.AIR.defaultBlockState()}); }

    @Override
    public void addDebugScreenInfo(List<String> result, RandomState random, BlockPos feet) { result.add("REALMS Astrál, " + RealmsElite.MODID); }
}
