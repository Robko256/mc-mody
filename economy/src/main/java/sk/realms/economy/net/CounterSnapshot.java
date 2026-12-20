package sk.realms.economy.net;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/**
 * Server → klient: čo má zobraziť obrazovka pokladne. Klient nič nepočíta, len zobrazuje.
 * Opačným smerom idú len kliknutia na tlačidlá (vanilla paket), ktoré server overí.
 */
public record CounterSnapshot(int containerId, long day, long balance, int rateBps,
                              int inputKind, long inputAmount, int inputUnits, int inputRemaining,
                              List<Line> statement, List<Rate> rates,
                              String messageKey, long messageAmount, int messageUnits, boolean messageOk) implements CustomPacketPayload {

    public static final int INPUT_NONE = 0;
    public static final int INPUT_COINS = 1;
    public static final int INPUT_SELL = 2;
    public static final int INPUT_LIMIT = 3;
    public static final int INPUT_REFUSED = 4;

    /** Riadok výpisu: deň, typ transakcie (poradie {@code TxType}), čistá zmena zostatku. */
    public record Line(long day, int type, long net) {
    }

    /** Výkupná cena CB pre hráča: cena ďalšieho kusu a zostávajúci limit v období. */
    public record Rate(String item, long nextPrice, int remaining, int limit) {
    }

    public static final Type<CounterSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "counter_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CounterSnapshot> STREAM_CODEC = StreamCodec.of(CounterSnapshot::write, CounterSnapshot::read);

    private static void write(RegistryFriendlyByteBuf buf, CounterSnapshot s) {
        buf.writeVarInt(s.containerId);
        buf.writeVarLong(s.day);
        buf.writeLong(s.balance);
        buf.writeVarInt(s.rateBps);
        buf.writeVarInt(s.inputKind);
        buf.writeVarLong(s.inputAmount);
        buf.writeVarInt(s.inputUnits);
        buf.writeVarInt(s.inputRemaining);
        buf.writeVarInt(s.statement.size());
        for (Line l : s.statement) {
            buf.writeVarLong(l.day);
            buf.writeVarInt(l.type);
            buf.writeLong(l.net);
        }
        buf.writeVarInt(s.rates.size());
        for (Rate r : s.rates) {
            buf.writeUtf(r.item, 128);
            buf.writeVarLong(r.nextPrice);
            buf.writeVarInt(r.remaining);
            buf.writeVarInt(r.limit);
        }
        buf.writeUtf(s.messageKey, 128);
        buf.writeVarLong(s.messageAmount);
        buf.writeVarInt(s.messageUnits);
        buf.writeBoolean(s.messageOk);
    }

    private static CounterSnapshot read(RegistryFriendlyByteBuf buf) {
        int id = buf.readVarInt();
        long day = buf.readVarLong();
        long balance = buf.readLong();
        int rate = buf.readVarInt();
        int kind = buf.readVarInt();
        long amount = buf.readVarLong();
        int units = buf.readVarInt();
        int remaining = buf.readVarInt();
        int lines = Math.min(buf.readVarInt(), 32);
        List<Line> statement = new ArrayList<>(lines);
        for (int i = 0; i < lines; i++) statement.add(new Line(buf.readVarLong(), buf.readVarInt(), buf.readLong()));
        int rateCount = Math.min(buf.readVarInt(), 16);
        List<Rate> rates = new ArrayList<>(rateCount);
        for (int i = 0; i < rateCount; i++) rates.add(new Rate(buf.readUtf(128), buf.readVarLong(), buf.readVarInt(), buf.readVarInt()));
        return new CounterSnapshot(id, day, balance, rate, kind, amount, units, remaining, statement, rates,
                buf.readUtf(128), buf.readVarLong(), buf.readVarInt(), buf.readBoolean());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
