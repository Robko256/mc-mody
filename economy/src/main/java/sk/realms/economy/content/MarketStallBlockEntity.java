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
import org.jspecify.annotations.Nullable;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.world.CommerceService;
import sk.realms.economy.world.EconomyService;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Stav trhového stánku (v spodnej polovici): majiteľ a tovary, ktoré majiteľ práve ponúka na trhovisku.
 * Tovar ani peniaze tu nie sú – vystavené predmety sú len obraz ponúk z jednej knihy trhu, ktorý sa raz za
 * {@link #REFRESH_TICKS} obnoví na serveri a pošle klientom (štít s menom a tovar na pulte kreslí renderer).
 */
public class MarketStallBlockEntity extends BlockEntity {
    public static final int REFRESH_TICKS = 100;
    public static final int MAX_SHOWN = 3;

    private @Nullable UUID owner;
    private String ownerName = "";
    private List<String> shown = List.of();
    private String event = "";

    public MarketStallBlockEntity(BlockPos pos, BlockState state) {
        super(EconomyContent.MARKET_STALL_BE.get(), pos, state);
    }

    public @Nullable UUID owner() { return owner; }

    public String ownerName() { return ownerName; }

    /** ID predmetov, ktoré majiteľ ponúka (najviac {@link #MAX_SHOWN}), v poradí ponúk. */
    public List<String> shown() { return shown; }

    /** Udalosť na trhu, ktorú okolo stánku vidno; prázdne = bežný deň. */
    public String event() { return event; }

    public void setOwner(UUID owner, String name) {
        this.owner = owner;
        this.ownerName = name;
        sync();
    }

    public boolean isOwner(UUID player) {
        return owner == null || owner.equals(player);
    }

    /** Obnoví vystavený tovar podľa aktuálnych predajných ponúk majiteľa (len server). */
    public void refresh(ServerLevel level) {
        List<String> now = new ArrayList<>();
        if (owner != null) {
            CommerceService.touchStall(level, worldPosition, owner.toString(), ownerName);
            CityMarket market = EconomyService.state(level.getServer()).market();
            for (CityMarket.Order o : market.ordersOf(owner.toString())) {
                if (o.side() == CityMarket.Side.SELL && o.remaining() > 0 && !now.contains(o.good())) now.add(o.good());
                if (now.size() >= MAX_SHOWN) break;
            }
        }
        String today = CommerceService.eventToday(level.getServer());
        if (!now.equals(shown) || !today.equals(event)) {
            event = today;
            shown = List.copyOf(now);
            sync();
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MarketStallBlockEntity stall) {
        if (level instanceof ServerLevel sl && (level.getGameTime() + pos.asLong()) % REFRESH_TICKS == 0) stall.refresh(sl);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel sl) CommerceService.removeStall(sl, pos);
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        owner = input.getString("owner").map(s -> {
            try {
                return UUID.fromString(s);
            } catch (IllegalArgumentException e) {
                return null;
            }
        }).orElse(null);
        ownerName = input.getStringOr("owner_name", "");
        event = input.getStringOr("event", "");
        String list = input.getStringOr("shown", "");
        shown = list.isEmpty() ? List.of() : List.of(list.split(","));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (owner != null) output.putString("owner", owner.toString());
        output.putString("owner_name", ownerName);
        output.putString("event", event);
        output.putString("shown", String.join(",", shown));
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
