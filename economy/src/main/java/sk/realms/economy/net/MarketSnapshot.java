package sk.realms.economy.net;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/**
 * Server → klient: čo zobrazí trhovisko (trhový stánok). Klient nič nepočíta; ceny sú v stotinách zlatého za kus.
 */
public record MarketSnapshot(int containerId, long day, long balance, int selected, int feeBps, List<Good> goods,
                             List<Level> sellers, List<Level> buyers, List<MyOrder> orders, int maxOrders,
                             String messageKey, long messageAmount, int messageUnits, boolean messageOk) implements CustomPacketPayload {

    /**
     * Riadok tovaru (aj pre nástenku).
     *
     * @param item       ID predmetu
     * @param ask        cena, za ktorú mesto predá kus (0 = nemá)
     * @param bid        cena, za ktorú mesto vykúpi kus (0 = nekupuje)
     * @param mid        stredná (referenčná) cena
     * @param stockLevel 0 nedostatok, 1 málo, 2 dosť, 3 prebytok
     * @param change7    zmena strednej ceny za 7 dní (bázické body)
     * @param stored     kusy hráča v sklade trhoviska
     */
    public record Good(String item, long ask, long bid, long mid, int stockLevel, long change7, long stored) {
    }

    public record Level(long price, long qty) {
    }

    /** Objednávka hráča: {@code side} 0 = kúpa, 1 = predaj. */
    public record MyOrder(long id, int good, int side, long price, long remaining, long day) {
    }

    public static final Type<MarketSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "market_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MarketSnapshot> STREAM_CODEC = StreamCodec.of(MarketSnapshot::write, MarketSnapshot::read);

    static void writeGood(RegistryFriendlyByteBuf buf, Good g) {
        buf.writeUtf(g.item, 128);
        buf.writeVarLong(g.ask);
        buf.writeVarLong(g.bid);
        buf.writeVarLong(g.mid);
        buf.writeVarInt(g.stockLevel);
        buf.writeLong(g.change7);
        buf.writeVarLong(g.stored);
    }

    static Good readGood(RegistryFriendlyByteBuf buf) {
        return new Good(buf.readUtf(128), buf.readVarLong(), buf.readVarLong(), buf.readVarLong(), buf.readVarInt(), buf.readLong(), buf.readVarLong());
    }

    private static void writeLevels(RegistryFriendlyByteBuf buf, List<Level> levels) {
        buf.writeVarInt(levels.size());
        for (Level l : levels) {
            buf.writeVarLong(l.price);
            buf.writeVarLong(l.qty);
        }
    }

    private static List<Level> readLevels(RegistryFriendlyByteBuf buf) {
        int n = Math.min(buf.readVarInt(), 16);
        List<Level> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(new Level(buf.readVarLong(), buf.readVarLong()));
        return out;
    }

    private static void write(RegistryFriendlyByteBuf buf, MarketSnapshot s) {
        buf.writeVarInt(s.containerId);
        buf.writeVarLong(s.day);
        buf.writeLong(s.balance);
        buf.writeVarInt(s.selected);
        buf.writeVarInt(s.feeBps);
        buf.writeVarInt(s.goods.size());
        for (Good g : s.goods) writeGood(buf, g);
        writeLevels(buf, s.sellers);
        writeLevels(buf, s.buyers);
        buf.writeVarInt(s.orders.size());
        for (MyOrder o : s.orders) {
            buf.writeVarLong(o.id);
            buf.writeVarInt(o.good);
            buf.writeVarInt(o.side);
            buf.writeVarLong(o.price);
            buf.writeVarLong(o.remaining);
            buf.writeVarLong(o.day);
        }
        buf.writeVarInt(s.maxOrders);
        buf.writeUtf(s.messageKey, 128);
        buf.writeVarLong(s.messageAmount);
        buf.writeVarInt(s.messageUnits);
        buf.writeBoolean(s.messageOk);
    }

    private static MarketSnapshot read(RegistryFriendlyByteBuf buf) {
        int id = buf.readVarInt();
        long day = buf.readVarLong();
        long balance = buf.readLong();
        int selected = buf.readVarInt();
        int fee = buf.readVarInt();
        int n = Math.min(buf.readVarInt(), 64);
        List<Good> goods = new ArrayList<>();
        for (int i = 0; i < n; i++) goods.add(readGood(buf));
        List<Level> sellers = readLevels(buf);
        List<Level> buyers = readLevels(buf);
        int m = Math.min(buf.readVarInt(), 64);
        List<MyOrder> orders = new ArrayList<>();
        for (int i = 0; i < m; i++) {
            orders.add(new MyOrder(buf.readVarLong(), buf.readVarInt(), buf.readVarInt(), buf.readVarLong(), buf.readVarLong(), buf.readVarLong()));
        }
        return new MarketSnapshot(id, day, balance, selected, fee, goods, sellers, buyers, orders, buf.readVarInt(),
                buf.readUtf(128), buf.readVarLong(), buf.readVarInt(), buf.readBoolean());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
