package sk.realms.economy.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.menu.BoardMenu;

import java.util.EnumMap;
import java.util.Map;

/**
 * Mestská nástenka – veľká tabuľa 3×3 bloky (zakladateľ 21.12.: „musí byť podstatne väčšia“). Kamenné pätky,
 * dva stĺpy, rám s korkovou tabuľou, erbová hlavička, pripnutý cenník, graf, oznam CB a vyhlášky, šindľová strecha.
 * <p>Deväť blokov s vlastnosťou {@link #PART} (riadok × 3 + stĺpec, riadok 0 = pri zemi, stĺpec 1 = stred).
 * Celý model kreslí len stredný blok (časť 4, súradnice modelu −16..32); ostatné časti majú prázdny model a len
 * kolíziu. Položí sa na miesto spodného stredu ({@link #ORIGIN}). Rozbitím ktorejkoľvek časti zmizne celá tabuľa
 * a padne jedna nástenka. Ukazuje cenník mestského trhu s grafom a základnú sadzbu CB.
 */
public class NoticeBoardBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<NoticeBoardBlock> CODEC = simpleCodec(NoticeBoardBlock::new);
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 8);
    /** Spodný stred – miesto, kam hráč nástenku položil. */
    public static final int ORIGIN = 1;
    private static final Map<Direction, VoxelShape[]> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            VoxelShape[] parts = new VoxelShape[9];
            for (int part = 0; part < 9; part++) parts[part] = rotate(northShape(part), d);
            SHAPES.put(d, parts);
        }
    }

    public NoticeBoardBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, ORIGIN));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    /** Pozícia časti voči spodnému stredu: stĺpec ide doprava v smere {@code facing.getClockWise()}. */
    public static BlockPos partPos(BlockPos origin, Direction facing, int part) {
        int row = part / 3, col = part % 3;
        return origin.above(row).relative(facing.getClockWise(), col - 1);
    }

    /** Spodný stred celej tabule pre ľubovoľnú časť. */
    public static BlockPos originOf(BlockPos pos, BlockState state) {
        int part = state.getValue(PART);
        Direction facing = state.getValue(FACING);
        return pos.below(part / 3).relative(facing.getClockWise(), 1 - part % 3);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos origin = context.getClickedPos();
        Direction facing = context.getHorizontalDirection().getOpposite();
        if (origin.getY() + 2 > level.getMaxY()) return null;
        for (int part = 0; part < 9; part++) {
            if (part == ORIGIN) continue;
            if (!level.getBlockState(partPos(origin, facing, part)).canBeReplaced(context)) return null;
        }
        return defaultBlockState().setValue(FACING, facing).setValue(PART, ORIGIN);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        Direction facing = state.getValue(FACING);
        for (int part = 0; part < 9; part++) {
            if (part != ORIGIN) level.setBlock(partPos(pos, facing, part), state.setValue(PART, part), Block.UPDATE_ALL);
        }
    }

    /** Postaví celú tabuľu – pre testy a scenár screenshotov. {@code origin} = spodný stred. */
    public static void placeAt(Level level, Block block, BlockPos origin, Direction facing) {
        BlockState state = block.defaultBlockState().setValue(FACING, facing);
        for (int part = 0; part < 9; part++) level.setBlock(partPos(origin, facing, part), state.setValue(PART, part), Block.UPDATE_ALL);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            BlockPos origin = originOf(pos, state);
            sp.openMenu(new SimpleMenuProvider((id, inventory, p) -> new BoardMenu(id, inventory, ContainerLevelAccess.create(level, origin)),
                    Component.translatable("container.realms_economy.notice_board")));
            if (sp.containerMenu instanceof BoardMenu menu) menu.sendSnapshot(sp);
        }
        return InteractionResult.SUCCESS;
    }

    /** Ak susedná časť tabule zmizne, zmizne aj táto (bez padnutia predmetu – padne len z rozbitej časti). */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        BlockPos origin = originOf(pos, state);
        Direction facing = state.getValue(FACING);
        for (int part = 0; part < 9; part++) {
            if (!partPos(origin, facing, part).equals(neighbourPos)) continue;
            if (!(neighbourState.is(this) && neighbourState.getValue(PART) == part && neighbourState.getValue(FACING) == facing)) {
                return Blocks.AIR.defaultBlockState();
            }
        }
        return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(PART) / 3 == 0) return true;
        BlockState below = level.getBlockState(pos.below());
        return below.is(this) && below.getValue(PART) == state.getValue(PART) - 3;
    }

    /** Rozbitie ktorejkoľvek časti odstráni celú tabuľu; ostatné časti zmiznú bez padnutia predmetu. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide()) {
            BlockPos origin = originOf(pos, state);
            Direction facing = state.getValue(FACING);
            for (int part = 0; part < 9; part++) {
                BlockPos p = partPos(origin, facing, part);
                if (p.equals(pos)) continue;
                if (level.getBlockState(p).is(this)) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING))[state.getValue(PART)];
    }

    /** Tvar časti pri pohľade na sever (predok tabule je na strane z = 0). */
    private static VoxelShape northShape(int part) {
        int row = part / 3, col = part % 3;
        VoxelShape slab = Block.box(0, 0, 6, 16, 16, 10);
        return switch (row) {
            case 0 -> col == 1 ? Shapes.or(Block.box(0, 10, 6, 16, 16, 10), Block.box(0, 0, 2, 10, 4, 8)) : slab;
            case 1 -> slab;
            default -> Shapes.or(Block.box(0, 0, 6, 16, 12, 10), Block.box(0, 11, 1, 16, 16, 15));
        };
    }

    /** Otočí tvar zo severu do smeru {@code to} okolo stredu bloku (rovnako ako blockstate y 90/180/270). */
    private static VoxelShape rotate(VoxelShape shape, Direction to) {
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
        builder.add(FACING, PART);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
