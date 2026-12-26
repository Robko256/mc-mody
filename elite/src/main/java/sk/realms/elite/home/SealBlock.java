package sk.realms.elite.home;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Neviditeľná výplň krídel, okna a podlahy výťahu: zavretá drží, otvorená prepustí. Kladie ju len {@link MotorEntity}. */
public final class SealBlock extends Block {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    /** Rovina krídla; Y = podlaha výťahu. */
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
    private static final VoxelShape X = Block.box(0, 0, 6, 16, 16, 10), Z = Block.box(6, 0, 0, 10, 16, 16);

    public SealBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(OPEN, false).setValue(AXIS, Direction.Axis.X));
    }

    static VoxelShape wing(Direction.Axis a) { return a == Direction.Axis.X ? X : a == Direction.Axis.Z ? Z : Shapes.block(); }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(OPEN, AXIS); }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return s.getValue(OPEN) ? Shapes.empty() : wing(s.getValue(AXIS)); }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) MotorEntity.touch(sp, pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected BlockState rotate(BlockState s, Rotation r) {
        Direction.Axis a = s.getValue(AXIS);
        return a == Direction.Axis.Y || r == Rotation.NONE || r == Rotation.CLOCKWISE_180 ? s : s.setValue(AXIS, a == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
    }

    @Override protected RenderShape getRenderShape(BlockState s) { return RenderShape.INVISIBLE; }
    @Override protected boolean propagatesSkylightDown(BlockState s) { return true; }
    @Override protected float getShadeBrightness(BlockState s, BlockGetter l, BlockPos at) { return 1; }
    @Override protected boolean isPathfindable(BlockState s, PathComputationType type) { return s.getValue(OPEN); }
}
