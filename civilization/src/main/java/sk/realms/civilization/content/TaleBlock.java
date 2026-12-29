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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Vec, ktorá v dome niečo prezrádza (docs/civilization/41, modely {@code tools/art/civ/bloky_pribeh.py}). Čo hráč zistí, určuje {@code world/TaleService}. */
public class TaleBlock extends HorizontalDirectionalBlock {
    /** Obrys pre pohľad na sever: x0, y0, z0, x1, y1, z1. */
    private final double[] box;

    public TaleBlock(Properties properties, double[] box) {
        super(properties);
        this.box = box;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return simpleCodec(p -> new TaleBlock(p, box)); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) { return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        double[] b = box;
        return switch (state.getValue(FACING)) {
            case SOUTH -> Block.box(16 - b[3], b[1], 16 - b[5], 16 - b[0], b[4], 16 - b[2]);
            case EAST -> Block.box(16 - b[5], b[1], b[0], 16 - b[2], b[4], b[3]);
            case WEST -> Block.box(b[2], b[1], 16 - b[3], b[5], b[4], 16 - b[0]);
            default -> Block.box(b[0], b[1], b[2], b[3], b[4], b[5]);
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) { return false; }

    /** Prestretý tanier: plný, alebo dojedený. Leží na stole pod sebou. */
    public static final class Setting extends TaleBlock {
        public static final BooleanProperty FULL = BooleanProperty.create("full");
        private static final double[] BOX = {1, 0, 1, 15, 3, 14};

        public Setting(Properties properties) {
            super(properties, BOX);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FULL, true));
        }

        @Override
        protected MapCodec<Setting> codec() { return simpleCodec(Setting::new); }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(FULL);
        }
    }
}
