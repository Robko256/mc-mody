package sk.realms.economy.finance;

/**
 * Pravidlá míľnika 2 (súbor {@code serverconfig/realms_economy-financie.toml}). Neskôr ich môže určovať vláda.
 *
 * @param lookupFee        poplatok mestu za nahliadnutie do úverového registra
 * @param cleanDays        dní bez meškania na zlepšenie známky o stupeň
 * @param forgetDays       koľko dní po splatení posledného úveru záznam zmizne
 * @param collateralPct    koľko z ceny zástavy banka požičia
 * @param reminderFee      poplatok NPC bánk za tretiu upomienku
 * @param auditFactorPct   šanca kontroly za týždeň = podozrenie × toto percento
 * @param finePct          pokuta za odhalené presuny (popri vrátení peňazí)
 * @param freightBps       doprava medzi mestami
 * @param lossBps          riziko straty zásielky
 * @param cargoInsuranceBps poistenie nákladu
 */
public record FinanceRules(long lookupFee, int cleanDays, int forgetDays, int collateralPct, long reminderFee, int auditFactorPct, int finePct,
                           int freightBps, int lossBps, int cargoInsuranceBps) {
    public static final FinanceRules DEFAULTS = new FinanceRules(5, 28, 56, 60, 25, 35, 50, 400, 200, 150);

    /** Úver bez zástavy podľa známky A–E. */
    public static final long[] UNSECURED = {20_000, 10_000, 3_000, 0, 0};
    /** Prirážka k úroku banky podľa známky A–E (v %). */
    public static final int[] RATE_PCT = {90, 100, 120, 150, 200};
}
