package sk.realms.economy.content;

import com.mojang.serialization.MapCodec;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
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
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.menu.FinanceMenu;

/**
 * Veľké bloky míľnika 2 (docs/economy/31): mapový stôl poisťovne, strom holdingu, trezor za portrétom, kartotéka
 * registra, tabuľa, voz a smerovník obchodnej stanice. Model nesie jedna stredná časť, ostatné sú len tvar na klikanie.
 */
public abstract class FinancePanel extends PanelBlock implements EntityBlock {
    public static final IntegerProperty PART20 = IntegerProperty.create("part", 0, 19);
    public static final IntegerProperty PART9 = IntegerProperty.create("part", 0, 8);
    public static final IntegerProperty PART3 = IntegerProperty.create("part", 0, 2);
    public static final IntegerProperty PART2 = IntegerProperty.create("part", 0, 1);
    /** Konár stromu: 0 holý (bez dcéry), 1 darí sa, 2 prerába, 3 suchý (bez peňazí). Má zmysel len na častiach s konárom. */
    public static final IntegerProperty LEAF = IntegerProperty.create("leaf", 0, 3);
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    public static final BooleanProperty HOME = BooleanProperty.create("home");
    /** Časti stromu s konármi v poradí dcér. */
    public static final int[] BRANCHES = {6, 8, 11, 13, 5, 9, 10, 14};

    private final FinanceMenu.Kind kind;

    protected FinancePanel(Properties properties, FinanceMenu.Kind kind) {
        super(properties);
        this.kind = kind;
    }

    @Override
    protected int cols() { return 3; }

    @Override
    protected void open(ServerPlayer player, Level level, BlockPos origin) {
        FinanceMenu.open(player, kind, level, origin, null);
    }

