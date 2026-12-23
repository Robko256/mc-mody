package sk.realms.civilization.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Úzky kus pouličného vybavenia bez otočenia: hlava lampy, smerovník. */
public class StreetPartBlock extends Block {
    private final double half, height;
    private final VoxelShape shape;

    public StreetPartBlock(Properties properties, double half, double height) {
        super(properties);
        this.half = half;
        this.height = height;
        this.shape = Block.box(8 - half, 0, 8 - half, 8 + half, height, 8 + half);
    }

    @Override
    protected MapCodec<? extends Block> codec() { return simpleCodec(p -> new StreetPartBlock(p, half, height)); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return shape; }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) { return false; }
}
