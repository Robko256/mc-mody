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
import sk.realms.economy.npc.Education;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.Temperament;
import sk.realms.economy.power.MagnateBook;
import sk.realms.economy.world.NpcService;
import sk.realms.economy.world.PowerService;

/**
 * Mešťania z Economy. Domácnosti mesta sa ďalej počítajú po skupinách, ale z každej majú traja ľudia stále meno, povahu a pamäť:
 * chodia po budovách, prichádzajú o prácu spolu so svojou skupinou a dá sa s nimi hovoriť. K nim patria magnáti.
 */
public final class Townsfolk implements Folk.Source {
    private static final int FACES = 3;
    private static final String[] MEN = {"Adam", "Boris", "Cyril", "Dalibor", "Emil", "Filip", "Gabriel", "Hugo", "Igor", "Ján", "Karol", "Ľuboš", "Marek", "Norbert", "Oskar", "Pavol",
            "Róbert", "Samuel", "Tibor", "Urban", "Viktor", "Zoltán", "Alojz", "Bohuš"};
    private static final String[] WOMEN = {"Alžbeta", "Beáta", "Cecília", "Darina", "Edita", "Flóra", "Gizela", "Hana", "Irena", "Jolana", "Klára", "Lýdia", "Magda", "Nina", "Oľga", "Paula",
            "Renáta", "Sofia", "Tereza", "Uršuľa", "Viera", "Zita", "Anežka", "Božena"};
    private static final String[][] LAST = {{"Baláž", "Balážová"}, {"Cibuľa", "Cibuľová"}, {"Dudáš", "Dudášová"}, {"Farkaš", "Farkašová"}, {"Gajdoš", "Gajdošová"}, {"Horváth", "Horváthová"},
            {"Chovan", "Chovanová"}, {"Jurík", "Juríková"}, {"Kováč", "Kováčová"}, {"Lacko", "Lacková"}, {"Mráz", "Mrázová"}, {"Novotný", "Novotná"}, {"Oravec", "Oravcová"}, {"Polák", "Poláková"},
            {"Rybár", "Rybárová"}, {"Sedlák", "Sedláková"}, {"Tkáč", "Tkáčová"}, {"Urban", "Urbanová"}, {"Vrabec", "Vrabcová"}, {"Zeman", "Zemanová"}, {"Bielik", "Bieliková"}, {"Hudec", "Hudecová"},
            {"Slivka", "Slivková"}, {"Tomko", "Tomková"}};

    /** Jeden stály mešťan. */
    private record Face(UUID id, String name, boolean female, int age, Education education, Temperament temperament, int seat) {
    }

    private static final Map<UUID, Face> ALL = new LinkedHashMap<>();

    static {
        int n = 0;
        for (Education e : Education.values()) for (Temperament t : Temperament.values()) for (int i = 0; i < FACES; i++, n++) {
            UUID id = id("mesto/" + e.key() + "/" + t.key() + "/" + i);
            boolean female = n % 2 == 1;
            // Každé krstné meno je len raz.
            ALL.put(id, new Face(id, (female ? WOMEN : MEN)[n / 2] + " " + LAST[n * 5 % 24][female ? 1 : 0], female, 20 + n * 17 % 45, e, t, i));
        }
    }

    private static UUID id(String s) { return UUID.nameUUIDFromBytes(("realms_economy:" + s).getBytes(StandardCharsets.UTF_8)); }

    public static UUID magnate(String magnate) { return id("magnat/" + magnate); }

    private static String city(MinecraftServer server) {
        CityApi.Seat s = CityApi.seat(server);
        return s == null ? "" : s.name();
    }

    /** Náhodný mešťan, ktorý práve vošiel do budovy. */
    public static UUID pick(RandomSource r) { return List.copyOf(ALL.keySet()).get(r.nextInt(ALL.size())); }

    @Override
    public Collection<Folk.Person> all(MinecraftServer server) {
        List<Folk.Person> out = new ArrayList<>();
        for (Face f : ALL.values()) out.add(person(server, f));
        for (MagnateBook.Magnate m : PowerService.state(server).magnates.active()) out.add(person(server, m));
        return out;
    }

    @Override
    public Folk.@Nullable Person find(MinecraftServer server, UUID id) {
        Face f = ALL.get(id);
        if (f != null) return person(server, f);
        for (MagnateBook.Magnate m : PowerService.state(server).magnates.active()) if (magnate(m.id).equals(id)) return person(server, m);
        return null;
    }

    private static @Nullable HouseholdGroup group(MinecraftServer server, Face f) {
        for (HouseholdGroup g : NpcService.city(server).groups()) if (g.education() == f.education && g.temperament() == f.temperament) return g;
        return null;
    }

    private static Folk.Person person(MinecraftServer server, Face f) {
        HouseholdGroup g = group(server, f);
        int wealth = g == null ? 30 : 10 + g.householdClass().ordinal() * 30 + f.seat * 5;
        boolean idle = MindData.get(server).book.jobless.contains(f.id.toString());
        String role = "realms_economy.mind.role." + (idle ? "jobless" : f.education.key()) + (f.female ? ".f" : ".m");
        return new Folk.Person(f.id, f.name, f.female, f.age, List.of(new Folk.Role(role, city(server))), wealth, 5 + f.education.ordinal() * 8, null);
    }

    private static Folk.Person person(MinecraftServer server, MagnateBook.Magnate m) {
        boolean female = List.of("zlata", "hedviga", "rozalia").contains(m.id);
        return new Folk.Person(magnate(m.id), "#realms_economy.magnate." + m.id, female, 45 + Math.floorMod(m.id.hashCode(), 25),
                List.of(new Folk.Role("realms_economy.mind.role.magnate" + (female ? ".f" : ".m"), city(server))), 95, 85, null);
    }

    @Override
    public Folk.@Nullable Where where(MinecraftServer server, UUID id) {
        if (!ALL.containsKey(id)) return null;
        for (ServerLevel level : server.getAllLevels()) for (VenueVisitor v : level.getEntities(sk.realms.economy.content.BuildingContent.VISITOR.get(), v -> id.equals(v.person))) return new Folk.Where(level.dimension(), v.blockPosition(), v);
        return null;
    }

    @Override
    public @Nullable UUID of(Entity body) { return body instanceof VenueVisitor v ? v.person : null; }

    /** Denná dávka: mešťan zažije to, čo jeho skupina; magnáti podľa vnútených emócií menia vzťah k hráčom. */
    static void day(MinecraftServer server, MindData.Book book) {
        for (Face f : ALL.values()) {
            HouseholdGroup g = group(server, f);
            if (g == null || g.households() == 0) continue;
            String key = f.id.toString();
            // Prvý z trojice príde o prácu, keď je bez nej štvrtina skupiny, posledný až pri troch štvrtinách.
            boolean idle = g.unemployed() * 4L >= g.households() * (f.seat + 1L);
            if (idle && book.jobless.add(key)) Minds.happen(server, f.id, Happening.LOST_JOB);
            else if (!idle && book.jobless.remove(key)) Minds.happen(server, f.id, Happening.GOT_JOB);
            if (g.fulfilledBps() < 5_000 + f.seat * 1_000) Minds.happen(server, f.id, Happening.HUNGER);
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
