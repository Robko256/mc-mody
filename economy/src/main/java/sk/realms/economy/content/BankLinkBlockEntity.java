package sk.realms.economy.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import sk.realms.economy.world.PlayerBankService;

/**
 * Pobočka alebo bankomat banky hráča: len odkaz na banku (ID a meno pre štítok). Peniaze ani klienti tu nie sú;
 * blok sa počíta do siete banky, kým stojí (pri odstránení sa sieť zmenší).
 */
public class BankLinkBlockEntity extends BlockEntity {
    private String bankId = "";
    private String bankName = "";
    private boolean counted;

    public BankLinkBlockEntity(BlockPos pos, BlockState state) {
        super(EconomyContent.BANK_LINK_BE.get(), pos, state);
    }

    public String bankId() { return bankId; }
    public String bankName() { return bankName; }

    /** Priradí blok banke a započíta ho do jej siete (len server, raz). */
    public void link(ServerLevel level, String id, String name) {
        bankId = id;
        bankName = name;
        if (!counted) {
            PlayerBankService.networkChanged(level.getServer(), id, isAtm(), 1);
            counted = true;
        }
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private boolean isAtm() {
        return getBlockState().getBlock() instanceof PlayerBankAtmBlock;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (counted && level instanceof ServerLevel sl && !bankId.isEmpty()) {
            PlayerBankService.networkChanged(sl.getServer(), bankId, isAtm(), -1);
            counted = false;
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        bankId = input.getStringOr("bank", "");
        bankName = input.getStringOr("bank_name", "");
        counted = input.getBooleanOr("counted", false);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("bank", bankId);
        output.putString("bank_name", bankName);
        output.putBoolean("counted", counted);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }
}
