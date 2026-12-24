package sk.realms.civilization.net;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStackTemplate;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.core.Admin;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Habits;
import sk.realms.civilization.core.House;
import sk.realms.civilization.core.Lab;
import sk.realms.civilization.core.Ring;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Substance;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.HouseService;
import sk.realms.civilization.world.MoneyService;
import sk.realms.civilization.world.PlayerHabits;
import sk.realms.civilization.world.RingService;
import sk.realms.economy.world.EconomyService;

/**
 * Dielňa, štvrte, súperi, liečba a dlžníci pre obrazovku. Cudzí hráč dostane len zákon a vlastný návyk; pozornosť stráže ide
 * aj majiteľovi len ako stupeň {@code signs}.
 */
public record RingSnapshot(boolean built, boolean substances, LabLine lab, Optional<BatchLine> batch, List<LotLine> lots, List<DistrictLine> districts, NetLine net, List<RivalLine> rivals, Optional<WarLine> war,
                           int raid, boolean raidLab, List<Ring.Entry> log, List<PatientLine> patients, List<DebtorLine> debtors, List<HoldingLine> holdings, HabitLine habit, int alcoholLaw, int substanceLaw) {
    /** {@code what} −1 = len byliny; {@code raw}: suroviny troch látok v sklade; {@code closed} = kľúč dôvodu, prečo dielňa stojí. */
    public record LabLine(int what, int cover, int level, int made, int practice, long book, int control, boolean master, int dilution, int seal, int name, int signs, boolean vent, String closed, int herbs, int herbsYesterday, long herbPrice, int skill, int staff, List<Integer> raw) {
        static final LabLine NONE = new LabLine(-1, 0, 1, 0, 0, 0, 50, true, 0, 0, 0, 0, false, "", 0, 0, 0, 0, 0, List.of(0, 0, 0));
    }

    public record BatchLine(int what, int raw, int stage, int percent, int meter, int quality) {
    }

    public record LotLine(int what, int grade, int dilution, int seal, int count, long price) {
    }

    /** {@code share}: hráč, Magda, Kolárovci, Havran v %. */
    public record DistrictLine(List<Integer> share, int full, int dealers, int demand) {
    }

    public record NetLine(int bulk, boolean house, int wash, long dirt, boolean protect, boolean smuggle, int bribe, int rehab, int sold, long income, long washed, long cart, long black, long wage, int hooked, int beds) {
        static final NetLine NONE = new NetLine(0, false, 0, 0, false, false, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    public record RivalLine(int influence, int stage, long peace) {
    }

    public record WarLine(int rival, int days, int dead, int fallen, int cap) {
    }

    /** {@code detox} = koľko dní liečby zostáva. */
    public record PatientLine(UUID id, String name, int level, int what, int detox) {
    }

    public record DebtorLine(UUID id, String name, long sum, int days, boolean collect, long purse) {
    }

    /** Podnik podsvetia: {@code law} zákon, ktorý preň platí, {@code state} = kľúč stavu. */
    public record HoldingLine(String name, int law, String state, long account, long income) {
    }

    public record HabitLine(int level, int what, int detox, int risk, boolean today) {
        static final HabitLine NONE = new HabitLine(0, 0, 0, 0, false);
    }

    public static final RingSnapshot NONE = new RingSnapshot(false, false, LabLine.NONE, Optional.empty(), List.of(), List.of(), NetLine.NONE, List.of(), Optional.empty(), 0, false, List.of(), List.of(), List.of(), List.of(), HabitLine.NONE, 0, 0);

    public static RingSnapshot of(ServerPlayer player, CivilizationState state, Settlement s) {
        MinecraftServer server = player.level().getServer();
        long day = CivilizationService.day(server), wage = MoneyService.cityWage(server);
        Habits.Habit mine = PlayerHabits.of(player);
        HabitLine habit = new HabitLine(mine.level, mine.what.ordinal(), mine.detox, mine.risk, mine.brew == day);
        Admin a = s.admin();
        Site x = RingService.herbary(state, s);
        boolean on = RingService.substances();
        if (!s.owner().equals(player.getUUID())) return new RingSnapshot(x != null, on, LabLine.NONE, Optional.empty(), List.of(), List.of(), NetLine.NONE, List.of(), Optional.empty(), 0, false, List.of(), List.of(), List.of(), List.of(), habit, a.alcohol.ordinal(), a.substances.ordinal());
        Ring g = a.ring();
        LabLine lab = LabLine.NONE;
        Optional<BatchLine> batch = Optional.empty();
        List<LotLine> lots = new ArrayList<>();
        if (x != null) {
            Lab l = x.workplace().lab();
            List<Integer> raw = new ArrayList<>();
            for (Substance q : Substance.values()) raw.add((int) Math.min(9999, s.stock().count(new ItemStackTemplate(q.raw()))));
            int skill = x.workplace().staff.stream().mapToInt(c -> c.skill(sk.realms.civilization.core.Job.HERBALIST)).max().orElse(0);
            String closed = !on ? "realms_civilization.lab.off" : l.shut >= day ? "realms_civilization.lab.shut" : l.what != null && l.idle >= day ? "realms_civilization.lab.idle" : x.workplace().staff.isEmpty() ? "realms_civilization.lab.no_staff" : "";
            lab = new LabLine(l.what == null ? -1 : l.what.ordinal(), l.cover, l.level, l.made, l.practice(), wage * l.book(), l.control, l.master, l.dilution, l.seal, l.name, l.heat >= 80 ? 3 : l.heat >= 60 ? 2 : l.heat >= 30 ? 1 : 0, l.vent, closed, l.herbs, l.herbsYesterday, Math.max(1, wage * 8 / 100), skill, x.workplace().staff.size(), raw);
            if (l.batch != null) batch = Optional.of(new BatchLine(l.batch.what.ordinal(), l.batch.raw, l.batch.stage.ordinal(), l.batch.percent(), l.batch.meter, l.batch.quality()));
            for (Lab.Lot q : l.stash) if (lots.size() < 24) lots.add(new LotLine(q.what().ordinal(), q.grade().ordinal(), q.dilution(), q.seal(), q.count(), q.what().street(wage, q.grade(), q.dilution(), a.substances)));
        }
        List<DistrictLine> districts = new ArrayList<>();
        for (Ring.District d : g.districts) districts.add(new DistrictLine(java.util.Arrays.stream(d.share).boxed().toList(), d.full, d.dealers, g.demand(d, lab.name)));
        List<RivalLine> rivals = new ArrayList<>();
        for (Ring.Rival v : Ring.Rival.values()) rivals.add(new RivalLine(g.influence(v), g.stage(v).ordinal(), RingService.peace(server, g, v)));
        List<PatientLine> patients = new ArrayList<>();
        List<Citizen> all = state.citizensOf(s);
        for (Citizen c : all) if (c.habit.level > 0 || c.habit.detox > 0) patients.add(new PatientLine(c.id(), c.fullName(), c.habit.level, c.habit.what.ordinal(), c.habit.detox));
        patients.sort(java.util.Comparator.comparingInt((PatientLine p) -> p.detox > 0 ? 0 : 1).thenComparingInt(p -> -p.level));
        Site palace = HouseService.palace(state, s);
        House h = palace == null ? null : palace.workplace().house();
        List<DebtorLine> debtors = new ArrayList<>();
        if (h != null) h.tabs.forEach((id, d) -> {
            Citizen c = state.citizen(id);
            if (c != null) debtors.add(new DebtorLine(id, c.fullName(), d.sum(), (int) Math.max(0, day - d.since()), d.collect(), c.purse()));
        });
        NetLine net = new NetLine(g.bulk, g.house, g.wash, g.dirt, g.protect, g.smuggle, g.bribe, g.rehab, g.sold.values().stream().mapToInt(Integer::intValue).sum(), g.income, g.washed, g.cart, RingService.blackMoney(server, s), wage, Habits.share(all), RingService.freeBeds(state, s));
        Site raided = g.raid == null ? null : state.site(g.raid.site());
        return new RingSnapshot(x != null, on, lab, batch, lots, districts, net, rivals, Optional.ofNullable(g.war).map(w -> new WarLine(w.rival().ordinal(), (int) (day - w.since()), w.dead(), w.fallen(), w.cap())),
                g.raid == null ? 0 : g.raid.left(), raided != null && raided.kind() == Blueprint.Kind.HERBARY, List.copyOf(g.log), patients.size() > 200 ? patients.subList(0, 200) : patients, debtors, holdings(server, state, s, x, palace, g, lab, wage), habit, a.alcohol.ordinal(), a.substances.ordinal());
    }

    private static List<HoldingLine> holdings(MinecraftServer server, CivilizationState state, Settlement s, Site lab, Site palace, Ring g, LabLine l, long wage) {
        List<HoldingLine> out = new ArrayList<>();
        var ledger = EconomyService.state(server).ledger();
        Admin a = s.admin();
        if (palace != null) {
            House h = palace.workplace().house();
            String account = HouseService.account(server, s, palace);
            out.add(new HoldingLine("palace", a.houses.ordinal(), h.open ? "open" : "closed", ledger.hasAccount(account) ? ledger.balance(account) : 0, h.nights.isEmpty() ? 0 : h.nights.getFirst().takings()));
        }
        for (Site x : state.sitesOf(s.id())) if (x.working() && x.kind() == Blueprint.Kind.BREWERY) {
            out.add(new HoldingLine("brewery", a.alcohol.ordinal(), x.workplace().staff.isEmpty() ? "closed" : "open", 0, 0));
            break;
        }
        if (lab != null) {
            String account = RingService.cover(server, s, lab);
            out.add(new HoldingLine("herbary", Admin.Law.ALLOWED.ordinal(), l.herbsYesterday > 0 ? "open" : "empty", ledger.hasAccount(account) ? ledger.balance(account) : 0, l.herbsYesterday * l.herbPrice));
            if (l.what >= 0) out.add(new HoldingLine("lab", a.substances.ordinal(), l.closed.isEmpty() ? "open" : "closed", RingService.blackMoney(server, s), g.income));
        }
        if (g.dealers() > 0) out.add(new HoldingLine("dealers", a.substances.ordinal(), "open", 0, 0));
        if (g.smuggle) out.add(new HoldingLine("smugglers", Admin.Law.BANNED.ordinal(), "open", 0, g.cart * 35 / 100));
        if (g.protect) out.add(new HoldingLine("protection", Admin.Law.BANNED.ordinal(), g.influence() > 0 ? "open" : "empty", 0, wage * g.influence() / 12));
        return out;
    }

    static void write(RegistryFriendlyByteBuf buf, RingSnapshot s) {
        buf.writeBoolean(s.built).writeBoolean(s.substances);
        LabLine l = s.lab;
        buf.writeInt(l.what);
        buf.writeVarInt(l.cover).writeVarInt(l.level).writeVarInt(l.made).writeVarInt(l.practice).writeVarLong(l.book).writeVarInt(l.control);
        buf.writeBoolean(l.master);
        buf.writeVarInt(l.dilution).writeVarInt(l.seal).writeVarInt(l.name).writeVarInt(l.signs);
        buf.writeBoolean(l.vent);
        buf.writeUtf(l.closed, 128).writeVarInt(l.herbs).writeVarInt(l.herbsYesterday).writeVarLong(l.herbPrice).writeVarInt(l.skill).writeVarInt(l.staff);
        buf.writeCollection(l.raw, (b, v) -> b.writeVarInt(v));
        buf.writeOptional(s.batch, (b, v) -> b.writeVarInt(v.what).writeVarInt(v.raw).writeVarInt(v.stage).writeVarInt(v.percent).writeVarInt(v.meter).writeVarInt(v.quality));
        buf.writeCollection(s.lots, (b, v) -> b.writeVarInt(v.what).writeVarInt(v.grade).writeVarInt(v.dilution).writeVarInt(v.seal).writeVarInt(v.count).writeVarLong(v.price));
        buf.writeCollection(s.districts, (b, v) -> {
            b.writeCollection(v.share, (c, i) -> c.writeVarInt(i));
            b.writeVarInt(v.full).writeVarInt(v.dealers).writeVarInt(v.demand);
        });
        NetLine n = s.net;
        buf.writeVarInt(n.bulk).writeVarInt(n.wash).writeVarLong(n.dirt).writeVarInt(n.bribe).writeVarInt(n.rehab).writeVarInt(n.sold).writeVarLong(n.income).writeVarLong(n.washed).writeVarLong(n.cart).writeVarLong(n.black).writeVarLong(n.wage).writeVarInt(n.hooked).writeVarInt(n.beds);
        buf.writeBoolean(n.house).writeBoolean(n.protect).writeBoolean(n.smuggle);
        buf.writeCollection(s.rivals, (b, v) -> b.writeVarInt(v.influence).writeVarInt(v.stage).writeVarLong(v.peace));
        buf.writeOptional(s.war, (b, v) -> b.writeVarInt(v.rival).writeVarInt(v.days).writeVarInt(v.dead).writeVarInt(v.fallen).writeVarInt(v.cap));
        buf.writeVarInt(s.raid);
        buf.writeBoolean(s.raidLab);
        buf.writeCollection(s.log, (b, v) -> b.writeVarLong(v.day()).writeUtf(v.key(), 64).writeUtf(v.a(), 64).writeUtf(v.b(), 64));
        buf.writeCollection(s.patients, (b, v) -> b.writeUUID(v.id).writeUtf(v.name, 64).writeVarInt(v.level).writeVarInt(v.what).writeVarInt(v.detox));
        buf.writeCollection(s.debtors, (b, v) -> {
            b.writeUUID(v.id).writeUtf(v.name, 64).writeVarLong(v.sum).writeVarInt(v.days).writeVarLong(v.purse);
            b.writeBoolean(v.collect);
        });
        buf.writeCollection(s.holdings, (b, v) -> b.writeUtf(v.name, 32).writeVarInt(v.law).writeUtf(v.state, 32).writeVarLong(v.account).writeVarLong(v.income));
        buf.writeVarInt(s.habit.level).writeVarInt(s.habit.what).writeVarInt(s.habit.detox).writeVarInt(s.habit.risk);
        buf.writeBoolean(s.habit.today);
        buf.writeVarInt(s.alcoholLaw).writeVarInt(s.substanceLaw);
    }

    static RingSnapshot read(RegistryFriendlyByteBuf buf) {
        boolean built = buf.readBoolean(), on = buf.readBoolean();
        LabLine lab = new LabLine(buf.readInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarLong(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(),
                buf.readUtf(128), buf.readVarInt(), buf.readVarInt(), buf.readVarLong(), buf.readVarInt(), buf.readVarInt(), buf.readList(b -> b.readVarInt()));
        Optional<BatchLine> batch = buf.readOptional(b -> new BatchLine(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt()));
        List<LotLine> lots = buf.readList(b -> new LotLine(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarLong()));
        List<DistrictLine> districts = buf.readList(b -> new DistrictLine(b.readList(c -> c.readVarInt()), b.readVarInt(), b.readVarInt(), b.readVarInt()));
        int bulk = buf.readVarInt(), wash = buf.readVarInt();
        long dirt = buf.readVarLong();
        int bribe = buf.readVarInt(), rehab = buf.readVarInt(), sold = buf.readVarInt();
        long income = buf.readVarLong(), washed = buf.readVarLong(), cart = buf.readVarLong(), black = buf.readVarLong(), wage = buf.readVarLong();
        int hooked = buf.readVarInt(), beds = buf.readVarInt();
        boolean house = buf.readBoolean(), protect = buf.readBoolean(), smuggle = buf.readBoolean();
        NetLine net = new NetLine(bulk, house, wash, dirt, protect, smuggle, bribe, rehab, sold, income, washed, cart, black, wage, hooked, beds);
        return new RingSnapshot(built, on, lab, batch, lots, districts, net, buf.readList(b -> new RivalLine(b.readVarInt(), b.readVarInt(), b.readVarLong())),
                buf.readOptional(b -> new WarLine(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt())), buf.readVarInt(), buf.readBoolean(),
                buf.readList(b -> new Ring.Entry(b.readVarLong(), b.readUtf(64), b.readUtf(64), b.readUtf(64))),
                buf.readList(b -> new PatientLine(b.readUUID(), b.readUtf(64), b.readVarInt(), b.readVarInt(), b.readVarInt())),
                buf.readList(b -> {
                    UUID id = b.readUUID();
                    String name = b.readUtf(64);
                    long sum = b.readVarLong();
                    int days = b.readVarInt();
                    long purse = b.readVarLong();
                    return new DebtorLine(id, name, sum, days, b.readBoolean(), purse);
                }),
                buf.readList(b -> new HoldingLine(b.readUtf(32), b.readVarInt(), b.readUtf(32), b.readVarLong(), b.readVarLong())),
                new HabitLine(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean()), buf.readVarInt(), buf.readVarInt());
    }
}
