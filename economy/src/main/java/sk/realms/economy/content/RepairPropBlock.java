package sk.realms.economy.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Čo stojí pri poškodenom dome: dymiace trosky, páska, lešenie a materiál stavbárov. Len výzdoba, nič sa z nej nedá získať. */
public class RepairPropBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<RepairPropBlock> CODEC = simpleCodec(RepairPropBlock::new);
    public static final int SCAFFOLD = 0, PLANKS = 1, BRICKS = 2, BARREL = 3, DEBRIS = 4, POST = 5, RIBBON = 6;
    public static final IntegerProperty KIND = IntegerProperty.create("kind", 0, 6);
    private static final VoxelShape FULL = Block.box(0, 0, 0, 16, 16, 16), PILE = Block.box(1, 0, 1, 15, 10, 15), LOW = Block.box(1, 0, 1, 15, 5, 15);

    public RepairPropBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(KIND, 0));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, KIND); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(KIND)) { case SCAFFOLD, POST, RIBBON -> FULL; case DEBRIS -> LOW; default -> PILE; };
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(KIND) != DEBRIS) return;
        double x = pos.getX() + 0.3 + random.nextDouble() * 0.4, z = pos.getZ() + 0.3 + random.nextDouble() * 0.4;
        if (random.nextInt(3) == 0) level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, x, pos.getY() + 0.4, z, 0, 0.05, 0);
        if (random.nextInt(2) == 0) level.addParticle(ParticleTypes.FLAME, x, pos.getY() + 0.35, z, 0, 0.005, 0);
    }
}
