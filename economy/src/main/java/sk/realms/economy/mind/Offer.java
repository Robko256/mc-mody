package sk.realms.economy.mind;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Ponuka človeku (nadprirodzená moc, tajná spolupráca). O odpovedi rozhodujú len pravidlá: povaha, emócie, vzťah k tomu, kto
 * ponúka, a riziko. Za rovnakých okolností je odpoveď vždy rovnaká a vie povedať svoje dôvody.
 *
 * @param by ID toho, kto ponúka
 * @param gain ako veľmi ponuka láka, 0 až 100
 * @param risk ako veľmi je nebezpečná alebo nečestná, 0 až 100
 */
public record Offer(String by, String byName, int gain, int risk) {
    /** Prijal, chce niečo navyše, váha (skús neskôr alebo zmeň jeho náladu), odmietol. */
    public enum Verdict { ACCEPT, BARGAIN, HESITATE, REFUSE }

    /** Dôvod a jeho váha v bodoch; text {@code realms_economy.mind.reason.<key>}. */
    public record Reason(String key, int points) {
        public String text() { return "realms_economy.mind.reason." + key; }
    }

    /** {@code price} = koľko eur pýta navyše (len {@link Verdict#BARGAIN}). */
    public record Answer(Verdict verdict, int score, List<Reason> reasons, long price) {
    }

    /** Od koľkých bodov prijme a od koľkých aspoň váha. */
    public static final int YES = 20, MAYBE = -15;
    /** Vnútená emócia priamo voči ponúkajúcemu, ktorej sa už nedá odolať. */
    public static final int GRIPPED = 80;

    public Answer weigh(UUID id, Mind m, long day) {
        if (m.grip != null && m.grip.master.equals(by)) return new Answer(Verdict.ACCEPT, 100, List.of(new Reason("bound", 100)), 0);
        List<Reason> why = new ArrayList<>();
        Mind.Tie tie = m.tie(by);
        add(why, "stranger", m.ties.containsKey(by) ? 0 : -15);
        add(why, "trust", tie.trust / 3 + tie.affection / 5);
        add(why, "gain", (gain - 40) / 2);
        add(why, "nature", (m.trait(id, Trait.AMBITION) - 50) / 2);
        add(why, "stubborn", (50 - m.trait(id, Trait.STUBBORN)) / 3);
        add(why, "risk", -risk * (130 - m.trait(id, Trait.COURAGE)) / 200);
        add(why, "honesty", -risk * m.trait(id, Trait.HONESTY) / 250);
        // Kto trpí alebo túži, siahne po moci skôr; vnútená emócia váži dvojnásobne.
        Emotion hurt = Emotion.ANGER;
        for (Emotion e : List.of(Emotion.REVENGE, Emotion.INJUSTICE, Emotion.ENVY, Emotion.FRUSTRATION, Emotion.SADNESS)) if (pull(m, e, null, day) > pull(m, hurt, null, day)) hurt = e;
        add(why, "emotion." + hurt.name().toLowerCase(java.util.Locale.ROOT), pull(m, hurt, null, day) / 2);
        add(why, "emotion.ambition", pull(m, Emotion.AMBITION, null, day) / 3);
        add(why, "emotion.content", -own(m, Emotion.CONTENT, day) / 3);
        add(why, "emotion.loyalty", (pull(m, Emotion.LOYALTY, by, day) + pull(m, Emotion.TRUST, by, day) + pull(m, Emotion.AFFECTION, by, day)) / 2);
        int dread = pull(m, Emotion.FEAR, by, day);
        add(why, "dread", dread / 2);
        add(why, "emotion.fear", dread > 0 ? 0 : -own(m, Emotion.FEAR, day) / 3);
        add(why, "grudge", -(pull(m, Emotion.ANGER, by, day) + pull(m, Emotion.REVENGE, by, day)) / 2);
        for (Emotion e : List.of(Emotion.LOYALTY, Emotion.TRUST, Emotion.AFFECTION, Emotion.FEAR)) if (m.imposed(e, by, day) >= GRIPPED) {
            add(why, "compelled", 300);
            break;
        }
        int score = why.stream().mapToInt(Reason::points).sum();
        why.sort(java.util.Comparator.comparingInt((Reason r) -> -Math.abs(r.points)));
        if (score >= YES) return new Answer(Verdict.ACCEPT, score, why, 0);
        if (score < MAYBE) return new Answer(Verdict.REFUSE, score, why, 0);
        boolean greedy = m.trait(id, Trait.HONESTY) < 45 || m.trait(id, Trait.AMBITION) > 65;
        return greedy ? new Answer(Verdict.BARGAIN, score, why, (YES - score) * 100L) : new Answer(Verdict.HESITATE, score, why, 0);
    }

    private static int pull(Mind m, Emotion e, @org.jspecify.annotations.Nullable String about, long day) { return m.level(e, about, day) + m.imposed(e, about, day); }

    /** Vnútený pokoj ani strach ponuke neprekáža: kto ho do mesta priniesol, nezatvára si tým dvere. */
    private static int own(Mind m, Emotion e, long day) { return m.natural(e, day); }

    private static void add(List<Reason> why, String key, int points) { if (points != 0) why.add(new Reason(key, points)); }
}
