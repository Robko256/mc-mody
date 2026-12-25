package sk.realms.elite.architect;

import java.util.Locale;
import java.util.SplittableRandom;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Mind;

/**
 * Sen ako štyri čísla: motív, miesto, dej a koniec. 20 × 12 × 10 × 8 = 19 200 rôznych snov, text sa skladá až pri zobrazení.
 * Koniec určuje, čo človek ráno cíti, dej ako silno. Bežný sen sa neukladá, vždy vyjde rovnako z ID človeka a dňa.
 */
public record Dream(int motif, int place, int plot, int end) {
    public static final int MOTIFS = 20, PLACES = 12, PLOTS = 10, ENDS = 8, ALL = MOTIFS * PLACES * PLOTS * ENDS;
    /** Od akej sily emócie je motív človeku blízky a sen naň pôsobí o polovicu silnejšie. */
    public static final int CLOSE = 20;
    private static final Emotion[] AFTER = {Emotion.CONTENT, Emotion.AMBITION, Emotion.AFFECTION, Emotion.TRUST, Emotion.SADNESS, Emotion.FEAR, Emotion.FRUSTRATION, Emotion.ANGER};
    private static final int[] FORCE = {18, 14, 24, 20, 22, 26, 16, 20, 15, 24};
    /** Koho sa motív dotkne: kráľ bez koruny závistlivca, prázdna kolíska smutného. */
    private static final Emotion[] TOUCHES = {
            Emotion.FEAR, Emotion.CONTENT, Emotion.FRUSTRATION, Emotion.AFFECTION, Emotion.ENVY, Emotion.AMBITION, Emotion.ANGER, Emotion.AMBITION, Emotion.INJUSTICE, Emotion.TRUST,
            Emotion.FEAR, Emotion.ENVY, Emotion.FEAR, Emotion.FRUSTRATION, Emotion.AFFECTION, Emotion.REVENGE, Emotion.SADNESS, Emotion.LOYALTY, Emotion.SADNESS, Emotion.TRUST};

    public Dream {
        motif = Math.floorMod(motif, MOTIFS);
        place = Math.floorMod(place, PLACES);
        plot = Math.floorMod(plot, PLOTS);
        end = Math.floorMod(end, ENDS);
    }

    public enum Part {
        MOTIF(MOTIFS), PLACE(PLACES), PLOT(PLOTS), END(ENDS);

        public final int size;

        Part(int size) { this.size = size; }

        public String key() { return name().toLowerCase(Locale.ROOT); }
    }

    public int get(Part p) {
        return switch (p) {
            case MOTIF -> motif;
            case PLACE -> place;
            case PLOT -> plot;
            case END -> end;
        };
    }

    public Dream with(Part p, int v) { return new Dream(p == Part.MOTIF ? v : motif, p == Part.PLACE ? v : place, p == Part.PLOT ? v : plot, p == Part.END ? v : end); }

    public static Dream of(int number) {
        int n = Math.floorMod(number, ALL);
        return new Dream(n / (PLACES * PLOTS * ENDS), n / (PLOTS * ENDS) % PLACES, n / ENDS % PLOTS, n % ENDS);
    }

    public int number() { return ((motif * PLACES + place) * PLOTS + plot) * ENDS + end; }

    public boolean nightmare() { return end >= ENDS / 2; }

    /** Čo po ňom človek cíti. */
    public Emotion leaves() { return AFTER[end]; }

    public static Emotion touches(int motif) { return TOUCHES[Math.floorMod(motif, MOTIFS)]; }

    public boolean close(Mind m, long day) { return m.level(touches(motif), day) >= CLOSE; }

    /** Sila emócie, ktorú sen zanechá, v %. */
    public int force(Mind m, long day) { return close(m, day) ? FORCE[plot] * 3 / 2 : FORCE[plot]; }

    /** Čo sa človeku sníva samo od seba: motív podľa toho, čo ho trápi, nočnú moru má skôr ten, komu je zle. */
    public static Dream natural(UUID id, Mind m, long day) {
        SplittableRandom r = new SplittableRandom(id.getMostSignificantBits() * 31 + id.getLeastSignificantBits() + day * 0x9E3779B97F4A7C15L);
        Mind.@Nullable Feeling f = m.strongest(day);
        int motif = r.nextInt(MOTIFS);
        if (f != null) for (int i = 0; i < MOTIFS; i++) if (touches(motif + i) == f.emotion) {
            motif += i;
            break;
        }
        boolean bad = r.nextInt(100) < (f == null ? 25 : f.emotion.good ? 10 : 30 + m.level(f.emotion, day) / 2);
        return new Dream(motif, r.nextInt(PLACES), r.nextInt(PLOTS), r.nextInt(ENDS / 2) + (bad ? ENDS / 2 : 0));
    }
}
