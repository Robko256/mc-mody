package sk.realms.economy.casino;

import java.util.List;
import java.util.random.RandomGenerator;

/** Pravidlá rulety a automatov: z návratnosti, ktorú určil zakladateľ, sa dopočíta šanca. Čistý výpočet bez sveta. */
public final class Odds {
    /** Jeden stupeň šťastia alebo smoly posunie návratnosť o dva percentuálne body. */
    public static final int LUCK = 200;
    /** Poradie čísel na kolese s jednou nulou. */
    public static final int[] WHEEL = {0, 32, 15, 19, 4, 21, 2, 25, 17, 34, 6, 27, 13, 36, 11, 30, 8, 23, 10, 5, 24, 16, 33, 1, 20, 14, 31, 9, 22, 18, 29, 7, 28, 12, 35, 3, 26};
    private static final long REDS = 1L << 1 | 1L << 3 | 1L << 5 | 1L << 7 | 1L << 9 | 1L << 12 | 1L << 14 | 1L << 16 | 1L << 18 | 1L << 19 | 1L << 21 | 1L << 23 | 1L << 25 | 1L << 27 | 1L << 30
            | 1L << 32 | 1L << 34 | 1L << 36;

    // Stávky rulety: 0–36 číslo, ďalej skupiny.
    public static final int LOW = 37, EVEN = 38, RED = 39, BLACK = 40, ODD = 41, HIGH = 42, BETS = 43;

    /** Všetko, čo sa môže objaviť na valcoch; poradie je v atlase {@code tools/art/kasino/ovocie.py}. */
    public static final List<String> SYMBOLS = List.of("cherry", "lemon", "orange", "plum", "grape", "strawberry", "banana", "bell", "star", "bar", "crown", "diamond", "seven");

    /** Automaty: každý má svojich šesť obrázkov (od najčastejšieho), koľkonásobok stávky vrátia tri rovnaké a akou časťou sa podieľajú na návratnosti. */
    public enum Machine {
        SLOTS(new int[] {0, 1, 2, 3, 7, 12}, new int[] {2, 5, 10, 20, 50, 200}, .26, .20, .15, .12, .08, .06),
        SLOTS_CITRUS(new int[] {1, 2, 6, 5, 8, 7}, new int[] {2, 3, 5, 8, 20, 80}, .46, .20, .10, .06, .03, .02),
        SLOTS_GRAPE(new int[] {4, 3, 5, 0, 11, 12}, new int[] {3, 8, 20, 50, 120, 500}, .20, .16, .15, .14, .12, .10),
        SLOTS_GOLD(new int[] {9, 7, 8, 10, 11, 12}, new int[] {5, 10, 25, 50, 100, 300}, .30, .20, .13, .10, .08, .06);

        public final int[] symbols, pays;
        private final double[] weight;
        /** Koľko by automat vrátil bez úprav. */
        private final double base;

        Machine(int[] symbols, int[] pays, double... share) {
            this.symbols = symbols;
            this.pays = pays;
            weight = new double[share.length];
            double sum = 0;
            for (int i = 0; i < share.length; i++) {
                weight[i] = share[i] / pays[i];
                sum += share[i];
            }
            base = sum;
        }

        public String key() { return "realms_economy.casino.machine." + name().toLowerCase(java.util.Locale.ROOT); }

        public int best() { return pays[pays.length - 1]; }
    }

    private Odds() {
    }

    public static boolean red(int n) { return (REDS >> n & 1) == 1; }

    public static boolean wins(int bet, int n) {
        return switch (bet) {
            case LOW -> n >= 1 && n <= 18;
            case HIGH -> n >= 19;
            case EVEN -> n > 0 && n % 2 == 0;
            case ODD -> n % 2 == 1;
            case RED -> red(n);
            case BLACK -> n > 0 && !red(n);
            default -> bet == n;
        };
    }

    /** Koľkonásobok stávky dostane výherca (aj s vrátenou stávkou). */
    public static int pays(int bet) { return bet < LOW ? 36 : 2; }

    /** Šanca stávky v rulete pri danej návratnosti (bázické body); nikdy nie istota. */
    public static double chance(int bet, int back) { return Math.min(.98, back / 10_000.0 / pays(bet)); }

    /** Roztočí koleso: najprv padne, či stávka vyhrala, potom číslo z tých, ktoré tomu zodpovedajú. */
    public static int spin(int bet, int back, RandomGenerator r) {
        boolean win = r.nextDouble() < chance(bet, back);
        int n;
        do n = r.nextInt(37); while (wins(bet, n) != win);
        return n;
    }

    /** Zatočenie automatu: tri obrázky (poradie v {@link Machine#symbols}) a násobok stávky (0 = nič). */
    public record Pull(int a, int b, int c, int pays) { }

    /** {@code back} je návratnosť bez podielu, ktorý ide do hlavnej výhry. */
    public static Pull pull(Machine m, int back, RandomGenerator r) {
        double scale = Math.max(0, back / 10_000.0 / m.base), x = r.nextDouble();
        for (int i = 6 - 1; i >= 0; i--) {
            x -= m.weight[i] * scale;
            if (x < 0) return new Pull(i, i, i, m.pays[i]);
        }
        int a = r.nextInt(6), b = r.nextInt(6), c = r.nextInt(6);
        if (a == b && b == c) c = (c + 1 + r.nextInt(6 - 1)) % 6;
        return new Pull(a, b, c, 0);
    }

    /** Ako často automat aspoň niečo vráti. */
    public static double hits(Machine m, int back) {
        double sum = 0;
        for (double w : m.weight) sum += w;
        return Math.min(1, sum * back / 10_000.0 / m.base);
    }

    /** Koľko zatočení po 1 € vydrží priemerný človek so 100 €; −1 = neminie ich. */
    public static long lasts(int back) { return back >= 10_000 ? -1 : Math.round(100 / (1 - back / 10_000.0)); }
}
