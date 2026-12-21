package sk.realms.economy.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.menu.BankMenu;

/**
 * Bankomat banky hráča: rovnaký dvojblok ako bankomat Mestskej banky, ale patrí do siete banky hráča (karta
 * tejto banky). Odkaz na banku je v spodnej polovici.
 */
public class PlayerBankAtmBlock extends AtmBlock implements EntityBlock {
    public static final MapCodec<PlayerBankAtmBlock> CODEC = simpleCodec(PlayerBankAtmBlock::new);

    public PlayerBankAtmBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new BankLinkBlockEntity(pos, state) : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        PlayerBankLinks.linkOnPlace(level, pos, by);
    }

    /** Postaví celý bankomat banky hráča (testy, scenár snímok). */
    public static void placeAt(Level level, BlockPos lower, Direction facing, String bankId, String name) {
        BlockState state = EconomyContent.PLAYER_BANK_ATM.get().defaultBlockState().setValue(FACING, facing);
        level.setBlock(lower, state.setValue(HALF, DoubleBlockHalf.LOWER), Block.UPDATE_ALL);
        level.setBlock(lower.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        PlayerBankLinks.linkDirect(level, lower, bankId, name);
    }

    private static @Nullable BankLinkBlockEntity link(Level level, BlockPos pos, BlockState state) {
        BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        return level.getBlockEntity(lower) instanceof BankLinkBlockEntity be ? be : null;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            BankLinkBlockEntity be = link(level, pos, state);
            if (be == null) return InteractionResult.SUCCESS;
            sp.openMenu(state.getMenuProvider(level, pos));
            if (sp.containerMenu instanceof BankMenu menu) {
                menu.setNetworkBank(be.bankId());
                menu.sendSnapshot(sp);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected @Nullable MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        BankLinkBlockEntity be = link(level, pos, state);
        Component title = be == null || be.bankName().isEmpty()
                ? Component.translatable("container.realms_economy.atm")
                : Component.translatable("container.realms_economy.player_bank_atm", be.bankName());
        return new SimpleMenuProvider((id, inventory, p) -> new BankMenu(BankMenu.Mode.ATM, id, inventory, ContainerLevelAccess.create(level, pos)), title);
    }
}
