package sk.realms.civilization.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Stĺp lampy: najnižší kus má pätku, ďalšie nadväzujú. */
public class StreetPostBlock extends StreetPartBlock {
    public static final BooleanProperty BASE = BooleanProperty.create("base");

    public StreetPostBlock(Properties properties) {
        super(properties, 2, 16);
        registerDefaultState(stateDefinition.any().setValue(BASE, true));
    }

    @Override
    protected MapCodec<? extends Block> codec() { return simpleCodec(StreetPostBlock::new); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(BASE, !c.getLevel().getBlockState(c.getClickedPos().below()).is(this)); }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction side, BlockPos other, BlockState now, RandomSource random) {
        return side == Direction.DOWN ? state.setValue(BASE, !now.is(this)) : state;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(BASE); }
}
