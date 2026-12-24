package sk.realms.economy.net;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/** Server → klient: čo zobrazí prepážka alebo bankomat Mestskej banky. Klient nič nepočíta. */
public record BankSnapshot(int containerId, int mode, long day, long balance, int cardState, String cardNumber,
                           long atmRemaining, long atmLimit, long instantLimit, long cardFee, long terminalFee, long inputAmount,
                           int cardColor, int paymentFeeBps,
                           int creditTier, long creditLimit, long creditUsed, long creditDue, long creditDueDay, int creditRatePct10, boolean creditOk,
                           List<Order> orders, List<Line> statement,
                           String messageKey, long messageAmount, boolean messageOk) implements CustomPacketPayload {

    public static final int CARD_NONE = 0;
    public static final int CARD_OK = 1;
    /** Hráč má aktívnu kartu, ale nemá ju v inventári. */
    public static final int CARD_MISSING = 2;
    /** Karta v inventári je stará alebo cudzia. */
    public static final int CARD_INVALID = 3;

    public record Order(long id, long amount, long readyDay) {
    }

    public record Line(long day, int type, long net) {
    }

    /** Horná hranica riadkov výpisu v jednom pakete (ochrana klienta pred nezmyselnou dĺžkou). */
    public static final int MAX_LINES = 100;

    public static final Type<BankSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "bank_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BankSnapshot> STREAM_CODEC = StreamCodec.of(BankSnapshot::write, BankSnapshot::read);

    private static void write(RegistryFriendlyByteBuf buf, BankSnapshot s) {
        buf.writeVarInt(s.containerId);
        buf.writeVarInt(s.mode);
        buf.writeVarLong(s.day);
        buf.writeLong(s.balance);
        buf.writeVarInt(s.cardState);
        buf.writeUtf(s.cardNumber, 32);
        buf.writeVarLong(s.atmRemaining);
        buf.writeVarLong(s.atmLimit);
        buf.writeVarLong(s.instantLimit);
        buf.writeVarLong(s.cardFee);
        buf.writeVarLong(s.terminalFee);
        buf.writeVarLong(s.inputAmount);
        buf.writeVarInt(s.cardColor);
        buf.writeVarInt(s.paymentFeeBps);
        buf.writeVarInt(s.creditTier);
        buf.writeVarLong(s.creditLimit);
        buf.writeVarLong(s.creditUsed);
        buf.writeVarLong(s.creditDue);
        buf.writeVarLong(s.creditDueDay);
        buf.writeVarInt(s.creditRatePct10);
        buf.writeBoolean(s.creditOk);
        buf.writeVarInt(s.orders.size());
        for (Order o : s.orders) {
            buf.writeVarLong(o.id);
            buf.writeVarLong(o.amount);
            buf.writeVarLong(o.readyDay);
        }
        buf.writeVarInt(s.statement.size());
        for (Line l : s.statement) {
            buf.writeVarLong(l.day);
            buf.writeVarInt(l.type);
            buf.writeLong(l.net);
        }
        buf.writeUtf(s.messageKey, 128);
        buf.writeVarLong(s.messageAmount);
        buf.writeBoolean(s.messageOk);
    }

    private static BankSnapshot read(RegistryFriendlyByteBuf buf) {
        int id = buf.readVarInt();
        int mode = buf.readVarInt();
        long day = buf.readVarLong();
        long balance = buf.readLong();
        int card = buf.readVarInt();
        String cardNumber = buf.readUtf(32);
        long atmRemaining = buf.readVarLong();
        long atmLimit = buf.readVarLong();
        long instant = buf.readVarLong();
        long cardFee = buf.readVarLong();
        long terminalFee = buf.readVarLong();
        long input = buf.readVarLong();
        int cardColor = buf.readVarInt();
        int feeBps = buf.readVarInt();
        int tier = buf.readVarInt();
        long cLimit = buf.readVarLong();
        long cUsed = buf.readVarLong();
        long cDue = buf.readVarLong();
        long cDay = buf.readVarLong();
        int cRate = buf.readVarInt();
        boolean cOk = buf.readBoolean();
        int orderCount = Math.min(buf.readVarInt(), 16);
        List<Order> orders = new ArrayList<>(orderCount);
        for (int i = 0; i < orderCount; i++) orders.add(new Order(buf.readVarLong(), buf.readVarLong(), buf.readVarLong()));
        int lines = Math.min(buf.readVarInt(), MAX_LINES);
        List<Line> statement = new ArrayList<>(lines);
        for (int i = 0; i < lines; i++) statement.add(new Line(buf.readVarLong(), buf.readVarInt(), buf.readLong()));
        return new BankSnapshot(id, mode, day, balance, card, cardNumber, atmRemaining, atmLimit, instant, cardFee, terminalFee, input, cardColor, feeBps,
                tier, cLimit, cUsed, cDue, cDay, cRate, cOk, orders, statement, buf.readUtf(128), buf.readVarLong(), buf.readBoolean());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
