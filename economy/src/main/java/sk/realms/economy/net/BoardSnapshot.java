package sk.realms.economy.net;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/**
 * Server → klient: mestská nástenka – cenník (všetky tovary, história stredných cien pre graf) a základná sadzba CB.
 * Len verejné údaje (docs/economy/08): cenník a sadzba.
 */
public record BoardSnapshot(int containerId, long day, List<MarketSnapshot.Good> goods, List<List<Long>> history,
                            int rateBps, int previousRateBps, long rateDay, long inflationBps, int targetBps, int periodDays,
                            List<Long> basket, List<Rate> rates, List<News> news) implements CustomPacketPayload {

    public record Rate(long day, int rateBps, long inflationBps) {
    }

    /** Správa z burzy: typ udalosti a údaje pre vetu (meno alebo sektor, suma, varianta textu). */
    public record News(long day, String type, String subject, long amount, int variant) {
    }

    public static final Type<BoardSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "board_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BoardSnapshot> STREAM_CODEC = StreamCodec.of(BoardSnapshot::write, BoardSnapshot::read);

    private static void writeLongs(RegistryFriendlyByteBuf buf, List<Long> values) {
        buf.writeVarInt(values.size());
        for (long v : values) buf.writeVarLong(v);
    }

    private static List<Long> readLongs(RegistryFriendlyByteBuf buf) {
        int n = Math.min(buf.readVarInt(), 128);
        List<Long> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(buf.readVarLong());
        return out;
    }

    private static void write(RegistryFriendlyByteBuf buf, BoardSnapshot s) {
        buf.writeVarInt(s.containerId);
        buf.writeVarLong(s.day);
        buf.writeVarInt(s.goods.size());
        for (MarketSnapshot.Good g : s.goods) MarketSnapshot.writeGood(buf, g);
        buf.writeVarInt(s.history.size());
        for (List<Long> h : s.history) writeLongs(buf, h);
        buf.writeVarInt(s.rateBps);
        buf.writeVarInt(s.previousRateBps);
        buf.writeVarLong(s.rateDay);
        buf.writeLong(s.inflationBps);
        buf.writeInt(s.targetBps);
        buf.writeVarInt(s.periodDays);
        writeLongs(buf, s.basket);
        buf.writeVarInt(s.rates.size());
        for (Rate r : s.rates) {
            buf.writeVarLong(r.day);
            buf.writeVarInt(r.rateBps);
            buf.writeLong(r.inflationBps);
        }
        buf.writeVarInt(s.news.size());
        for (News n : s.news) {
            buf.writeVarLong(n.day);
            buf.writeUtf(n.type, 64);
            buf.writeUtf(n.subject, 64);
            buf.writeLong(n.amount);
            buf.writeVarInt(n.variant);
        }
    }

    private static BoardSnapshot read(RegistryFriendlyByteBuf buf) {
        int id = buf.readVarInt();
        long day = buf.readVarLong();
        int n = Math.min(buf.readVarInt(), 64);
        List<MarketSnapshot.Good> goods = new ArrayList<>();
        for (int i = 0; i < n; i++) goods.add(MarketSnapshot.readGood(buf));
        int h = Math.min(buf.readVarInt(), 64);
        List<List<Long>> history = new ArrayList<>();
        for (int i = 0; i < h; i++) history.add(readLongs(buf));
        int rate = buf.readVarInt();
        int prev = buf.readVarInt();
        long rateDay = buf.readVarLong();
        long infl = buf.readLong();
        int target = buf.readInt();
        int period = buf.readVarInt();
        List<Long> basket = readLongs(buf);
        int r = Math.min(buf.readVarInt(), 64);
        List<Rate> rates = new ArrayList<>();
        for (int i = 0; i < r; i++) rates.add(new Rate(buf.readVarLong(), buf.readVarInt(), buf.readLong()));
        int m = Math.min(buf.readVarInt(), 32);
        List<News> news = new ArrayList<>();
        for (int i = 0; i < m; i++) news.add(new News(buf.readVarLong(), buf.readUtf(64), buf.readUtf(64), buf.readLong(), buf.readVarInt()));
        return new BoardSnapshot(id, day, goods, history, rate, prev, rateDay, infl, target, period, basket, rates, news);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
