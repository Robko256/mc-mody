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

    /** Obrázky na valcoch a koľkonásobok stávky vrátia tri rovnaké. */
    public static final int[] PAYS = {2, 5, 10, 20, 50, 200};
    private static final double[] WEIGHT = {.13, .04, .015, .006, .0016, .0003};
    /** Koľko by automat vrátil bez úprav. */
    private static final double BASE;

    static {
        double sum = 0;
        for (int i = 0; i < PAYS.length; i++) sum += PAYS[i] * WEIGHT[i];
        BASE = sum;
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

    /** Zatočenie automatu: tri obrázky a násobok stávky (0 = nič). */
    public record Pull(int a, int b, int c, int pays) { }

    /** {@code back} je návratnosť bez podielu, ktorý ide do hlavnej výhry. */
    public static Pull pull(int back, RandomGenerator r) {
        double scale = Math.max(0, back / 10_000.0 / BASE), x = r.nextDouble();
        for (int i = PAYS.length - 1; i >= 0; i--) {
            x -= WEIGHT[i] * scale;
            if (x < 0) return new Pull(i, i, i, PAYS[i]);
        }
        int a = r.nextInt(PAYS.length), b = r.nextInt(PAYS.length), c = r.nextInt(PAYS.length);
        if (a == b && b == c) c = (c + 1 + r.nextInt(PAYS.length - 1)) % PAYS.length;
        return new Pull(a, b, c, 0);
    }

    /** Ako často automat aspoň niečo vráti. */
    public static double hits(int back) {
        double sum = 0;
        for (double w : WEIGHT) sum += w;
        return Math.min(1, sum * back / 10_000.0 / BASE);
    }

    /** Koľko zatočení po 1 € vydrží priemerný človek so 100 €; −1 = neminie ich. */
    public static long lasts(int back) { return back >= 10_000 ? -1 : Math.round(100 / (1 - back / 10_000.0)); }

    public static final List<String> SYMBOLS = List.of("cherry", "coin", "star", "bell", "crown", "seven");
}
