package sk.realms.economy.mind;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.api.CityApi;
import sk.realms.economy.content.VenueVisitor;
import sk.realms.economy.core.Tuning;
import sk.realms.economy.npc.Education;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.Temperament;
import sk.realms.economy.people.Life;
import sk.realms.economy.power.MagnateBook;
import sk.realms.economy.world.NpcService;
import sk.realms.economy.world.PowerService;

/**
 * Mešťania z Economy. Domácnosti mesta sa ďalej počítajú po skupinách, ale z každej majú traja ľudia stále meno, povahu a pamäť:
 * chodia po budovách, prichádzajú o prácu spolu so svojou skupinou a dá sa s nimi hovoriť. K nim patria magnáti.
 * Každé z ich miest je rod: človek na ňom starne, zomrie a po ňom vyrastá ďalší s iným menom aj tvárou ({@link Life#turn}).
 */
public final class Townsfolk implements Folk.Source {
    private static final int FACES = 3, RETIRED = 62;

    /** Miesto rodu v meste; {@code first} je vek prvého človeka v roku 0. */
    private record Seat(UUID root, int n, int first, Education education, Temperament temperament, int seat) {
    }

    /** Človek, ktorý na mieste práve žije. */
    private record Face(UUID id, String name, boolean female, int age, Seat at) {
        boolean adult() { return age >= Life.ADULT; }
    }

    private static final List<Seat> SEATS = new ArrayList<>();
    /** Dnešní ľudia; zmenia sa len s rokom sveta. */
    private static Map<UUID, Face> now = Map.of();
    private static long nowYear = Long.MIN_VALUE;

    static {
        int n = 0;
        for (Education e : Education.values()) for (Temperament t : Temperament.values()) for (int i = 0; i < FACES; i++, n++) {
            // Mesto nezačína len z dospelých: šestina sú deti, osmina starí.
            int first = n % 6 == 5 ? 4 + n % 11 : n % 8 == 0 ? 66 + n % 13 : 20 + n * 17 % 45;
            SEATS.add(new Seat(id("mesto/" + e.key() + "/" + t.key() + "/" + i), n, first, e, t, i));
        }
    }

    private static Face live(Seat s, long year) {
        Life.Turn t = Life.turn(s.root.getLeastSignificantBits(), s.first, 0, 66, 26, year);
        int g = t.generation(), n = s.n;
        // Každé krstné meno je v prvej generácii len raz, priezvisko sa v rode dedí.
        boolean female = (n + g) % 2 == 1;
        return new Face(Life.heir(s.root, g), sk.realms.economy.people.Calendar.at(female, n / 2 + g * 41) + " " + sk.realms.economy.people.Surnames.at(female, n), female, t.age(), s);
    }

    /** Živí mešťania; zabití v zozname nie sú. */
    private static Map<UUID, Face> faces(MinecraftServer server) {
        Map<UUID, Face> all = everyone(server);
        java.util.Set<String> dead = MindData.get(server).book.dead;
        if (dead.isEmpty()) return all;
        Map<UUID, Face> out = new LinkedHashMap<>(all);
        dead.forEach(id -> out.remove(UUID.fromString(id)));
        return out;
    }

    private static synchronized Map<UUID, Face> everyone(MinecraftServer server) {
        long year = Minds.day(server) / Life.DAYS_PER_YEAR;
        if (year != nowYear) {
            Map<UUID, Face> out = new LinkedHashMap<>();
            for (Seat s : SEATS) {
                Face f = live(s, year);
                out.put(f.id, f);
            }
            now = out;
            nowYear = year;
        }
        return now;
    }

    /** Mešťan a jeho skupina domácností ({@code HouseholdGroup.key}). */
    public record Home(UUID id, String name, int age, String group) { }

    public static List<Home> homes(MinecraftServer server) {
        return faces(server).values().stream().map(f -> new Home(f.id, f.name, f.age, f.at.education.key() + "_" + f.at.temperament.key())).toList();
    }

    private static UUID id(String s) { return UUID.nameUUIDFromBytes(("realms_economy:" + s).getBytes(StandardCharsets.UTF_8)); }

    public static UUID magnate(String magnate) { return id("magnat/" + magnate); }

    private static String city(MinecraftServer server) {
        CityApi.Seat s = CityApi.seat(server);
        return s == null ? "" : s.name();
    }

    /** Náhodný dospelý mešťan. */
    public static UUID pick(MinecraftServer server, RandomSource r) { return pick(server, r, Life.ADULT); }

    /** Náhodný mešťan, ktorý má aspoň {@code from} rokov. */
    public static UUID pick(MinecraftServer server, RandomSource r, int from) {
        List<Face> some = faces(server).values().stream().filter(f -> f.age >= from && !away(f)).toList();
        return some.isEmpty() ? everyone(server).keySet().iterator().next() : some.get(r.nextInt(some.size())).id;
    }

    @Override
    public Collection<Folk.Person> all(MinecraftServer server) {
        List<Folk.Person> out = new ArrayList<>();
        for (Face f : faces(server).values()) if (!away(f)) out.add(person(server, f));
        for (MagnateBook.Magnate m : PowerService.state(server).magnates.active()) out.add(person(server, m));
        return out;
    }

    @Override
    public Folk.@Nullable Person find(MinecraftServer server, UUID id) {
        Face f = faces(server).get(id);
        if (f != null) return person(server, f);
        for (MagnateBook.Magnate m : PowerService.state(server).magnates.active()) if (magnate(m.id).equals(id)) return person(server, m);
        return null;
    }

