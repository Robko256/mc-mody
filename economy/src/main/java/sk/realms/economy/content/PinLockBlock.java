package sk.realms.economy.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.world.FittingService;

/** PIN zámok na stenu: správny kód dá na tri sekundy signál (otvorí železné dvere vedľa alebo za stenou), tri zlé pokusy spustia alarm. */
public class PinLockBlock extends Block {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    private static final int OPEN_TICKS = 60;
    private static final VoxelShape[] SHAPES = {box(4, 3, 0, 12, 13, 3), box(13, 3, 4, 16, 13, 12), box(4, 3, 13, 12, 13, 16), box(0, 3, 4, 3, 13, 12)};

    public PinLockBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, POWERED); }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPES[s.getValue(FACING).get2DDataValue()]; }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction face = c.getClickedFace();
        return defaultBlockState().setValue(FACING, face.getAxis().isHorizontal() ? face : c.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState s, @Nullable LivingEntity by, ItemStack stack) {
        if (by instanceof ServerPlayer p) FittingService.lockPlaced(p, pos);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) FittingService.lock(sp, pos);
        return InteractionResult.SUCCESS;
    }

    public void open(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!s.is(this)) return;
        level.setBlock(pos, s.setValue(POWERED, true), UPDATE_ALL);
        neighbors(level, pos, s);
        level.scheduleTick(pos, this, OPEN_TICKS);
    }

    private void neighbors(Level level, BlockPos pos, BlockState s) {
        level.updateNeighborsAt(pos, this);
        level.updateNeighborsAt(pos.relative(s.getValue(FACING).getOpposite()), this);
    }

    @Override
    protected void tick(BlockState s, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!s.getValue(POWERED)) return;
        level.setBlock(pos, s.setValue(POWERED, false), UPDATE_ALL);
        neighbors(level, pos, s);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState s, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        if (s.getValue(POWERED)) neighbors(level, pos, s);
        FittingService.removed(level, pos, s);
    }

    @Override protected boolean isSignalSource(BlockState s) { return true; }
    @Override protected int getSignal(BlockState s, BlockGetter level, BlockPos pos, Direction d) { return s.getValue(POWERED) ? 15 : 0; }
    @Override protected int getDirectSignal(BlockState s, BlockGetter level, BlockPos pos, Direction d) { return s.getValue(POWERED) && s.getValue(FACING) == d ? 15 : 0; }
    @Override protected BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }
    @Override protected BlockState mirror(BlockState s, Mirror m) { return s.rotate(m.getRotation(s.getValue(FACING))); }
}
