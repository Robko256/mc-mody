package sk.realms.civilization.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Suroviny látok: skrytý záhon rastie len v tme, nočný úľ len v noci pri kvetoch a iskrivá huba len hlboko pod zemou. Zrelé sa
 * oberú kliknutím a rastú odznova. Nočné včely sú v noci vonku, cez deň sa bránia.
 */
public class GrowBlock extends LabBlock {
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    private static final int DARK = 7, DEEP = 32;

    public GrowBlock(Properties properties, Use use, double height) {
        super(properties, use, height);
        registerDefaultState(defaultBlockState().setValue(AGE, 0));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return simpleCodec(p -> new GrowBlock(p, use, height)); }

    /** Má tu teraz dobre? */
    public boolean thrives(Level level, BlockPos pos) {
        return switch (use) {
            case BED -> level.getMaxLocalRawBrightness(pos.above()) <= DARK;
            case FUNGUS -> pos.getY() <= DEEP;
            default -> level.isDarkOutside() && flowers(level, pos);
        };
    }

    private static boolean flowers(Level level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-5, -2, -5), pos.offset(5, 2, 5))) if (level.getBlockState(p).is(BlockTags.FLOWERS)) return true;
        return false;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(AGE) < 3 && random.nextInt(3) == 0 && thrives(level, pos)) level.setBlock(pos, state.setValue(AGE, state.getValue(AGE) + 1), 2);
    }

    private Item crop() { return (use == Use.BED ? CivContent.MIST_LEAF : use == Use.HIVE ? CivContent.NIGHT_HONEY : CivContent.SPARK_CAP).get(); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        if (state.getValue(AGE) < 3) {
            sp.sendOverlayMessage(Component.translatable(thrives(level, pos) ? "realms_civilization.grow.wait" : use == Use.BED ? "realms_civilization.grow.light" : use == Use.HIVE ? "realms_civilization.grow.hive" : "realms_civilization.grow.shallow"));
            return InteractionResult.SUCCESS_SERVER;
        }
        level.setBlock(pos, state.setValue(AGE, 0), 2);
        if (use == Use.HIVE && !level.isDarkOutside()) {
            sp.addEffect(new MobEffectInstance(MobEffects.POISON, 100));
            sp.sendOverlayMessage(Component.translatable("realms_civilization.grow.stung"));
            level.playSound(null, pos, SoundEvents.BEE_LOOP_AGGRESSIVE, SoundSource.BLOCKS, 1, 1);
            sl.sendParticles(ParticleTypes.ANGRY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 6, 0.4, 0.3, 0.4, 0);
            return InteractionResult.SUCCESS_SERVER;
        }
        Block.popResource(level, pos.above(), new ItemStack(crop(), 2));
        level.playSound(null, pos, use == Use.HIVE ? SoundEvents.BEEHIVE_SHEAR : SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1, 1);
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) { return use != Use.FUNGUS || level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP); }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, AGE); }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (use == Use.FUNGUS && random.nextInt(6) == 0) level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + random.nextDouble(), pos.getY() + 0.5, pos.getZ() + random.nextDouble(), 0, 0.04, 0);
        if (use == Use.HIVE && level.isDarkOutside() && random.nextInt(4) == 0) level.addParticle(ParticleTypes.FALLING_NECTAR, pos.getX() + random.nextDouble(), pos.getY() + 1, pos.getZ() + random.nextDouble(), 0, 0, 0);
    }
}
