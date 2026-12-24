package sk.realms.economy.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/**
 * Klient → server: hráč napísal sumu do políčka a stlačil tlačidlo (vklad, výber, ohlásenie, cena terminálu).
 * Je to len požiadavka – server overí okno, vlastníctvo, limity a zostatok rovnako ako pri kliknutí na tlačidlo.
 */
public record AmountRequest(int containerId, int action, long amount) implements CustomPacketPayload {
    public static final int WITHDRAW = 0;
    public static final int DEPOSIT = 1;
    public static final int ORDER = 2;
    public static final int PRICE = 3;
    /** Kreditná karta: čerpanie z rámca a splátka dlhu. */
    public static final int CREDIT_DRAW = 4;
    public static final int CREDIT_REPAY = 5;
    /** Najväčšia suma, ktorú možno napísať (9 číslic). */
    public static final long MAX = 999_999_999L;

    public static final Type<AmountRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "amount_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AmountRequest> STREAM_CODEC = StreamCodec.of(
            (buf, r) -> {
                buf.writeVarInt(r.containerId);
                buf.writeVarInt(r.action);
                buf.writeVarLong(r.amount);
            },
            buf -> new AmountRequest(buf.readVarInt(), buf.readVarInt(), buf.readVarLong()));

    public boolean valid() {
        return action >= WITHDRAW && action <= CREDIT_REPAY && amount >= 0 && amount <= MAX;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
