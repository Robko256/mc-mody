package sk.realms.elite.home;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Kus nábytku ({@link Piece}). Viacdielny sa položí aj zbúra naraz a vypadne raz. */
public class HomeBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** Vlastnosti sa čítajú už v konštruktore predka (registrácia beží v jednom vlákne). */
    private static Piece building;

    public final Piece piece;
    public final IntegerProperty part;
    private final Map<Direction, VoxelShape> shapes;

    private HomeBlock(Piece piece, Properties p) {
        super(p);
        this.piece = piece;
        part = (IntegerProperty) stateDefinition.getProperty("part");
        shapes = Shapes.rotateHorizontal(piece.north);
        BlockState s = stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(part, 0);
        registerDefaultState(s.hasProperty(LIT) ? s.setValue(LIT, true) : s);
    }

    /** Skrinka a regál majú vlastný obsah. */
    private static final class Holder extends HomeBlock implements EntityBlock {
        Holder(Piece piece, Properties p) { super(piece, p); }

        @Override
        public BlockEntity newBlockEntity(BlockPos at, BlockState s) { return new StoreEntity(at, s); }
    }

    static HomeBlock create(Piece piece, Properties p) {
        building = piece;
        return piece.use == Piece.Use.STORE ? new Holder(piece, p) : new HomeBlock(piece, p);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        // Vlastnosť potrebuje aspoň dve hodnoty.
        b.add(FACING, IntegerProperty.create("part", 0, Math.max(1, building.parts - 1)));
        if (building.lit()) b.add(LIT);
    }

    /** Kde stojí i-ty diel, keď nultý je na {@code origin}. */
    private BlockPos at(BlockPos origin, Direction f, int i) { return piece.tall() ? origin.above(i) : origin.relative(f.getClockWise(), i); }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction f = c.getHorizontalDirection().getOpposite();
        for (int i = 1; i < piece.span(); i++) if (!c.getLevel().getBlockState(at(c.getClickedPos(), f, i)).canBeReplaced(c)) return null;
        return defaultBlockState().setValue(FACING, f).setValue(part, piece.single());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState s, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, s, by, stack);
        if (!level.isClientSide()) for (int i = 1; i < piece.span(); i++) level.setBlock(at(pos, s.getValue(FACING), i), s.setValue(part, i), UPDATE_ALL);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState s, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(s, level, pos, movedByPiston);
        if (piece.span() < 2) return;
        BlockPos origin = at(pos, s.getValue(FACING), -s.getValue(part));
        for (int i = 0; i < piece.span(); i++) {
            BlockPos q = at(origin, s.getValue(FACING), i);
            BlockState o = level.getBlockState(q);
            if (o.is(this) && o.getValue(part) == i && o.getValue(FACING) == s.getValue(FACING)) level.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return shapes.get(s.getValue(FACING)); }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (piece.use == Piece.Use.NONE) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp && !sp.isSpectator()) HomeService.use(sp, pos, s, piece);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }

    @Override
    protected BlockState mirror(BlockState s, Mirror m) { return s.rotate(m.getRotation(s.getValue(FACING))); }

    @Override
    protected boolean isPathfindable(BlockState s, PathComputationType type) { return false; }
}
