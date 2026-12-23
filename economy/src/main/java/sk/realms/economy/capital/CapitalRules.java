package sk.realms.economy.capital;

/**
 * Čísla míľnika 5 (config {@code realms_economy-fondy.toml}); ladia sa v audite.
 *
 * @param equityMin     najmenší vklad do private equity
 * @param hedgeMin      najmenší vklad do hedge fondu
 * @param infraMin      najmenší vklad do infraštruktúry
 * @param equityDays    život private equity fondu
 * @param raiseDays     koľko prvých dní private equity prijíma vklady
 * @param earlyFeeBps   poplatok za predčasný výber z private equity
 * @param infraReturnPct koľko z ceny stavby dostanú investori, kým mýto prejde mestu
 * @param tradeFeeBps   dopravca a banka z predaja hedge fondu
 * @param auditFee      cena auditu
 * @param auditDays     ako dlho známka platí
 * @param sealDays      koľko dní má dlžník po zapečatení
 * @param bailiffBps    odmena exekútora z predaja zástavy
 * @param traceBps      denná šanca na odhalenie podvodu na jeden bod stopy
 * @param finePct       trest za odhalený podvod v % získanej výhody
 * @param npcBps        ako veľmi domácnosti vkladajú do veľkých fondov a dlhopisov (10 000 = bežne)
 * @param emissionDays  na koľko dní miezd si firma NPC požičia dlhopisom (0 = firmy ani mesto dlhopisy nevydávajú)
 * @param lendPct       koľko % dlhopisovej časti majetku smú fondy požičať
 * @param boostPct      o koľko % viac vyrobí firma s celou emisiou preinvestovanou do prevádzky
 */
public record CapitalRules(long equityMin, long hedgeMin, long infraMin, int equityDays, int raiseDays, int earlyFeeBps, int infraReturnPct, int tradeFeeBps,
                           long auditFee, int auditDays, int sealDays, int bailiffBps, int traceBps, int finePct, int npcBps,
                           int emissionDays, int lendPct, int boostPct) {
    public CapitalRules scaled(int bps) {
        if (bps == 10_000) return this;
        java.util.function.LongUnaryOperator f = v -> sk.realms.economy.core.PriceLevel.scale(v, bps);
        return new CapitalRules(f.applyAsLong(equityMin), f.applyAsLong(hedgeMin), f.applyAsLong(infraMin), equityDays, raiseDays, earlyFeeBps,
                infraReturnPct, tradeFeeBps, f.applyAsLong(auditFee), auditDays, sealDays, bailiffBps, traceBps, finePct, npcBps, emissionDays, lendPct, boostPct);
    }

    public static final CapitalRules DEFAULTS = new CapitalRules(100, 10_000, 5_000, 56, 14, 2_000, 130, 500, 400, 56, 3, 1_500, 4, 150, 10_000, 28, 85, 3);
}
