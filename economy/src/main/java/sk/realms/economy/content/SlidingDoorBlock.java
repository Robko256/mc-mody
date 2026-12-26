package sk.realms.economy.content;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.Map;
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
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Posuvné dvere 3 × 3 (docs/economy/55): tri krídla sa samy rozostúpia, keď k nim niekto príde, a zasunú sa do steny po stranách.
 * Pohyb rieši {@link SlidingDoorEntity}; v bloku ostáva len koľajnica hore a prah dole.
 */
public class SlidingDoorBlock extends PanelBlock implements EntityBlock {
    public static final MapCodec<SlidingDoorBlock> CODEC = simpleCodec(SlidingDoorBlock::new);
    public static final int COLS = 3;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, COLS * ROWS - 1);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    private static final Map<Direction, VoxelShape[]> SHAPES = new EnumMap<>(Direction.class);

    static {
        VoxelShape[] own = {box(0, 0, 4, 16, 16, 12), box(0, 0, 4, 16, .5, 12), box(0, 13, 4, 16, 16, 12)};
        for (Direction d : Direction.Plane.HORIZONTAL) {
            VoxelShape[] turned = new VoxelShape[own.length];
            for (int i = 0; i < own.length; i++) turned[i] = rotate(own[i], d);
            SHAPES.put(d, turned);
        }
    }

    private final int rows;

    public SlidingDoorBlock(Properties p) { this(p, ROWS); }

    /** Nízke dvere majú dva bloky, koľajnicu nad nimi drží preklad. */
    public SlidingDoorBlock(Properties p, int rows) {
        super(p);
        this.rows = rows;
        registerDefaultState(defaultBlockState().setValue(OPEN, false));
    }

    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected IntegerProperty part() { return PART; }
    @Override protected int cols() { return COLS; }
    @Override public int rows() { return rows; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, PART, OPEN); }

    /** Dvere sa otvárajú samy, klik ich len popoženie. */
    @Override
    protected void open(ServerPlayer player, Level level, BlockPos origin) {
        if (level.getBlockEntity(origin) instanceof SlidingDoorEntity door) door.move(true);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape[] own = SHAPES.get(s.getValue(FACING));
        if (!s.getValue(OPEN)) return own[0];
        return switch (s.getValue(PART) / COLS) { case 0 -> own[1]; case 1 -> net.minecraft.world.phys.shapes.Shapes.empty(); default -> own[2]; };
    }

    /** Kto ide okolo, tomu sa otvoria: cesta cez ne vedie vždy. */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) { return type == PathComputationType.LAND; }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return s.getValue(PART) == origin() ? new SlidingDoorEntity(pos, s) : null; }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
        return (l, pos, state, be) -> {
            if (be instanceof SlidingDoorEntity d) d.tick();
        };
    }
}
