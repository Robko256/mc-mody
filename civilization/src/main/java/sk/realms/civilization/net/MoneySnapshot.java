package sk.realms.civilization.net;

import java.util.List;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;

/**
 * Peniaze osady pre obrazovku: zostatok, sadzby a mzdy v %, súhrny dní, obchod, domy, parcely a firmy vlastníka.
 * {@code mine} = účet hráča, ktorý sa pozerá; {@code need} = mzdy a podpory na deň pri dnešných ľuďoch.
 */
public record MoneySnapshot(boolean open, long balance, long mine, long cityWage, long savings, long need, int unpaid, int hands, boolean sellHomes,
                            List<Integer> rates, List<Integer> pay, List<DayLine> days, List<DealLine> deals, List<DeedLine> deeds, List<ParcelLine> parcels, List<CompanyLine> companies) {
    /** Sumy podľa poradia {@code Budget.Flow}. */
    public record DayLine(long day, List<Long> sums, long balance) {
    }

    /** {@code bid} a {@code ask}: koľko mesto za kus dá a koľko pýta (stotiny €); {@code units} a {@code money} posledný deň. */
    public record DealLine(String good, int trade, int keep, long have, long bid, long ask, int units, long money) {
    }

    public record DeedLine(UUID site, String owner, long price) {
    }

    public record ParcelLine(UUID id, int x0, int z0, int x1, int z1, boolean lease, long price, UUID holder, String name, int owes) {
    }

    public record CompanyLine(String id, String name) {
    }

    static void write(RegistryFriendlyByteBuf buf, MoneySnapshot m) {
        buf.writeBoolean(m.open);
        buf.writeVarLong(m.balance).writeVarLong(m.mine).writeVarLong(m.cityWage).writeVarLong(m.savings).writeVarLong(m.need).writeVarInt(m.unpaid).writeVarInt(m.hands);
        buf.writeBoolean(m.sellHomes);
        buf.writeCollection(m.rates, (b, v) -> b.writeVarInt(v));
        buf.writeCollection(m.pay, (b, v) -> b.writeVarInt(v));
        buf.writeCollection(m.days, (b, d) -> {
            b.writeVarLong(d.day);
            b.writeCollection(d.sums, (x, v) -> x.writeVarLong(v));
            b.writeVarLong(d.balance);
        });
        buf.writeCollection(m.deals, (b, d) -> {
            b.writeUtf(d.good, 64).writeVarInt(d.trade).writeVarInt(d.keep).writeVarLong(d.have).writeVarLong(d.bid).writeVarLong(d.ask).writeVarInt(d.units);
            b.writeLong(d.money);
        });
        buf.writeCollection(m.deeds, (b, d) -> b.writeUUID(d.site).writeUtf(d.owner, 64).writeVarLong(d.price));
        buf.writeCollection(m.parcels, (b, p) -> {
            b.writeUUID(p.id);
            b.writeInt(p.x0);
            b.writeInt(p.z0);
            b.writeInt(p.x1);
            b.writeInt(p.z1);
            b.writeBoolean(p.lease);
            b.writeVarLong(p.price).writeUUID(p.holder).writeUtf(p.name, 64).writeVarInt(p.owes);
        });
        buf.writeCollection(m.companies, (b, c) -> b.writeUtf(c.id, 64).writeUtf(c.name, 128));
    }

    static MoneySnapshot read(RegistryFriendlyByteBuf buf) {
        return new MoneySnapshot(buf.readBoolean(), buf.readVarLong(), buf.readVarLong(), buf.readVarLong(), buf.readVarLong(), buf.readVarLong(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(),
                buf.readList(b -> b.readVarInt()), buf.readList(b -> b.readVarInt()),
                buf.readList(b -> new DayLine(b.readVarLong(), b.readList(x -> x.readVarLong()), b.readVarLong())),
                buf.readList(b -> new DealLine(b.readUtf(64), b.readVarInt(), b.readVarInt(), b.readVarLong(), b.readVarLong(), b.readVarLong(), b.readVarInt(), b.readLong())),
                buf.readList(b -> new DeedLine(b.readUUID(), b.readUtf(64), b.readVarLong())),
                buf.readList(b -> new ParcelLine(b.readUUID(), b.readInt(), b.readInt(), b.readInt(), b.readInt(), b.readBoolean(), b.readVarLong(), b.readUUID(), b.readUtf(64), b.readVarInt())),
                buf.readList(b -> new CompanyLine(b.readUtf(64), b.readUtf(128))));
    }
}
