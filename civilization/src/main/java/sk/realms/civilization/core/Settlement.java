package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;

/**
 * Osada: radnica (stred územia), územie, evidované postele a sklady, obyvatelia a pravidlá príchodu.
 * Územie je štvorec so stranou {@code 2 × polomer + 1} okolo radnice, výška neobmedzená.
 */
public final class Settlement {
    public static final int MAX_NAME = 32;

    public static final Codec<Settlement> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(s -> s.id),
            Codec.STRING.fieldOf("name").forGetter(s -> s.name),
            UUIDUtil.CODEC.fieldOf("owner").forGetter(s -> s.owner),
            Codec.STRING.fieldOf("owner_name").forGetter(s -> s.ownerName),
            BlockPos.CODEC.fieldOf("center").forGetter(s -> s.center),
            Codec.INT.fieldOf("radius").forGetter(s -> s.radius),
            Codec.BOOL.fieldOf("town_hall").forGetter(s -> s.townHall),
            Codec.LONG.fieldOf("founded_day").forGetter(s -> s.foundedDay),
            Codec.BOOL.fieldOf("migration_open").forGetter(Settlement::migrationOpen),
            Codec.LONG.fieldOf("last_arrival_day").forGetter(s -> s.lastArrivalDay),
            UUIDUtil.CODEC.listOf().fieldOf("citizens").forGetter(s -> s.citizens),
            BlockPos.CODEC.listOf().fieldOf("beds").forGetter(s -> s.beds),
            BlockPos.CODEC.listOf().fieldOf("warehouses").forGetter(s -> s.warehouses),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, BlockPos.CODEC).optionalFieldOf("player_beds", Map.of()).forGetter(s -> s.playerBeds),
            // Starší svet evidenciu nemá.
            BuildingData.CODEC.optionalFieldOf("c2").forGetter(s -> Optional.of(new BuildingData(s.stock, s.focus, Optional.ofNullable(s.hall), s.shelves))),
            PeopleData.CODEC.optionalFieldOf("c3").forGetter(s -> Optional.of(new PeopleData(s.migration, s.autoJobs, s.guests, new Streets(s.roadStyle, s.roads, s.unlinked, s.infra, s.fittings), s.events, s.budget, s.admin, s.outlook)))
    ).apply(i, (id, name, owner, ownerName, center, radius, hall, founded, open, arrival, citizens, beds, warehouses, playerBeds, c2, c3) -> {
        Settlement s = new Settlement(id, name, owner, ownerName, center, radius, founded);
        s.townHall = hall;
        s.migration = open ? MigrationMode.OPEN : MigrationMode.CLOSED;
        s.lastArrivalDay = arrival;
        s.citizens.addAll(citizens);
        s.beds.addAll(beds);
        s.warehouses.addAll(warehouses);
        s.playerBeds.putAll(playerBeds);
        c2.ifPresent(d -> {
            s.stock = d.stock;
            s.focus = d.focus;
            s.hall = d.hall.orElse(center);
            s.shelves.addAll(d.shelves);
        });
        c3.ifPresent(d -> {
            s.migration = d.migration;
            s.autoJobs = d.autoJobs;
            s.guests.addAll(d.guests);
            s.events.addAll(d.events);
            s.budget = d.budget;
            s.admin = d.admin;
            s.outlook = d.outlook;
            s.roadStyle = d.streets.style;
            s.roads.addAll(d.streets.roads);
            s.unlinked.addAll(d.streets.unlinked);
            s.infra = d.streets.infra;
            s.fittings.addAll(d.streets.fittings);
        });
        return s;
    }));

    private final UUID id;
    private String name;
    private final UUID owner;
    private String ownerName;
    private final BlockPos center;
    private int radius;
    private boolean townHall = true;
    private final long foundedDay;
    private MigrationMode migration = MigrationMode.OPEN;
    /** Prácu rozdeľuje radnica sama; koho určil hráč, toho nemení. */
    private boolean autoJobs = true;
    private final List<Guest> guests = new ArrayList<>();
    private final List<LifeEvent> events = new ArrayList<>();
    private Budget budget = new Budget();
    private Admin admin = new Admin();
    private Outlook outlook = new Outlook();
    /** Návrh štvrte, ktorý hráč ešte neschválil (neukladá sa). */
    public transient sk.realms.civilization.build.DistrictService.Draft draft;
    /** Bezpečnosť osady v % (počíta denná dávka a radnica, neukladá sa). */
    public transient int safety = 100;
    /** Svadba alebo pohreb, na ktorých sa práve schádzajú ľudia (neukladá sa). */
    /** Má osada kuriérov v práci a čo je práve mimo skladu (na pracoviskách a na ceste). Neukladá sa. */
    public transient boolean couriers;
    /** Kam práve kráča kuriér a čo nesie ({@code null} = ide naprázdno). */
    public record Trip(net.minecraft.core.BlockPos at, net.minecraft.world.item.ItemStackTemplate item) { }
    public final transient java.util.Map<UUID, Trip> trips = new java.util.HashMap<>();
    public final transient java.util.Map<net.minecraft.world.item.Item, Long> way = new java.util.HashMap<>();
    /** Dnešný deň osád, pre večerný program (neukladá sa). */
    public transient long today;
    public final transient java.util.ArrayDeque<Gathering> gatherings = new java.util.ArrayDeque<>();

    /** Zhromaždenie: kto príde, kam a koľko sekúnd ešte trvá. */
    public static final class Gathering {
        public final LifeEvent.Kind kind;
        public final List<UUID> people;
        public final BlockPos at;
        public int left;
        /** V kostole: koľkí prví stoja pri oltári, ostatní sedia; −1 = nie je v kostole. Miesta na sedenie sa zistia raz. */
        public int front = -1;
        public @Nullable List<BlockPos> pews;

        public Gathering(LifeEvent.Kind kind, List<UUID> people, BlockPos at, int seconds) {
            this.kind = kind;
            this.people = people;
            this.at = at;
            this.left = seconds;
        }
    }

    /** Hostia kamenného paláca z mesta, ktorí majú dnes večer postavu. */
    public final transient List<Citizen> visitors = new ArrayList<>();

    /** Lôžka v ošetrovniach pre chorých (neukladá sa). */
    public transient List<BlockPos> careBeds = List.of();

    /** Postele v krčmách a ošetrovniach: nie na bývanie (neukladá sa). */
    public transient List<BlockPos> guestBeds = List.of();
    private long lastArrivalDay;
    private final List<UUID> citizens = new ArrayList<>();
    private final List<BlockPos> beds = new ArrayList<>();
    private final List<BlockPos> warehouses = new ArrayList<>();
    /** Postele, v ktorých majú hráči bod oživenia: nepatria do bývania obyvateľov. */
    private final Map<UUID, BlockPos> playerBeds = new LinkedHashMap<>();
    private Stock stock = new Stock();
    private Focus focus = Focus.TRADE;
    /** Kde stojí úrad radnice; na začiatku stôl v strede územia, neskôr vnútri budovy. */
    private BlockPos hall;
    private final List<BlockPos> shelves = new ArrayList<>();

    private RoadStyle roadStyle = RoadStyle.PATH;
    private final List<Road> roads = new ArrayList<>();
    /** Budovy, ktoré čakajú na cestu (terén ešte nie je načítaný). */
    private final List<UUID> unlinked = new ArrayList<>();
    /** Zapnuté časti infraštruktúry (bity {@link Infra}). */
    private int infra = Infra.ALL;
    private final List<Fitting> fittings = new ArrayList<>();
    /** Sieť ciest sa zmenila, vybavenie ulíc treba rozvrhnúť znova (neukladá sa). */
    public boolean replan = true;
    /** Posledné meranie osvetlenia ciest v percentách a kedy bolo (neukladá sa). */
    public int lit;
    public long litAt;

    /** Posledná verzia zásob ukázaná na regáloch (neukladá sa). */
    public int shownVersion = -1;

    /** Údaje od míľnika C3. */
    private record PeopleData(MigrationMode migration, boolean autoJobs, List<Guest> guests, Streets streets, List<LifeEvent> events, Budget budget, Admin admin, Outlook outlook) {
        static final Codec<PeopleData> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.xmap(MigrationMode::valueOf, MigrationMode::name).fieldOf("migration").forGetter(PeopleData::migration),
                Codec.BOOL.fieldOf("auto_jobs").forGetter(PeopleData::autoJobs),
                Guest.CODEC.listOf().fieldOf("guests").forGetter(PeopleData::guests),
                Streets.CODEC.optionalFieldOf("streets", new Streets(RoadStyle.PATH, List.of(), List.of(), Infra.ALL, List.of())).forGetter(PeopleData::streets),
                LifeEvent.CODEC.listOf().optionalFieldOf("events", List.of()).forGetter(PeopleData::events),
                Budget.CODEC.optionalFieldOf("budget").xmap(b -> b.orElseGet(Budget::new), Optional::of).forGetter(PeopleData::budget),
                Admin.CODEC.optionalFieldOf("admin").xmap(a -> a.orElseGet(Admin::new), Optional::of).forGetter(PeopleData::admin),
                Outlook.CODEC.optionalFieldOf("outlook").xmap(o -> o.orElseGet(Outlook::new), Optional::of).forGetter(PeopleData::outlook)).apply(i, PeopleData::new));
    }

    /** Cesty osady a ich vybavenie. */
    private record Streets(RoadStyle style, List<Road> roads, List<UUID> unlinked, int infra, List<Fitting> fittings) {
        static final Codec<Streets> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.xmap(RoadStyle::valueOf, RoadStyle::name).fieldOf("style").forGetter(Streets::style),
                Road.CODEC.listOf().fieldOf("roads").forGetter(Streets::roads),
                UUIDUtil.CODEC.listOf().fieldOf("unlinked").forGetter(Streets::unlinked),
                Codec.INT.optionalFieldOf("infra", Infra.ALL).forGetter(Streets::infra),
                Fitting.CODEC.listOf().optionalFieldOf("fittings", List.of()).forGetter(Streets::fittings)).apply(i, Streets::new));
    }

    /** Údaje od míľnika C2 (codec má najviac 16 polí). */
    private record BuildingData(Stock stock, Focus focus, Optional<BlockPos> hall, List<BlockPos> shelves) {
        static final Codec<BuildingData> CODEC = RecordCodecBuilder.create(i -> i.group(
                Stock.CODEC.fieldOf("stock").forGetter(BuildingData::stock),
                Codec.STRING.xmap(Focus::of, Focus::key).fieldOf("focus").forGetter(BuildingData::focus),
                BlockPos.CODEC.optionalFieldOf("hall").forGetter(BuildingData::hall),
                BlockPos.CODEC.listOf().fieldOf("shelves").forGetter(BuildingData::shelves)).apply(i, BuildingData::new));
    }

    public Settlement(UUID id, String name, UUID owner, String ownerName, BlockPos center, int radius, long foundedDay) {
        this.id = id;
        this.name = name;
        this.owner = owner;
        this.ownerName = ownerName;
        this.center = center.immutable();
        this.hall = this.center;
        this.radius = radius;
        this.foundedDay = foundedDay;
        this.lastArrivalDay = foundedDay;
    }

    public UUID id() { return id; }
    /** Prázdne meno = predvolené „Osada hráča X“ (prekladá klient). */
    public String name() { return name; }
    public void setName(String name) { this.name = sanitizeName(name); }
    public UUID owner() { return owner; }
    public String ownerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }
    public BlockPos center() { return center; }
    public int radius() { return radius; }
    public void setRadius(int radius) { this.radius = radius; }
    public boolean townHall() { return townHall; }
    public void setTownHall(boolean townHall) { this.townHall = townHall; }
    public long foundedDay() { return foundedDay; }
    public boolean migrationOpen() { return migration == MigrationMode.OPEN; }
    public void setMigrationOpen(boolean open) { migration = open ? MigrationMode.OPEN : MigrationMode.CLOSED; }
    public MigrationMode migration() { return migration; }
    public void setMigration(MigrationMode mode) { migration = mode; }
    public boolean autoJobs() { return autoJobs; }
    public void setAutoJobs(boolean auto) { autoJobs = auto; }
    public List<Guest> guests() { return guests; }
    public Budget budget() { return budget; }
    public Admin admin() { return admin; }
    public Outlook outlook() { return outlook; }
    /** Kronika osady od najstaršej udalosti. */
    public List<LifeEvent> events() { return events; }

    /** Zapíše udalosť; pamätná stena si úmrtia drží dlhšie než ostatné udalosti. */
    public void record(LifeEvent e) {
        events.add(e);
        while (events.size() > 240) {
            LifeEvent old = events.stream().filter(x -> x.kind() != LifeEvent.Kind.DEATH).findFirst().orElse(events.getFirst());
            events.remove(old);
        }
    }
    public long lastArrivalDay() { return lastArrivalDay; }
    public void setLastArrivalDay(long day) { this.lastArrivalDay = day; }
    public List<UUID> citizens() { return citizens; }
    public List<BlockPos> beds() { return beds; }
    public List<BlockPos> warehouses() { return warehouses; }
    public Map<UUID, BlockPos> playerBeds() { return playerBeds; }
    public Stock stock() { return stock; }
    public Focus focus() { return focus; }
    public void setFocus(Focus focus) { this.focus = focus; }
    public BlockPos hall() { return hall; }
    public void setHall(BlockPos hall) { this.hall = hall.immutable(); }
    public List<BlockPos> shelves() { return shelves; }
    public RoadStyle roadStyle() { return roadStyle; }
    public void setRoadStyle(RoadStyle style) { roadStyle = style; }
    public List<Road> roads() { return roads; }
    public List<UUID> unlinked() { return unlinked; }
    public int infra() { return infra; }
    public boolean has(Infra i) { return (infra & i.bit()) != 0; }
    public void setInfra(int mask) { infra = mask & Infra.ALL; }
    public List<Fitting> fittings() { return fittings; }

    /** Leží blok v území osady (štvorec okolo radnice, ľubovoľná výška)? */
    public boolean contains(BlockPos pos) {
        return Math.abs(pos.getX() - center.getX()) <= radius && Math.abs(pos.getZ() - center.getZ()) <= radius;
    }

    /** Prekrývali by sa územia dvoch osád s rovnakým polomerom? */
    public boolean overlaps(BlockPos otherCenter, int otherRadius) {
        int gap = radius + otherRadius;
        return Math.abs(otherCenter.getX() - center.getX()) <= gap && Math.abs(otherCenter.getZ() - center.getZ()) <= gap;
    }

    public static String sanitizeName(String raw) {
        if (raw == null) return "";
        StringBuilder sb = new StringBuilder();
        int[] cps = raw.strip().codePoints().toArray();
        for (int i = 0; i < cps.length && sb.codePointCount(0, sb.length()) < MAX_NAME; i++) {
            int cp = cps[i];
            if (cp == 0xA7) {
                i++; // formátovací kód (§c) sa vynechá celý
                continue;
            }
            if (cp >= 32 && cp != 127) sb.appendCodePoint(cp);
        }
        return sb.toString().strip();
    }
}
