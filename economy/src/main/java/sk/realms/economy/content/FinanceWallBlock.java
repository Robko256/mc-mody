package sk.realms.economy.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.menu.FinanceMenu;
import sk.realms.economy.world.FinanceWorld;

/** Čo visí na stene domu: značka poisťovne a list s upomienkou. */
public abstract class FinanceWallBlock extends HorizontalDirectionalBlock {
    private static final VoxelShape SHAPE = Block.box(2, 1, 13, 14, 15, 16);

    protected FinanceWallBlock(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        for (Direction d : context.getNearestLookingDirections()) {
            if (d.getAxis().isVertical()) continue;
            BlockState s = defaultBlockState().setValue(FACING, d.getOpposite());
            if (s.canSurvive(context.getLevel(), context.getClickedPos())) return s;
        }
        return null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction back = state.getValue(FACING).getOpposite();
        return level.getBlockState(pos.relative(back)).isFaceSturdy(level, pos.relative(back), back.getOpposite());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return direction == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return PanelBlock.rotate(SHAPE, state.getValue(FACING));
    }

    /** Značka poisťovne: 0 poistené, 1 škoda alebo oprava, 2 bez krytia (nezaplatené, zmluva neplatí). */
    public static class Plaque extends FinanceWallBlock implements EntityBlock {
        public static final MapCodec<Plaque> CODEC = simpleCodec(Plaque::new);
        public static final IntegerProperty STATE = IntegerProperty.create("state", 0, 2);

        public Plaque(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STATE, 2));
        }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, STATE); }

        @Override
        public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new FinanceBlockEntity(pos, state); }

        @Override
        public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            return FinanceBlockEntity.ticker(level);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (player instanceof ServerPlayer sp) sp.sendSystemMessage(Component.translatable("realms_economy.plaque.none"), true);
            return InteractionResult.SUCCESS;
        }
    }

    /** Upomienka na dome dlžníka, 1–3 pečate. Vešia ju banka; majiteľ dlhu z nej otvorí svoje úvery. */
    public static class Letter extends FinanceWallBlock {
        public static final MapCodec<Letter> CODEC = simpleCodec(Letter::new);
        public static final IntegerProperty LEVEL = IntegerProperty.create("level", 1, 3);

        public Letter(Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LEVEL, 1));
        }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, LEVEL); }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
            if (FinanceWorld.letterOwner(sp.level(), pos).equals(sp.getUUID().toString())) FinanceMenu.open(sp, FinanceMenu.Kind.LOANS, level, pos, null);
            else sp.sendSystemMessage(Component.translatable("realms_economy.finance.letter.other"), true);
            return InteractionResult.SUCCESS;
        }
    }
}
