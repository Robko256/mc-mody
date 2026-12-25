package sk.realms.religion.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Zariadenie krypty (oltár, lavica, svietnik, znak kriedou). Kreslí ho klient z drobných kociek, blok je len telo a svetlo. */
public class CryptFurniture extends HorizontalDirectionalBlock implements EntityBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final MapCodec<CryptFurniture> CODEC = simpleCodec(p -> new CryptFurniture(p, Shapes.block()));
    private final VoxelShape along, across;

    /** {@code shape} platí pre predok na sever a juh; na východ a západ sa pootočí. */
    public CryptFurniture(Properties properties, VoxelShape shape) {
        super(properties);
        along = shape;
        VoxelShape turned = Shapes.empty();
        for (var b : shape.toAabbs()) turned = Shapes.or(turned, Shapes.create(b.minZ, b.minY, b.minX, b.maxZ, b.maxY, b.maxX));
        across = turned;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, true));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, LIT); }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext context) { return s.getValue(FACING).getAxis() == Direction.Axis.Z ? along : across; }

    @Override
    protected RenderShape getRenderShape(BlockState s) { return RenderShape.INVISIBLE; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new Body(pos, s); }

    /** Bez údajov; drží len kresbu. */
    public static final class Body extends BlockEntity {
        public Body(BlockPos pos, BlockState s) { super(CultContent.FURNITURE.get(), pos, s); }
    }
}
