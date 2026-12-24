package sk.realms.civilization.net;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStackTemplate;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.FoodStore;
import sk.realms.civilization.core.Haul;
import sk.realms.civilization.core.Housing;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Outlook;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.InstitutionService;
import sk.realms.civilization.world.MoneyService;
import sk.realms.civilization.world.RealmService;

/** Sídla hráča pre obrazovku; cudziemu hráčovi sa neposiela nič. {@code charter} = druh vystrojeného sídla, −1 = nikto nečaká. */
public record RealmSnapshot(UUID here, List<Place> places, int charter, boolean charterHere, String charterProblem, String promoteProblem, List<HaulLine> hauls, List<OrderLine> orders, Nether nether, List<Note> notes) {
    /** {@code money} −1 = bez účtu, {@code food} desatiny dňa. */
    public record Place(UUID id, String name, String owner, int kind, BlockPos at, int people, int beds, int jobs, int idle, int mood, long food, long money, boolean subsidy, boolean hall, boolean portal, int away) {
    }

    /** Voz: {@code waiting} = stojí pred plným skladom. */
    public record HaulLine(UUID from, UUID to, ItemStackTemplate item, int count, int percent, boolean waiting) {
    }

    /** Stále zásobovanie sídla {@code to}. */
    public record OrderLine(UUID from, UUID to, ItemStackTemplate item, int keep) {
    }

    public record LoadLine(ItemStackTemplate item, int count) {
    }

    /** Výprava: {@code percent} −1 = nikto nie je na ceste. */
    public record Nether(List<UUID> members, int percent, int days, boolean standing, int trips, List<LoadLine> found, int hurt, String problem, long food, long foodNeed) {
    }

    /** Inštitúcia: voda okolo prístavu v % (−1 = nemeralo sa) a riadky modu, ktorý ju prevzal. */
    public record Note(UUID site, int water, List<Component> lines) {
    }

    private static final RealmSnapshot EMPTY = new RealmSnapshot(CivSnapshot.NONE, List.of(), -1, false, "", "", List.of(), List.of(), new Nether(List.of(), -1, 0, false, 0, List.of(), 0, "", 0, 0), List.of());

    public static RealmSnapshot of(ServerPlayer player, CivilizationState state, Settlement s) {
        if (!s.owner().equals(player.getUUID())) return EMPTY;
        MinecraftServer server = player.level().getServer();
        long time = server.overworld().getGameTime();
        int per = CivilizationConfig.nutritionPerDay();
        List<Place> places = new ArrayList<>();
        List<OrderLine> orders = new ArrayList<>();
        int charter = -1;
        boolean charterHere = false;
        for (Settlement x : state.realm(s.owner())) {
            List<Citizen> people = state.citizensOf(x);
            Outlook o = x.outlook();
            if (o.charter != null) {
                charter = o.charter.kind().ordinal();
                charterHere = x == s;
            }
            for (Outlook.Order r : o.orders) orders.add(new OrderLine(r.from(), x.id(), r.item(), r.keep()));
            places.add(new Place(x.id(), x.name(), x.ownerName(), o.kind.ordinal(), x.center(), people.size(), Housing.freeBeds(x, people.size()), RealmService.vacancies(state, x, people),
                    (int) people.stream().filter(c -> c.worker() && c.job() == Job.NONE).count(), (int) people.stream().mapToInt(c -> c.mood).average().orElse(0),
                    x.warehouses().isEmpty() ? 0 : FoodStore.daysTenths(CivilizationService.food(x), (int) CivilizationService.need(people, per), 1),
                    x.budget().open ? MoneyService.balance(server, x) : -1, o.subsidy, x.townHall(), o.portal != null, (int) people.stream().filter(c -> c.away).count()));
        }
        List<Note> notes = new ArrayList<>();
        for (Site x : state.sitesOf(s.id())) if (x.kind() != null && x.kind().institution() && x.working()) notes.add(new Note(x.id(), x.workplace().water, InstitutionService.lines(server, state, x)));
        List<HaulLine> hauls = new ArrayList<>();
        for (Haul h : state.hauls()) if (h.from().equals(s.id()) || h.to().equals(s.id())) hauls.add(new HaulLine(h.from(), h.to(), h.item(), h.count(), h.percent(time), h.arrive() <= time));
        Outlook o = s.outlook();
        Outlook.Expedition e = o.expedition;
        Nether nether = new Nether(e == null ? List.of() : e.members(), e == null ? -1 : e.percent(time), e == null ? 0 : (int) Math.max(1, (e.arrive() - time + CivilizationService.TICKS_PER_DAY - 1) / CivilizationService.TICKS_PER_DAY), o.standing, o.trips,
                o.found.stream().map(l -> new LoadLine(l.item(), l.count())).toList(), o.hurt, RealmService.expeditionProblem(state, s), CivilizationService.food(s), RealmService.partyFood());
        return new RealmSnapshot(s.id(), places, charter, charterHere, s.citizens().size() < RealmService.SETTLERS_FROM ? "realms_civilization.charter.people" : "", RealmService.promoteProblem(s), hauls, orders, nether, notes);
    }

