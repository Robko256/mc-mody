package sk.realms.economy.dev;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Skúšobná pokladnička (12×9×10 px). Len dekoratívny blok bez inventára. */
public class DevStrongboxBlock extends Block {
    public static final MapCodec<DevStrongboxBlock> CODEC = simpleCodec(DevStrongboxBlock::new);
    private static final VoxelShape SHAPE = Block.box(2, 0, 3, 14, 9, 13);

    public DevStrongboxBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
