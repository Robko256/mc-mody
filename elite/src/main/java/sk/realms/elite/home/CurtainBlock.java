package sk.realms.elite.home;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Záves: klik kamkoľvek na okno zatiahne alebo odostrie celý, látka sa posúva v štyroch krokoch ({@code pull}). */
public final class CurtainBlock extends Block {
    public enum Part implements StringRepresentable {
        SIDE, LEFT, MID, RIGHT;

        @Override
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    public static final IntegerProperty PULL = IntegerProperty.create("pull", 0, 3);
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    private static final VoxelShape NORTH = Block.box(0, 0, 12, 16, 16, 15);
    private static final int STEP = 3;

    public CurtainBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.SIDE).setValue(PULL, 0).setValue(TOP, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, PART, PULL, TOP); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()); }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return Shapes.rotateHorizontal(NORTH).get(s.getValue(FACING)); }

    /** Všetky časti toho istého okna. */
    private Set<BlockPos> all(Level level, BlockPos from) {
        Direction f = level.getBlockState(from).getValue(FACING), side = f.getClockWise();
        Set<BlockPos> seen = new HashSet<>(Set.of(from));
        ArrayDeque<BlockPos> todo = new ArrayDeque<>(seen);
        while (!todo.isEmpty() && seen.size() < 200) {
            BlockPos p = todo.poll();
            for (BlockPos q : new BlockPos[] {p.above(), p.below(), p.relative(side), p.relative(side.getOpposite())}) {
                BlockState s = level.getBlockState(q);
                // Susedné okno má vlastný záves: dva kraje vedľa seba k sebe nepatria.
                if (!s.is(this) || s.getValue(FACING) != f || q.getY() == p.getY() && s.getValue(PART) == Part.SIDE && level.getBlockState(p).getValue(PART) == Part.SIDE || !seen.add(q)) continue;
                todo.add(q);
            }
        }
        return seen;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            Set<BlockPos> all = all(level, pos);
            boolean close = all.stream().allMatch(p -> level.getBlockState(p).getValue(PULL) == 0);
            // Krok sa začne od jednej strany pohybu, smer nesie poradie: párne číslo úlohy netreba, stačí prvý posun.
            for (BlockPos p : all) level.setBlock(p, level.getBlockState(p).setValue(PULL, close ? 1 : 2), UPDATE_CLIENTS);
            RUN.put(level.dimension().identifier() + "/" + pos.asLong(), new Run((ServerLevel) level, all, close));
            level.scheduleTick(pos, this, STEP);
            level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1, close ? 0.7F : 0.9F);
        }
        return InteractionResult.SUCCESS;
    }

    private record Run(ServerLevel level, Set<BlockPos> all, boolean close) { }

    private static final java.util.Map<String, Run> RUN = new java.util.HashMap<>();

    @Override
    protected void tick(BlockState s, ServerLevel level, BlockPos pos, RandomSource random) {
        Run run = RUN.get(level.dimension().identifier() + "/" + pos.asLong());
        int now = s.getValue(PULL), next = run == null ? now < 2 ? 0 : 3 : now + (run.close ? 1 : -1);
        for (BlockPos p : run == null ? all(level, pos) : run.all) if (level.getBlockState(p).is(this)) level.setBlock(p, level.getBlockState(p).setValue(PULL, next), UPDATE_CLIENTS);
        if (next > 0 && next < 3) level.scheduleTick(pos, this, STEP);
        else RUN.remove(level.dimension().identifier() + "/" + pos.asLong());
    }

    @Override
    protected BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }
}
