package sk.realms.religion.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Trait;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.CultData;
import sk.realms.religion.core.God;

/** Koho pápež nájde medzi skutočnými ľuďmi sveta. Poradie je vždy dané ich povahou a zážitkami, nikdy náhodou. */
public final class People {
    /** Emócie, na ktorých sa dá stavať, a povaha, z ktorej vyrastú, keď človeka nič nezlomilo. */
    private static final Emotion[] BROKEN = {Emotion.REVENGE, Emotion.ANGER, Emotion.INJUSTICE, Emotion.ENVY, Emotion.FRUSTRATION, Emotion.SADNESS, Emotion.FEAR};
    /** Pocity toho, komu niekto ublížil. */
    static final List<Emotion> WRONGED = List.of(Emotion.INJUSTICE, Emotion.REVENGE, Emotion.ANGER);
    /** Pocity toho, komu je jeho miesto malé. */
    static final List<Emotion> RESTLESS = List.of(Emotion.FRUSTRATION, Emotion.ENVY, Emotion.AMBITION);
    /** Pocity toho, kto by bol radšej niekým iným. */
    static final List<Emotion> MASKED = List.of(Emotion.ENVY, Emotion.FEAR);
    /** Slabšia emócia ako toto ešte nie je dôvod; hľadá sa v povahe. */
    private static final int REAL = 25;
    /** Čitatelia posledného EliNews písaného pocitom; po reštarte pápež hľadá bez nich. */
    private static final Set<UUID> READERS = new HashSet<>();

    /** Človek a emócia, na ktorej sa dá pripraviť. {@code cause} = kľúč spomienky, prázdne = taká je jeho povaha. */
    public record Pick(Folk.Person person, Emotion emotion, int level, String cause, String who, int stubborn, boolean reader) {
    }

    private People() {
    }

    static void readers(List<UUID> ids) {
        READERS.clear();
        READERS.addAll(ids);
    }

    static void reset() { READERS.clear(); }

    public static boolean magnate(Folk.Person p) { return p.roles().stream().anyMatch(r -> r.key().contains("role.magnate")); }

    /** Dospelí, ktorých nikto neovláda a kult ich ešte nemá. */
    private static List<Folk.Person> free(MinecraftServer server, Cult c) {
        return Folk.all(server).values().stream().filter(p -> p.adult() && !CultData.get(server).taken(p.id().toString()) && !c.pledged.containsKey(p.id().toString()) && Minds.of(server, p.id()).grip == null).toList();
    }

    public static Pick pick(MinecraftServer server, Cult c, Folk.Person p) { return switch (c.kind()) {
        case NECROMANCER -> mourner(server, p);
        case JUDGE -> wronged(server, p);
        case DIMENSIONIST -> restless(server, p);
        case PHANTOM -> liar(server, p);
        case FOUNDER -> broken(server, p);
    }; }

    /** Pre Sudcu: komu sa stala krivda. Kto žiadnu nenesie, toho privedie len čestná povaha. */
    private static Pick wronged(MinecraftServer server, Folk.Person p) { return seek(server, p, WRONGED, Emotion.INJUSTICE, Minds.of(server, p.id()).trait(p.id(), Trait.HONESTY)); }

    /** Pre Dimenzionistu: komu je jeho miesto malé. Spokojného privedie len odvaha ísť ďalej. */
    private static Pick restless(MinecraftServer server, Folk.Person p) { return seek(server, p, RESTLESS, Emotion.AMBITION, Minds.of(server, p.id()).trait(p.id(), Trait.COURAGE)); }

    /** Pre Prízraka: kto by bol radšej niekým iným. Ostatných privedie len to, ako ľahko klamú. */
    private static Pick liar(MinecraftServer server, Folk.Person p) { return seek(server, p, MASKED, Emotion.ENVY, 100 - Minds.of(server, p.id()).trait(p.id(), Trait.HONESTY)); }

    /** Najsilnejší z hľadaných pocitov; keď ho človek nemá, stačí polovica povahy, z ktorej by vyrástol. */
    private static Pick seek(MinecraftServer server, Folk.Person p, List<Emotion> wanted, Emotion calm, int nature) {
        long day = Minds.day(server);
        Mind m = Minds.of(server, p.id());
        int stubborn = m.trait(p.id(), Trait.STUBBORN);
        boolean reader = READERS.contains(p.id());
        Mind.Feeling best = null;
        for (Mind.Feeling f : m.felt(day)) if (wanted.contains(f.emotion) && (best == null || f.at(day) > best.at(day))) best = f;
        if (best != null && best.at(day) >= REAL) return new Pick(p, best.emotion, (int) Math.round(best.at(day)), best.cause, best.who, stubborn, reader);
        return new Pick(p, calm, nature / 2, "", "", stubborn, reader);
    }

    /** Komu človek najviac verí a koho má najradšej; {@code null} = nikomu. */
    static Folk.@org.jspecify.annotations.Nullable Person friend(MinecraftServer server, Folk.Person p) {
        return Minds.of(server, p.id()).ties.entrySet().stream().filter(e -> e.getValue().trust + e.getValue().affection > 0)
                .sorted(Comparator.comparingInt((java.util.Map.Entry<String, Mind.Tie> e) -> -e.getValue().trust - e.getValue().affection).thenComparing(java.util.Map.Entry::getKey))
                .map(e -> find(server, e.getKey())).filter(o -> o != null && o.adult() && !o.id().equals(p.id())).findFirst().orElse(null);
    }

