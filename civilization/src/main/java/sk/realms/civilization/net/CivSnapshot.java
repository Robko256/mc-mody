package sk.realms.civilization.net;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.codec.StreamDecoder;
import net.minecraft.network.codec.StreamEncoder;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStackTemplate;
import sk.realms.civilization.RealmsCivilization;

/** Server → klient: čo zobrazí správa osady. Klient nič nepočíta, plány stavieb pozná z modu. */
public record CivSnapshot(int containerId, int place, String name, String ownerName, boolean owner, long day, int radius, Numbers numbers,
                          int mode, boolean auto, BlockPos center, String notice, int migration, int focus, boolean focusLocked, List<Integer> materials, UUID here,
                          List<ProblemLine> problems, List<CitizenLine> citizens, List<StockLine> stock, List<MoveLine> moves, List<SiteLine> sites, List<WorkLine> works, List<ZoneLine> zones, List<GuestLine> guests,
                          int roadStyle, List<RoadLine> roads, Streets streets, List<EventLine> events, List<TripLine> trips, MoneySnapshot money, TownSnapshot town, DenSnapshot den, RingSnapshot ring, RealmSnapshot realm) implements CustomPacketPayload {
    public static final int MAX_CITIZENS = 1000, MAX_STOCK = 160;
    public static final UUID NONE = new UUID(0, 0);

    public record Numbers(boolean townHall, int population, int beds, int homeless, int warehouses, int shelves, int slotsUsed, int slotsTotal, long food, long foodDaysTenths) {
    }

    public record ProblemLine(int problem, int value) {
    }

    /** {@code home}: kľúč druhu budovy, „own“ mimo stavieb osady, prázdne bez postele. */
    public record CitizenLine(UUID id, String name, int age, boolean female, int role, int job, String home, UUID homeSite, boolean hungry, boolean sleeping, UUID site, UUID work, boolean chosen, int skill, Life life) {
    }

    /** Rodina a stav: percentá, dni choroby, dôvody spokojnosti ako dvojice (poradie v {@code Mood.Reason}, body), úspory, denná mzda a vyplatený podiel (−1 = bez mzdy). */
    public record Life(UUID partner, List<UUID> parents, int mood, int health, int sick, int schooling, List<Integer> why, long purse, long wage, int paid) {
    }

    /** Udalosť z kroniky od najnovšej. */
    public record EventLine(long day, int kind, String who, String other, int years) {
    }

    /** Pracovisko {@code id} (stavba): {@code brewing} várky v sudoch, {@code ready} najskoršia z nich v percentách. */
    public record WorkLine(UUID id, int status, int staff, int wanted, int today, int yesterday, int drink, int brewing, int ready, Craft craft) {
    }

    /** Dôležitosť, tovar čakajúci na odvoz, štôlne bane, práca do ďalšej štôlne a trojice (cieľ, zásoba, dnes vyťažené) podľa poradia receptov; {@code company} = firma, ktorej patrí. */
    public record Craft(int priority, int waiting, int level, int digging, List<Integer> goods, String company) {
    }

    /** Zásielka na ceste do skladu. */
    public record TripLine(UUID store, UUID from, String courier, ItemStackTemplate item, int count, int percent) {
    }

    /** Pozemok pracoviska {@code site}; {@code status} −1 = bez problému, {@code cells} políčka, stromy alebo zvieratá. */
    public record ZoneLine(UUID id, UUID site, int use, int x0, int z0, int x1, int z1, int percent, boolean working, int cells, int status) {
    }

    public record GuestLine(UUID id, String name, boolean female, int age, int trade, int skill, ItemStackTemplate wish, int count, long have, int days) {
    }

    /** Cesta: {@code cells} = políčka osi (stĺpec × strana územia + riadok, od rohu územia), {@code site} budova alebo {@code NONE}. */
    public record RoadLine(UUID id, UUID site, int percent, boolean waiting, List<Integer> cells) {
    }

    /** Infraštruktúra: maska zapnutých častí, osvetlenie ciest v %, stav častí v % (−1 = nič) a políčka lámp ako v {@link RoadLine}. */
    public record Streets(int mask, int lit, boolean waiting, List<Integer> percent, List<Integer> lamps) {
    }

    public record StockLine(ItemStackTemplate item, long count) {
    }

    public record MoveLine(long day, int reason, ItemStackTemplate item, long count) {
    }

    /** {@code need}: suroviny podľa poradia {@code Material} (kusy, ktoré stavba ešte spotrebuje), {@code missing}: z nich chýba v sklade. */
    public record SiteLine(UUID id, String plan, int state, int status, int percent, int crew, List<Integer> need, List<Integer> missing, BlockPos at, int facing) {
    }

    public static final Type<CivSnapshot> TYPE = new Type<>(Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CivSnapshot> STREAM_CODEC = StreamCodec.of(CivSnapshot::write, CivSnapshot::read);

    private static <T> void list(RegistryFriendlyByteBuf buf, List<T> list, StreamEncoder<RegistryFriendlyByteBuf, T> w) {
        buf.writeCollection(list, (b, v) -> w.encode(buf, v));
    }

    private static <T> List<T> list(RegistryFriendlyByteBuf buf, StreamDecoder<RegistryFriendlyByteBuf, T> r) {
        return buf.readList(b -> r.decode(buf));
    }

    private static void ints(RegistryFriendlyByteBuf buf, List<Integer> v) { buf.writeCollection(v, (b, i) -> b.writeVarInt(i)); }
    private static List<Integer> ints(RegistryFriendlyByteBuf buf) { return buf.readList(b -> b.readVarInt()); }

    private static void write(RegistryFriendlyByteBuf buf, CivSnapshot s) {
        buf.writeVarInt(s.containerId).writeVarInt(s.place).writeUtf(s.name, 64).writeUtf(s.ownerName, 64);
        buf.writeBoolean(s.owner);
        buf.writeVarLong(s.day).writeVarInt(s.radius);
        Numbers n = s.numbers;
        buf.writeBoolean(n.townHall);
        buf.writeVarInt(n.population).writeVarInt(n.beds).writeVarInt(n.homeless).writeVarInt(n.warehouses).writeVarInt(n.shelves)
                .writeVarInt(n.slotsUsed).writeVarInt(n.slotsTotal).writeVarLong(n.food);
        buf.writeLong(n.foodDaysTenths);
        buf.writeVarInt(s.mode);
        buf.writeBoolean(s.auto);
        buf.writeBlockPos(s.center);
        buf.writeUtf(s.notice, 128);
        buf.writeVarInt(s.migration).writeVarInt(s.focus);
        buf.writeBoolean(s.focusLocked);
        ints(buf, s.materials);
        buf.writeUUID(s.here);
        list(buf, s.problems, (b, p) -> b.writeVarInt(p.problem).writeVarInt(p.value));
        list(buf, s.citizens, (b, c) -> {
            b.writeUUID(c.id);
            b.writeUtf(c.name, 64).writeVarInt(c.age);
            b.writeBoolean(c.female);
            b.writeVarInt(c.role).writeVarInt(c.job).writeUtf(c.home, 32).writeUUID(c.homeSite);
            b.writeBoolean(c.hungry);
            b.writeBoolean(c.sleeping);
            b.writeUUID(c.site).writeUUID(c.work);
            b.writeBoolean(c.chosen);
            b.writeVarInt(c.skill);
            b.writeUUID(c.life.partner);
            b.writeCollection(c.life.parents, (x, id) -> x.writeUUID(id));
            b.writeVarInt(c.life.mood).writeVarInt(c.life.health).writeVarInt(c.life.sick).writeVarInt(c.life.schooling);
            b.writeCollection(c.life.why, (x, v) -> x.writeInt(v));
            b.writeVarLong(c.life.purse).writeVarLong(c.life.wage).writeInt(c.life.paid);
        });
        list(buf, s.stock, (b, l) -> {
            ItemStackTemplate.STREAM_CODEC.encode(b, l.item);
            b.writeVarLong(l.count);
        });
        list(buf, s.moves, (b, m) -> {
            b.writeVarLong(m.day).writeVarInt(m.reason);
            ItemStackTemplate.STREAM_CODEC.encode(b, m.item);
            b.writeLong(m.count);
        });
        list(buf, s.sites, (b, x) -> {
            b.writeUUID(x.id);
            b.writeUtf(x.plan, 64).writeVarInt(x.state).writeVarInt(x.status).writeVarInt(x.percent).writeVarInt(x.crew);
            ints(b, x.need);
            ints(b, x.missing);
            b.writeBlockPos(x.at);
            b.writeVarInt(x.facing);
        });
        list(buf, s.works, (b, w) -> b.writeUUID(w.id).writeVarInt(w.status).writeVarInt(w.staff).writeVarInt(w.wanted).writeVarInt(w.today).writeVarInt(w.yesterday)
                .writeVarInt(w.drink).writeVarInt(w.brewing).writeVarInt(w.ready).writeVarInt(w.craft.priority).writeVarInt(w.craft.waiting).writeVarInt(w.craft.level).writeVarInt(w.craft.digging)
                .writeUtf(w.craft.company, 64).writeCollection(w.craft.goods, (x, v) -> x.writeVarInt(v)));
        list(buf, s.zones, (b, z) -> {
            b.writeUUID(z.id).writeUUID(z.site).writeVarInt(z.use);
            b.writeInt(z.x0);
            b.writeInt(z.z0);
            b.writeInt(z.x1);
            b.writeInt(z.z1);
            b.writeVarInt(z.percent);
            b.writeBoolean(z.working);
            b.writeVarInt(z.cells).writeInt(z.status);
        });
        list(buf, s.guests, (b, v) -> {
            b.writeUUID(v.id).writeUtf(v.name, 64);
            b.writeBoolean(v.female);
            b.writeVarInt(v.age).writeVarInt(v.trade).writeVarInt(v.skill);
            ItemStackTemplate.STREAM_CODEC.encode(b, v.wish);
            b.writeVarInt(v.count).writeVarLong(v.have).writeVarInt(v.days);
        });
        buf.writeVarInt(s.roadStyle);
        list(buf, s.roads, (b, r) -> {
            b.writeUUID(r.id).writeUUID(r.site).writeVarInt(r.percent);
            b.writeBoolean(r.waiting);
            ints(b, r.cells);
        });
        buf.writeVarInt(s.streets.mask).writeVarInt(s.streets.lit);
        buf.writeBoolean(s.streets.waiting);
        buf.writeCollection(s.streets.percent, (b, i) -> b.writeInt(i));
        ints(buf, s.streets.lamps);
        list(buf, s.events, (b, e) -> b.writeVarLong(e.day).writeVarInt(e.kind).writeUtf(e.who, 64).writeUtf(e.other, 64).writeVarInt(e.years));
        list(buf, s.trips, (b, t) -> {
            b.writeUUID(t.store).writeUUID(t.from).writeUtf(t.courier, 64);
            ItemStackTemplate.STREAM_CODEC.encode(b, t.item);
            b.writeVarInt(t.count).writeVarInt(t.percent);
        });
        MoneySnapshot.write(buf, s.money);
        TownSnapshot.write(buf, s.town);
        DenSnapshot.write(buf, s.den);
        RingSnapshot.write(buf, s.ring);
        RealmSnapshot.write(buf, s.realm);
    }

    private static CivSnapshot read(RegistryFriendlyByteBuf buf) {
        return new CivSnapshot(buf.readVarInt(), buf.readVarInt(), buf.readUtf(64), buf.readUtf(64), buf.readBoolean(), buf.readVarLong(), buf.readVarInt(),
                new Numbers(buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarLong(), buf.readLong()),
                buf.readVarInt(), buf.readBoolean(), buf.readBlockPos(), buf.readUtf(128), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), ints(buf), buf.readUUID(),
                list(buf, b -> new ProblemLine(b.readVarInt(), b.readVarInt())),
                list(buf, b -> new CitizenLine(b.readUUID(), b.readUtf(64), b.readVarInt(), b.readBoolean(), b.readVarInt(), b.readVarInt(), b.readUtf(32), b.readUUID(), b.readBoolean(), b.readBoolean(), b.readUUID(), b.readUUID(), b.readBoolean(), b.readVarInt(),
                        new Life(b.readUUID(), b.readList(x -> x.readUUID()), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readList(x -> x.readInt()), b.readVarLong(), b.readVarLong(), b.readInt()))),
                list(buf, b -> new StockLine(ItemStackTemplate.STREAM_CODEC.decode(b), b.readVarLong())),
                list(buf, b -> new MoveLine(b.readVarLong(), b.readVarInt(), ItemStackTemplate.STREAM_CODEC.decode(b), b.readLong())),
                list(buf, b -> new SiteLine(b.readUUID(), b.readUtf(64), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), ints(b), ints(b), b.readBlockPos(), b.readVarInt())),
                list(buf, b -> new WorkLine(b.readUUID(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(),
                        craft(b))),
                list(buf, b -> new ZoneLine(b.readUUID(), b.readUUID(), b.readVarInt(), b.readInt(), b.readInt(), b.readInt(), b.readInt(), b.readVarInt(), b.readBoolean(), b.readVarInt(), b.readInt())),
                list(buf, b -> new GuestLine(b.readUUID(), b.readUtf(64), b.readBoolean(), b.readVarInt(), b.readVarInt(), b.readVarInt(), ItemStackTemplate.STREAM_CODEC.decode(b), b.readVarInt(), b.readVarLong(), b.readVarInt())),
                buf.readVarInt(), list(buf, b -> new RoadLine(b.readUUID(), b.readUUID(), b.readVarInt(), b.readBoolean(), ints(b))),
                new Streets(buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readList(b -> b.readInt()), ints(buf)),
                list(buf, b -> new EventLine(b.readVarLong(), b.readVarInt(), b.readUtf(64), b.readUtf(64), b.readVarInt())),
                list(buf, b -> new TripLine(b.readUUID(), b.readUUID(), b.readUtf(64), ItemStackTemplate.STREAM_CODEC.decode(b), b.readVarInt(), b.readVarInt())), MoneySnapshot.read(buf), TownSnapshot.read(buf), DenSnapshot.read(buf), RingSnapshot.read(buf), RealmSnapshot.read(buf));
    }

    private static Craft craft(RegistryFriendlyByteBuf b) {
        int priority = b.readVarInt(), waiting = b.readVarInt(), level = b.readVarInt(), digging = b.readVarInt();
        String company = b.readUtf(64);
        return new Craft(priority, waiting, level, digging, b.readList(x -> x.readVarInt()), company);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
