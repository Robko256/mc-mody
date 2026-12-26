package sk.realms.economy.people;

import java.util.UUID;

/**
 * Život človeka v rokoch: ako vek mení výšku, postavu, vlasy a tvár. Jediné miesto, kde sa z veku robí vzhľad, preto telo vždy
 * sedí s vekom v okne. Každý starne trochu inak (podľa {@link Look}), nič sa neukladá.
 */
public final class Life {
    /** Rok života sú dva herné dni, v osade aj v meste. */
    public static final int DAYS_PER_YEAR = 2;
    /** Od tohto veku je človek dospelý (práca, reči o peniazoch, cudzie moci). */
    public static final int ADULT = 16;

    /** Obdobie života; podľa neho sa vyberá odev, účes a slovo v okne ({@code realms_economy.life.<key>}). */
    public enum Phase {
        TODDLER(0), CHILD(5), TEEN(12), YOUNG(18), ADULT(30), MATURE(45), SENIOR(62), ELDER(76);

        public final int from;

        Phase(int from) { this.from = from; }

        public String key() { return "realms_economy.life." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** Výška v % dospelej: krivka rastu detí, v starobe pár centimetrov dolu. */
    private static final double[][] GROWTH = {{0, 42}, {1, 46}, {3, 55}, {6, 66}, {9, 76}, {12, 86}, {14, 93}, {16, 98}, {18, 100}, {62, 100}, {90, 95}};

    private Life() {
    }

    public static Phase phase(int age) {
        Phase p = Phase.TODDLER;
        for (Phase x : Phase.values()) if (age >= x.from) p = x;
        return p;
    }

    /** Hrubý stupeň pre kód, ktorému stačí: 0 dieťa, 1 dospelý, 2 starší, 3 starec. */
    public static int stage(int age) { return age < ADULT ? 0 : age < Phase.MATURE.from ? 1 : age < Phase.SENIOR.from ? 2 : 3; }

    /** Vek postavy, o ktorej vieme len stupeň. */
    public static int typical(int stage) { return stage <= 0 ? 9 : stage == 1 ? 28 : stage == 2 ? 52 : 74; }

    /** Výška voči dospelému (0 až 1). */
    public static double growth(int age) {
        double[] a = GROWTH[0];
        for (double[] b : GROWTH) {
            if (age <= b[0]) return (b[0] == a[0] ? b[1] : a[1] + (b[1] - a[1]) * (age - a[0]) / (b[0] - a[0])) / 100;
            a = b;
        }
        return a[1] / 100;
    }

    /** Koľko z dospelej postavy už telo má (0 do 11 rokov, 1 od 18). */
    public static float grown(int age) { return Math.clamp((age - 11) / 7F, 0, 1); }

    /** Vlastná výška človeka navrch k rastu; deti sa od seba líšia málo, dospelí naplno. */
    public static float tall(int look, int age) { return 1 + (Look.height(look) / 100F - 1) * (0.4F + 0.6F * grown(age)); }

    /** Zhrbenie: 0 do šesťdesiatky, 1 okolo osemdesiatky. */
    public static float stoop(int age) { return Math.clamp((age - 60) / 20F, 0, 1); }

    /** Šediny: začnú medzi 36 a 53 rokom, o dvadsať rokov sú vlasy biele. */
    public static float grey(int look, int age) { return Math.clamp((age - 36 - Look.roll(look, 50, 18)) / 20F, 0, 1); }

    /** Vrásky: 0 žiadne, 1 pri očiach, 2 aj pri ústach a na čele, 3 hlboké. */
    public static int wrinkles(int look, int age) {
        int own = age + Look.roll(look, 51, 7) - 3;
        return own < 42 ? 0 : own < 56 ? 1 : own < 70 ? 2 : 3;
    }

    /** Plešivenie mužov: 0 nie, 1 ustupujúce čelo, 2 veniec vlasov. Vlasy strácajú dve pätiny mužov, nikdy pred tridsiatkou. */
    public static int bald(int look, int age) {
        if (Look.female(look) || Look.roll(look, 52, 5) > 1) return 0;
        int from = 32 + Look.roll(look, 53, 26);
        return age < from ? 0 : age < from + 12 ? 1 : 2;
    }

    /** Okuliare: kto ich raz má, tomu ostanú; s vekom pribúdajú. */
    public static boolean glasses(int look, int age) { return Look.roll(look, 18, 100) < (age < 6 ? 0 : age < 45 ? 7 : age < 62 ? 18 : 34); }

    /** S palicou chodia len starí. */
    public static boolean cane(int look, int age) { return age >= 68 + Look.roll(look, 49, 16); }

    /** Koľký účes a odev už človek vystriedal: mení ich pri každom období života a v dospelosti asi raz za desať rokov. */
    public static int style(int look, int age) {
        int p = phase(age).ordinal();
        return p < Phase.YOUNG.ordinal() ? p : 3 + (age - 18 + Look.roll(look, 54, 10)) / 10;
    }

    /** Človek na jednom mieste v rode: koľký v poradí a koľko má rokov. */
    public record Turn(int generation, int age) {
    }

    /**
     * Rod, v ktorom po smrti jedného človeka vyrastá ďalší. Je celý daný semienkom a rokom sveta, takže sa neukladá a po načítaní sveta
     * vyjde rovnako. {@code first} vek prvého človeka v roku 0, {@code from} vek, v ktorom prichádza každý ďalší, {@code to} vek, od ktorého
     * najskôr odchádza (smrť, v práci dôchodok), {@code spread} o koľko rokov neskôr najviac.
     */
    public static Turn turn(long seed, int first, int from, int to, int spread, long year) {
        long start = -first;
        for (int g = 0; ; g++) {
            int end = Math.max(g == 0 ? first + 1 : from + 1, to + Math.floorMod(mix(seed, g), spread + 1));
            if (year < start + end) return new Turn(g, (int) (year - start));
            // Ďalší nastúpi v roku odchodu predchodcu vo veku from.
            start += end - from;
        }
    }

    private static int mix(long seed, int g) {
        long h = (seed ^ g * 0x9E3779B97F4A7C15L) * 0xBF58476D1CE4E5B9L;
        h ^= h >>> 31;
        return (int) (h ^ h >>> 32);
    }

    /** Identita ďalšieho človeka v rode; prvý má pôvodné ID. */
    public static UUID heir(UUID first, int generation) {
        return generation == 0 ? first : UUID.nameUUIDFromBytes((first + "/" + generation).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
