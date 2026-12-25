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

    /** Raz za deň: rozhovor zvýši dôveru a človek povie, ako sa má. Vráti kľúč vety alebo {@code null}, ak sa hovoriť nedá. */
    public static @Nullable String talk(ServerPlayer p, UUID id) {
        MinecraftServer server = p.level().getServer();
        if (Folk.find(server, id) == null || !Folk.reaches(p, id)) return null;
        // Prestrojeného pozná človek pod jeho falošným menom.
        Minds.Guise guise = Minds.guise(p);
        String me = guise.id();
        long day = Minds.day(server);
        Mind m = Minds.of(server, id);
        String say;
        if (m.talked.getOrDefault(me, -1L) >= day) say = "realms_economy.mind.say.enough";
        else {
            Mind.Feeling f = m.strongest(day);
            say = "realms_economy.mind.say." + (f == null ? "calm" : m.level(Emotion.ANGER, me, day) >= 40 || m.level(Emotion.REVENGE, me, day) >= 40 ? "hostile" : f.emotion.name().toLowerCase(Locale.ROOT));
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
        v.inside = Minds.sees(p);
        v.near = Folk.reaches(p, id);
        v.talked = m.talked.getOrDefault(me, -1L) >= day;
        for (Folk.Role r : who.roles()) {
            v.roles.add(r.key());
            v.places.add(r.place());
        }
        Mind.Tie tie = m.tie(me);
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
