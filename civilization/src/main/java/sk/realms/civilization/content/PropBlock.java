package sk.realms.civilization.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Vybavenie pozemku bez obrazovky: kŕmidlo na pastvine, strašiak na poli. */
public class PropBlock extends HorizontalDirectionalBlock {
    private final double height;
    private final VoxelShape shape;

    private final double edge;

    public PropBlock(Properties properties, double height) { this(properties, height, 1); }

    /** {@code edge} je odstup od kraja bunky; pódium ho nemá, aby sa po ňom dalo chodiť. */
    public PropBlock(Properties properties, double height, double edge) {
        super(properties);
        this.height = height;
        this.edge = edge;
        this.shape = Block.box(edge, 0, edge, 16 - edge, height, 16 - edge);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return simpleCodec(p -> new PropBlock(p, height, edge)); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) { return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return shape; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) { return false; }
}
