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
    // pečať: {@code a} režim alebo cesta, {@code b} dni a príznaky (stovky)
    public static final int SET = 50, PLAN = 51, FATE = 52, EVENT = 53, UNDO = 54;
    /** Vykoná radu: {@code id} = „firma|kľúč rady“, {@code a} = poradie rady. */
    public static final int ADVICE = 55;

    /** Príznaky v {@code b}: b = dni + 100 · (isté) + 200 · (napísať do novín). */
    public static int flags(int days, boolean sure, boolean tell) { return days + (sure ? 100 : 0) + (tell ? 200 : 0); }

    public int days() { return b % 100; }
    public boolean sure() { return b / 100 % 2 == 1; }
    public boolean tell() { return b / 200 % 2 == 1; }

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

    public boolean valid() { return action >= 0 && action <= ADVICE && a >= 0 && b >= 0 && amount >= 0 && amount <= AmountRequest.MAX; }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
