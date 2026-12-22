package sk.realms.economy.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import sk.realms.economy.world.CapitalService;

/** Páska s červenou pečaťou pred dverami dlžníka. Dvere sa dajú ďalej používať, do domu ani do truhlíc exekútor nesmie. */
public class SealBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<SealBlock> CODEC = simpleCodec(SealBlock::new);
    private static final VoxelShape SHAPE = Block.box(0, 4, 13, 16, 16, 16);

    public SealBlock(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext c) { return PanelBlock.rotate(SHAPE, s.getValue(FACING)); }
    @Override protected boolean canSurvive(BlockState s, LevelReader level, BlockPos pos) { return level.getBlockState(pos.relative(s.getValue(FACING).getOpposite())).getBlock() instanceof DoorBlock; }

    @Override
    protected BlockState updateShape(BlockState s, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir, BlockPos at, BlockState next, RandomSource random) {
        return canSurvive(s, level, pos) ? super.updateShape(s, level, ticks, pos, dir, at, next, random) : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        // Klik na pásku otvorí dvere za ňou; v podrepe sa dá pečať prečítať.
        if (player.isShiftKeyDown()) {
            if (player instanceof ServerPlayer sp) sp.sendSystemMessage(CapitalService.readSeal(sp, level, pos));
            return InteractionResult.SUCCESS;
        }
        BlockPos door = pos.relative(state.getValue(FACING).getOpposite());
        BlockState d = level.getBlockState(door);
        if (d.getBlock() instanceof DoorBlock b && b.type().canOpenByHand()) {
            b.setOpen(player, level, d, door, !b.isOpen(d));
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
