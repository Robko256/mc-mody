package sk.realms.elite.reign;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.world.EliteService;

/**
 * Žalúdočná kyselina v bruchu Devourera: nehorí, pomaly leptá živých, veci aj bloky. Plte, domy a steny žalúdka jej odolajú (značka
 * {@code acid_proof}). Vedro na ňu nie je, preto sa do iného sveta nedostane.
 */
public final class Acid {
    public static final ResourceKey<DamageType> HURT = ResourceKey.create(Registries.DAMAGE_TYPE, id("acid"));
    public static final TagKey<Block> PROOF = TagKey.create(Registries.BLOCK, id("acid_proof"));
    private static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, RealmsElite.MODID);
    private static final DeferredRegister<net.minecraft.world.level.material.Fluid> FLUIDS = DeferredRegister.create(BuiltInRegistries.FLUID, RealmsElite.MODID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsElite.MODID);

    public static final DeferredHolder<FluidType, FluidType> TYPE = TYPES.register("acid", () -> new FluidType(FluidType.Properties.create().descriptionId("block.realms_elite.acid")
            .lightLevel(9).density(1300).viscosity(2600).motionScale(0.009).canExtinguish(true).canHydrate(false).canConvertToSource(false)));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Source> STILL = FLUIDS.register("acid", () -> new Still(shape()));
    public static final DeferredHolder<net.minecraft.world.level.material.Fluid, BaseFlowingFluid.Flowing> FLOWING = FLUIDS.register("flowing_acid", () -> new BaseFlowingFluid.Flowing(shape()));
    public static final DeferredBlock<LiquidBlock> BLOCK = BLOCKS.registerBlock("acid", Liquid::new, () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).replaceable().noCollision()
            .strength(100).lightLevel(s -> 9).pushReaction(PushReaction.DESTROY).noLootTable().liquid().randomTicks());

    /** Z piatich pokusov na jednom mieste jeden blok zmizne. */
    private static final int SLOW = 5;

    private Acid() { }

    private static Identifier id(String name) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, name); }

    private static BaseFlowingFluid.Properties shape() { return new BaseFlowingFluid.Properties(TYPE, () -> STILL.get(), () -> FLOWING.get()).block(BLOCK).tickRate(12).levelDecreasePerBlock(2).explosionResistance(100); }

    static void register(IEventBus bus) {
        TYPES.register(bus);
        FLUIDS.register(bus);
        BLOCKS.register(bus);
        // Brucho z verzie s lávou sa prerobí, keď sa načíta.
        NeoForge.EVENT_BUS.addListener(ChunkEvent.Load.class, e -> {
            if (!(e.getLevel() instanceof ServerLevel level) || level.dimension() != Abyss.BELLY || !(e.getChunk() instanceof LevelChunk chunk) || !molten(chunk)) return;
            level.getServer().execute(() -> cool(level, chunk));
        });
    }

    private static boolean molten(LevelChunk chunk) {
        for (LevelChunkSection s : chunk.getSections()) if (s.maybeHas(b -> b.is(Blocks.LAVA))) return true;
        return false;
    }

    /** Láva v kusi sveta sa zmení na kyselinu. */
    public static int cool(ServerLevel level, LevelChunk chunk) {
        int n = 0;
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = 36; y <= AbyssGenerator.ACID; y++) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) if (chunk.getBlockState(p.set(x0 + x, y, z0 + z)).is(Blocks.LAVA)) {
            level.setBlock(p, BLOCK.get().defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            n++;
        }
        return n;
    }

    /** Naleptá jeden susedný blok; {@code true}, keď nejaký zmizol. */
    public static boolean eat(ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos at = pos.relative(Direction.getRandom(random));
        BlockState s = level.getBlockState(at);
        if (s.isAir() || !s.getFluidState().isEmpty() || s.is(PROOF) || s.hasBlockEntity() || s.getDestroySpeed(level, at) < 0) return false;
        level.sendParticles(new DustParticleOptions(0xF2B03A, 1.2F), at.getX() + 0.5, at.getY() + 0.9, at.getZ() + 0.5, 14, 0.35, 0.3, 0.35, 0);
        level.playSound(null, at, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.BLOCKS, 1, 0.6F);
        if (random.nextInt(SLOW) != 0) return false;
        return level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static final class Still extends BaseFlowingFluid.Source {
        Still(BaseFlowingFluid.Properties p) { super(p); }

        @Override protected boolean isRandomlyTicking() { return true; }

        @Override protected void randomTick(ServerLevel level, BlockPos pos, FluidState s, RandomSource random) { eat(level, pos, random); }

        /** Bubliny na hladine, bez ohňa a dymu. */
        @Override
        protected void animateTick(Level level, BlockPos pos, FluidState s, RandomSource random) {
            if (!level.getBlockState(pos.above()).isAir()) return;
            double x = pos.getX() + random.nextDouble(), z = pos.getZ() + random.nextDouble(), y = pos.getY() + 0.92;
            if (random.nextInt(22) == 0) {
                level.addParticle(ParticleTypes.BUBBLE_POP, x, y, z, 0, 0.02, 0);
                level.addParticle(new DustParticleOptions(0xFFD873, 0.7F), x, y + 0.1, z, 0, 0.05, 0);
            }
            if (random.nextInt(420) == 0) level.playLocalSound(x, y, z, SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, SoundSource.AMBIENT, 0.7F, 0.45F + random.nextFloat() * 0.3F, false);
        }
    }

    private static final class Liquid extends LiquidBlock {
        Liquid(Properties p) { super(STILL.get(), p); }

        @Override
        protected void entityInside(BlockState s, Level level, BlockPos pos, Entity e, InsideBlockEffectApplier effects, boolean precise) {
            if (!(level instanceof ServerLevel l) || e.tickCount % 10 != 0) return;
            if (e instanceof ItemEntity i) {
                // Vec sa rozpustí asi za desať sekúnd.
                if (l.getRandom().nextInt(20) == 0) {
                    l.sendParticles(new DustParticleOptions(0xF2B03A, 1), i.getX(), i.getY() + 0.2, i.getZ(), 10, 0.15, 0.15, 0.15, 0);
                    i.discard();
                }
            } else if (e instanceof LivingEntity w && !(w instanceof FormEntity) && !(w instanceof ServerPlayer p && EliteService.founder(p))) {
                w.hurtServer(l, l.damageSources().source(HURT), 2);
            }
        }
    }
}
