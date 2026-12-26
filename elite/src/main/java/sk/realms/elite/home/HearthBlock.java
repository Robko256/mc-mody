package sk.realms.elite.home;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Polená v kozube: svietia, praskajú, nikoho nepopália a dom nezapália. */
public final class HearthBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(1, 0, 3, 15, 6, 13);

    public HearthBlock(Properties p) { super(p); }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return SHAPE; }

    @Override
    public void animateTick(BlockState s, Level level, BlockPos at, RandomSource r) {
        if (r.nextInt(24) == 0) level.playLocalSound(at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.5F + r.nextFloat() * 0.4F, 0.7F + r.nextFloat() * 0.5F, false);
    }
}
