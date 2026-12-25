package sk.realms.civilization.content;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Nábytok osady (docs/civilization/30, modely {@code tools/art/civ/bloky_nabytok.py}). Predok je na strane {@code facing}.
 * Každý kus niečo robí: na stoličku sa sadá, stôl a linka menia prestretie, záves sa zaťahuje, sviečka sa zapáli
 * a skriňa s linkou sú v osade sklad ({@code world/Furnishings}).
 */
public abstract class Furniture extends HorizontalDirectionalBlock {
    /** Dreviny; poradie je aj poradie v ponuke. */
    public static final List<String> WOODS = List.of("spruce", "oak", "dark_oak", "birch");

    protected Furniture(Properties properties) { super(properties); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()); }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) { return false; }

    /** Obdĺžnik zapísaný pre pohľad na sever a otočený podľa predku. */
    private static VoxelShape turned(Direction facing, double x0, double y0, double z0, double x1, double y1, double z1) {
        return switch (facing) {
            case SOUTH -> Block.box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
            case EAST -> Block.box(16 - z1, y0, x0, 16 - z0, y1, x1);
            case WEST -> Block.box(z0, y0, 16 - x1, z1, y1, 16 - x0);
            default -> Block.box(x0, y0, z0, x1, y1, z1);
        };
    }

    private static InteractionResult change(Level level, BlockPos pos, BlockState next, SoundEvent sound) {
        if (!level.isClientSide()) {
            level.setBlock(pos, next, UPDATE_ALL);
            level.playSound(null, pos, sound, SoundSource.BLOCKS, 0.6F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }

    /** Stolička a lavica. */
    public static final class Seat extends Furniture {
        private final boolean back;

        public Seat(Properties p, boolean back) {
            super(p);
            this.back = back;
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override protected MapCodec<Seat> codec() { return simpleCodec(p -> new Seat(p, back)); }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) {
            VoxelShape seat = back ? Block.box(2, 0, 2, 14, 9, 14) : turned(s.getValue(FACING), 0, 0, 3, 16, 9, 13);
            return back ? Shapes.or(seat, turned(s.getValue(FACING), 2, 9, 12, 14, 20, 14)) : seat;
        }
    }

    /** Stôl: susedné stoly sa spoja do jedného, nohy ostanú len v rohoch. Klik zmení, čo je na ňom. */
    public static final class Table extends Block {
        public static final IntegerProperty SET = IntegerProperty.create("set", 0, 3);
        private static final List<Direction> SIDES = List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);
        private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 15, 16);

        public Table(Properties p) {
            super(p);
            BlockState s = stateDefinition.any().setValue(SET, 0);
            for (Direction d : SIDES) s = s.setValue(side(d), false);
            registerDefaultState(s);
        }

        private static BooleanProperty side(Direction d) {
            return switch (d) {
                case EAST -> BlockStateProperties.EAST;
                case SOUTH -> BlockStateProperties.SOUTH;
                case WEST -> BlockStateProperties.WEST;
                default -> BlockStateProperties.NORTH;
            };
        }

        @Override protected MapCodec<Table> codec() { return simpleCodec(Table::new); }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) {
            BlockState s = defaultBlockState();
            for (Direction d : SIDES) s = s.setValue(side(d), c.getLevel().getBlockState(c.getClickedPos().relative(d)).is(this));
            return s;
        }

        @Override
        protected BlockState updateShape(BlockState s, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos other, BlockState now, RandomSource random) {
            return side.getAxis().isHorizontal() ? s.setValue(side(side), now.is(this)) : s;
        }

        @Override
        protected BlockState rotate(BlockState s, Rotation r) {
            BlockState out = s;
            for (Direction d : SIDES) out = out.setValue(side(r.rotate(d)), s.getValue(side(d)));
            return out;
        }

        @Override
        protected BlockState mirror(BlockState s, Mirror m) {
            BlockState out = s;
            for (Direction d : SIDES) out = out.setValue(side(m.mirror(d)), s.getValue(side(d)));
            return out;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) { return change(level, pos, s.cycle(SET), SoundEvents.WOOD_PLACE); }

        @Override protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) { return SHAPE; }
        @Override protected boolean isPathfindable(BlockState s, PathComputationType type) { return false; }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(BlockStateProperties.NORTH, BlockStateProperties.EAST, BlockStateProperties.SOUTH, BlockStateProperties.WEST, SET); }
    }

    /** Kus v štyroch podobách, ktoré prepína klik v podrepe: kuchynská linka, polica, závesný rám. */
    public static final class Dressed extends Furniture {
        public enum Form { COUNTER, SHELF, HANGER }

        public static final IntegerProperty KIND = IntegerProperty.create("kind", 0, 3);
        private final Form form;

        public Dressed(Properties p, Form form) {
            super(p);
            this.form = form;
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(KIND, 0));
        }

        public Form form() { return form; }

        @Override protected MapCodec<Dressed> codec() { return simpleCodec(p -> new Dressed(p, form)); }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) { return change(level, pos, s.cycle(KIND), SoundEvents.WOOD_PLACE); }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) {
            return switch (form) {
                case COUNTER -> turned(s.getValue(FACING), 0, 0, 3, 16, 15, 16);
                case SHELF -> turned(s.getValue(FACING), 0, 1, 9.6, 16, 13, 16);
                case HANGER -> Block.box(1, 3, 1, 15, 16, 15);
            };
        }

        @Override protected boolean isPathfindable(BlockState s, PathComputationType type) { return form != Form.COUNTER; }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(KIND);
        }
    }

    /** Nočný stolík so sviečkou. */
    public static final class Nightstand extends Furniture {
        public static final BooleanProperty LIT = BlockStateProperties.LIT;

        public Nightstand(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, true));
        }

        @Override protected MapCodec<Nightstand> codec() { return simpleCodec(Nightstand::new); }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            return change(level, pos, s.cycle(LIT), s.getValue(LIT) ? SoundEvents.CANDLE_EXTINGUISH : SoundEvents.FLINTANDSTEEL_USE);
        }

        @Override protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) { return turned(s.getValue(FACING), 1, 0, 4, 15, 11, 16); }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(LIT);
        }
    }

    /** Skriňa na dva bloky. */
    public static final class Wardrobe extends Furniture {
        public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

        public Wardrobe(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER));
        }

        @Override protected MapCodec<Wardrobe> codec() { return simpleCodec(Wardrobe::new); }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext c) {
            BlockPos up = c.getClickedPos().above();
            return !c.getLevel().isOutsideBuildHeight(up) && c.getLevel().getBlockState(up).canBeReplaced(c) ? super.getStateForPlacement(c) : null;
        }

        @Override
        public void setPlacedBy(Level level, BlockPos pos, BlockState s, LivingEntity by, ItemStack stack) { level.setBlock(pos.above(), s.setValue(HALF, DoubleBlockHalf.UPPER), UPDATE_ALL); }

        @Override
        protected BlockState updateShape(BlockState s, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos other, BlockState now, RandomSource random) {
            boolean lower = s.getValue(HALF) == DoubleBlockHalf.LOWER;
            return side == (lower ? Direction.UP : Direction.DOWN) && !(now.is(this) && now.getValue(HALF) != s.getValue(HALF)) ? Blocks.AIR.defaultBlockState() : s;
        }

        /** Hráč v tvorivom režime rozbije hornú polovicu: spodná zmizne bez kusu. */
        @Override
        public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState s, Player player) {
            if (!level.isClientSide() && player.preventsBlockDrops() && s.getValue(HALF) == DoubleBlockHalf.UPPER && level.getBlockState(pos.below()).is(this)) {
                level.setBlock(pos.below(), Fluids.EMPTY.defaultFluidState().createLegacyBlock(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
            }
            return super.playerWillDestroy(level, pos, s, player);
        }

        @Override
        protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) { return turned(s.getValue(FACING), 0, 0, 3, 16, s.getValue(HALF) == DoubleBlockHalf.LOWER ? 16 : 14, 16); }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(HALF);
        }
    }

    /** Záves pred oknom: susedné kusy sa spoja, látka ostane pri kraji. Klik zatiahne alebo roztiahne celé okno. */
    public static final class Curtain extends Furniture {
        public static final BooleanProperty TOP = BooleanProperty.create("top"), LOW = BooleanProperty.create("low"), LEFT = BooleanProperty.create("left"), RIGHT = BooleanProperty.create("right"), OPEN = BlockStateProperties.OPEN;

        public Curtain(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TOP, true).setValue(LOW, true).setValue(LEFT, false).setValue(RIGHT, false).setValue(OPEN, true));
        }

        @Override protected MapCodec<Curtain> codec() { return simpleCodec(Curtain::new); }

        private boolean joins(BlockState s, BlockState now) { return now.is(this) && now.getValue(FACING) == s.getValue(FACING); }

        private BlockState fit(BlockState s, LevelReader level, BlockPos pos) {
            Direction f = s.getValue(FACING);
            return s.setValue(TOP, !joins(s, level.getBlockState(pos.above()))).setValue(LOW, !joins(s, level.getBlockState(pos.below())))
                    .setValue(LEFT, joins(s, level.getBlockState(pos.relative(f.getClockWise())))).setValue(RIGHT, joins(s, level.getBlockState(pos.relative(f.getCounterClockWise()))));
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return fit(super.getStateForPlacement(c), c.getLevel(), c.getClickedPos()); }

        @Override
        protected BlockState updateShape(BlockState s, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos other, BlockState now, RandomSource random) { return fit(s, level, pos); }

        @Override
        protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            boolean open = !s.getValue(OPEN);
            var todo = new java.util.ArrayDeque<BlockPos>(List.of(pos));
            var seen = new java.util.HashSet<BlockPos>(todo);
            Direction right = s.getValue(FACING).getClockWise();
            while (!todo.isEmpty() && seen.size() <= 32) {
                BlockPos at = todo.poll();
                level.setBlock(at, level.getBlockState(at).setValue(OPEN, open), UPDATE_CLIENTS);
                for (BlockPos n : new BlockPos[]{at.above(), at.below(), at.relative(right), at.relative(right.getOpposite())}) if (joins(s, level.getBlockState(n)) && seen.add(n)) todo.add(n);
            }
            level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.7F, open ? 1.1F : 0.9F);
            return InteractionResult.SUCCESS;
        }

        @Override protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) { return turned(s.getValue(FACING), 0, 0, 12, 16, 16, 16); }
        @Override protected boolean isPathfindable(BlockState s, PathComputationType type) { return true; }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(TOP, LOW, LEFT, RIGHT, OPEN);
        }
    }
}
