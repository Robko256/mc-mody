package sk.realms.civilization.net;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import sk.realms.civilization.build.DistrictService;
import sk.realms.civilization.build.WallService;
import sk.realms.civilization.core.Admin;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Wall;
import sk.realms.civilization.world.StewardService;
import sk.realms.civilization.world.TownService;

/** Správa mesta pre obrazovku: územie, návrh štvrte, hradby, stav budov, stráže a správcovia. */
public record TownSnapshot(int nextRadius, List<Integer> expansion, String expandProblem, int safety, int guards, int guardsNeeded, int repelled,
                           Optional<DraftLine> draft, Optional<WallLine> wall, List<StateLine> states, List<StewardLine> stewards, List<ProposalLine> proposals, List<LogLine> log) {
    public record LotLine(UUID id, String plan, BlockPos at, int facing) {
    }

    /** {@code streets}: štvorice x0 z0 x1 z1. */
    public record DraftLine(UUID id, int purpose, int x0, int z0, int x1, int z1, List<LotLine> lots, List<Integer> streets) {
    }

    /** {@code gates}: dvojice x z. */
    public record WallLine(int x0, int z0, int x1, int z1, int percent, boolean waiting, boolean razing, List<Integer> gates) {
    }

    /** Stav budovy v %, počet vybúraných blokov a či ju postavil hráč. */
    public record StateLine(UUID site, int percent, int broken, boolean own) {
    }

    public record StewardLine(int office, UUID who, String name, int freedom, int limit) {
    }

    public record ProposalLine(UUID id, int office, int act, String what, int amount, long cost) {
    }

    public record LogLine(long day, int office, int act, String what, int amount, long cost, boolean asked) {
    }

    public static TownSnapshot of(ServerLevel level, CivilizationState state, Settlement s, List<Site> sites, List<Citizen> people) {
        Admin a = s.admin();
        Optional<DraftLine> draft = Optional.empty();
        if (s.draft != null) {
            DistrictService.Draft d = s.draft;
            List<Integer> streets = new ArrayList<>();
            for (var t : d.streets()) streets.addAll(List.of(t.x0(), t.z0(), t.x1(), t.z1()));
            draft = Optional.of(new DraftLine(d.id(), d.purpose().ordinal(), d.x0(), d.z0(), d.x1(), d.z1(),
                    d.lots().stream().map(l -> new LotLine(l.id(), l.plan().id(), l.origin(), l.facing().ordinal())).toList(), streets));
        }
        Optional<WallLine> wall = Optional.empty();
        if (a.wall != null) {
            Wall w = a.wall;
            WallService.list(s, w);
            List<Integer> gates = new ArrayList<>();
            for (int g : w.gates) gates.addAll(List.of(w.at(g)[0], w.at(g)[1]));
            wall = Optional.of(new WallLine(w.x0, w.z0, w.x1, w.z1, w.percent(), w.waiting, w.razing, gates));
        }
        List<StateLine> states = new ArrayList<>();
        for (Site x : sites) if (x.done() && x.kind() != null) states.add(new StateLine(x.id(), x.conditionPercent(), x.broken.size(), x.own()));
        states.sort(java.util.Comparator.comparing(StateLine::own).thenComparingInt(StateLine::percent));
        List<StewardLine> stewards = new ArrayList<>();
        a.stewards.forEach((office, st) -> {
            Citizen c = state.citizen(st.who());
            if (c != null) stewards.add(new StewardLine(office.ordinal(), st.who(), c.fullName(), st.freedom().ordinal(), st.limit()));
        });
        List<LogLine> log = new ArrayList<>();
        for (Admin.Entry e : a.log) log.addFirst(new LogLine(e.day(), e.office().ordinal(), e.act().ordinal(), e.what(), e.amount(), e.cost(), e.asked()));
        int[] need = TownService.expansion(s);
        return new TownSnapshot(TownService.nextRadius(s), List.of(need[0], need[1], need[2]), TownService.expandProblem(state, s), TownService.safety(s, sites, people),
                (int) people.stream().filter(c -> c.job() == Job.GUARD).count(), Math.max(1, (people.size() + TownService.PER_GUARD - 1) / TownService.PER_GUARD), a.repelled, draft, wall, states, stewards,
                a.proposals.stream().map(p -> new ProposalLine(p.id(), p.office().ordinal(), p.act().ordinal(), StewardService.label(p), p.amount(), p.cost())).toList(), log);
    }

    private static void ints(RegistryFriendlyByteBuf buf, List<Integer> list) { buf.writeCollection(list, (b, v) -> b.writeInt(v)); }
    private static List<Integer> ints(RegistryFriendlyByteBuf buf) { return buf.readList(b -> b.readInt()); }

    static void write(RegistryFriendlyByteBuf buf, TownSnapshot t) {
        buf.writeVarInt(t.nextRadius);
        ints(buf, t.expansion);
        buf.writeUtf(t.expandProblem, 128).writeVarInt(t.safety).writeVarInt(t.guards).writeVarInt(t.guardsNeeded).writeVarInt(t.repelled);
        buf.writeBoolean(t.draft.isPresent());
        t.draft.ifPresent(d -> {
            buf.writeUUID(d.id).writeVarInt(d.purpose);
            ints(buf, List.of(d.x0, d.z0, d.x1, d.z1));
            buf.writeCollection(d.lots, (b, l) -> {
                b.writeUUID(l.id);
                b.writeUtf(l.plan, 64);
                b.writeBlockPos(l.at);
                b.writeVarInt(l.facing);
            });
            ints(buf, d.streets);
        });
        buf.writeBoolean(t.wall.isPresent());
        t.wall.ifPresent(w -> {
            ints(buf, List.of(w.x0, w.z0, w.x1, w.z1, w.percent));
            buf.writeBoolean(w.waiting);
            buf.writeBoolean(w.razing);
            ints(buf, w.gates);
        });
        buf.writeCollection(t.states, (b, x) -> {
            b.writeUUID(x.site);
            b.writeVarInt(x.percent);
            b.writeVarInt(x.broken);
            b.writeBoolean(x.own);
        });
        buf.writeCollection(t.stewards, (b, x) -> {
            b.writeVarInt(x.office);
            b.writeUUID(x.who);
            b.writeUtf(x.name, 64);
            b.writeVarInt(x.freedom);
            b.writeVarInt(x.limit);
        });
        buf.writeCollection(t.proposals, (b, x) -> {
            b.writeUUID(x.id);
            b.writeVarInt(x.office);
            b.writeVarInt(x.act);
            b.writeUtf(x.what, 128);
            b.writeVarInt(x.amount);
            b.writeVarLong(x.cost);
        });
        buf.writeCollection(t.log, (b, x) -> {
            b.writeVarLong(x.day);
            b.writeVarInt(x.office);
            b.writeVarInt(x.act);
            b.writeUtf(x.what, 128);
            b.writeVarInt(x.amount);
            b.writeVarLong(x.cost);
            b.writeBoolean(x.asked);
        });
    }

    static TownSnapshot read(RegistryFriendlyByteBuf buf) {
        int next = buf.readVarInt();
        List<Integer> expansion = ints(buf);
        String problem = buf.readUtf(128);
        int safety = buf.readVarInt(), guards = buf.readVarInt(), needed = buf.readVarInt(), repelled = buf.readVarInt();
        Optional<DraftLine> draft = Optional.empty();
        if (buf.readBoolean()) {
            UUID id = buf.readUUID();
            int purpose = buf.readVarInt();
            List<Integer> n = ints(buf);
            List<LotLine> lots = buf.readList(b -> new LotLine(b.readUUID(), b.readUtf(64), b.readBlockPos(), b.readVarInt()));
            draft = Optional.of(new DraftLine(id, purpose, n.get(0), n.get(1), n.get(2), n.get(3), lots, ints(buf)));
        }
        Optional<WallLine> wall = Optional.empty();
        if (buf.readBoolean()) {
            List<Integer> n = ints(buf);
            boolean waiting = buf.readBoolean(), razing = buf.readBoolean();
            wall = Optional.of(new WallLine(n.get(0), n.get(1), n.get(2), n.get(3), n.get(4), waiting, razing, ints(buf)));
        }
        return new TownSnapshot(next, expansion, problem, safety, guards, needed, repelled, draft, wall,
                buf.readList(b -> new StateLine(b.readUUID(), b.readVarInt(), b.readVarInt(), b.readBoolean())),
                buf.readList(b -> new StewardLine(b.readVarInt(), b.readUUID(), b.readUtf(64), b.readVarInt(), b.readVarInt())),
                buf.readList(b -> new ProposalLine(b.readUUID(), b.readVarInt(), b.readVarInt(), b.readUtf(128), b.readVarInt(), b.readVarLong())),
                buf.readList(b -> new LogLine(b.readVarLong(), b.readVarInt(), b.readVarInt(), b.readUtf(128), b.readVarInt(), b.readVarLong(), b.readBoolean())));
    }
}
