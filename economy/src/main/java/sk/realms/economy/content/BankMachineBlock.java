package sk.realms.economy.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.menu.BankMenu;

/**
 * Prepážka (pobočka) alebo bankomat Mestskej banky. Blok nemá inventár ani vlastný stav – všetko je v účtovnej
 * knihe a v záznamoch banky, takže rozbitie ani výbuch nič nezmení.
 */
public class BankMachineBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<BankMachineBlock> BRANCH_CODEC = simpleCodec(p -> new BankMachineBlock(BankMenu.Mode.BRANCH, p));
    public static final MapCodec<BankMachineBlock> ATM_CODEC = simpleCodec(p -> new BankMachineBlock(BankMenu.Mode.ATM, p));
    private static final VoxelShape BRANCH_SHAPE = Block.box(0, 0, 0, 16, 15, 16);
    private static final VoxelShape ATM_SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    private final BankMenu.Mode mode;

    public BankMachineBlock(BankMenu.Mode mode, Properties properties) {
        super(properties);
        this.mode = mode;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public BankMenu.Mode mode() { return mode; }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return mode == BankMenu.Mode.ATM ? ATM_CODEC : BRANCH_CODEC;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.openMenu(state.getMenuProvider(level, pos));
            if (serverPlayer.containerMenu instanceof BankMenu menu) menu.sendSnapshot(serverPlayer);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected @Nullable MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        Component title = Component.translatable(mode == BankMenu.Mode.ATM ? "container.realms_economy.atm" : "container.realms_economy.bank_counter");
        return new SimpleMenuProvider((id, inventory, player) -> new BankMenu(mode, id, inventory, ContainerLevelAccess.create(level, pos)), title);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return mode == BankMenu.Mode.ATM ? ATM_SHAPE : BRANCH_SHAPE;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
