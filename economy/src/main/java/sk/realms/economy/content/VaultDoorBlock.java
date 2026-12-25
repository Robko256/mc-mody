package sk.realms.economy.content;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.world.VaultService;

/**
 * Trezorové dvere 3 × 3 (docs/economy/54): okrúhle krídlo, ktoré pustí majiteľa, vybraných ľudí a toho, kto pozná kód.
 * {@link #OPEN} platí, až keď je krídlo celé otvorené; pohyb rieši {@link VaultEntity}, práva a stráženie {@link VaultService}.
 */
public class VaultDoorBlock extends PanelBlock implements EntityBlock {
    public static final MapCodec<VaultDoorBlock> CODEC = simpleCodec(VaultDoorBlock::new);
    public static final int COLS = 3;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, COLS * ROWS - 1);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    private static final Map<Direction, VoxelShape[]> SHAPES = new EnumMap<>(Direction.class);

    static {
        VoxelShape[] own = {box(0, 0, 2, 16, 16, 14), box(0, 0, 3, 16, 6, 13), box(0, 13, 3, 16, 16, 13)};
        for (Direction d : Direction.Plane.HORIZONTAL) {
            VoxelShape[] turned = new VoxelShape[own.length];
            for (int i = 0; i < own.length; i++) turned[i] = rotate(own[i], d);
            SHAPES.put(d, turned);
        }
    }

    public VaultDoorBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(OPEN, false));
    }

    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected IntegerProperty part() { return PART; }
    @Override protected int cols() { return COLS; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, PART, OPEN); }

    @Override
    protected void open(ServerPlayer player, Level level, BlockPos origin) { VaultService.use(player, origin); }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (by instanceof ServerPlayer p) VaultService.placed(p, pos);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape[] own = SHAPES.get(s.getValue(FACING));
        int part = s.getValue(PART);
        if (!s.getValue(OPEN) || part % COLS != 1) return own[0];
        return switch (part / COLS) { case 0 -> own[1]; case 1 -> net.minecraft.world.phys.shapes.Shapes.empty(); default -> own[2]; };
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState s, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        if (s.getValue(PART) == origin()) VaultService.removed(level, pos);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return s.getValue(PART) == origin() ? new VaultEntity(pos, s) : null; }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
        return (l, pos, state, be) -> {
            if (be instanceof VaultEntity v) v.tick();
        };
    }
}
