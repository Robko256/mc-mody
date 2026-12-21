package sk.realms.economy.core;

/**
 * Ilustračné pravidlo základnej sadzby CB podľa inflácie (košík cien mestského trhu). Raz za obdobie (7 dní):
 * {@code nová = stará + (inflácia − cieľ) / 2}, najviac o {@code stepBps}, v rozsahu {@code minBps..maxBps}.
 *
 * @param targetBps cieľová zmena cien košíka za obdobie (20 = 0,2 % za 7 dní, mierna inflácia)
 * @param stepBps   najväčšia zmena sadzby naraz
 * @param minBps    najnižšia sadzba
 * @param maxBps    najvyššia sadzba
 */
public record RateRules(int targetBps, int stepBps, int minBps, int maxBps) {
    public static final RateRules DEFAULTS = new RateRules(20, 50, 50, 2_000);

    public int next(int rateBps, long inflationBps) {
        long move = (inflationBps - targetBps) / 2;
        move = Math.max(-stepBps, Math.min(stepBps, move));
        return (int) Math.max(minBps, Math.min(maxBps, rateBps + move));
    }
}
