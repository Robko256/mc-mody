package sk.realms.economy.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.net.BuildingSnapshot;

/** Stavby podnikov hráčov: kde stoja, komu patria a koľko z nich je hotové. Po reštarte sa v stavbe pokračuje. */
public final class VenueData extends SavedData {
    /** Prevádzka a bezpečnosť budovy: kto smie dnu, PIN dverí, otváracie hodiny a záznam. */
    public static final class Access {
        /** Otváracie hodiny: cez deň, stále, zatvorené. */
        public static final int DAY = 0, ALWAYS = 1, NEVER = 2;
        static final int LOG = 40;
        private static final Codec<BuildingSnapshot.Entry> ENTRY = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("day").forGetter(BuildingSnapshot.Entry::day),
                Codec.INT.fieldOf("minute").forGetter(BuildingSnapshot.Entry::minute),
                Codec.STRING.fieldOf("key").forGetter(BuildingSnapshot.Entry::key),
                Codec.STRING.fieldOf("who").forGetter(BuildingSnapshot.Entry::who)
        ).apply(i, BuildingSnapshot.Entry::new));
        public static final Codec<Access> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.optionalFieldOf("pin", "").forGetter(a -> a.pin),
                Codec.STRING.listOf().optionalFieldOf("guests", List.of()).forGetter(a -> a.guests),
                ENTRY.listOf().optionalFieldOf("log", List.of()).forGetter(a -> a.log),
                Codec.INT.optionalFieldOf("hours", DAY).forGetter(a -> a.hours),
                Codec.BOOL.optionalFieldOf("alarm", true).forGetter(a -> a.alarm),
                Codec.BOOL.optionalFieldOf("dark", false).forGetter(a -> a.dark),
                Codec.BOOL.optionalFieldOf("empty", false).forGetter(a -> a.empty),
                Codec.LONG.optionalFieldOf("served_day", -1L).forGetter(a -> a.servedDay),
                Codec.INT.optionalFieldOf("served", 0).forGetter(a -> a.served)
        ).apply(i, Access::new));

        String pin;
        final List<String> guests;
        final List<BuildingSnapshot.Entry> log;
        int hours;
        boolean alarm;
        /** Skutočný stav vo svete: zhasnuté a zamestnanci doma. */
        boolean dark, empty;
        long servedDay;
        int served;

        Access() { this("", List.of(), List.of(), DAY, true, false, false, -1, 0); }

        private Access(String pin, List<String> guests, List<BuildingSnapshot.Entry> log, int hours, boolean alarm, boolean dark, boolean empty, long servedDay, int served) {
            this.pin = pin;
            this.guests = new ArrayList<>(guests);
            this.log = new ArrayList<>(log);
            this.hours = hours;
            this.alarm = alarm;
            this.dark = dark;
            this.empty = empty;
            this.servedDay = servedDay;
            this.served = served;
        }
    }

    /** Vydanie plánov; budova uložená so starším číslom sa ďalej riadi plánom, podľa ktorého bola postavená. */
    private static final int PLANS = 2;

    /** Jedna stavba. {@code progress} = hotové kroky; po dokončení je {@code done}. {@code razing} = práve sa búra. */
    public static final class Site {
        public static final Codec<Site> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("venue").forGetter(s -> s.venue),
                Codec.STRING.fieldOf("company").forGetter(s -> s.company),
                Codec.STRING.fieldOf("name").forGetter(s -> s.name),
                Codec.STRING.fieldOf("owner").forGetter(s -> s.owner),
                BlockPos.CODEC.fieldOf("origin").forGetter(s -> s.origin),
                Direction.CODEC.fieldOf("facing").forGetter(s -> s.facing),
                Codec.INT.optionalFieldOf("progress", 0).forGetter(s -> s.progress),
                Codec.BOOL.optionalFieldOf("done", false).forGetter(s -> s.done),
                Codec.BOOL.optionalFieldOf("razing", false).forGetter(s -> s.razing),
                Codec.INT.optionalFieldOf("color", VenueSite.GOLD).forGetter(s -> s.color),
                Access.CODEC.optionalFieldOf("access").forGetter(s -> java.util.Optional.of(s.access)),
                Codec.BOOL.optionalFieldOf("vacant", false).forGetter(s -> s.vacant),
                Codec.BOOL.optionalFieldOf("stale", false).forGetter(s -> s.stale),
                Codec.INT.optionalFieldOf("plans", 0).forGetter(s -> PLANS)
        ).apply(i, (venue, company, name, owner, origin, facing, progress, done, razing, color, access, vacant, stale, plans) -> {
            Site s = new Site(plans < PLANS ? VenuePlan.retired(venue, plans) : venue, company, name, owner, origin, facing, progress, done, razing, color, access);
            s.vacant = vacant;
            s.stale = stale;
            return s;
        }));

        public final String venue;
        /** Komu budova slúži; mení sa, keď podnik skončí a na jej pulte otvorí iný. */
        public String company, name, owner;
        public final BlockPos origin;
        public final Direction facing;
        int progress;
        boolean done, razing;
        /** Prázdna budova čaká na ďalší podnik; {@code stale} = tabuľu treba prepísať, keď bude niekto nablízku. */
        boolean vacant, stale;
        int color;
        public final Access access;

        Site(String venue, String company, String name, String owner, BlockPos origin, Direction facing, int progress, boolean done, boolean razing, int color, java.util.Optional<Access> access) {
            this.venue = venue;
            this.company = company;
            this.name = name;
            this.owner = owner;
            this.origin = origin.immutable();
            this.facing = facing;
            this.progress = progress;
            this.done = done;
            this.razing = razing;
            this.color = color;
            this.access = access.orElseGet(Access::new);
        }

        public boolean done() { return done; }
        public boolean vacant() { return vacant; }
        public int color() { return color; }
        public BoundingBox lot() { return VenuePlan.info(venue).lot(origin, facing); }

        /** Pozemok aj so suterénom: personál a ochrana platia aj pod zemou. */
        public BoundingBox whole() {
            BoundingBox b = lot();
            return new BoundingBox(b.minX(), origin.getY() + Math.min(0, VenuePlan.info(venue).low()), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
        }
    }

    public static final Codec<VenueData> CODEC = Site.CODEC.listOf().fieldOf("sites").codec().xmap(VenueData::new, d -> d.sites);
    public static final SavedDataType<VenueData> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "venues"), VenueData::new, CODEC);

    final List<Site> sites = new ArrayList<>();

    public VenueData() {
    }

    private VenueData(List<Site> saved) {
        for (Site s : saved) {
            if (VenuePlan.info(s.venue) != null) sites.add(s);
            else RealmsEconomy.LOGGER.warn("Stavba podniku {} na {} už v mode nie je, bloky ostávajú", s.venue, s.origin.toShortString());
        }
    }

    public static VenueData get(MinecraftServer server) { return server.getDataStorage().computeIfAbsent(TYPE); }

    /** Stredy hotových budov. */
    public List<BlockPos> doneAt() { return sites.stream().filter(s -> s.done && !s.razing).map(s -> s.lot().getCenter().atY(s.origin.getY() + 1)).toList(); }

    public List<Site> all() { return List.copyOf(sites); }

    public List<Site> of(String company) { return sites.stream().filter(s -> s.company.equals(company) && !s.razing).toList(); }
}
