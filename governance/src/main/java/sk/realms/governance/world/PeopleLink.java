package sk.realms.governance.world;

import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Happening;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.MindEvent;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Trait;
import sk.realms.governance.core.Deal;
import sk.realms.governance.core.House;
import sk.realms.governance.core.Motion;
import sk.realms.governance.core.Party;
import sk.realms.governance.core.Person;
import sk.realms.governance.core.Province;
import sk.realms.governance.core.Realm;
import sk.realms.governance.core.State;

/**
 * Politici ako ľudia s mysľou ({@link Minds} v Economy). Nové úrady dostávajú prednostne skutoční dospelí z osád štátu a
 * mešťania, zvyšok sú úradníci len s menom. Čo politik cíti, posúva jeho oddanosť, poctivosť a pevnú ruku, a tým hlasovanie.
 */
public final class PeopleLink implements Folk.Source {
    /** Koľko bývalých politikov si štát pamätá. */
    private static final int FORMER = 12;

    /** Miesto v štáte; od {@link #SEAT} vyššie je to úrad, ktorého strata bolí. */
    private record Office(Person person, String role, int standing) {
    }

    private static final int SEAT = 50;

    private PeopleLink() {
    }

    public static void register(IEventBus bus) {
        Folk.add(new PeopleLink());
        bus.addListener(MindEvent.class, e -> {
            if (e.kind() == MindEvent.Kind.GONE) gone(e.server(), e.person());
            if (e.kind() == MindEvent.Kind.SWAYED) for (State s : GovService.realm(e.server()).states) for (Office o : offices(s)) if (e.person().equals(o.person.id)) {
                sway(e.server(), s, o.person);
                GovSavedData.get(e.server()).setDirty();
            }
        });
    }

    // ------------------------------------------------------------------ úrady

    /** Všetci NPC, ktorí v štáte niečo znamenajú; jeden človek môže mať viac miest a po načítaní sveta aj viac kópií záznamu. */
    private static List<Office> offices(State s) {
        List<Office> out = new ArrayList<>();
        add(out, s.headPerson, "head", 95);
        add(out, s.chancellor, "chancellor", 88);
        add(out, s.judge, "judge", 75);
        if (s.agency != null) add(out, s.agency.chief, "chief", 70);
        for (Province p : s.provinces) add(out, p.governor, "governor", 65);
        for (Party p : s.parties) add(out, p.leader, "leader", 60);
        for (House h : s.houses) add(out, h.leader, "noble", 55);
        for (Person p : s.council) add(out, p, "council", SEAT);
        for (Person p : s.chancellors) add(out, p, "candidate", 30);
        for (Person p : s.judges) add(out, p, "candidate", 30);
        for (Motion m : s.motions) add(out, m.person, "candidate", 30);
        for (Person p : s.former) add(out, p, "former", 20);
        return out;
    }

    private static void add(List<Office> out, @Nullable Person p, String role, int standing) { if (p != null && p.player == null && !p.name.isEmpty()) out.add(new Office(p, role, standing)); }

    /** Najvyššie miesto každého človeka. */
    private static Map<UUID, Office> top(State s) {
        Map<UUID, Office> out = new LinkedHashMap<>();
        for (Office o : offices(s)) if (o.person.id != null) out.merge(o.person.id, o, (a, b) -> a.standing >= b.standing ? a : b);
        return out;
    }

    /** Každý politik má stále ID; vymyslenému ho určí štát a meno, takže rovnaké dostanú aj všetky kópie jeho záznamu. */
    static void sync(State s) {
        for (Office o : offices(s)) if (o.person.id == null) o.person.id = UUID.nameUUIDFromBytes((s.id + "/" + o.person.name).getBytes(StandardCharsets.UTF_8));
    }

    // ------------------------------------------------------------------ obsadzovanie skutočnými ľuďmi

    private static final class Pool implements UnaryOperator<Person> {
        private final MinecraftServer server;
        private final int x, z, radius;
        private final @Nullable State state;
        private final boolean city;
        private @Nullable Deque<Folk.Person> free;

        private Pool(MinecraftServer server, @Nullable State state, int x, int z, int radius) {
            this.server = server;
            this.state = state;
            this.x = x;
            this.z = z;
            this.radius = radius;
            List<State> all = GovService.realm(server).states;
            city = all.isEmpty() || all.getFirst() == state;
        }

        @Override
        public Person apply(Person p) {
            if (free == null) free = people();
            Folk.Person who = free.poll();
            if (who == null) return p;
            Mind m = Minds.of(server, who.id());
            p.id = who.id();
            p.real = true;
            p.name = who.name();
            p.female = who.female();
            p.skill = (p.skill + m.trait(who.id(), Trait.WIT)) / 2;
            p.honesty = (p.honesty + m.trait(who.id(), Trait.HONESTY)) / 2;
            return p;
        }

