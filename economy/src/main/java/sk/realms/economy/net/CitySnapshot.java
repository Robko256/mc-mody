package sk.realms.economy.net;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;

/**
 * Server → klient: verejný prehľad ekonomiky mesta (domácnosti, banky, firmy) pre obrazovku „Ekonomika mesta“.
 * Len to, čo by videl obyvateľ alebo investor; klient nič nepočíta.
 */
public record CitySnapshot(long day, List<Day> history, List<ClassRow> classes, List<BankRow> banks, List<FirmRow> firms,
                           int founded, int bankrupt, long baseWage, int unemploymentBps, int students, String seat, int settlers) implements CustomPacketPayload {

    /** Deň grafu: zamestnanosť (bázické body), peniaze domácností, naplnenie potrieb. */
    public record Day(long day, int employmentBps, long money, int fulfilledBps) {
    }

    /** Domácnosti jedného stupňa vzdelania spolu (4 povahy); {@code wage} je bežná denná mzda stupňa v meste. */
    public record ClassRow(int households, int employed, long money, long spending, long income, int fulfilledBps, long wage) {
    }

    public record BankRow(String nameKey, long deposits, int shareBps, int rateBps, int network, int reputation, long capital) {
    }

    public record FirmRow(String nameKey, String nameArg, int sector, int style, int workers, long priceCenti,
                          long lastProfit, long lastRevenue, String bankNameKey, boolean founding) {
    }

    public static final Type<CitySnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "city_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CitySnapshot> STREAM_CODEC = StreamCodec.of(CitySnapshot::write, CitySnapshot::read);

    private static void write(RegistryFriendlyByteBuf buf, CitySnapshot s) {
        buf.writeVarLong(s.day);
        buf.writeVarInt(s.history.size());
        for (Day d : s.history) {
            buf.writeVarLong(d.day());
            buf.writeVarInt(d.employmentBps());
            buf.writeVarLong(d.money());
            buf.writeVarInt(d.fulfilledBps());
        }
        buf.writeVarInt(s.classes.size());
        for (ClassRow c : s.classes) {
            buf.writeVarInt(c.households());
            buf.writeVarInt(c.employed());
            buf.writeVarLong(c.money());
            buf.writeVarLong(c.spending());
            buf.writeVarLong(c.income());
            buf.writeVarInt(c.fulfilledBps());
            buf.writeVarLong(c.wage());
        }
        buf.writeVarInt(s.banks.size());
        for (BankRow b : s.banks) {
            buf.writeUtf(b.nameKey());
            buf.writeVarLong(b.deposits());
            buf.writeVarInt(b.shareBps());
            buf.writeVarInt(b.rateBps());
            buf.writeVarInt(b.network());
            buf.writeVarInt(b.reputation());
            buf.writeLong(b.capital());
        }
        buf.writeVarInt(s.firms.size());
        for (FirmRow f : s.firms) {
            buf.writeUtf(f.nameKey());
            buf.writeUtf(f.nameArg());
            buf.writeVarInt(f.sector());
            buf.writeVarInt(f.style());
            buf.writeVarInt(f.workers());
            buf.writeVarLong(f.priceCenti());
            buf.writeLong(f.lastProfit());
            buf.writeLong(f.lastRevenue());
            buf.writeUtf(f.bankNameKey());
            buf.writeBoolean(f.founding());
        }
        buf.writeVarInt(s.founded);
        buf.writeVarInt(s.bankrupt);
        buf.writeVarLong(s.baseWage);
        buf.writeVarInt(s.unemploymentBps);
        buf.writeVarInt(s.students);
        buf.writeUtf(s.seat, 64);
        buf.writeVarInt(s.settlers);
    }

    private static CitySnapshot read(RegistryFriendlyByteBuf buf) {
        long day = buf.readVarLong();
        List<Day> history = new ArrayList<>();
        for (int i = Math.min(64, buf.readVarInt()); i > 0; i--) {
            history.add(new Day(buf.readVarLong(), buf.readVarInt(), buf.readVarLong(), buf.readVarInt()));
        }
        List<ClassRow> classes = new ArrayList<>();
        for (int i = Math.min(8, buf.readVarInt()); i > 0; i--) {
            classes.add(new ClassRow(buf.readVarInt(), buf.readVarInt(), buf.readVarLong(), buf.readVarLong(), buf.readVarLong(), buf.readVarInt(), buf.readVarLong()));
        }
        List<BankRow> banks = new ArrayList<>();
        for (int i = Math.min(16, buf.readVarInt()); i > 0; i--) {
            banks.add(new BankRow(buf.readUtf(), buf.readVarLong(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readLong()));
        }
        List<FirmRow> firms = new ArrayList<>();
        for (int i = Math.min(64, buf.readVarInt()); i > 0; i--) {
            firms.add(new FirmRow(buf.readUtf(), buf.readUtf(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarLong(),
                    buf.readLong(), buf.readLong(), buf.readUtf(), buf.readBoolean()));
        }
        return new CitySnapshot(day, history, classes, banks, firms, buf.readVarInt(), buf.readVarInt(), buf.readVarLong(), buf.readVarInt(), buf.readVarInt(), buf.readUtf(64), buf.readVarInt());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
