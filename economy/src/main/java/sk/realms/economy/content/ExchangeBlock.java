package sk.realms.economy.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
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
import sk.realms.economy.menu.ExchangeMenu;

import java.util.EnumMap;
import java.util.Map;

/**
 * Kurzová tabuľa burzy, 5×3 bloky (zakladateľ 22.12.: burza nemá byť len blok). Bridlica v orechovom a mosadznom ráme
 * so zvončekom na polici; živé ceny, graf a krízu na ňu kreslí {@code ExchangeBoardRenderer} z údajov v {@link ExchangeBlockEntity}.
 * Pri tabuli sa obchoduje hneď; na diaľku ide obchod cez makléra ({@link BrokerBookItem}).
 * <p>Model majú len časti 5, 7 a 9 (ľavé dva stĺpce, stred, pravé dva stĺpce).
 */
public class ExchangeBlock extends PanelBlock implements EntityBlock {
    public static final MapCodec<ExchangeBlock> CODEC = simpleCodec(ExchangeBlock::new);
    public static final int COLS = 5;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, COLS * ROWS - 1);
    /** Stred tabule – nesie údaje o kurzoch. */
    public static final int CENTER = 7;
    private static final Map<Direction, VoxelShape[]> SHAPES = new EnumMap<>(Direction.class);

    static {
        VoxelShape[] rows = {
                Shapes.or(Block.box(0, 4, 9, 16, 8, 16), Block.box(0, 8, 12, 16, 16, 16)),
                Block.box(0, 0, 12, 16, 16, 16),
                Shapes.or(Block.box(0, 0, 12, 16, 10, 16), Block.box(0, 10, 9, 16, 14, 16))};
        for (Direction d : Direction.Plane.HORIZONTAL) {
            VoxelShape[] turned = new VoxelShape[rows.length];
            for (int i = 0; i < rows.length; i++) turned[i] = rotate(rows[i], d);
            SHAPES.put(d, turned);
        }
    }

    public ExchangeBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected IntegerProperty part() { return PART; }

    @Override
    protected int cols() { return COLS; }

    public static BlockPos partPos(BlockPos origin, Direction facing, int part) { return partPos(origin, facing, part, COLS); }

    @Override
    protected void open(ServerPlayer player, Level level, BlockPos origin) {
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, p) -> new ExchangeMenu(id, inventory, ContainerLevelAccess.create(level, origin)),
                Component.translatable("container.realms_economy.exchange")));
        if (player.containerMenu instanceof ExchangeMenu menu) menu.sendSnapshot(player);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == CENTER ? new ExchangeBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || state.getValue(PART) != CENTER) return null;
        return (l, pos, s, be) -> {
            if (be instanceof ExchangeBlockEntity board) ExchangeBlockEntity.serverTick(l, pos, board);
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING))[state.getValue(PART) / COLS];
    }
}