    /** S kým má človek najväčší spor: komu najmenej verí alebo na koho sa hnevá; {@code null} = s nikým. */
    static Folk.@org.jspecify.annotations.Nullable Person rival(MinecraftServer server, Folk.Person p) {
        long day = Minds.day(server);
        Mind m = Minds.of(server, p.id());
        java.util.Map<String, Integer> grudge = new java.util.TreeMap<>();
        m.ties.forEach((id, t) -> { if (t.trust + t.affection < 0) grudge.merge(id, -t.trust - t.affection, Integer::sum); });
        for (Mind.Feeling f : m.felt(day)) if (WRONGED.contains(f.emotion) && !f.about.isEmpty()) grudge.merge(f.about, (int) f.at(day), Integer::sum);
        return grudge.entrySet().stream().sorted(java.util.Map.Entry.<String, Integer>comparingByValue().reversed()).map(e -> find(server, e.getKey()))
                .filter(o -> o != null && o.adult() && !o.id().equals(p.id())).findFirst().orElse(null);
    }

    private static Folk.@org.jspecify.annotations.Nullable Person find(MinecraftServer server, String id) {
        try {
            return Folk.find(server, UUID.fromString(id));
        } catch (IllegalArgumentException e) {
            // Spor nemusí byť s človekom, ale napríklad s firmou.
            return null;
        }
    }

    /** Vek, od ktorého človek myslí na smrť, a najmladší, koho Nekromantov kult bez smútku prijme. */
    private static final int OLD = 45;

    /** Pre Nekromanta: kto smúti alebo sa bojí smrti, a kto je starý. Vek počíta ako strach zo smrti. */
    private static Pick mourner(MinecraftServer server, Folk.Person p) {
        long day = Minds.day(server);
        Mind m = Minds.of(server, p.id());
        int stubborn = m.trait(p.id(), Trait.STUBBORN), age = p.age() < OLD ? p.age() / 3 : Math.min(95, 40 + (p.age() - OLD) * 2);
        Mind.Feeling best = null;
        for (Mind.Feeling f : m.felt(day)) if ((f.emotion == Emotion.SADNESS || f.emotion == Emotion.FEAR) && (best == null || f.at(day) > best.at(day))) best = f;
        boolean reader = READERS.contains(p.id());
        if (best != null && best.at(day) >= REAL && best.at(day) >= age) return new Pick(p, best.emotion, (int) Math.round(best.at(day)), best.cause, best.who, stubborn, reader);
        return new Pick(p, Emotion.FEAR, age, "realms_religion.cause.age", Integer.toString(p.age()), stubborn, reader);
    }

    private static Pick broken(MinecraftServer server, Folk.Person p) {
        long day = Minds.day(server);
        Mind m = Minds.of(server, p.id());
        Mind.Feeling best = null;
        for (Mind.Feeling f : m.felt(day)) if (List.of(BROKEN).contains(f.emotion) && (best == null || f.at(day) > best.at(day))) best = f;
        int stubborn = m.trait(p.id(), Trait.STUBBORN);
        boolean reader = READERS.contains(p.id());
        if (best != null && best.at(day) >= REAL) return new Pick(p, best.emotion, (int) Math.round(best.at(day)), best.cause, best.who, stubborn, reader);
        int temper = m.trait(p.id(), Trait.TEMPER), hard = 100 - m.trait(p.id(), Trait.KINDNESS), high = m.trait(p.id(), Trait.AMBITION);
        Emotion e = temper >= hard && temper >= high ? Emotion.ANGER : hard >= high ? Emotion.REVENGE : Emotion.ENVY;
        return new Pick(p, e, Math.max(temper, Math.max(hard, high)) / 2, "", "", stubborn, reader);
    }

    /** Koho by pápež pripravoval: najsilnejšia emócia prvá, čitatelia EliNews majú náskok. */
    public static List<Pick> subjects(MinecraftServer server, Cult c, int n) {
        long day = Minds.day(server);
        List<Pick> out = new ArrayList<>();
        for (Folk.Person p : free(server, c)) if (c.rested(p.id().toString(), day)) out.add(pick(server, c, p));
        out.sort(Comparator.comparingInt((Pick p) -> -p.level - (p.reader ? 15 : 0) - (p.cause.isEmpty() ? 0 : 20)).thenComparing(p -> p.person.id()));
        return out.size() > n ? List.copyOf(out.subList(0, n)) : out;
    }

    /** Nový člen: ten, koho svet najviac sklamal, okrem boháčov. */
    static Folk.@org.jspecify.annotations.Nullable Person recruit(MinecraftServer server, Cult c) {
        for (Pick p : subjects(server, c, 40)) if (!magnate(p.person)) return p.person;
        return null;
    }

    /** Na koho sa oplatí mieriť príkazom: najvplyvnejší prví. */
    public static List<Folk.Person> targets(MinecraftServer server, Cult c, int n) {
        return Folk.all(server).values().stream().filter(p -> p.adult() && !CultData.get(server).taken(p.id().toString()))
                .sorted(Comparator.comparingInt((Folk.Person p) -> -p.standing()).thenComparing(Folk.Person::id)).limit(n).toList();
    }
}