    private static @Nullable HouseholdGroup group(MinecraftServer server, Face f) {
        for (HouseholdGroup g : NpcService.city(server).groups()) if (g.education() == f.at.education && g.temperament() == f.at.temperament) return g;
        return null;
    }

    /** Operátor ho poslal z mesta; vráti sa, keď sa zásah skončí. */
    private static boolean away(Face f) { return Tuning.get("away|" + f.id, 0) != 0; }

    /** Účet domácností, z ktorých človek je; prázdne = nie je mešťan. */
    public static String account(MinecraftServer server, UUID id) {
        Face f = faces(server).get(id);
        HouseholdGroup g = f == null ? null : group(server, f);
        return g == null ? "" : g.accountId();
    }

    /** Človek dostane alebo stratí prácu a zapamätá si to. */
    public static void work(MinecraftServer server, UUID id, boolean has) {
        MindData d = MindData.get(server);
        if (has ? d.book.jobless.remove(id.toString()) : d.book.jobless.add(id.toString())) Minds.happen(server, id, has ? Happening.GOT_JOB : Happening.LOST_JOB);
        d.setDirty();
    }

    private static Folk.Person person(MinecraftServer server, Face f) {
        HouseholdGroup g = group(server, f);
        int wealth = g == null ? 30 : 10 + g.householdClass().ordinal() * 30 + f.at.seat * 5;
        boolean idle = MindData.get(server).book.jobless.contains(f.id.toString());
        String role = "realms_economy.mind.role." + (!f.adult() ? "child" : f.age >= RETIRED ? "retired" : idle ? "jobless" : f.at.education.key()) + (f.female ? ".f" : ".m");
        return new Folk.Person(f.id, f.name, f.female, f.age, List.of(new Folk.Role(role, city(server))), wealth, f.adult() ? 5 + f.at.education.ordinal() * 8 : 0, null);
    }

    private static Folk.Person person(MinecraftServer server, MagnateBook.Magnate m) {
        boolean female = List.of("zlata", "hedviga", "rozalia").contains(m.id);
        return new Folk.Person(magnate(m.id), "#realms_economy.magnate." + m.id, female, 45 + Math.floorMod(m.id.hashCode(), 25),
                List.of(new Folk.Role("realms_economy.mind.role.magnate" + (female ? ".f" : ".m"), city(server))), 95, 85, null);
    }

    @Override
    public Folk.@Nullable Where where(MinecraftServer server, UUID id) {
        if (!faces(server).containsKey(id)) return null;
        for (ServerLevel level : server.getAllLevels()) for (VenueVisitor v : level.getEntities(sk.realms.economy.content.BuildingContent.VISITOR.get(), v -> id.equals(v.person))) return new Folk.Where(level.dimension(), v.blockPosition(), v);
        return null;
    }

    @Override
    public @Nullable UUID of(Entity body) { return body instanceof VenueVisitor v ? v.person : null; }

    /** Denná dávka: mešťan zažije to, čo jeho skupina; magnáti podľa vnútených emócií menia vzťah k hráčom. */
    static void day(MinecraftServer server, MindData.Book book) {
        // Kto bol v meste naposledy a dnes už na jeho mieste vyrastá niekto iný, zomrel.
        java.util.Set<String> alive = new java.util.HashSet<>();
        for (UUID id : faces(server).keySet()) alive.add(id.toString());
        for (String id : book.living) if (!alive.contains(id)) {
            book.jobless.remove(id);
            Minds.gone(server, UUID.fromString(id));
        }
        book.living = alive;
        if (!book.dead.isEmpty()) {
            java.util.Set<UUID> seats = everyone(server).keySet();
            book.dead.removeIf(id -> !seats.contains(UUID.fromString(id)));
        }
        for (Face f : faces(server).values()) {
            HouseholdGroup g = group(server, f);
            if (g == null || g.households() == 0) continue;
            String key = f.id.toString();
            if (!f.adult() || f.age >= RETIRED) {
                book.jobless.remove(key);
                if (g.fulfilledBps() < 5_000 + f.at.seat * 1_000) Minds.happen(server, f.id, Happening.HUNGER);
                continue;
            }
            // Prvý z trojice príde o prácu, keď je bez nej štvrtina skupiny, posledný až pri troch štvrtinách.
            boolean idle = g.unemployed() * 4L >= g.households() * (f.at.seat + 1L);
            int told = Tuning.get("job|" + f.id, -1);
            if (told >= 0) idle = told == 0;
            if (idle && book.jobless.add(key)) Minds.happen(server, f.id, Happening.LOST_JOB);
            else if (!idle && book.jobless.remove(key)) Minds.happen(server, f.id, Happening.GOT_JOB);
            if (g.fulfilledBps() < 5_000 + f.at.seat * 1_000) Minds.happen(server, f.id, Happening.HUNGER);
        }
        long day = Minds.day(server);
        for (MagnateBook.Magnate m : PowerService.state(server).magnates.active()) {
            Mind mind = Minds.of(server, magnate(m.id));
            for (Mind.Feeling f : mind.felt(day)) {
                if (!f.held(day) || f.about.isEmpty()) continue;
                int d = switch (f.emotion) {
                    case TRUST, LOYALTY, AFFECTION -> 3;
                    case ANGER, REVENGE, ENVY, INJUSTICE -> -3;
                    default -> 0;
                };
                if (d != 0) PowerService.like(server, m, f.about, (int) Math.round(d * f.level / 100));
            }
        }
    }
}
