package sk.realms.elite.dimen;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Priestorová kotva: v okruhu {@link Dimen#ANCHOR} blokov nikto neskočí a brány nefungujú. Kúpi alebo vyrobí si ju ktokoľvek. */
public class AnchorBlock extends Block implements EntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(box(1, 0, 1, 15, 2, 15), box(4, 2, 4, 12, 20, 12));

    public AnchorBlock(Properties properties) { super(properties); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (level instanceof ServerLevel sl && !old.is(this)) DimenService.anchor(sl, pos, true);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved) { DimenService.anchor(level, pos, false); }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new Body(pos, state); }

    /** Bez údajov; drží len kresbu prstenca. */
    public static class Body extends BlockEntity {
        public Body(BlockPos pos, BlockState state) { super(DimenContent.ANCHOR_BE.get(), pos, state); }
    }
}