    static void write(RegistryFriendlyByteBuf buf, RealmSnapshot r) {
        buf.writeUUID(r.here);
        buf.writeCollection(r.places, (b, p) -> {
            b.writeUUID(p.id);
            b.writeUtf(p.name, 64).writeUtf(p.owner, 64).writeVarInt(p.kind).writeBlockPos(p.at);
            b.writeVarInt(p.people).writeVarInt(p.beds).writeVarInt(p.jobs).writeVarInt(p.idle).writeVarInt(p.mood);
            b.writeLong(p.food);
            b.writeLong(p.money);
            b.writeBoolean(p.subsidy);
            b.writeBoolean(p.hall);
            b.writeBoolean(p.portal);
            b.writeVarInt(p.away);
        });
        buf.writeInt(r.charter);
        buf.writeBoolean(r.charterHere);
        buf.writeUtf(r.charterProblem, 128).writeUtf(r.promoteProblem, 128);
        buf.writeCollection(r.hauls, (b, h) -> {
            b.writeUUID(h.from).writeUUID(h.to);
            ItemStackTemplate.STREAM_CODEC.encode(buf, h.item);
            b.writeVarInt(h.count).writeVarInt(h.percent);
            b.writeBoolean(h.waiting);
        });
        buf.writeCollection(r.orders, (b, o) -> {
            b.writeUUID(o.from).writeUUID(o.to);
            ItemStackTemplate.STREAM_CODEC.encode(buf, o.item);
            b.writeVarInt(o.keep);
        });
        Nether n = r.nether;
        buf.writeCollection(n.members, (b, id) -> b.writeUUID(id));
        buf.writeInt(n.percent);
        buf.writeVarInt(n.days);
        buf.writeBoolean(n.standing);
        buf.writeVarInt(n.trips);
        buf.writeCollection(n.found, (b, l) -> {
            ItemStackTemplate.STREAM_CODEC.encode(buf, l.item);
            b.writeVarInt(l.count);
        });
        buf.writeVarInt(n.hurt).writeUtf(n.problem, 128).writeVarLong(n.food).writeVarLong(n.foodNeed);
        buf.writeCollection(r.notes, (b, x) -> {
            b.writeUUID(x.site).writeInt(x.water);
            b.writeCollection(x.lines, (c, l) -> ComponentSerialization.STREAM_CODEC.encode(buf, l));
        });
    }

    static RealmSnapshot read(RegistryFriendlyByteBuf buf) {
        return new RealmSnapshot(buf.readUUID(),
                buf.readList(b -> new Place(b.readUUID(), b.readUtf(64), b.readUtf(64), b.readVarInt(), b.readBlockPos(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readLong(), b.readLong(), b.readBoolean(), b.readBoolean(), b.readBoolean(), b.readVarInt())),
                buf.readInt(), buf.readBoolean(), buf.readUtf(128), buf.readUtf(128),
                buf.readList(b -> new HaulLine(b.readUUID(), b.readUUID(), ItemStackTemplate.STREAM_CODEC.decode(buf), b.readVarInt(), b.readVarInt(), b.readBoolean())),
                buf.readList(b -> new OrderLine(b.readUUID(), b.readUUID(), ItemStackTemplate.STREAM_CODEC.decode(buf), b.readVarInt())),
                new Nether(buf.readList(b -> b.readUUID()), buf.readInt(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), buf.readList(b -> new LoadLine(ItemStackTemplate.STREAM_CODEC.decode(buf), b.readVarInt())),
                        buf.readVarInt(), buf.readUtf(128), buf.readVarLong(), buf.readVarLong()),
                buf.readList(b -> new Note(b.readUUID(), b.readInt(), b.readList(c -> ComponentSerialization.STREAM_CODEC.decode(buf)))));
    }
}
