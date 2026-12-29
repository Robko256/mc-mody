package sk.realms.world.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.world.RealmsWorld;

/** Podzemná stavba, ktorá si vyberá miesto: okolo vchodu nesmie terén prudko klesať, inak by zo svahu trčali holé steny podzemných siení. */
public final class Site extends Structure {
    public static final MapCodec<Site> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(JigsawStructure.CODEC.forGetter(s -> s.inner), Codec.intRange(8, 64).fieldOf("site_radius").forGetter(s -> s.radius),
            Codec.intRange(1, 64).fieldOf("site_drop").forGetter(s -> s.drop)).apply(i, Site::new));
    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, RealmsWorld.MODID);
    private static final DeferredHolder<StructureType<?>, StructureType<Site>> TYPE = TYPES.register("miesto", () -> () -> CODEC);
    private final JigsawStructure inner;
    private final int radius;
    private final int drop;

    private Site(JigsawStructure inner, int radius, int drop) {
        super(inner.getModifiedStructureSettings());
        this.inner = inner;
        this.radius = radius;
        this.drop = drop;
    }

    public static void register(IEventBus modBus) { TYPES.register(modBus); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return inner.findGenerationPoint(context).filter(stub -> {
            int x = stub.position().getX(), z = stub.position().getZ(), middle = height(context, x, z);
            for (int i = 0; i < 8; i++) {
                double r = i * Math.PI / 4;
                if (height(context, x + (int) Math.round(Math.cos(r) * radius), z + (int) Math.round(Math.sin(r) * radius)) < middle - drop) return false;
            }
            return true;
        });
    }

    private static int height(GenerationContext c, int x, int z) { return c.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, c.heightAccessor(), c.randomState()); }

    @Override
    public StructureType<?> type() { return TYPE.get(); }
}
