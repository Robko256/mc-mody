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
 * @param unsecuredA       úver bez zástavy pre známku A
 * @param unsecuredB       úver bez zástavy pre známku B
 * @param unsecuredC       úver bez zástavy pre známku C (nový klient)
 */
public record FinanceRules(long lookupFee, int cleanDays, int forgetDays, int collateralPct, long reminderFee, int auditFactorPct, int finePct,
                           int freightBps, int lossBps, int cargoInsuranceBps, long unsecuredA, long unsecuredB, long unsecuredC) {
    public FinanceRules scaled(int bps) {
        if (bps == 10_000) return this;
        java.util.function.LongUnaryOperator f = v -> sk.realms.economy.core.PriceLevel.scale(v, bps);
        return new FinanceRules(f.applyAsLong(lookupFee), cleanDays, forgetDays, collateralPct, f.applyAsLong(reminderFee), auditFactorPct, finePct,
                freightBps, lossBps, cargoInsuranceBps, f.applyAsLong(unsecuredA), f.applyAsLong(unsecuredB), f.applyAsLong(unsecuredC));
    }

    public static final FinanceRules DEFAULTS = new FinanceRules(5, 28, 56, 60, 25, 35, 50, 400, 200, 150, 60_000, 25_000, 10_000);

    /** Úver bez zástavy podľa známky A–E (0–4); D a E bez zástavy nedostanú nič. */
    public long unsecured(int grade) {
        return switch (grade) { case 0 -> unsecuredA; case 1 -> unsecuredB; case 2 -> unsecuredC; default -> 0; };
    }

    /** Prirážka k úroku banky podľa známky A–E (v %). */
    public static final int[] RATE_PCT = {90, 100, 120, 150, 200};
}
