package sk.realms.economy.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Klient → server: žiadosť vo veľkom fonde alebo pri úradnom stole. Význam polí určuje akcia, oprávnenie overuje server vždy znova. */
public record CapitalRequest(int containerId, int action, String id, int a, int b, long amount) implements CustomPacketPayload {
    // fondy: otvoriť ({@code a} odmena za správu, {@code b} z výnosu), vložiť, vybrať, koľko požičiavať
    public static final int OPEN = 0, INVEST = 1, REDEEM = 2, CREDIT = 3;
    // private equity ({@code amount} = číslo firmy)
    public static final int PROBE = 10, BUY = 11, DECIDE = 12;
    // hedge a infraštruktúra
    public static final int TRADE = 20, START = 21, TOLL = 22;
    // nebankovka
    public static final int LEND = 30, RATE = 31, WAIT = 32, TO_BAILIFF = 33;
    // exekútor
    public static final int ACCEPT = 40, SELL = 41, AUCTION = 42;
    // audítor ({@code a} známka, {@code b} = 1 prijať úplatok)
    public static final int GRADE = 50;
    // služba pri stole
    public static final int AUDIT = 60, COOK = 61, CONFESS = 62, HIDE = 63, APPLY = 64, PAY = 65;

    public static final Type<CapitalRequest> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "capital_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CapitalRequest> STREAM_CODEC = StreamCodec.of(
            (buf, r) -> {
                buf.writeVarInt(r.containerId);
                buf.writeVarInt(r.action);
                buf.writeUtf(r.id, 128);
                buf.writeVarInt(r.a);
                buf.writeVarInt(r.b);
                buf.writeVarLong(r.amount);
            },
            buf -> new CapitalRequest(buf.readVarInt(), buf.readVarInt(), buf.readUtf(128), buf.readVarInt(), buf.readVarInt(), buf.readVarLong()));

    public boolean valid() { return action >= 0 && action <= PAY && a >= 0 && b >= 0 && amount >= 0 && amount <= AmountRequest.MAX; }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
