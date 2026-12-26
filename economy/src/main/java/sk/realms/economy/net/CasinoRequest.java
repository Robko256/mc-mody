package sk.realms.economy.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Klient → server: ťah pri stole, recepcia alebo nastavenie kasína. Význam polí určuje akcia; stôl pozná server z otvoreného okna. */
public record CasinoRequest(int containerId, int action, String id, int a, long amount) implements CustomPacketPayload {
    // hry: {@code amount} = stávka, {@code a} = pole rulety alebo ťah v pokri
    public static final int SPIN = 0, PULL = 1, DEAL = 2, HIT = 3, STAND = 4, SIT = 5, MOVE = 6;
    // recepcia
    public static final int BUY = 10, CASH = 11, PLEDGE = 12, REDEEM = 13, JOIN = 14, BORROW = 15, REPAY = 16;
    // zakladateľ: nastavenie {@code id} s poradím {@code a}
    public static final int PLAN = 20, RAZE = 21, FILL = 22, DRAW = 23, SET = 24, LEND = 25, BAN = 26, INVITE = 27, SELL = 28, DARE = 29;

    public static final Type<CasinoRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "casino_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CasinoRequest> STREAM_CODEC = StreamCodec.of(
            (buf, r) -> {
                buf.writeVarInt(r.containerId);
                buf.writeVarInt(r.action);
                buf.writeUtf(r.id, 96);
                buf.writeVarInt(r.a);
                buf.writeVarLong(r.amount);
            },
            buf -> new CasinoRequest(buf.readVarInt(), buf.readVarInt(), buf.readUtf(96), buf.readVarInt(), buf.readVarLong()));

    public boolean valid() { return action >= 0 && action <= DARE && a >= 0 && amount >= 0 && amount <= AmountRequest.MAX; }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
