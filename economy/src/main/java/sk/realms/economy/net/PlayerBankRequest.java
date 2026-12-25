package sk.realms.economy.net;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/**
 * Klient → server: akcia na pobočke banky hráča. Server overí blok na {@code pos} (pobočka tejto banky, v dosahu),
 * vlastníka a všetky hranice; klient posiela len zámer.
 */
public record PlayerBankRequest(BlockPos pos, int action, int field, long value, String firm) implements CustomPacketPayload {
    public static final int REFRESH = 0, SET_PRODUCT = 1, TEMPLATE = 2, APPROVE = 3, REJECT = 4, WITHDRAW = 5, DEPOSIT = 6,
            MOVE_ACCOUNT = 7, OPEN_COUNTER = 8, OPEN_LOANS = 9,
            PREVIEW = 10;

    public static final Type<PlayerBankRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "player_bank_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerBankRequest> STREAM_CODEC = StreamCodec.of(
            (buf, r) -> {
                buf.writeBlockPos(r.pos);
                buf.writeVarInt(r.action);
                buf.writeVarInt(r.field);
                buf.writeLong(r.value);
                buf.writeUtf(r.firm, 64);
            },
            buf -> new PlayerBankRequest(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readLong(), buf.readUtf(64)));

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
