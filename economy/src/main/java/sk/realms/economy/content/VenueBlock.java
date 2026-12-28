package sk.realms.economy.content;

import java.math.BigInteger;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.world.FittingService;

/**
 * Blok stavebnej sady podnikov: hladká strecha, svietidlo, nábytok, okno. Stav {@code part} vyberá tvar, {@code facing} ho otočí;
 * ten istý tvar používajú všetky stavby. Čo kus robí po kliknutí, hovorí {@link Fittings}; svietidlo a kozub sa dajú zhasnúť.
 */
public class VenueBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Len svietidlo a kozub. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** Vlastnosti sa čítajú už v konštruktore predka (registrácia beží v jednom vlákne). */
    private static VenueParts.Entry building;

    private final IntegerProperty part;
    private final Map<Integer, Fittings.Kind> kinds;
    private final VoxelShape[][] shapes;

    /** Zárubňa cez celú výšku: mriežka by jej dala hrúbku štvrť bloku a hráč (0,6) by polblokovým otvorom neprešiel. */
    private static final BigInteger JAMBS_X = new BigInteger("9".repeat(32), 16), JAMBS_Z = new BigInteger("f00f".repeat(8), 16);
    private static final VoxelShape FRAME_X = Shapes.or(box(0, 0, 0, 1.6, 16, 16), box(14.4, 0, 0, 16, 16, 16)), FRAME_Z = Shapes.or(box(0, 0, 0, 16, 16, 1.6), box(0, 0, 14.4, 16, 16, 16));

    private static VoxelShape shape(BigInteger grid) { return grid.equals(JAMBS_X) ? FRAME_X : grid.equals(JAMBS_Z) ? FRAME_Z : CentralBlock.shape(grid); }

    private VenueBlock(VenueParts.Entry entry, Properties p) {
        super(p);
        kinds = Fittings.of(entry.id());
        part = (IntegerProperty) stateDefinition.getProperty("part");
        shapes = new VoxelShape[4][entry.grids().size()];
        for (int i = 0; i < entry.grids().size(); i++) {
            BigInteger g = entry.grids().get(i);
            for (int turn = 0; turn < 4; turn++, g = VenueParts.turn(g)) shapes[turn][i] = shape(g);
        }
        BlockState s = stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(part, 0);
        registerDefaultState(s.hasProperty(LIT) ? s.setValue(LIT, true) : s);
    }

    public static VenueBlock create(VenueParts.Entry entry, Properties p) {
        building = entry;
        return new VenueBlock(entry, p);
    }

    public IntegerProperty part() { return part; }

    public Fittings.@Nullable Kind kind(BlockState s) { return kinds.get(s.getValue(part)); }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, IntegerProperty.create("part", 0, Math.max(1, building.grids().size() - 1)));
        if (building.light() > 0) builder.add(LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape[] own = shapes[s.getValue(FACING).get2DDataValue()];
        return own[Math.min(s.getValue(part), own.length - 1)];
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        Fittings.Kind kind = kind(s);
        if (kind == null) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) FittingService.use(sp, pos, s, kind);
        return InteractionResult.SUCCESS;
    }

    /** Predmet z viacerých buniek zmizne celý, nie po kúskoch (docs/economy/61). */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState s, Player player) {
        if (!level.isClientSide()) for (BlockPos q : Pieces.cells(level, pos, s)) if (!q.equals(pos)) level.destroyBlock(q, false, player);
        return super.playerWillDestroy(level, pos, s, player);
    }

    /** Rozbitý regál alebo sejf vydá, čo v ňom bolo. */
    @Override
    protected void affectNeighborsAfterRemoval(BlockState s, ServerLevel level, BlockPos pos, boolean movedByPiston) { FittingService.removed(level, pos, s); }

    @Override
    protected BlockState rotate(BlockState s, Rotation rotation) { return s.setValue(FACING, rotation.rotate(s.getValue(FACING))); }

    @Override
    protected BlockState mirror(BlockState s, Mirror mirror) { return s.rotate(mirror.getRotation(s.getValue(FACING))); }

    @Override
    protected boolean isPathfindable(BlockState s, PathComputationType type) {
        VoxelShape[] own = shapes[0];
        return own[Math.min(s.getValue(part), own.length - 1)].isEmpty();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) { return true; }
}
