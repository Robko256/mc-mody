package sk.realms.economy.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Cenová hladina mesta (docs/economy/40). Pevné sumy hry (zápis firmy, licencie, imania, nájmy, poplatky) sú v nastaveniach
 * napísané pri referenčnej základnej mzde; keď je základná mzda mesta iná, prepočítajú sa v rovnakom pomere. V chudobnom
 * meste je tak všetko lacnejšie a v bohatom drahšie. Server hladinu nastaví raz za herný deň a pošle ju klientom.
 */
public final class PriceLevel {
    private static volatile int bps = 10_000;

    private PriceLevel() {
    }

    public static int bps() { return bps; }

    public static void set(int value) { bps = Math.max(100, value); }

    /** Hladina, pri ktorej sú napísané sumy priamo v kóde (základná mzda 240 €). */
    public static final int START = 30_000;

    /**
     * Suma napísaná v kóde pri počiatočnej mzde mesta, prepočítaná na dnešnú mzdu. Kým hladinu nikto nenastavil
     * (testy pravidiel bez sveta), ostáva suma tak, ako je napísaná.
     */
    public static long live(long sum) {
        int now = bps;
        return now == 10_000 || now == START ? sum : scale(sum, (int) Math.round(now * 10_000.0 / START));
    }

    /** Suma z nastavení prepočítaná na dnešnú hladinu mesta. */
    public static long of(long sum) { return scale(sum, bps); }

    /** Prepočet so zaokrúhlením na okrúhlu sumu (nikdy pod 1 €, nula ostáva nulou). */
    public static long scale(long sum, int levelBps) {
        if (sum <= 0 || levelBps == 10_000) return sum;
        double v = sum * (double) levelBps / 10_000;
        long step = v < 50 ? 1 : v < 500 ? 10 : v < 5_000 ? 50 : v < 50_000 ? 500 : 5_000;
        return Math.max(1, Math.round(v / step) * step);
    }

    public static List<Long> scale(List<Long> sums, int levelBps) {
        List<Long> out = new ArrayList<>(sums.size());
        for (long s : sums) out.add(scale(s, levelBps));
        return List.copyOf(out);
    }
}