        /** Dospelí z územia štátu, ktorí ešte žiadny úrad nemajú; mešťania patria najstaršiemu štátu. Do politiky idú bystrí a ctižiadostiví. */
        private Deque<Folk.Person> people() {
            Set<UUID> taken = new HashSet<>();
            Set<String> names = new HashSet<>();
            for (State s : GovService.realm(server).states) for (Office o : offices(s)) {
                taken.add(o.person.id);
                if (s == state) names.add(o.person.name);
            }
            List<Folk.Person> out = new ArrayList<>();
            for (Folk.Person p : Folk.all(server).values()) {
                if (!p.adult() || p.standing() >= 80 || taken.contains(p.id()) || p.name().startsWith("#") || !(p.home() == null ? city : inside(p.home()))) continue;
                if (names.add(p.name())) out.add(p);
            }
            out.sort(Comparator.comparingInt((Folk.Person p) -> -call(p.id())).thenComparing(Folk.Person::id));
            return new ArrayDeque<>(out);
        }

        private boolean inside(BlockPos at) {
            if (state != null) return GovService.realm(server).at(at.getX(), at.getZ()) == state;
            return Math.abs(at.getX() - x) <= radius && Math.abs(at.getZ() - z) <= radius;
        }

        private int call(UUID id) {
            Mind m = Minds.of(server, id);
            return m.trait(id, Trait.WIT) + m.trait(id, Trait.AMBITION) + Math.floorMod(id.hashCode(), 40);
        }
    }

    private static <T> T cast(Pool pool, Supplier<T> work) {
        Person.casting(pool);
        try {
            return work.get();
        } finally {
            Person.casting(null);
        }
    }

    static State founding(MinecraftServer server, int x, int z, int radius, Supplier<State> work) {
        State s = cast(new Pool(server, null, x, z, radius), work);
        sync(s);
        for (Office o : top(s).values()) if (o.standing >= SEAT) Minds.happen(server, o.person.id, Happening.OFFICE, head(s), s.headName);
        for (Office o : offices(s)) sway(server, s, o.person);
        return s;
    }

    // ------------------------------------------------------------------ zmeny v úradoch

    /** Denná dávka štátu: zmeny v úradoch a emócie politikov do hlasovania. */
    static void day(MinecraftServer server, State s, Runnable day) {
        around(server, s, () -> {
            day.run();
            return null;
        });
        for (Office o : offices(s)) sway(server, s, o.person);
    }

    /** Vykoná rozhodnutie, pri ktorom sa môžu zmeniť úrady, a zapíše, čo pre ľudí znamenalo. */
    static <T> T around(MinecraftServer server, State s, Supplier<T> work) {
        sync(s);
        Map<UUID, Office> before = top(s);
        UUID chancellor = s.chancellor == null ? null : s.chancellor.id;
        T out = cast(new Pool(server, s, s.x, s.z, s.radius), work);
        sync(s);
        Map<UUID, Office> after = top(s);
        String head = head(s);
        for (Office o : after.values()) {
            Office was = before.get(o.person.id);
            if (o.standing >= SEAT && (was == null || was.standing < SEAT)) Minds.happen(server, o.person.id, Happening.OFFICE, head, s.headName);
        }
        for (Office o : before.values()) {
            Office now = after.get(o.person.id);
            UUID id = o.person.id;
            if (o.standing >= SEAT && (now == null || now.standing < SEAT)) {
                boolean caught = s.deals.stream().anyMatch(d -> d.heads.contains(o.person.name) || d.kind == Deal.Kind.JUDGE && o.role.equals("judge") && d.with.equals(o.person.name));
                Minds.happen(server, id, caught ? Happening.SCANDAL : Happening.OUSTED, head, s.headName);
            } else if (o.role.equals("candidate") && s.chancellor != null && s.chancellor.id != null && !s.chancellor.id.equals(chancellor) && !id.equals(s.chancellor.id))
                Minds.happen(server, id, Happening.PASSED_OVER, s.chancellor.id.toString(), s.chancellor.name);
            if (now != null || o.person.real) continue;
            // Vymyslený politik bez miesta by zmizol: kto mal úrad alebo koho drží moc, ostane medzi bývalými. Hlava rodu mizne len smrťou.
            if (!o.role.equals("noble") && o.standing >= SEAT || Minds.of(server, id).grip != null) s.former.add(o.person);
            else Minds.gone(server, id);
        }
        while (s.former.size() > FORMER) {
            Person old = s.former.stream().filter(p -> Minds.of(server, p.id).grip == null).findFirst().orElse(null);
            if (old == null) break;
            s.former.remove(old);
            Minds.gone(server, old.id);
        }
        return out;
    }

