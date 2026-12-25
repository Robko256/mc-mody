package sk.realms.economy.content;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.world.CentralBankService;

/**
 * Tvarovaný blok budovy centrálnej banky. Jeden blok = jedna rola (prepážka, schránky, regál…), stav {@code part} vyberá tvar.
 * Čo sa stane po kliknutí, rozhoduje rola ({@link Role}); bloky {@code cb_part_*} sú len ozdoba.
 */
public class CentralBlock extends Block implements EntityBlock {
    public enum Role { DECOR, BUYBACK, EXCHANGE, REGISTER, CITY, DESK, WRITING, SHELF, SEAT, BOX, GOLD, RATE, CLOCK, VAULT, DOOR }

    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    /** Vlastnosti sa čítajú už v konštruktore predka, preto ide počet tvarov cez túto premennú (registrácia beží v jednom vlákne). */
    private static @Nullable String building;

    private final String id;
    private final Role role;
    private final IntegerProperty part;
    private final List<CentralParts.Part> parts;
    private final VoxelShape[] shapes;

    private CentralBlock(String id, Role role, Properties p) {
        super(p);
        this.id = id;
        this.role = role;
        parts = CentralParts.of(id);
        part = (IntegerProperty) stateDefinition.getProperty("part");
        shapes = parts.stream().map(x -> shape(x.grid())).toArray(VoxelShape[]::new);
        BlockState s = stateDefinition.any().setValue(part, 0);
        registerDefaultState(role == Role.DOOR ? s.setValue(OPEN, false) : s);
    }

    public static CentralBlock create(String id, Role role, Properties p) {
        building = id;
        return new CentralBlock(id, role, p);
    }

    public Role role() { return role; }

    public int part(BlockState s) { return s.getValue(part); }

    /** Predmet, ktorého je blok časťou (pre spoločný obrys); {@code null} = samostatný blok. */
    public @Nullable String kind(BlockState s) { return CentralParts.kind(id, part(s)); }

    public CentralParts.@Nullable Anchor anchor(BlockState s) { return parts.get(part(s)).anchor(); }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(IntegerProperty.create("part", 0, Math.max(1, CentralParts.of(building).size() - 1)));
        if (building.equals("cb_vault_door")) builder.add(OPEN);
    }

    static VoxelShape shape(java.math.BigInteger grid) {
        if (grid.signum() == 0) return Shapes.empty();
        if (grid.bitCount() == 128) return Shapes.block();
        BitSetDiscreteVoxelShape v = new BitSetDiscreteVoxelShape(4, 8, 4);
        for (int i = 0; i < 128; i++) if (grid.testBit(i)) v.fill(i & 3, i >> 4, (i >> 2) & 3);
        double[] q = {0, .25, .5, .75, 1}, e = {0, .125, .25, .375, .5, .625, .75, .875, 1};
        return new ArrayVoxelShape(v, q, e, q) {
        };
    }

    private static final VoxelShape DISC = Block.box(0, 0, 4, 16, 16, 12);

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape own = shapes[Math.min(part(s), shapes.length - 1)];
        return role == Role.DOOR && !s.getValue(OPEN) ? Shapes.or(own, DISC) : own;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (role == Role.DECOR || role == Role.CLOCK) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) CentralBankService.use(sp, pos, role);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) { return false; }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) { return true; }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState s) {
        return part(s) < parts.size() && anchor(s) != null ? new CentralBlockEntity(pos, s) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState s, BlockEntityType<T> type) {
        if (role != Role.DOOR && (level.isClientSide() || role != Role.CLOCK && role != Role.RATE)) return null;
        return (l, pos, state, be) -> {
            if (be instanceof CentralBlockEntity c) c.tick(role);
        };
    }
}
