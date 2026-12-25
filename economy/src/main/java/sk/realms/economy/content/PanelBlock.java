package sk.realms.economy.content;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Veľká tabuľa z viacerých blokov, vysoká {@link #rows()} a široká {@link #cols()} (nástenka 3×3, burza 5×3).
 * <p>Vlastnosť {@link #part()} = riadok × šírka + stĺpec, riadok 0 je pri zemi. Položí sa na miesto spodného stredu
 * ({@link #origin()}). Rozbitím ktorejkoľvek časti zmizne celá tabuľa a padne jeden predmet.
 */
public abstract class PanelBlock extends HorizontalDirectionalBlock {
    public static final int ROWS = 3;

    protected PanelBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(part(), origin()));
    }

    /** Vlastnosť časti; musí byť statická v podtriede (číta sa už v konštruktore bloku). */
    protected abstract IntegerProperty part();

    /** Šírka v blokoch (nepárna). */
    protected abstract int cols();

    /** Otvorí obrazovku; {@code origin} = spodný stred. */
    protected abstract void open(ServerPlayer player, Level level, BlockPos origin);

    /** Výška v blokoch (predvolene {@link #ROWS}). */
    protected int rows() { return ROWS; }

    public final int parts() { return cols() * rows(); }
    public final BlockPos pos(BlockPos origin, Direction facing, int part) { return partPos(origin, facing, part, cols()); }

    /** Spodný stred – miesto, kam hráč tabuľu položil. */
    public final int origin() { return cols() / 2; }

    /** Pozícia časti voči spodnému stredu: stĺpec ide doprava v smere {@code facing.getClockWise()}. */
    protected static BlockPos partPos(BlockPos origin, Direction facing, int part, int cols) {
        return origin.above(part / cols).relative(facing.getClockWise(), part % cols - cols / 2);
    }

    /** Spodný stred celej tabule pre ľubovoľnú časť. */
    public static BlockPos originOf(BlockPos pos, BlockState state) {
        PanelBlock block = (PanelBlock) state.getBlock();
        int part = state.getValue(block.part());
        return pos.below(part / block.cols()).relative(state.getValue(FACING).getClockWise(), block.cols() / 2 - part % block.cols());
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos origin = context.getClickedPos();
        Direction facing = context.getHorizontalDirection().getOpposite();
        if (origin.getY() + rows() - 1 > level.getMaxY()) return null;
        for (int part = 0; part < parts(); part++) {
            if (part == origin()) continue;
            if (!level.getBlockState(partPos(origin, facing, part, cols())).canBeReplaced(context)) return null;
        }
        return defaultBlockState().setValue(FACING, facing).setValue(part(), origin());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        Direction facing = state.getValue(FACING);
        for (int part = 0; part < parts(); part++) {
            if (part != origin()) level.setBlock(partPos(pos, facing, part, cols()), state.setValue(part(), part), Block.UPDATE_ALL);
        }
    }

    /** Postaví celú tabuľu – pre testy a scenár screenshotov. {@code origin} = spodný stred. */
    public static void placeAt(Level level, PanelBlock block, BlockPos origin, Direction facing) {
        BlockState state = block.defaultBlockState().setValue(FACING, facing);
        for (int part = 0; part < block.parts(); part++) {
            level.setBlock(partPos(origin, facing, part, block.cols()), state.setValue(block.part(), part), Block.UPDATE_ALL);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp) open(sp, level, originOf(pos, state));
        return InteractionResult.SUCCESS;
    }

    /** Ak susedná časť tabule zmizne, zmizne aj táto (bez padnutia predmetu – padne len z rozbitej časti). */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        BlockPos origin = originOf(pos, state);
        Direction facing = state.getValue(FACING);
        for (int part = 0; part < parts(); part++) {
            if (!partPos(origin, facing, part, cols()).equals(neighbourPos)) continue;
            if (!(neighbourState.is(this) && neighbourState.getValue(part()) == part && neighbourState.getValue(FACING) == facing)) {
                return Blocks.AIR.defaultBlockState();
            }
        }
        return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(part()) / cols() == 0) return true;
        BlockState below = level.getBlockState(pos.below());
        return below.is(this) && below.getValue(part()) == state.getValue(part()) - cols();
    }

    /**
     * Jeden predmet za celú tabuľu, nech zmizne akokoľvek (hráč, výbuch, piest, odobratá spodná časť). Padá len z časti, ktorá zmizla
     * ako prvá: vtedy tabuľa ešte stojí celá, alebo ju hráč práve odobral. Ostatné časti sa rozpadnú samy a nedajú nič.
     */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        BlockPos pos = BlockPos.containing(params.getParameter(LootContextParams.ORIGIN));
        Level level = params.getLevel();
        if (!level.getBlockState(pos).is(this)) return super.getDrops(state, params);
        BlockPos origin = originOf(pos, state);
        for (int part = 0; part < parts(); part++) {
            BlockState there = level.getBlockState(partPos(origin, state.getValue(FACING), part, cols()));
            if (!there.is(this) || there.getValue(part()) != part || there.getValue(FACING) != state.getValue(FACING)) return List.of();
        }
        return super.getDrops(state, params);
    }

    /** Otočí tvar zo severu do smeru {@code to} okolo stredu bloku (rovnako ako blockstate y 90/180/270). */
    protected static VoxelShape rotate(VoxelShape shape, Direction to) {
        VoxelShape[] out = {Shapes.empty()};
        shape.forAllBoxes((x0, y0, z0, x1, y1, z1) -> {
            double ax0, az0, ax1, az1;
            switch (to) {
                case SOUTH -> { ax0 = 1 - x1; ax1 = 1 - x0; az0 = 1 - z1; az1 = 1 - z0; }
                case EAST -> { ax0 = 1 - z1; ax1 = 1 - z0; az0 = x0; az1 = x1; }
                case WEST -> { ax0 = z0; ax1 = z1; az0 = 1 - x1; az1 = 1 - x0; }
                default -> { ax0 = x0; ax1 = x1; az0 = z0; az1 = z1; }
            }
            out[0] = Shapes.or(out[0], Shapes.box(ax0, y0, az0, ax1, y1, az1));
        });
        return out[0];
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, part());
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
