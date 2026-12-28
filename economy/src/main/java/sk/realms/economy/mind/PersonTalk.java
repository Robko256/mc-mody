package sk.realms.economy.mind;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.menu.PersonMenu;
import sk.realms.economy.net.PersonSnapshot;

/** Rozhovor s človekom a čo z neho hráč uvidí. */
public final class PersonTalk {
    /** Od akej dôvery povie hráčovi, čo zažil. */
    public static final int OPEN = 20;
    private static final int SHOWN = 6;

    private PersonTalk() {
    }

    /** Reči z vlastného života (osada): {@code n} = koľká veta dnes; {@code null} = nemá čo dodať. */
    public interface Voice { @Nullable String line(MinecraftServer server, UUID person, String me, int n); }

    private static final List<Voice> VOICES = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static void addVoice(Voice v) { VOICES.add(v); }

    /** Príbeh človeka do jeho karty; {@code null} = tento mod ho nepozná. */
    public interface Tale { PersonSnapshot.@Nullable Story story(ServerPlayer p, UUID person, boolean open); }

    private static final List<Tale> TALES = new java.util.concurrent.CopyOnWriteArrayList<>();

    public static void addTale(Tale t) { TALES.add(t); }
    /** Koľko viet dnes komu kto povedal; po reštarte sa začne odznova. */
    private static final java.util.Map<String, Integer> SAID = new java.util.HashMap<>();

    /** Pozdrav pri oslovení podľa vzťahu; prázdny, ak je človek ďaleko. */
    public static String greet(ServerPlayer p, UUID id) {
        MinecraftServer server = p.level().getServer();
        if (Folk.find(server, id) == null || !Folk.reaches(p, id)) return "";
        String me = Minds.guise(p).id();
        Mind m = Minds.of(server, id);
        return hello(m, id, me, Minds.day(server));
    }

    /** Čo povie na ulici alebo pri oslovení: podľa strachu, hnevu a dôvery. */
    public static String hello(Mind m, UUID id, String me, long day) {
        String kind = hostile(m, me, day) ? "hostile" : m.level(Emotion.FEAR, me, day) >= Reactions.AFRAID ? "afraid" : m.tie(me).trust >= OPEN ? "friend" : m.talked.containsKey(me) || m.tie(me).trust != 0 ? "known" : "stranger";
        return Say.one("hello." + kind, id.hashCode() + day);
    }

    private static boolean hostile(Mind m, String me, long day) { return m.level(Emotion.ANGER, me, day) >= 40 || m.level(Emotion.REVENGE, me, day) >= 40; }

    /** Ďalšia veta v ten istý deň: povaha, práca a potom reči o všeličom. Vzťah už nemení. */
    private static String more(MinecraftServer server, Mind m, Folk.Person who, UUID id, String me, long day) {
        if (hostile(m, me, day)) return Say.one("hello.hostile", id.hashCode() + day * 7 + System.nanoTime());
        if (SAID.size() > 4_096) SAID.clear();
        int n = SAID.merge(me + id + day, 1, Integer::sum) - 1;
        if (n == 0) {
            Trait t = java.util.Arrays.stream(Trait.values()).max(Comparator.comparingInt(x -> Math.abs(m.trait(id, x) - 50))).orElseThrow();
            return "realms_economy.mind.say.trait." + t.name().toLowerCase(Locale.ROOT) + (m.trait(id, t) >= 50 ? ".high" : ".low");
        }
        if (n == 1) return "realms_economy.mind.say." + (who.roles().stream().anyMatch(r -> r.key().contains("jobless")) ? "idle" : "work");
        // Čo sa hovorí o tebe, ti povie len ten, kto ti verí; o ostatných povie každý.
        Rumor mine = n == 2 && m.tie(me).trust >= OPEN ? Rumor.best(m.heard, me, "", day) : null;
        if (mine != null) return mine.toYou();
        Rumor other = n % 3 == 0 ? Rumor.best(m.heard, null, me, day) : null;
        if (other != null) return other.text();
        for (Voice v : VOICES) {
            String s = v.line(server, id, me, n);
            if (s != null) return s;
        }
        return Say.one("more", id.hashCode() + day * 31 + n * 7L);
    }

