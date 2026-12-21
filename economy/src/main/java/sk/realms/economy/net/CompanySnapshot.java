package sk.realms.economy.net;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.core.company.CompanyReport;

/** Server → klient: čo zobrazí register firiem. Klient nič nepočíta, len kreslí. */
public record CompanySnapshot(int containerId, long day, long playerBalance, List<Long> rules, boolean banksEnabled,
                              List<Row> companies, Detail detail,
                              String messageKey, long messageAmount, int messageUnits, boolean messageOk) implements CustomPacketPayload {

    /** Riadok zoznamu firiem hráča. */
    public record Row(String id, String name, int type, int form, int status, long balance) {
    }

    public record Employee(String id, String name, boolean npc, int headcount, long wage) {
    }

    /** Karta vybranej firmy. {@code last} je null, kým neprebehlo prvé obdobie. */
    public record Detail(String id, String name, int type, int form, int license, int status, long capital, long balance,
                         int terminals, CompanyReport current, CompanyReport last, List<Employee> employees) {
    }

    /** Poradie čísel v {@link #rules}: min. imanie živnosť, 1-os., s.r.o., a.s., ľahká, plná; poplatok register, ľahká, plná. */
    public static final int RULES = 9;
    public static final int MAX_ROWS = 32;
    public static final int MAX_EMPLOYEES = 32;

    public static final Type<CompanySnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "company_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CompanySnapshot> STREAM_CODEC = StreamCodec.of(CompanySnapshot::write, CompanySnapshot::read);

    private static void writeReport(RegistryFriendlyByteBuf buf, CompanyReport r) {
        buf.writeVarLong(r.fromDay());
        buf.writeVarLong(r.toDay());
        buf.writeLong(r.revenue());
        buf.writeLong(r.wages());
        buf.writeLong(r.costs());
        buf.writeLong(r.ownerNet());
        buf.writeLong(r.balanceEnd());
        buf.writeVarInt(r.headcount());
        buf.writeLong(r.unpaidWages());
        buf.writeVarInt(r.verdict().ordinal());
        buf.writeVarInt(Math.min(r.dailyProfit().size(), 7));
        for (int i = Math.max(0, r.dailyProfit().size() - 7); i < r.dailyProfit().size(); i++) buf.writeLong(r.dailyProfit().get(i));
    }

    private static CompanyReport readReport(RegistryFriendlyByteBuf buf, String id) {
        long from = buf.readVarLong();
        long to = buf.readVarLong();
        long revenue = buf.readLong();
        long wages = buf.readLong();
        long costs = buf.readLong();
        long owner = buf.readLong();
        long balance = buf.readLong();
        int headcount = buf.readVarInt();
        long unpaid = buf.readLong();
        CompanyReport.Verdict[] verdicts = CompanyReport.Verdict.values();
        CompanyReport.Verdict verdict = verdicts[Math.floorMod(buf.readVarInt(), verdicts.length)];
        int n = Math.min(buf.readVarInt(), 7);
        List<Long> daily = new ArrayList<>(n);
        for (int i = 0; i < n; i++) daily.add(buf.readLong());
        return new CompanyReport(id, from, to, revenue, wages, costs, owner, balance, daily, headcount, unpaid, verdict);
    }

    private static void write(RegistryFriendlyByteBuf buf, CompanySnapshot s) {
        buf.writeVarInt(s.containerId);
        buf.writeVarLong(s.day);
        buf.writeLong(s.playerBalance);
        for (int i = 0; i < RULES; i++) buf.writeVarLong(i < s.rules.size() ? s.rules.get(i) : 0);
        buf.writeBoolean(s.banksEnabled);
        int rows = Math.min(s.companies.size(), MAX_ROWS);
        buf.writeVarInt(rows);
        for (int i = 0; i < rows; i++) {
            Row r = s.companies.get(i);
            buf.writeUtf(r.id, 64);
            buf.writeUtf(r.name, 64);
            buf.writeVarInt(r.type);
            buf.writeVarInt(r.form);
            buf.writeVarInt(r.status);
            buf.writeLong(r.balance);
        }
        buf.writeBoolean(s.detail != null);
        if (s.detail != null) {
            Detail d = s.detail;
            buf.writeUtf(d.id, 64);
            buf.writeUtf(d.name, 64);
            buf.writeVarInt(d.type);
            buf.writeVarInt(d.form);
            buf.writeVarInt(d.license);
            buf.writeVarInt(d.status);
            buf.writeLong(d.capital);
            buf.writeLong(d.balance);
            buf.writeVarInt(d.terminals);
            writeReport(buf, d.current);
            buf.writeBoolean(d.last != null);
            if (d.last != null) writeReport(buf, d.last);
            int emps = Math.min(d.employees.size(), MAX_EMPLOYEES);
            buf.writeVarInt(emps);
            for (int i = 0; i < emps; i++) {
                Employee e = d.employees.get(i);
                buf.writeUtf(e.id, 64);
                buf.writeUtf(e.name, 64);
                buf.writeBoolean(e.npc);
                buf.writeVarInt(e.headcount);
                buf.writeVarLong(e.wage);
            }
        }
        buf.writeUtf(s.messageKey, 128);
        buf.writeLong(s.messageAmount);
        buf.writeVarInt(s.messageUnits);
        buf.writeBoolean(s.messageOk);
    }

    private static CompanySnapshot read(RegistryFriendlyByteBuf buf) {
        int containerId = buf.readVarInt();
        long day = buf.readVarLong();
        long balance = buf.readLong();
        List<Long> rules = new ArrayList<>(RULES);
        for (int i = 0; i < RULES; i++) rules.add(buf.readVarLong());
        boolean banks = buf.readBoolean();
        int rows = Math.min(buf.readVarInt(), MAX_ROWS);
        List<Row> companies = new ArrayList<>(rows);
        for (int i = 0; i < rows; i++) {
            companies.add(new Row(buf.readUtf(64), buf.readUtf(64), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readLong()));
        }
        Detail detail = null;
        if (buf.readBoolean()) {
            String id = buf.readUtf(64);
            String name = buf.readUtf(64);
            int type = buf.readVarInt();
            int form = buf.readVarInt();
            int license = buf.readVarInt();
            int status = buf.readVarInt();
            long capital = buf.readLong();
            long bal = buf.readLong();
            int terminals = buf.readVarInt();
            CompanyReport current = readReport(buf, id);
            CompanyReport last = buf.readBoolean() ? readReport(buf, id) : null;
            int emps = Math.min(buf.readVarInt(), MAX_EMPLOYEES);
            List<Employee> employees = new ArrayList<>(emps);
            for (int i = 0; i < emps; i++) {
                employees.add(new Employee(buf.readUtf(64), buf.readUtf(64), buf.readBoolean(), buf.readVarInt(), buf.readVarLong()));
            }
            detail = new Detail(id, name, type, form, license, status, capital, bal, terminals, current, last, employees);
        }
        return new CompanySnapshot(containerId, day, balance, rules, banks, companies, detail,
                buf.readUtf(128), buf.readLong(), buf.readVarInt(), buf.readBoolean());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
