package sk.realms.civilization.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import sk.realms.civilization.menu.Place;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.HouseService;

/** Prepínateľné bloky kamenného paláca: červený lampáš, záves lóže a falošná stena. */
public class DenBlock extends HorizontalDirectionalBlock {
    public enum Use {
        /** Svieti = dom je otvorený. */ LANTERN,
        /** Zatiahnutý záves = nikto nepočuje. */ CURTAIN,
        /** Skrýša: zatvorená vyzerá ako múr. */ WALL
    }

    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    private static final VoxelShape LANTERN = Block.box(5, 0, 5, 11, 16, 11);
    private final Use use;

    public DenBlock(Properties properties, Use use) {
        super(properties);
        this.use = use;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return simpleCodec(p -> new DenBlock(p, use)); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) { return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (use == Use.LANTERN) {
            if (!HouseService.lantern(sp, pos)) CivilizationService.openBlock(sp, pos, Place.DEN);
            return InteractionResult.SUCCESS;
        }
        boolean open = !state.getValue(OPEN);
        level.setBlock(pos, state.setValue(OPEN, open), 3);
        // Stena aj záves sa hýbu celé, nie po jednom bloku.
        for (Direction d : use == Use.WALL ? new Direction[]{Direction.UP, Direction.DOWN} : new Direction[]{state.getValue(FACING).getClockWise(), state.getValue(FACING).getCounterClockWise()}) {
            BlockState next = level.getBlockState(pos.relative(d));
            if (next.is(this)) level.setBlock(pos.relative(d), next.setValue(OPEN, open), 3);
        }
        level.playSound(null, pos, use == Use.WALL ? SoundEvents.GRINDSTONE_USE : SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.5F, open ? 0.9F : 0.7F);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (use == Use.LANTERN) return LANTERN;
        Direction f = state.getValue(FACING);
        if (use == Use.CURTAIN) return f.getAxis() == Direction.Axis.Z ? Block.box(0, 0, 6, 16, 16, 10) : Block.box(6, 0, 0, 10, 16, 16);
        if (!state.getValue(OPEN)) return Shapes.block();
        return switch (f) {
            case NORTH -> Block.box(0, 0, 0, 3, 16, 16);
            case EAST -> Block.box(0, 0, 0, 16, 16, 3);
            case SOUTH -> Block.box(13, 0, 0, 16, 16, 16);
            default -> Block.box(0, 0, 13, 16, 16, 16);
        };
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return use == Use.CURTAIN ? Shapes.empty() : super.getCollisionShape(state, level, pos, context);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, OPEN); }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) { return use == Use.CURTAIN || use == Use.WALL && state.getValue(OPEN); }
}
