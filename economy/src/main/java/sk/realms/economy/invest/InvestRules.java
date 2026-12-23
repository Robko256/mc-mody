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
 * @param rateDays           dĺžka herného roka v dňoch (56 = 8 týždňov); všetky ročné výnosy, poplatky a pásma sa rátajú na toľkoto dní
 * @param cityBrokerBps      poplatok Mestskej investičnej za pokyn z maklérskej knihy
 * @param listedMaxWage      najvyššia denná mzda hráča vo firme na burze (inak by ňou majiteľ obchádzal dividendu)
 * @param npcInvestBps       ako veľmi domácnosti investujú (10 000 = bežne, 0 = vôbec)
 * @param yearsStable        ocenenie stabilnej firmy: koľko ročných ziskov stojí (16 = dividenda asi 5 % ročne)
 * @param yearsGrowth        to isté pre rastovú firmu
 * @param yearsSpeculative   to isté pre špekulatívnu firmu
 * @param profitWeeks        z koľkých týždenných výkazov sa ráta priemerný zisk (viac = pokojnejšie ceny)
 * @param swingPct           ako silno kolíše nálada trhu (100 = bežne, 0 = vôbec)
 * @param yearMinPct         najhorší výnos akcie za herný rok, na ktorý cena ešte klesne (−25)
 * @param yearMaxPct         najlepší výnos akcie za herný rok, na ktorý cena ešte vystúpi (40)
 * @param worldDriftBps      ročný rast zahraničných akcií v akciovom fonde (bázické body)
 * @param startPct           na koľko % prvého výkazu sa odhadne bežný zisk novej mestskej firmy
 * @param growthBps          o koľko ročne rastie cena akcie zdravej mestskej firmy (bázické body; 500 = 5 %)
 * @param rentBps            ročný výnos z nájmu v realitnom fonde nad sadzbu CB (bázické body)
 * @param realSectorPct      koľko % realitného fondu sleduje akcie stavebných firiem (zvyšok je nájom)
 * @param reinvest           výnos fondu sa hráčovi predvolene pripisuje k vkladu (zložené úročenie)
 * @param playerFirmWeeks    firma hráča na burze stojí toľko týždenných ziskov (jej dividendu určuje majiteľ, nie pravidlo)
 * @param saveBps            koľko z výplaty posiela domácnosť bez školy do fondov (200 = 2 %); vzdelanejší viac
 */
public record InvestRules(int spreadBps, int eventChanceBps, int crisisChanceBps, int marketHoldBps, long listingFee,
                          long listingMinCapital, int listingReports, int listingProfitable, int listingMinFloatBps,
                          int rateDays, int cityBrokerBps, int npcInvestBps, long listedMaxWage,
                          int yearsStable, int yearsGrowth, int yearsSpeculative, int profitWeeks, int swingPct,
                          int yearMinPct, int yearMaxPct, int worldDriftBps, int playerFirmWeeks, int startPct,
                          int growthBps, int rentBps, int realSectorPct, boolean reinvest, int saveBps) {
    /** Poplatok za vstup na burzu, najmenšie imanie a strop mzdy pri inej cenovej hladine mesta. */
    public InvestRules scaled(int bps) {
        if (bps == 10_000) return this;
        java.util.function.LongUnaryOperator f = v -> sk.realms.economy.core.PriceLevel.scale(v, bps);
        return new InvestRules(spreadBps, eventChanceBps, crisisChanceBps, marketHoldBps, f.applyAsLong(listingFee), f.applyAsLong(listingMinCapital),
                listingReports, listingProfitable, listingMinFloatBps, rateDays, cityBrokerBps, npcInvestBps, f.applyAsLong(listedMaxWage),
                yearsStable, yearsGrowth, yearsSpeculative, profitWeeks, swingPct, yearMinPct, yearMaxPct, worldDriftBps, playerFirmWeeks, startPct,
                growthBps, rentBps, realSectorPct, reinvest, saveBps);
    }

    public static final InvestRules DEFAULTS = new InvestRules(100, 800, 170, 3_000, 10_000, 50_000, 4, 3, 500, 56, 100, 10_000, 800);

    /** Staršie volanie bez čísel ocenenia: predvolené hodnoty. */
    public InvestRules(int spreadBps, int eventChanceBps, int crisisChanceBps, int marketHoldBps, long listingFee,
                       long listingMinCapital, int listingReports, int listingProfitable, int listingMinFloatBps,
                       int rateDays, int cityBrokerBps, int npcInvestBps, long listedMaxWage) {
        this(spreadBps, eventChanceBps, crisisChanceBps, marketHoldBps, listingFee, listingMinCapital, listingReports, listingProfitable,
                listingMinFloatBps, rateDays, cityBrokerBps, npcInvestBps, listedMaxWage, 16, 22, 28, 8, 100, -25, 40, 600, 12, 45, 200, 500, 30, true, 200);
    }

    /** Herný rok v týždňoch (predvolene 8). */
    public int weeks() {
        return Math.max(1, rateDays / 7);
    }

    /** Koľko týždenných ziskov stojí firma podľa typu (stabilná, rastová, špekulatívna). */
    public double multiple(int style) {
        return weeks() * switch (style) { case 0 -> yearsStable; case 1 -> yearsGrowth; default -> yearsSpeculative; };
    }
}
