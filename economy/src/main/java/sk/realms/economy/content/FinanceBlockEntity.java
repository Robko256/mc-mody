package sk.realms.economy.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.world.FinanceWorld;

/** Majiteľ bloku a text pre klienta. Vzhľad sa obnovuje raz za {@link #REFRESH_TICKS} a posiela len pri zmene. */
public class FinanceBlockEntity extends BlockEntity {
    public static final int REFRESH_TICKS = 60;

    private String owner = "";
    private String text = "";

    public FinanceBlockEntity(BlockPos pos, BlockState state) {
        super(FinanceContent.FINANCE_BE.get(), pos, state);
    }

    public String owner() { return owner; }
    public String text() { return text; }

    public void setOwner(String owner) {
        this.owner = owner;
        setChanged();
        if (level instanceof ServerLevel sl) FinanceWorld.refresh(sl, worldPosition, this);
    }

    public void setText(String next) {
        if (next.equals(text)) return;
        text = next;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    static <T extends BlockEntity> @Nullable BlockEntityTicker<T> ticker(Level level) {
        if (level.isClientSide()) return null;
        return (l, pos, s, be) -> {
            if (l instanceof ServerLevel sl && (l.getGameTime() + pos.asLong()) % REFRESH_TICKS == 0 && be instanceof FinanceBlockEntity f) FinanceWorld.refresh(sl, pos, f);
        };
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        owner = input.getStringOr("owner", "");
        text = input.getStringOr("text", "");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("owner", owner);
        output.putString("text", text);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("text", text); // majiteľ ostáva na serveri
        return tag;
    }
}
