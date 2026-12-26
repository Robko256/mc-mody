package sk.realms.economy.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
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
import sk.realms.economy.menu.CommerceMenu;

/** Bloky míľnika 3 (docs/economy/33): pult predajne, brána súkromného trhoviska a zmluvný stôl. Model nesie stredná časť. */
public abstract class CommercePanel extends PanelBlock implements EntityBlock {
    /** Poloha časti v svete (pre testy a scénu snímok). */

    private final CommerceMenu.Kind kind;

    protected CommercePanel(Properties properties, CommerceMenu.Kind kind) {
        super(properties);
        this.kind = kind;
    }

    @Override protected int cols() { return 3; }

    @Override
    protected void open(ServerPlayer player, Level level, BlockPos origin) { CommerceMenu.open(player, kind, level, origin); }

    /** Časť, ktorá nesie model a údaje. */
    protected abstract int dataPart();

    public BlockPos dataPos(BlockPos origin, Direction facing) { return partPos(origin, facing, dataPart(), cols()); }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(part()) == dataPart() ? new CommerceBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) { return CommerceBlockEntity.ticker(level); }

    /** Nízky trojblok: pult a stôl. */
    private abstract static class Low extends CommercePanel {
        private final VoxelShape shape;

        Low(Properties p, CommerceMenu.Kind kind, int height) {
            super(p, kind);
            shape = Block.box(0, 0, 0, 16, height, 16);
        }

        @Override protected IntegerProperty part() { return FinancePanel.PART3; }
        @Override protected int rows() { return 1; }
        @Override protected int dataPart() { return 1; }
        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return shape; }
    }

    /** Pult predajne, 3×1. */
    public static class Counter extends Low {
        public static final MapCodec<Counter> CODEC = simpleCodec(Counter::new);

        public Counter(Properties p) { super(p, CommerceMenu.Kind.SHOP, 16); }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    }

    /** Zmluvný stôl, 3×1. */
    public static class DealTable extends Low {
        public static final MapCodec<DealTable> CODEC = simpleCodec(DealTable::new);

        public DealTable(Properties p) { super(p, CommerceMenu.Kind.DEAL, 16); }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    }

    /** Cenová tabuľa na ulici, 1×2: ukazuje štyri veci najbližšieho podniku a ich dnešné ceny. */
    public static class PriceBoard extends CommercePanel {
        public static final MapCodec<PriceBoard> CODEC = simpleCodec(PriceBoard::new);
        public static final IntegerProperty PART2 = IntegerProperty.create("part", 0, 1);
        private static final VoxelShape SHAPE = Block.box(0, 0, 5, 16, 16, 11);

        public PriceBoard(Properties p) { super(p, CommerceMenu.Kind.SHOP); }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
        @Override protected IntegerProperty part() { return PART2; }
        @Override protected int cols() { return 1; }
        @Override protected int rows() { return 2; }
        @Override protected int dataPart() { return 0; }
        /** Tabuľa sa len číta; ceny sa menia pri pulte. */
        @Override protected void open(ServerPlayer player, Level level, BlockPos origin) { player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("realms_economy.price_board.hint")); }
        @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return rotate(SHAPE, state.getValue(FACING)); }
    }

    /** Brána trhoviska, 7×5; prejde sa ňou celým stredom medzi stĺpmi. */
    public static class Gate extends CommercePanel {
        public static final MapCodec<Gate> CODEC = simpleCodec(Gate::new);
        public static final IntegerProperty PART35 = IntegerProperty.create("part", 0, 34);
        private static final VoxelShape POST_LEFT = Block.box(3, 0, 1, 15, 16, 15), POST_RIGHT = Block.box(1, 0, 1, 13, 16, 15),
                BEAM_LOW = Block.box(0, 9, 1, 16, 16, 15), BEAM = Block.box(0, 0, 0, 16, 15, 16);

        public Gate(Properties p) { super(p, CommerceMenu.Kind.MARKETPLACE); }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
        @Override protected IntegerProperty part() { return PART35; }
        @Override protected int cols() { return 7; }
        @Override protected int rows() { return 5; }
        @Override protected int dataPart() { return 31; }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            int p = state.getValue(part());
            int col = p % 7, row = p / 7;
            if (row == 4) return rotate(BEAM, state.getValue(FACING));
            if (col == 0 || col == 6) return rotate(col == 0 ? POST_LEFT : POST_RIGHT, state.getValue(FACING));
            return row == 3 ? rotate(BEAM_LOW, state.getValue(FACING)) : Shapes.empty();
        }
    }
}
