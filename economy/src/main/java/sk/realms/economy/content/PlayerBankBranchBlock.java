package sk.realms.economy.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.menu.BankMenu;
import sk.realms.economy.world.PlayerBankNet;

/**
 * Pobočka banky hráča. Otvorí obrazovku banky: vlastník ju riadi (produkty, úvery, rezervy, peniaze), ostatní
 * vidia cenník a môžu si sem presunúť účet; služby prepážky (karta, terminál) dostane klient banky.
 */
public class PlayerBankBranchBlock extends BankMachineBlock implements EntityBlock {
    public static final MapCodec<PlayerBankBranchBlock> CODEC = simpleCodec(PlayerBankBranchBlock::new);

    public PlayerBankBranchBlock(Properties properties) {
        super(BankMenu.Mode.BRANCH, properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BankLinkBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        PlayerBankLinks.linkOnPlace(level, pos, by);
    }

    /** Pre testy a scenár snímok: pobočka priradená banke bez hráča. */
    public static void placeAt(Level level, BlockPos pos, net.minecraft.core.Direction facing, String bankId, String name) {
        level.setBlock(pos, EconomyContent.PLAYER_BANK_BRANCH.get().defaultBlockState().setValue(FACING, facing), PlayerBankLinks.UPDATE);
        PlayerBankLinks.linkDirect(level, pos, bankId, name);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof BankLinkBlockEntity be) {
            PlayerBankNet.open(sp, pos, be.bankId());
        }
        return InteractionResult.SUCCESS;
    }
}
