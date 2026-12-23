package sk.realms.economy.invest;

/**
 * Čísla burzy a fondov (docs/economy/22). Sumy v celých eurách, sadzby v bázických bodoch (100 = 1 %).
 * Testovacie hodnoty; v hre ich prepisuje {@code realms_economy-burza.toml}.
 *
 * @param spreadBps          rozpätie burzy na každú stranu
 * @param eventChanceBps     šanca udalosti sektora za deň (najviac jedna na sektor za 7 dní)
 * @param crisisChanceBps    šanca krízy alebo konjunktúry celého trhu za deň (cca 1× za 60 dní)
 * @param marketHoldBps      koľko z NPC firmy drží na začiatku trh (voľné akcie)
 * @param listingFee         poplatok mestu za vstup hráčskej firmy na burzu
 * @param listingMinCapital  najmenšie imanie firmy na burze
 * @param listingReports     koľko týždenných výkazov treba a
 * @param listingProfitable  koľko z nich musí byť ziskových
 * @param listingMinFloatBps najmenej toľko akcií ide do predaja
 * @param rateDays           sadzba CB je výnos za toľkoto herných dní
 * @param cityBrokerBps      poplatok Mestskej investičnej za pokyn z maklérskej knihy
 * @param listedMaxWage      najvyššia denná mzda hráča vo firme na burze (inak by ňou majiteľ obchádzal dividendu)
 * @param npcInvestBps       ako veľmi domácnosti investujú (10 000 = bežne, 0 = vôbec)
 */
public record InvestRules(int spreadBps, int eventChanceBps, int crisisChanceBps, int marketHoldBps, long listingFee,
                          long listingMinCapital, int listingReports, int listingProfitable, int listingMinFloatBps,
                          int rateDays, int cityBrokerBps, int npcInvestBps, long listedMaxWage) {
    public static final InvestRules DEFAULTS = new InvestRules(100, 800, 170, 3_000, 10_000, 50_000, 4, 3, 500, 56, 100, 10_000, 800);
}
