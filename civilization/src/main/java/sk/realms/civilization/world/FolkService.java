package sk.realms.civilization.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Fate;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.menu.FolkMenu;
import sk.realms.civilization.net.FolkSnapshot;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.PersonTalk;
import sk.realms.economy.mind.Rumor;
import sk.realms.economy.world.HubService;

/** Podklady okna „Ľudia a ty“ (docs/civilization/40). Počítajú sa len pri otvorení. */
public final class FolkService {
    public static final String KEY = "realms_civilization.folk";
    private static final int PEOPLE = 60, TALKS = 40, LIVES = 80;

    private FolkService() {
    }

    static void register() {
        HubService.add(new HubService.Entry(KEY, p -> !Folk.all(p.level().getServer()).isEmpty(), FolkMenu::open));
        HubService.notes((p, notes) -> {
            Minds.Standing s = Minds.standing(p.level().getServer(), Minds.guise(p).id());
            if (s.known() > 0) notes.put(KEY + "#realms_civilization.folk.tab.known", "realms_civilization.folk.note|" + s.known() + "|" + s.trust());
        });
    }

    public static FolkSnapshot.View view(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        String me = Minds.guise(p).id();
        long day = Minds.day(server);
        FolkSnapshot.View v = new FolkSnapshot.View();
        Minds.Standing standing = Minds.standing(server, me);
        v.known = standing.known();
        v.trust = standing.trust();
        v.shunned = Minds.shunned(server, me);
        boolean inside = Minds.sees(p);
        Map<UUID, Folk.Person> all = Folk.all(server);
        for (UUID id : Minds.about(server, me)) {
            Folk.Person x = all.get(id);
            if (x == null) continue;
            Mind m = Minds.of(server, id);
            Mind.Memory why = m.memories.stream().filter(y -> y.about.equals(me)).max(Comparator.comparingInt((Mind.Memory y) -> Math.abs(y.weight)).thenComparingLong(y -> y.day)).orElse(null);
            Rumor r = Rumor.best(m.heard, me, "", day);
            // Čo hráč urobil jemu samému, netreba opakovať ako klebetu.
            if (r != null && r.from.isEmpty()) r = null;
            var feel = m.felt(day).stream().filter(y -> y.about.equals(me)).max(Comparator.comparingDouble(y -> y.at(day))).orElse(null);
            Mind.Tie tie = m.tie(me);
            Fate f = LivesService.fate(server, id);
            String back = f == null || f.arc == null || !f.arc.about.equals(me) ? "" : f.arc.stage == 1 ? "away" : f.arc.stage == 2 ? f.arc.foe ? "foe" : "friend" : "";
            Folk.Person from = r == null ? null : all.get(UUID.fromString(r.from));
            v.people.add(new FolkSnapshot.Known(id.toString(), x.name(), role(x), place(x), tie.trust, tie.affection, why == null ? "" : why.key, why == null ? 0 : day - why.day,
                    r == null ? "" : r.text(), from == null ? "" : from.name(), feel == null ? "" : feel.emotion.key(), back, Folk.reaches(p, id) || inside));
        }
        v.people.sort(Comparator.comparingInt((FolkSnapshot.Known x) -> x.back().isEmpty() ? 1 : 0).thenComparingInt(x -> -Math.abs(x.trust()) - Math.abs(x.affection()) / 2));
        if (v.people.size() > PEOPLE) v.people = new ArrayList<>(v.people.subList(0, PEOPLE));
        talks(p, v, all, me, day, inside);
        lives(p, v, all, me, day, inside);
        return v;
    }

    private static String role(Folk.Person x) { return x.roles().isEmpty() ? "" : x.roles().getFirst().key(); }

    private static String place(Folk.Person x) { return x.roles().isEmpty() ? "" : x.roles().getFirst().place(); }

    /** Tá istá reč od viacerých ľudí je jeden riadok v podobe, v akej ju pozná najviac z nich. */
    private static void talks(ServerPlayer p, FolkSnapshot.View v, Map<UUID, Folk.Person> all, String me, long day, boolean inside) {
        MinecraftServer server = p.level().getServer();
        record Key(Rumor.Topic topic, String about) {
        }
        Map<Key, List<Rumor>> by = new HashMap<>();
        for (UUID id : all.keySet()) for (Rumor r : Minds.of(server, id).heard) if (day - r.day <= Rumor.STALE) by.computeIfAbsent(new Key(r.topic, r.about), k -> new ArrayList<>()).add(r);
        for (var e : by.entrySet()) {
            List<Rumor> all2 = e.getValue();
            int[] stage = new int[Rumor.STAGES + 1];
            for (Rumor r : all2) stage[r.stage]++;
            Rumor most = all2.stream().max(Comparator.comparingInt((Rumor r) -> stage[r.stage]).thenComparingInt(r -> r.stage)).orElseThrow();
            boolean mine = e.getKey().about.equals(me);
            boolean card = false;
            if (!mine) try {
                UUID id = UUID.fromString(most.about);
                card = all.containsKey(id) && (inside || Folk.reaches(p, id));
            } catch (IllegalArgumentException ignored) {
                // Firma alebo iný pojem bez karty.
            }
            v.talks.add(new FolkSnapshot.Talk(most.text(), most.who, all2.size(), all2.stream().mapToInt(r -> r.stage).max().orElse(1), day - all2.stream().mapToLong(r -> r.day).max().orElse(day), mine, most.topic.good(), most.about, card));
        }
        v.talks.sort(Comparator.comparingInt((FolkSnapshot.Talk t) -> t.mine() ? 0 : 1).thenComparingInt(t -> -t.known()));
        if (v.talks.size() > TALKS) v.talks = new ArrayList<>(v.talks.subList(0, TALKS));
    }

    private static void lives(ServerPlayer p, FolkSnapshot.View v, Map<UUID, Folk.Person> all, String me, long day, boolean inside) {
        MinecraftServer server = p.level().getServer();
        var state = CivilizationService.state(server);
        for (var e : LivesData.get(server).book.fates.entrySet()) {
            UUID id = UUID.fromString(e.getKey());
            Citizen c = state.citizen(id);
            Folk.Person x = all.get(id);
            if (c == null || x == null || c.child()) continue;
            Settlement s = state.settlement(c.settlement());
            Fate f = e.getValue();
            boolean open = inside || s != null && s.owner().equals(p.getUUID()) || Minds.of(server, id).tie(me).trust >= PersonTalk.OPEN;
            var steps = LivesService.steps(f, open, day, 4);
            v.lives.add(new FolkSnapshot.Life(id.toString(), x.name(), role(x), open ? LivesService.goal(f) : "", f.goal == null ? 0 : f.progress, steps.stream().map(y -> y.text()).toList(), Folk.reaches(p, id) || inside));
        }
        // Najprv tí, ktorým sa niečo deje.
        v.lives.sort(Comparator.comparingInt((FolkSnapshot.Life l) -> -l.steps().size() * 100 - l.percent()).thenComparing(FolkSnapshot.Life::name));
        if (v.lives.size() > LIVES) v.lives = new ArrayList<>(v.lives.subList(0, LIVES));
    }
}
