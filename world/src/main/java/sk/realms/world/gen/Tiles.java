package sk.realms.world.gen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElementType;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.world.RealmsWorld;

/**
 * Veľká stavba rozrezaná na dlaždice (súbory meno_0_0, meno_0_1 …). Hra kladie stavbu po kúskoch sveta a pri jednom pláne by pre každý
 * kúsok prešla všetky bloky mesta; takto prečíta len dlaždice, ktorých sa kúsok týka.
 */
public final class Tiles extends StructurePoolElement {
    public static final MapCodec<Tiles> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Identifier.CODEC.fieldOf("location").forGetter(t -> t.name), Vec3i.CODEC.fieldOf("size").forGetter(t -> t.size),
            Codec.INT.fieldOf("tile").forGetter(t -> t.tile), projectionCodec()).apply(i, Tiles::new));
    private static final DeferredRegister<StructurePoolElementType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_POOL_ELEMENT, RealmsWorld.MODID);
    private static final DeferredHolder<StructurePoolElementType<?>, StructurePoolElementType<Tiles>> TYPE = TYPES.register("dlazdice", () -> () -> CODEC);
    private final Identifier name;
    private final Vec3i size;
    private final int tile;

    private Tiles(Identifier name, Vec3i size, int tile, StructureTemplatePool.Projection projection) {
        super(projection);
        this.name = name;
        this.size = size;
        this.tile = tile;
    }

    public static void register(IEventBus modBus) { TYPES.register(modBus); }

    @Override
    public Vec3i getSize(StructureTemplateManager manager, Rotation rotation) {
        return rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90 ? new Vec3i(size.getZ(), size.getY(), size.getX()) : size;
    }

    @Override
    public List<StructureTemplate.JigsawBlockInfo> getShuffledJigsawBlocks(StructureTemplateManager manager, BlockPos position, Rotation rotation, RandomSource random) { return List.of(); }

    @Override
    public BoundingBox getBoundingBox(StructureTemplateManager manager, BlockPos position, Rotation rotation) { return box(position, rotation, BlockPos.ZERO, size); }

    private static BoundingBox box(BlockPos position, Rotation rotation, BlockPos from, Vec3i size) {
        return BoundingBox.fromCorners(position.offset(from.rotate(rotation)), position.offset(from.offset(size.getX() - 1, size.getY() - 1, size.getZ() - 1).rotate(rotation)));
    }

    @Override
    public boolean place(StructureTemplateManager manager, WorldGenLevel level, StructureManager structures, ChunkGenerator generator, BlockPos position, BlockPos reference, Rotation rotation, BoundingBox chunk,
            RandomSource random, LiquidSettings liquids, boolean keepJigsaws) {
        for (int x = 0; x * tile < size.getX(); x++) for (int z = 0; z * tile < size.getZ(); z++) {
            BlockPos from = new BlockPos(x * tile, 0, z * tile);
            Vec3i part = new Vec3i(Math.min(tile, size.getX() - from.getX()), size.getY(), Math.min(tile, size.getZ() - from.getZ()));
            if (!box(position, rotation, from, part).intersects(chunk)) continue;
            var template = manager.get(name.withSuffix("_" + x + "_" + z));
            if (template.isEmpty()) continue;
            var settings = new StructurePlaceSettings().setBoundingBox(chunk).setRotation(rotation).setKnownShape(true).setIgnoreEntities(false).setFinalizeEntities(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
            BlockPos at = position.offset(from.rotate(rotation));
            template.get().placeInWorld(level, at, at, settings, random, 18);
        }
        return true;
    }

    @Override
    public StructurePoolElementType<?> getType() { return TYPE.get(); }

    @Override
    public String toString() { return "Tiles[" + name + "]"; }
}
