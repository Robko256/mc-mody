package sk.realms.economy.mind;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Klebeta: čo človek o niekom vie alebo si myslí, že vie. Kto bol pri tom, pozná pravdu (stupeň 1); cestou od úst k ústam rastie
 * na zveličenie (2) a výmysel (3). Mení len to, čo si ľudia o človeku myslia. Čistý výpočet nad dvoma mysľami.
 */
public final class Rumor {
    /** Námet: ako veľmi zmení dôveru toho, kto jej uverí, a čo pri tom cíti. */
    public enum Topic {
        THEFT(-16, Map.of(Emotion.ANGER, 26, Emotion.FEAR, 8)), BEATING(-18, Map.of(Emotion.FEAR, 34, Emotion.ANGER, 10)), THREAT(-15, Map.of(Emotion.FEAR, 32)),
        CRIME(-14, Map.of(Emotion.FEAR, 14, Emotion.ANGER, 14)), SACKING(-13, Map.of(Emotion.INJUSTICE, 18, Emotion.ANGER, 14)), CRUEL(-15, Map.of(Emotion.INJUSTICE, 22, Emotion.ANGER, 14)),
        RUIN(-12, Map.of(Emotion.INJUSTICE, 16, Emotion.FEAR, 10)), DEBT(-8, Map.of()), AFFAIR(-8, Map.of(Emotion.ENVY, 6)), SECRET(-10, Map.of(Emotion.FEAR, 6)), FEUD(-4, Map.of()),
        KIND(16, Map.of(Emotion.TRUST, 14, Emotion.LOYALTY, 10)), FAIR(10, Map.of(Emotion.TRUST, 10)), RICH(0, Map.of(Emotion.ENVY, 16)), BACK(0, Map.of());

        public final int trust;
        final Map<Emotion, Integer> feels;

        Topic(int trust, Map<Emotion, Integer> feels) {
            this.trust = trust;
            this.feels = feels;
        }

        public boolean good() { return trust > 0; }
    }

    public static final int KEPT = 4, STAGES = 3;
    /** Po toľkých dňoch sa o tom už nehovorí. */
    public static final int STALE = 14;
    private static final double[] WEIGHT = {.6, 1, 1.5};

    public Topic topic = Topic.CRIME;
    /** O kom je: ID a meno. */
    public String about = "", who = "";
    /** Od koho ju má; prázdne = bol pri tom. */
    public String from = "";
    public int stage = 1;
    public long day;

    /** Text klebety s menom (pre {@link Say}). */
    public String text() { return "realms_economy.mind.rumor." + topic.name().toLowerCase(Locale.ROOT) + "." + stage + "|" + who; }

    /** To isté povedané rovno tomu, o kom je. */
    public String toYou() { return "realms_economy.mind.rumor." + topic.name().toLowerCase(Locale.ROOT) + ".you"; }

    /** O čom sa začne hovoriť, keď sa človeku stane toto a stojí za tým niekto konkrétny. */
    static @Nullable Topic of(Happening h) {
        return switch (h) {
            case ROBBED -> Topic.THEFT;
            case BEATEN -> Topic.BEATING;
            case THREATENED, BLACKMAILED -> Topic.THREAT;
            case SAW_CRIME -> Topic.CRIME;
            case SACKED -> Topic.SACKING;
            case HUMILIATED, REPORTED -> Topic.CRUEL;
            case CASINO_HOME -> Topic.RUIN;
            case HELPED -> Topic.KIND;
            case AMENDS, RECONCILED -> Topic.FAIR;
            default -> null;
        };
    }

    /**
     * Rozprávač povie poslucháčovi najsilnejšiu novinku, ktorú ten ešte nepozná. Vráti, čo si poslucháč zapamätal, alebo {@code null}.
     * Bystrý človek pridáva a verí menej; komu poslucháč neverí, toho klebeta ním pohne slabšie.
     */
    public static @Nullable Rumor tell(Mind from, UUID teller, String name, Mind to, UUID listener, long day, Random r) {
        String l = listener.toString(), t = teller.toString();
        Rumor best = from.heard.stream().filter(x -> day - x.day <= STALE && !x.about.equals(l) && !x.about.equals(t) && !x.from.equals(l)
                && to.heard.stream().noneMatch(y -> y.topic == x.topic && y.about.equals(x.about) && y.stage >= x.stage)).max(Comparator.comparingDouble(x -> x.stir() - (day - x.day) * 2)).orElse(null);
        if (best == null) return null;
        // Kto má dotyčného rád, zlé reči o ňom nešíri; kto ho neznáša, nešíri dobré.
        int fond = from.tie(best.about).trust;
        if (best.topic.trust < 0 && fond > 35 || best.topic.good() && fond < -20) return null;
        int grow = 40 + (50 - from.trait(teller, Trait.HONESTY)) / 2;
        Rumor x = new Rumor();
        x.topic = best.topic;
        x.about = best.about;
        x.who = best.who;
        x.from = t;
        x.day = best.day;
        x.stage = Math.min(STAGES, best.stage + (r.nextInt(100) < grow ? 1 : 0));
        int belief = Math.clamp(60 + to.tie(t).trust / 2 - (x.stage - 1) * Math.max(0, to.trait(listener, Trait.WIT) - 40) / 3 - (x.topic.trust < 0 ? Math.max(0, to.tie(x.about).trust) / 2 : 0), 10, 100);
        double share = belief / 100.0 * WEIGHT[x.stage - 1];
        // Klebetám o tom istom sa ľudia postupne prestanú diviť.
        int moved = (int) Math.round(x.topic.trust * share);
        if (moved != 0) to.bond(x.about, x.who, moved, moved / 3, day);
        x.topic.feels.forEach((e, v) -> to.feel(e, v * share, x.about, x.who, "", day));
        to.hear(x);
        return x;
    }

    /** Ako veľmi o tom ľudia chcú hovoriť. */
    double stir() { return Math.abs(topic.trust) + stage * 4 + (topic == Topic.BACK || topic == Topic.RICH ? 8 : 0); }

    /** Najčerstvejšia klebeta, ktorú o niekom pozná; {@code about} {@code null} = o komkoľvek okrem {@code not}. */
    public static @Nullable Rumor best(List<Rumor> heard, @Nullable String about, String not, long day) {
        return heard.stream().filter(x -> day - x.day <= STALE && (about == null ? !x.about.equals(not) : x.about.equals(about))).max(Comparator.comparingDouble(Rumor::stir)).orElse(null);
    }
}
