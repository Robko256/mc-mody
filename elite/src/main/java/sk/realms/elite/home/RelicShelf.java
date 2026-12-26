package sk.realms.elite.home;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import sk.realms.elite.world.EliteService;

/** Jedno miesto na polici: klik vezme predmet do ruky, klik s tým istým predmetom ho vráti. Stratený predmet sa na prázdnej polici zjaví znova. */
public final class RelicShelf extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty N = IntegerProperty.create("n", 0, 15);
    public static final BooleanProperty TAKEN = BooleanProperty.create("taken");
    private static final VoxelShape NORTH = Block.box(0, 0, 2, 16, 16, 14);

    public RelicShelf(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(N, 0).setValue(TAKEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, N, TAKEN); }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos at, CollisionContext c) { return Shapes.rotateHorizontal(NORTH).get(s.getValue(FACING)); }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp && EliteService.founder(sp)) touch(sp, pos, s);
        return InteractionResult.SUCCESS;
    }

    static void touch(ServerPlayer sp, BlockPos pos, BlockState s) {
        Relic r = Relic.of(s.getValue(N));
        ItemStack held = sp.getMainHandItem();
        boolean mine = held.is(HomeContent.RELIC.get(r).get());
        if (s.getValue(TAKEN) && mine) {
            // Aj s amokom vnútri: kým predmet stojí na polici, amoka nesie ďalej Argos svojou mysľou.
            if (held.has(sk.realms.elite.reign.ReignContent.LINK.get())) {
                sp.sendOverlayMessage(Component.translatable("realms_elite.relic.busy"));
                return;
            }
            held.shrink(1);
        } else if (s.getValue(TAKEN) && sp.getInventory().contains(x -> x.is(HomeContent.RELIC.get(r).get()))) {
            sp.sendOverlayMessage(Component.translatable("realms_elite.relic.hold"));
            return;
        } else {
            ItemStack one = new ItemStack(HomeContent.RELIC.get(r).get());
            if (held.isEmpty()) sp.setItemInHand(InteractionHand.MAIN_HAND, one);
            else if (!sp.getInventory().add(one)) sp.drop(one, false);
            sp.sendOverlayMessage(Component.translatable("realms_elite.relic.taken", Component.translatable("realms_elite.senti." + r.senti.key())));
        }
        boolean taken = !(s.getValue(TAKEN) && mine);
        sp.level().setBlock(pos, s.setValue(TAKEN, taken), UPDATE_ALL);
        sp.level().playSound(null, pos, taken ? SoundEvents.ITEM_FRAME_REMOVE_ITEM : SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8F, 0.8F);
    }

    @Override
    protected BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }
}