    /** Posadí skutočného človeka do rady; stoličku mu uvoľní vymyslený radca, ktorý nevedie stranu. */
    public static boolean seat(MinecraftServer server, State s, UUID person) {
        Folk.Person who = Folk.find(server, person);
        if (who == null || !who.adult() || offices(s).stream().anyMatch(o -> person.equals(o.person.id) && o.standing >= SEAT)) return false;
        for (int i = 0; i < s.council.size(); i++) {
            Person old = s.council.get(i);
            if (old.player != null || old.real || s.parties.stream().anyMatch(p -> p.leader != null && p.leader.name.equals(old.name))) continue;
            Mind m = Minds.of(server, person);
            Person p = new Person();
            p.id = person;
            p.real = true;
            p.name = who.name();
            p.female = who.female();
            p.skill = m.trait(person, Trait.WIT);
            p.honesty = m.trait(person, Trait.HONESTY);
            p.order = old.order;
            p.market = old.market;
            p.party = old.party;
            p.loyalty = 50;
            p.since = GovService.day(server);
            int at = i;
            around(server, s, () -> s.council.set(at, p));
            sway(server, s, p);
            return true;
        }
        return false;
    }

    private static String head(State s) { return s.headPerson != null && s.headPerson.id != null ? s.headPerson.id.toString() : s.head.toString(); }

    /** Premietne emócie politika do čísel, podľa ktorých hlasuje. */
    private static void sway(MinecraftServer server, State s, Person p) {
        Mind m = Minds.of(server, p.id);
        long day = Minds.day(server);
        String head = head(s);
        int loyal = m.level(Emotion.LOYALTY, head, day) / 3 + m.level(Emotion.TRUST, head, day) / 5 + m.level(Emotion.AFFECTION, head, day) / 6
                - m.level(Emotion.ANGER, head, day) / 3 - m.level(Emotion.REVENGE, head, day) / 2 - m.level(Emotion.INJUSTICE, head, day) / 5;
        int honest = -(m.imposed(Emotion.REVENGE, null, day) + m.imposed(Emotion.ENVY, null, day) + m.imposed(Emotion.AMBITION, null, day)) / 5;
        int order = m.level(Emotion.FEAR, day) / 4 - m.level(Emotion.INJUSTICE, day) / 5;
        int l = keep(p.loyalty - p.swayLoyalty, loyal), h = keep(p.honesty - p.swayHonesty, honest), o = keep(p.order - p.swayOrder, order);
        p.loyalty += l - p.swayLoyalty;
        p.honesty += h - p.swayHonesty;
        p.order += o - p.swayOrder;
        p.swayLoyalty = l;
        p.swayHonesty = h;
        p.swayOrder = o;
    }

    /** Posun, po ktorom hodnota ostane medzi 2 a 98 %. */
    private static int keep(int base, int d) { return Math.max(Math.min(0, 2 - base), Math.min(Math.max(0, 98 - base), d)); }

    /** Skutočný človek zomrel alebo odišiel: jeho miesto prevezme zástupca. */
    private static void gone(MinecraftServer server, UUID id) {
        for (State s : GovService.realm(server).states) {
            List<Office> all = offices(s).stream().filter(o -> id.equals(o.person.id) && o.person.real).toList();
            if (all.isEmpty()) continue;
            long day = GovService.day(server);
            Person next = Person.random(new Random(id.getLeastSignificantBits() ^ day), day);
            String old = all.getFirst().person.name;
            for (Office o : all) {
                Person p = o.person;
                if (o.role.equals("head")) s.headName = next.name;
                p.name = next.name;
                p.female = next.female;
                p.skill = next.skill;
                p.honesty = next.honesty;
                p.loyalty = next.loyalty;
                p.since = day;
                p.id = null;
                p.real = false;
                p.swayLoyalty = p.swayHonesty = p.swayOrder = 0;
            }
            sync(s);
            if (all.stream().anyMatch(o -> o.standing >= SEAT)) s.record(day, "deputy", next.name, old);
            GovSavedData.get(server).setDirty();
        }
    }

    // ------------------------------------------------------------------ adresár ľudí

    private static Folk.Person person(State s, Office o) {
        Person p = o.person;
        int age = 28 + Math.floorMod(p.id.hashCode(), 38);
        return new Folk.Person(p.id, p.name, p.female, age, List.of(new Folk.Role("realms_governance.folk." + o.role + (p.female ? ".f" : ".m"), s.name)), p.real ? 0 : Math.max(20, o.standing - 15), o.standing, new BlockPos(s.x, s.y, s.z));
    }

    @Override
    public Collection<Folk.Person> all(MinecraftServer server) {
        List<Folk.Person> out = new ArrayList<>();
        for (State s : GovService.realm(server).states) for (Office o : top(s).values()) out.add(person(s, o));
        return out;
    }

    @Override
    public Folk.@Nullable Person find(MinecraftServer server, UUID id) {
        for (State s : GovService.realm(server).states) {
            Office o = top(s).get(id);
            if (o != null) return person(s, o);
        }
        return null;
    }

    /** Občan štátu môže svojho politika osloviť cez okno štátu. */
    @Override
    public boolean known(ServerPlayer player, UUID id) {
        for (State s : GovService.realm(player.level().getServer()).states) if ((s.isHead(player.getUUID()) || s.citizens.containsKey(player.getUUID())) && top(s).containsKey(id)) return true;
        return false;
    }
}
