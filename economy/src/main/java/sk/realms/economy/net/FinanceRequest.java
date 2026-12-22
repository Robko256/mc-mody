package sk.realms.economy.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/**
 * Klient → server: žiadosť poisťovne, holdingu, registra, úverov alebo obchodu. Význam {@code id}, {@code target},
 * {@code a}, {@code b} a {@code amount} určuje akcia; server všetko overí (vlastníka, zostatky, rozsahy).
 */
public record FinanceRequest(int containerId, int action, String id, String target, int a, int b, long amount) implements CustomPacketPayload {
    // poisťovňa
    public static final int SIGN = 0, CLEAR_SURVEY = 1, CANCEL_POLICY = 2, PAY_POLICY = 3, SETTLE = 4, SET_TERM = 5;
    // holding
    public static final int ATTACH = 10, DETACH = 11, MANAGE = 12, MOVE = 13, SIPHON = 14;
    // register
    public static final int LOOKUP = 20;
    // úvery
    public static final int TAKE_LOAN = 30, REPAY = 31, REMIND = 32, FORGIVE = 33, AUTO_REMIND = 34, REMINDER_FEE = 35;
    // obchod
    public static final int SEND = 40;

    public static final Type<FinanceRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "finance_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FinanceRequest> STREAM_CODEC = StreamCodec.of(
            (buf, r) -> {
                buf.writeVarInt(r.containerId);
                buf.writeVarInt(r.action);
                buf.writeUtf(r.id, 96);
                buf.writeUtf(r.target, 160);
                buf.writeVarInt(r.a);
                buf.writeVarInt(r.b);
                buf.writeVarLong(r.amount);
            },
            buf -> new FinanceRequest(buf.readVarInt(), buf.readVarInt(), buf.readUtf(96), buf.readUtf(160), buf.readVarInt(), buf.readVarInt(), buf.readVarLong()));

    public boolean valid() {
        return action >= 0 && action <= SEND && a >= 0 && b >= 0 && amount >= 0 && amount <= AmountRequest.MAX;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
