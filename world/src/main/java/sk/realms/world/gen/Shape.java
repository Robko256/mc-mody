package sk.realms.world.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.world.RealmsWorld;

/**
 * Strom, rebro, kryštál či ostrov z plánu: vyberie jednu podobu, otočí ju a zapustí do zeme. Plány robí tools/art/world/priroda.py.
 * Podoba smie mať najviac 32 × 32 blokov, inak by presiahla susedný chunk.
 */
public final class Shape extends Feature<Shape.Config> {
    /** sink = o koľko je plán pod povrchom, slope = najväčší rozdiel výšky pod ním, lift = výška nad zemou (ostrovy). */
    public record Config(List<Identifier> plans, int sink, int slope, int lift, boolean water) implements FeatureConfiguration {
        static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                Identifier.CODEC.listOf().fieldOf("plans").forGetter(Config::plans),
                Codec.INT.optionalFieldOf("sink", 1).forGetter(Config::sink),
                Codec.INT.optionalFieldOf("slope", 4).forGetter(Config::slope),
                Codec.INT.optionalFieldOf("lift", 0).forGetter(Config::lift),
                Codec.BOOL.optionalFieldOf("water", false).forGetter(Config::water)).apply(i, Config::new));
    }

    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, RealmsWorld.MODID);
    public static final DeferredHolder<Feature<?>, Shape> SHAPE = FEATURES.register("shape", Shape::new);

    private Shape() { super(Config.CODEC); }

    public static void register(IEventBus modBus) { FEATURES.register(modBus); }

    @Override
    public boolean place(FeaturePlaceContext<Config> c) {
        Config cfg = c.config();
        var level = c.level();
        var random = c.random();
        var plan = level.getLevel().getServer().getStructureManager().getOrCreate(cfg.plans().get(random.nextInt(cfg.plans().size())));
        Rotation turn = Rotation.getRandom(random);
        var size = plan.getSize(turn);
        if (size.getX() == 0) return false;
        BlockPos at = c.origin();
        int foot = cfg.lift() > 0 ? 0 : Math.min(3, Math.min(size.getX(), size.getZ()) / 4), low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (int x = -foot; x <= foot; x += Math.max(1, foot)) for (int z = -foot; z <= foot; z += Math.max(1, foot)) {
            int y = level.getHeight(cfg.water() ? Heightmap.Types.OCEAN_FLOOR_WG : Heightmap.Types.WORLD_SURFACE_WG, at.getX() + x, at.getZ() + z);
            // Mestá a dungeony stoja skôr ako stromy: kde je niečo postavené, nič nerastie.
            if (!cfg.water() && level.getHeight(Heightmap.Types.WORLD_SURFACE, at.getX() + x, at.getZ() + z) > y + 2) return false;
            low = Math.min(low, y);
            high = Math.max(high, y);
        }
        if (high - low > cfg.slope() || !cfg.water() && low <= level.getSeaLevel() && cfg.lift() == 0) return false;
        BlockPos corner = new BlockPos(at.getX() - size.getX() / 2, low - cfg.sink() + cfg.lift(), at.getZ() - size.getZ() / 2);
        if (cfg.lift() == 0 && !level.getBlockState(new BlockPos(at.getX(), low - 1, at.getZ())).isSolidRender()) return false;
        BlockPos zero = plan.getZeroPositionWithTransform(corner, Mirror.NONE, turn);
        int cx = at.getX() >> 4 << 4, cz = at.getZ() >> 4 << 4;
        var settings = new StructurePlaceSettings().setRotation(turn).setRandom(random).setKnownShape(true)
                .setBoundingBox(new BoundingBox(cx - 16, level.getMinY(), cz - 16, cx + 31, level.getMaxY(), cz + 31));
        return plan.placeInWorld(level, zero, zero, settings, random, 2 | 16);
    }
}