    /** Hovoriť sa dá vždy; dôveru zvýši len prvý rozhovor dňa. Vráti kľúč vety alebo {@code null}, ak je človek ďaleko. */
    public static @Nullable String talk(ServerPlayer p, UUID id) {
        MinecraftServer server = p.level().getServer();
        Folk.Person who = Folk.find(server, id);
        if (who == null || !Folk.reaches(p, id)) return null;
        // Prestrojeného pozná človek pod jeho falošným menom.
        Minds.Guise guise = Minds.guise(p);
        String me = guise.id();
        long day = Minds.day(server);
        Mind m = Minds.of(server, id);
        String say;
        if (m.talked.getOrDefault(me, -1L) >= day) say = more(server, m, who, id, me, day);
        else {
            Mind.Feeling f = m.strongest(day);
            say = "realms_economy.mind.say." + (f == null ? "calm" : hostile(m, me, day) ? "hostile" : f.emotion.name().toLowerCase(Locale.ROOT));
            Minds.happen(server, id, Happening.TALK, me, guise.name());
            m = Minds.edit(server, id);
            m.talked.put(me, day);
            if (m.trait(id, Trait.KINDNESS) > 60) m.bond(me, guise.name(), 2, 1, day);
            MindData.get(server).book.talkers.add(p.getUUID().toString());
        }
        if (p.containerMenu instanceof PersonMenu menu && id.equals(menu.person())) PersonMenu.send(p, say);
        return say;
    }

    /** Karta človeka pre hráča: kto má dar vidieť dovnútra, vidí všetko, ostatní len to, čo človek dáva najavo. */
    public static PersonSnapshot.@Nullable View view(ServerPlayer p, UUID id) {
        MinecraftServer server = p.level().getServer();
        Folk.Person who = Folk.find(server, id);
        if (who == null) return null;
        long day = Minds.day(server);
        String me = Minds.guise(p).id();
        Mind m = Minds.of(server, id);
        PersonSnapshot.View v = new PersonSnapshot.View();
        v.id = id.toString();
        v.name = who.name();
        v.female = who.female();
        v.age = who.age();
        Folk.Face face = Folk.face(server, id);
        v.body = face == null ? who.age() : face.age();
        v.plea = PersonMenu.plea(p, id);
        v.inside = Minds.sees(p);
        v.near = Folk.reaches(p, id);
        v.book = PersonMenu.book(p, id) != null;
        v.talked = m.talked.getOrDefault(me, -1L) >= day;
        for (Folk.Role r : who.roles()) {
            v.roles.add(r.key());
            v.places.add(r.place());
        }
        Mind.Tie tie = m.tie(me);
        for (Tale t : TALES) if (v.story == null) v.story = t.story(p, id, v.inside || v.book || tie.trust >= OPEN);
        v.trust = tie.trust;
        v.affection = tie.affection;
        boolean open = v.inside || tie.trust >= OPEN;
        List<PersonSnapshot.Trait> traits = new ArrayList<>();
        for (Trait t : Trait.values()) traits.add(new PersonSnapshot.Trait(t.key(), m.trait(id, t)));
        // Cudzí si všimne len dve najvýraznejšie črty.
        if (!open) traits = traits.stream().sorted(Comparator.comparingInt((PersonSnapshot.Trait t) -> -Math.abs(t.percent() - 50))).limit(2).toList();
        v.traits.addAll(traits);
        for (Mind.Feeling f : m.felt(day)) {
            // Jeden riadok na emóciu: rovnaká voči viacerým ľuďom sa ukáže najsilnejšia.
            if (v.feelings.stream().anyMatch(x -> x.emotion().equals(f.emotion.key()))) continue;
            boolean held = f.held(day);
            if (!v.inside && (!v.feelings.isEmpty() || f.at(day) < 15)) break;
            v.feelings.add(new PersonSnapshot.Feeling(f.emotion.key(), v.inside ? (int) Math.round(f.at(day)) : f.at(day) >= 50 ? 75 : 25, open && !held ? f.cause : "", f.who, v.inside ? f.who : "",
                    !v.inside || !held ? 0 : f.until < 0 ? -1 : (int) (f.until - day)));
            if (v.feelings.size() >= SHOWN) break;
        }
        if (v.inside) {
            v.wealth = who.wealth();
            v.standing = who.standing();
            Mind.Feeling f = m.strongest(day);
            v.wish = f == null ? "realms_economy.mind.wish.calm" : f.emotion.wish();
        }
        if (open) {
            m.memories.stream().sorted(Comparator.comparingLong((Mind.Memory x) -> -x.day)).limit(SHOWN).forEach(x -> v.memories.add(new PersonSnapshot.Memory(x.key, x.who, day - x.day, x.weight > 0)));
            m.ties.entrySet().stream().filter(e -> !e.getKey().equals(me)).sorted(Comparator.comparingInt(e -> -Math.abs(e.getValue().trust) - Math.abs(e.getValue().affection))).limit(4)
                    .forEach(e -> v.ties.add(new PersonSnapshot.Tie(e.getValue().who, e.getValue().trust, e.getValue().affection)));
        }
        return v;
    }
}
