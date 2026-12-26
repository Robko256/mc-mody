package sk.realms.economy.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/**
 * Klient → server: žiadosť vydavateľstva, čitateľa, magnátovho hosťa alebo operátora s pečaťou. Význam polí určuje akcia; kto smie čo
 * urobiť, overuje server pri každej akcii znova.
 */
public record PowerRequest(int containerId, int action, String id, int a, int b, long amount) implements CustomPacketPayload {
    // vydavateľstvo
    public static final int OPEN_PRESS = 0, PRINT = 1, PRICE = 2, SUBSCRIPTION = 3, AD_PRICE = 4, POSTER_PRICE = 5, LICENSE = 6, RELEASE = 7;
    // čitateľ
    public static final int BUY = 20, SUBSCRIBE = 21, PROPOSE = 22, SEE_OFFER = 23;
    // ponuka magnáta
    public static final int ANSWER = 30;
    // moc operátora: {@code id} cieľ, {@code a} poradie moci, {@code b} trvanie a či sa o tom napíše; vrátenie má číslo zásahu v {@code amount}
    public static final int MIGHT = 50, UNDO = 51, UNDO_OLD = 52;

    public static int flags(int time, boolean tell) { return time + (tell ? 10 : 0); }

    public int time() { return b % 10; }
    public boolean tell() { return b >= 10; }

    public static final Type<PowerRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "power_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PowerRequest> STREAM_CODEC = StreamCodec.of(
            (buf, r) -> {
                buf.writeVarInt(r.containerId);
                buf.writeVarInt(r.action);
                buf.writeUtf(r.id, 128);
                buf.writeVarInt(r.a);
                buf.writeVarInt(r.b);
                buf.writeVarLong(r.amount);
            },
            buf -> new PowerRequest(buf.readVarInt(), buf.readVarInt(), buf.readUtf(128), buf.readVarInt(), buf.readVarInt(), buf.readVarLong()));

    public boolean valid() { return action >= 0 && action <= UNDO_OLD && a >= 0 && b >= 0 && amount >= 0 && amount <= AmountRequest.MAX; }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
