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
import sk.realms.economy.world.PowerService;

/** Čo je vidno na stánku, plagátovej tabuli a šachovom stole. Údaje patria stavu sveta, blok má len ich obraz a majiteľa. */
public class PowerBlockEntity extends BlockEntity {
    public static final int REFRESH_TICKS = 60;

    private String text = "";
    /** Kto blok postavil (UUID); šachový stôl ukazuje jeho postavenie. */
    private String owner = "";
    /** Medzipamäť klienta (postava predavača); server ju nepoužíva. */
    public @Nullable Object cache;

    public PowerBlockEntity(BlockPos pos, BlockState state) { super(PowerContent.POWER_BE.get(), pos, state); }

    public String text() { return text; }

    public String owner() { return owner; }

    public void setOwner(String owner) {
        this.owner = owner;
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
            if (l instanceof ServerLevel sl && (l.getGameTime() + pos.asLong()) % REFRESH_TICKS == 0 && be instanceof PowerBlockEntity b) PowerService.refresh(sl, b);
        };
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel sl) PowerService.removed(sl, PanelBlock.originOf(pos, state));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        text = input.getStringOr("text", "");
        owner = input.getStringOr("owner", "");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("text", text);
        output.putString("owner", owner);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveCustomOnly(registries); }
}
