package sk.realms.economy.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import sk.realms.economy.world.InvestService;

/** Kurzy na tabuli: obraz stavu burzy, ktorý server obnoví raz za {@link #REFRESH_TICKS} a pošle len pri zmene. */
public class ExchangeBlockEntity extends BlockEntity {
    public static final int REFRESH_TICKS = 100;

    private String json = "";
    private InvestService.BoardData data = new InvestService.BoardData();

    public ExchangeBlockEntity(BlockPos pos, BlockState state) {
        super(ExchangeContent.EXCHANGE_BE.get(), pos, state);
    }

    public InvestService.BoardData data() { return data; }

    static void serverTick(Level level, BlockPos pos, ExchangeBlockEntity board) {
        if (level instanceof ServerLevel sl && (board.json.isEmpty() || (level.getGameTime() + pos.asLong()) % REFRESH_TICKS == 0)) board.refresh(sl);
    }

    public void refresh(ServerLevel level) {
        String now = InvestService.board(level.getServer());
        if (now.equals(json)) return;
        json = now;
        data = InvestService.BoardData.parse(now);
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        json = input.getStringOr("quotes", "");
        data = InvestService.BoardData.parse(json);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("quotes", json);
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