    /** Časť, ktorá nesie údaje (majiteľ, text tabule); −1 = blok žiadne nemá. */
    protected int dataPart() { return -1; }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return dataPart() >= 0 && state.getValue(part()) == dataPart() ? new FinanceBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return FinanceBlockEntity.ticker(level);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (dataPart() >= 0 && by instanceof Player p
                && level.getBlockEntity(partPos(pos, state.getValue(FACING), dataPart(), cols())) instanceof FinanceBlockEntity be) {
            be.setOwner(p.getUUID().toString());
        }
    }

    /** Pozícia časti (pre testy, snímky a živé časti stromu). */
    public BlockPos pos(BlockPos origin, Direction facing, int part) { return partPos(origin, facing, part, cols()); }

    protected VoxelShape shape(int part, Direction facing) { return Block.box(0, 0, 0, 16, 16, 16); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state.getValue(part()), state.getValue(FACING));
    }

    private static <B extends HorizontalDirectionalBlock> MapCodec<B> codecOf(Function<Properties, B> f) { return simpleCodec(f); }

    /** Mapový stôl poisťovne, 3×1. */
    public static class Table extends FinancePanel {
        public static final MapCodec<Table> CODEC = codecOf(Table::new);
        private static final VoxelShape TOP = Block.box(0, 0, 0, 16, 16, 16);

        public Table(Properties p) { super(p, FinanceMenu.Kind.INSURANCE); }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
        @Override protected IntegerProperty part() { return PART3; }
        @Override protected int rows() { return 1; }
        @Override protected VoxelShape shape(int part, Direction facing) { return TOP; }
    }

    /** Kartotéka úverového registra, 3×3. */
    public static class Cabinet extends FinancePanel {
        public static final MapCodec<Cabinet> CODEC = codecOf(Cabinet::new);

        public Cabinet(Properties p) { super(p, FinanceMenu.Kind.REGISTER); }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
        @Override protected IntegerProperty part() { return PART9; }
    }

    /** Zlatý strom holdingu, 5×4; konáre s erbom ukazujú, ako sa darí prvým ôsmim dcéram majiteľa stromu. */
    public static class Tree extends FinancePanel {
        public static final MapCodec<Tree> CODEC = codecOf(Tree::new);

        public Tree(Properties p) {
            super(p, FinanceMenu.Kind.HOLDING);
            registerDefaultState(defaultBlockState().setValue(LEAF, 0));
        }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
        @Override protected IntegerProperty part() { return PART20; }
        @Override protected int cols() { return 5; }
        @Override protected int rows() { return 4; }
        @Override protected int dataPart() { return 7; }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(LEAF);
        }

        @Override
        protected VoxelShape shape(int part, Direction facing) {
            int col = part % 5, row = part / 5;
            if (row == 0) return col == 2 ? Block.box(0, 0, 0, 16, 12, 16) : net.minecraft.world.phys.shapes.Shapes.empty();
            return col == 2 && row < 3 ? Block.box(4, 0, 4, 12, 16, 12) : Block.box(1, 0, 3, 15, 16, 13);
        }
    }

    /** Portrét zakladateľa s trezorom, 1×2. Pri otvorenom okne je odklopený. */
    public static class Portrait extends FinancePanel {
        public static final MapCodec<Portrait> CODEC = codecOf(Portrait::new);
        private static final VoxelShape THIN = Block.box(0, 0, 12, 16, 16, 16);

        public Portrait(Properties p) {
            super(p, FinanceMenu.Kind.PORTRAIT);
            registerDefaultState(defaultBlockState().setValue(OPEN, false));
        }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
        @Override protected IntegerProperty part() { return PART2; }
        @Override protected int cols() { return 1; }
        @Override protected int rows() { return 2; }
        @Override protected VoxelShape shape(int part, Direction facing) { return rotate(THIN, facing); }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(OPEN);
        }

        @Override
        protected void open(ServerPlayer player, Level level, BlockPos origin) {
            setOpen(level, origin, true);
            super.open(player, level, origin);
        }

        public static void setOpen(Level level, BlockPos origin, boolean open) {
            for (BlockPos p : new BlockPos[]{origin, origin.above()}) {
                BlockState s = level.getBlockState(p);
                if (s.getBlock() instanceof Portrait && s.getValue(OPEN) != open) level.setBlock(p, s.setValue(OPEN, open), Block.UPDATE_CLIENTS);
            }
            level.playSound(null, origin, open ? net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_OPEN : net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_CLOSE,
                    net.minecraft.sounds.SoundSource.BLOCKS, 0.5F, 0.9F);
        }
    }

    /** Tabuľa príchodov obchodnej stanice, 3×3; text kreslí klient. */
    public static class TradeBoard extends FinancePanel {
        public static final MapCodec<TradeBoard> CODEC = codecOf(TradeBoard::new);
        private static final VoxelShape THIN = Block.box(0, 0, 8, 16, 16, 16);

        public TradeBoard(Properties p) { super(p, FinanceMenu.Kind.TRADE); }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
        @Override protected IntegerProperty part() { return PART9; }
        @Override protected int dataPart() { return 4; }
        @Override protected VoxelShape shape(int part, Direction facing) { return rotate(THIN, facing); }
    }

    /** Obchodný voz, 3×3. Keď je na ceste, na mieste ostanú len debny a nakladacia rampa. */
    public static class Cart extends FinancePanel {
        public static final MapCodec<Cart> CODEC = codecOf(Cart::new);
        private static final VoxelShape EMPTY_SPOT = Block.box(0, 0, 0, 16, 4, 16);

        public Cart(Properties p) {
            super(p, FinanceMenu.Kind.TRADE);
            registerDefaultState(defaultBlockState().setValue(HOME, true));
        }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
        @Override protected IntegerProperty part() { return PART9; }
        @Override protected int dataPart() { return 4; }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(HOME);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            if (state.getValue(HOME)) return super.getShape(state, level, pos, context);
            return state.getValue(PART9) < 3 ? EMPTY_SPOT : net.minecraft.world.phys.shapes.Shapes.empty();
        }
    }

    /** Smerovník do cudzích miest, 1×3. */
    public static class Signpost extends FinancePanel {
        public static final MapCodec<Signpost> CODEC = codecOf(Signpost::new);
        private static final VoxelShape POST = Block.box(5, 0, 5, 11, 16, 11);

        public Signpost(Properties p) { super(p, FinanceMenu.Kind.TRADE); }

        @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
        @Override protected IntegerProperty part() { return PART3; }
        @Override protected int dataPart() { return 1; }
        @Override protected int cols() { return 1; }
        @Override protected VoxelShape shape(int part, Direction facing) { return POST; }
    }
}
