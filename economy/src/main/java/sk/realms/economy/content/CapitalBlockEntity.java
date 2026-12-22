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
import sk.realms.economy.world.CapitalService;

/** Čo je vidno na presýpacích hodinách, váhach, závore a úradnom stole. Údaje patria stavu sveta, blok má len ich obraz a firmu. */
public class CapitalBlockEntity extends BlockEntity {
    public static final int REFRESH_TICKS = 60;

    private String text = "";
    /** Firma, ktorej blok patrí (id z registra); prázdne = zatiaľ nikomu, úradný stôl je potom mestský. */
    private String company = "";

    public CapitalBlockEntity(BlockPos pos, BlockState state) { super(CapitalContent.CAPITAL_BE.get(), pos, state); }

    public String text() { return text; }

    public String company() { return company; }

    public void setCompany(String company) {
        this.company = company;
        setChanged();
    }

    /** Miesto celého bloku = spodný stred. */
    public BlockPos origin() { return PanelBlock.originOf(worldPosition, getBlockState()); }

    public void setText(String next) {
        if (next.equals(text)) return;
        text = next;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    static <T extends BlockEntity> @Nullable BlockEntityTicker<T> ticker(Level level) {
        if (level.isClientSide()) return null;
        return (l, pos, s, be) -> {
            if (l instanceof ServerLevel sl && (l.getGameTime() + pos.asLong()) % REFRESH_TICKS == 0 && be instanceof CapitalBlockEntity b) CapitalService.refresh(sl, b);
        };
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        text = input.getStringOr("text", "");
        company = input.getStringOr("company", "");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("text", text);
        output.putString("company", company);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveCustomOnly(registries); }
}
