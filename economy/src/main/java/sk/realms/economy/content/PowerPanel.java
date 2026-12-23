package sk.realms.economy.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.menu.PowerMenu;
import sk.realms.economy.world.PowerService;

/** Bloky míľnika 4 (docs/economy/34): tlačiarenský lis, stánok s novinami, plagátová tabuľa, holubník a šachový stôl. */
public abstract class PowerPanel extends PanelBlock implements EntityBlock {
    protected PowerPanel(Properties properties) { super(properties); }

    @Override protected int cols() { return 3; }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return state.getValue(part()) == origin() ? new PowerBlockEntity(pos, state) : null; }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) { return PowerBlockEntity.ticker(level); }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (level instanceof ServerLevel sl && by instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof PowerBlockEntity be) PowerService.placed(sp, sl, pos, be);
    }

    protected abstract VoxelShape shape(int col, int row);

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int p = state.getValue(part());
        return rotate(shape(p % cols(), p / cols()), state.getValue(FACING));
    }

    /** Lis a stánok: vysoké štyri bloky, plné okrem vrchnej časti. */
    private abstract static class Big extends PowerPanel {
        static final IntegerProperty PART12 = IntegerProperty.create("part", 0, 11);
        private static final VoxelShape TOP = Block.box(0, 0, 0, 16, 14, 16);

        Big(Properties p) { super(p); }

        @Override protected IntegerProperty part() { return PART12; }
        @Override protected int rows() { return 4; }
        @Override protected VoxelShape shape(int col, int row) { return row == 3 ? TOP : Shapes.block(); }
    }

    public static class Press extends Big {
        public static final MapCodec<Press> CODEC = simpleCodec(Press::new);

        public Press(Properties p) { super(p); }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
        @Override protected void open(ServerPlayer player, Level level, BlockPos origin) { PowerMenu.open(player, PowerMenu.Kind.PRESS, level, origin, ""); }
    }

    /** Stánok predáva noviny; vydavateľ ho v podrepe priradí svojim alebo pustí. */
    public static class Stand extends Big {
        public static final MapCodec<Stand> CODEC = simpleCodec(Stand::new);

        public Stand(Properties p) { super(p); }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

        @Override
        protected void open(ServerPlayer player, Level level, BlockPos origin) {
            if (player.isShiftKeyDown()) PowerService.assign(player, level, origin, false);
            else PowerMenu.open(player, PowerMenu.Kind.READ, level, origin, "");
        }
    }

    public static class Posters extends PowerPanel {
        public static final MapCodec<Posters> CODEC = simpleCodec(Posters::new);
        private static final VoxelShape BOARD = Block.box(0, 0, 4, 16, 16, 13);

        public Posters(Properties p) { super(p); }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
        @Override protected IntegerProperty part() { return FinancePanel.PART9; }
        @Override protected VoxelShape shape(int col, int row) { return BOARD; }

        @Override
        protected void open(ServerPlayer player, Level level, BlockPos origin) {
            if (player.isShiftKeyDown()) PowerService.assign(player, level, origin, true);
            else PowerService.aboutBoard(player, level, origin);
        }
    }

    /** Holubník stojí na jednom stĺpe, popod búdu sa dá prejsť. */
    public static class Dovecote extends PowerPanel {
        public static final MapCodec<Dovecote> CODEC = simpleCodec(Dovecote::new);
        static final IntegerProperty PART15 = IntegerProperty.create("part", 0, 14);
        private static final VoxelShape POLE = Block.box(3, 0, 3, 13, 16, 13);

        public Dovecote(Properties p) { super(p); }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
        @Override protected IntegerProperty part() { return PART15; }
        @Override protected int rows() { return 5; }
        @Override protected VoxelShape shape(int col, int row) { return row > 1 ? Shapes.block() : col == 1 ? POLE : Shapes.empty(); }
        @Override protected void open(ServerPlayer player, Level level, BlockPos origin) { PowerService.aboutDovecote(player, level, origin); }
    }

    /** Šachový stôl: doska je tri bloky široká aj hlboká, preto potrebuje voľné miesto pred sebou aj za sebou. */
    public static class Chess extends PowerPanel {
        public static final MapCodec<Chess> CODEC = simpleCodec(Chess::new);
        private static final VoxelShape TABLE = Block.box(0, 0, -15, 16, 20, 31);

        public Chess(Properties p) { super(p); }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
        @Override protected IntegerProperty part() { return FinancePanel.PART3; }
        @Override protected int rows() { return 1; }
        @Override protected VoxelShape shape(int col, int row) { return TABLE; }
        @Override protected void open(ServerPlayer player, Level level, BlockPos origin) { PowerMenu.open(player, PowerMenu.Kind.CHESS, level, origin, ""); }

        @Override
        public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
            BlockState s = super.getStateForPlacement(context);
            if (s == null) return null;
            Direction facing = s.getValue(FACING);
            for (int part = 0; part < parts(); part++) {
                for (int d = -1; d <= 1; d += 2) {
                    if (!context.getLevel().getBlockState(partPos(context.getClickedPos(), facing, part, cols()).relative(facing, d)).canBeReplaced(context)) return null;
                }
            }
            return s;
        }
    }
}
