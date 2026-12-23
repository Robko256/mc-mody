package sk.realms.economy.content;

import java.math.BigInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Blok stavebnej sady podnikov: hladká strecha, svietidlo, nábytok, okno. Stav {@code part} vyberá tvar, {@code facing} ho otočí;
 * ten istý tvar používajú všetky stavby. Na sedadlo sa dá sadnúť, svietidlá naozaj svietia.
 */
public class VenueBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Vlastnosti sa čítajú už v konštruktore predka (registrácia beží v jednom vlákne). */
    private static VenueParts.Entry building;

    private final IntegerProperty part;
    private final boolean seat;
    private final VoxelShape[][] shapes;

    private VenueBlock(VenueParts.Entry entry, Properties p) {
        super(p);
        seat = entry.role().equals("seat");
        part = (IntegerProperty) stateDefinition.getProperty("part");
        shapes = new VoxelShape[4][entry.grids().size()];
        for (int i = 0; i < entry.grids().size(); i++) {
            BigInteger g = entry.grids().get(i);
            for (int turn = 0; turn < 4; turn++, g = VenueParts.turn(g)) shapes[turn][i] = CentralBlock.shape(g);
        }
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(part, 0));
    }

    public static VenueBlock create(VenueParts.Entry entry, Properties p) {
        building = entry;
        return new VenueBlock(entry, p);
    }

    public IntegerProperty part() { return part; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, IntegerProperty.create("part", 0, Math.max(1, building.grids().size() - 1)));
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape[] own = shapes[s.getValue(FACING).get2DDataValue()];
        return own[Math.min(s.getValue(part), own.length - 1)];
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!seat) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) CentralSeat.sit(sp, pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected BlockState rotate(BlockState s, Rotation rotation) { return s.setValue(FACING, rotation.rotate(s.getValue(FACING))); }

    @Override
    protected BlockState mirror(BlockState s, Mirror mirror) { return s.rotate(mirror.getRotation(s.getValue(FACING))); }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) { return false; }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) { return true; }
}
