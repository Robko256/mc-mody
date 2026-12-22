package sk.realms.economy.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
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
import sk.realms.economy.menu.CapitalMenu;
import sk.realms.economy.world.CapitalService;

/**
 * Bloky míľnika 5 (docs/economy/35): presýpacie hodiny private equity, váhy hedge fondu, mýtna závora infraštruktúry a úradný stôl.
 * Blok patrí firme; majiteľ ho v podrepe prepne na inú svoju firmu.
 */
public abstract class CapitalPanel extends PanelBlock implements EntityBlock {
    protected CapitalPanel(Properties properties) { super(properties); }

    @Override protected int cols() { return 3; }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return state.getValue(part()) == origin() ? new CapitalBlockEntity(pos, state) : null; }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) { return CapitalBlockEntity.ticker(level); }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (level instanceof ServerLevel sl && by instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof CapitalBlockEntity be) CapitalService.placed(sp, sl, be);
    }

    @Override
    protected void open(ServerPlayer player, Level level, BlockPos origin) {
        if (player.isShiftKeyDown()) CapitalService.switchCompany(player, level, origin);
        else CapitalService.open(player, level, origin);
    }

    protected abstract VoxelShape shape(int col, int row);

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int p = state.getValue(part());
        return rotate(shape(p % cols(), p / cols()), state.getValue(FACING));
    }

    public static class Hourglass extends CapitalPanel {
        public static final MapCodec<Hourglass> CODEC = simpleCodec(Hourglass::new);
        private static final IntegerProperty PART = IntegerProperty.create("part", 0, 11);
        private static final VoxelShape SIDE_L = Block.box(5, 0, 0, 16, 16, 16), SIDE_R = Block.box(0, 0, 0, 11, 16, 16);

        public Hourglass(Properties p) { super(p); }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
        @Override protected IntegerProperty part() { return PART; }
        @Override protected int rows() { return 4; }
        @Override protected VoxelShape shape(int col, int row) { return row == 3 ? col == 1 ? Block.box(0, 0, 0, 16, 9, 16) : Shapes.empty() : col == 0 ? SIDE_L : col == 2 ? SIDE_R : Shapes.block(); }
    }

    /** Váhy sú päť blokov široké a vysoké; prejsť sa dá popod misky, pevný je len podstavec a stĺp. */
    public static class Scales extends CapitalPanel {
        public static final MapCodec<Scales> CODEC = simpleCodec(Scales::new);
        private static final IntegerProperty PART = IntegerProperty.create("part", 0, 24);
        private static final VoxelShape BASE = Block.box(0, 0, 0, 16, 9, 16), POLE = Block.box(5, 0, 5, 11, 16, 11), PAN = Block.box(0, 4, 0, 16, 12, 16);

        public Scales(Properties p) { super(p); }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
        @Override protected IntegerProperty part() { return PART; }
        @Override protected int cols() { return 5; }
        @Override protected int rows() { return 5; }

        @Override
        protected VoxelShape shape(int col, int row) {
            if (col == 2) return row == 0 ? Shapes.or(BASE, POLE) : POLE;
            return row == 0 ? col == 1 || col == 3 ? Block.box(col == 1 ? 10 : 0, 0, 0, col == 1 ? 16 : 6, 5, 16) : Shapes.empty() : row == (col < 2 ? 2 : 1) ? PAN : Shapes.empty();
        }
    }

    /** Závora: pevný je len stĺpik s pokladničkou, ramenom vozy aj hráči prejdú. */
    public static class Toll extends CapitalPanel {
        public static final MapCodec<Toll> CODEC = simpleCodec(Toll::new);
        private static final VoxelShape BOX = Block.box(3, 0, 1, 15, 16, 15), LAMP = Block.box(4, 0, 3, 14, 5, 13), ARM = Block.box(0, 0, 5, 16, 7, 11);

        public Toll(Properties p) { super(p); }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
        @Override protected IntegerProperty part() { return FinancePanel.PART9; }
        @Override protected VoxelShape shape(int col, int row) { return col == 2 ? row == 2 ? LAMP : BOX : row == 1 ? col == 1 ? Block.box(0, 0, 5, 16, 16, 11) : ARM : col == 0 && row == 0 ? Block.box(0, 0, 6, 5, 16, 10) : Shapes.empty(); }

        @Override
        protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return state.getValue(part()) % cols() == 2 ? getShape(state, level, pos, context) : Shapes.empty();
        }
    }

    /** Úradný stôl nebankovky, exekútora alebo audítora; bez firmy je to mestská služba auditu. */
    public static class Desk extends CapitalPanel {
        public static final MapCodec<Desk> CODEC = simpleCodec(Desk::new);
        private static final VoxelShape TABLE = Shapes.or(Block.box(0, 15, 0, 16, 16, 16), Block.box(1, 0, 0, 15, 15, 16)), SIGN = Block.box(0, 0, 9, 16, 16, 13);

        public Desk(Properties p) { super(p); }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
        @Override protected IntegerProperty part() { return FinancePanel.PART9; }
        @Override protected VoxelShape shape(int col, int row) { return row == 0 ? TABLE : row == 1 ? SIGN : Block.box(0, 0, 9, 16, 12, 13); }
    }
}
