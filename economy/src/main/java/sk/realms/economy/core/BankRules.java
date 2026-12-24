package sk.realms.economy.core;

/**
 * Ilustračné pravidlá banky (konfigurovateľné v serverovom configu). Sumy v €.
 *
 * @param cardFee            poplatok za vydanie platobnej karty
 * @param terminalFee        poplatok za vydanie platobného terminálu
 * @param paymentFeeBps      poplatok banky z platby terminálom v bázických bodoch (100 = 1 %), platí obchodník
 * @param atmDailyLimit      max. výber z bankomatov na jednu kartu za herný deň
 * @param instantLimit       najväčší výber bez ohlásenia v pobočke; väčší sa ohlasuje vopred
 * @param vaultTarget        zásoba mincí, ktorú si banka každý deň doobjedná od CB
 * @param orderDelayDays     za koľko herných dní sú ohlásené mince pripravené
 */
public record BankRules(long cardFee, long terminalFee, int paymentFeeBps, long atmDailyLimit, long instantLimit,
                        long vaultTarget, int orderDelayDays) {
    public BankRules scaled(int bps) {
        if (bps == 10_000) return this;
        return new BankRules(PriceLevel.scale(cardFee, bps), PriceLevel.scale(terminalFee, bps), paymentFeeBps, PriceLevel.scale(atmDailyLimit, bps),
                PriceLevel.scale(instantLimit, bps), PriceLevel.scale(vaultTarget, bps), orderDelayDays);
    }

    public BankRules withCardFee(long fee) {
        return new BankRules(fee, terminalFee, paymentFeeBps, atmDailyLimit, instantLimit, vaultTarget, orderDelayDays);
    }

    public static final BankRules DEFAULTS = new BankRules(10, 300, 100, 300, 500, 2_000, 1);

    /** Poplatok z platby (zaokrúhlený nadol; malé platby sú bez poplatku). */
    public long paymentFee(long amount) {
        return amount / 10_000 * paymentFeeBps + (amount % 10_000) * paymentFeeBps / 10_000;
    }
}
