package sk.realms.economy.npc;

import java.util.List;

/**
 * Ilustračné čísla NPC ekonomiky (serverový config {@code realms_economy-npc.toml}). Sumy v zlatých, množstvá v stotinách
 * jednotky, podiely v bázických bodoch (10 000 = 100 %). Indexy polí: trieda {@link HouseholdClass}, povaha
 * {@link Temperament}, sektor {@link Sector}.
 */
public final class NpcRules {
    /** Domácnosti v meste podľa triedy. */
    public int[] households = {120, 60, 20};
    /** Rozdelenie domácností triedy medzi povahy (súčet 10 000). */
    public int[] temperamentBps = {2_500, 2_000, 2_500, 3_000};
    /** Denná mzda pracujúceho podľa triedy. */
    /** Výplata miezd raz za toľko herných dní (predvolene 7 = týždenne, nastaviteľné); sadzba {@link #wage} je za deň. */
    public int wagePeriodDays = 7;
    public long[] wage = {80, 150, 400};
    /** Počiatočné úspory na domácnosť podľa triedy (vzniknú raz pri prvom dni sveta). */
    public long[] seedSavings = {281, 1_688, 11_250};
    /** Denná potreba domácnosti podľa triedy a sektora (stotiny jednotky; baníctvo domácnosti nekupujú). */
    public int[][] needs = {
            {100, 0, 30, 100},
            {150, 0, 100, 200},
            {220, 0, 200, 300}};
    /** Koľko z úspor denne minie povaha navyše na remeslá a služby (bázické body). */
    public int[] wealthSpendBps = {70, 170, 120, 280};
    /** Rezerva domácnosti v týždenných mzdách; až úspory nad ňu sa míňajú navyše. */
    public int reserveWeeks = 2;
    /** Násobok potreby remesiel a služieb podľa povahy. */
    public int[] craftsNeedBps = {8_000, 11_000, 10_000, 13_000};
    /** Výkon pracovníka za deň podľa sektora (stotiny jednotky). */
    public int[] productivity = {600, 500, 300, 900};
    /** Zloženie pracovníkov sektora podľa triedy (súčet 10 000). */
    public int[][] workerMix = {
            {8_000, 1_800, 200},
            {8_500, 1_300, 200},
            {5_500, 4_000, 500},
            {6_000, 3_500, 500}};
    /** Základná marža sektora. */
    public int[] marginBps = {2_000, 2_500, 3_000, 3_500};
    /** O koľko klesne marža za každého ďalšieho konkurenta v sektore. */
    public int competitorDiscountBps = 300;
    public int minMarginBps = 800;
    /** Remeslá potrebujú na jednotku výrobku toľko surovín z baníctva (bázické body jednotky). */
    public int craftsInputBps = 4_000;
    /** Koľko suroviny z baníctva (kameň, kov) potrebujú stavby a sklady na jednotku služby (bázické body). */
    public int housingInputBps = 1_500;

    public int inputBps(Sector sector) {
        return sector == Sector.CRAFTS ? craftsInputBps : sector == Sector.HOUSING ? housingInputBps : 0;
    }
    /** Citlivosť zákazníkov na cenu (exponent pomeru cien). */
    public double priceElasticity = 2.0;

    /** Firma drží rezervu na toľko dní nákladov; nad ňu raz za 7 dní vypláca dividendu. */
    public int reserveDays = 5;
    public int dividendPayoutBps = 8_000;
    /**
     * Akú časť výplaty dostanú akcionári ako dividendu; zvyšok sú podiely na zisku pre rodiny zakladateľov a ľudí firmy.
     * Od tohto čísla závisí cena akcií: firma na burze stojí toľko rokov zisku, ktorý patrí akcionárom, koľko určuje burza.
     */
    public int shareholderBps = 200;
    /** Najvyšší úver firmy v dňoch mzdových nákladov. */
    public int maxLoanDays = 30;
    /** Banka nepožičia pod túto hranicu vlastného kapitálu. */
    public long bankMinCapital = 12_000;
    /** Splátka istiny z prebytku nad rezervu raz za 7 dní. */
    public int loanRepayBps = 2_500;

    /** Mesto si drží túto rezervu; z prebytku nad ňou raz za 7 dní minie túto časť na služby pre domácnosti. */
    public long cityReserve = 25_000;
    public int citySpendBps = 2_500;
    /** Banka mesta raz za 7 dní vyplatí vlastníkom túto časť kapitálu nad rezervu (jeden a pol násobok cieľa). */
    public int bankPayoutBps = 2_500;
    /** Najviac firiem: jedna na toľko domácností, a najviac na sektor. */
    public int householdsPerFirm = 20;
    public int maxFirmsPerSector = 4;
    /** Nová firma vznikne, ak sektor 7 dní nestíha dopyt aspoň o toľko a je ziskový. */
    public int foundingShortageBps = 1_500;
    public long foundingCapital = 7_000;
    /** Krok ceny NPC firiem v stotinách (100 = ceny len v celých eurách, bez centov). */
    public long priceStepCenti = 100;
    /** Postupný krach: každých 7 dní so stratou a bez peňazí na mzdy = o stupeň horšie (ťažkosti → reštrukturalizácia → konkurz). */
    public int[] distressLayoffBps = {0, 2_000, 3_300};

    /** Povinné rezervy (nezverejnené): banka drží aspoň takúto časť vkladov na svojom účte, inak nepožičia. */
    public int reserveRatioBps = 1_000;
    /** Pri krachu banky prídu vkladatelia o takúto časť vkladov v nej; zvyšok prevezme iná banka. */
    public int failureHaircutBps = 3_000;
    /** Najväčší núdzový úver CB NPC banke (okrem Mestskej banky, ktorú CB zachráni vždy – systémová banka). */
    public long cbEmergencyLimit = 36_000;
    /** Banka hráča: počiatočná reputácia novej banky (NPC banky 50–70). */
    public int playerBankReputation = 40;
    /** Časť peňazí domácnosti na sporiacom účte podľa triedy (chudobní, stredná, bohatí); zvyšok je bežný účet. */
    public int[] savingsShareBps = {2_000, 4_000, 6_000};
    /** O koľko musí byť úver inej banky lacnejší (bps za 7 dní), aby k nej NPC firma prešla. */
    public int firmSwitchBps = 5;
    /** Pod touto reputáciou alebo pri nedostatku rezerv vypukne panika: ľudia berú vklady rýchlejšie. */
    public int panicReputation = 30;
    public int panicSpeedMultiplier = 4;
    /** Zisky domácností z dividend: vlastníci zakladajúcich firiem podľa triedy (zvyšok podielov si kúpia hráči na burze neskôr). */
    public int[] ownershipBps = {0, 2_000, 8_000};

    /** Ako rýchlo domácnosti presúvajú vklady medzi bankami (bázické body rozdielu za deň) podľa povahy. */
    public int[] switchSpeedBps = {300, 600, 50, 300};
    /** Váhy výberu banky podľa povahy: {úrok, sieť, reputácia}. */
    public int[][] bankWeights = {
            {2_000, 2_000, 6_000},
            {7_000, 1_500, 1_500},
            {3_334, 3_333, 3_333},
            {1_500, 7_000, 1_500}};

    /** Banky mesta. Prvá je Mestská banka (účet {@code bank:city} z míľnika 2). */
    public List<BankDefaults> banks = List.of(
            new BankDefaults("city", 10, 80, 3, 70, 60_000),
            new BankDefaults("merchant", 25, 70, 1, 50, 60_000));

    /** Počiatočné firmy mesta (rovnaké názvy a typy ako v koncepte burzy, docs/economy/22). */
    public List<FirmDefaults> firms = List.of(
            new FirmDefaults("zlaty_klas", Sector.FOOD, FirmStyle.STABLE, "city", 24, 13_800),
            new FirmDefaults("rybarske_cechy", Sector.FOOD, FirmStyle.GROWTH, "merchant", 18, 10_600),
            new FirmDefaults("zelezne_vrchy", Sector.MINING, FirmStyle.STABLE, "city", 7, 8_800),
            new FirmDefaults("strieborna_zila", Sector.MINING, FirmStyle.SPECULATIVE, "merchant", 5, 7_100),
            new FirmDefaults("kovacsky_cech", Sector.CRAFTS, FirmStyle.STABLE, "city", 26, 15_900),
            new FirmDefaults("modra_nit", Sector.CRAFTS, FirmStyle.GROWTH, "merchant", 22, 12_300),
            new FirmDefaults("kamenarsky_dom", Sector.HOUSING, FirmStyle.STABLE, "city", 22, 15_900),
            new FirmDefaults("pristavne_sklady", Sector.HOUSING, FirmStyle.SPECULATIVE, "merchant", 16, 10_600));

    public record BankDefaults(String id, int depositRateBps, int loanRateBps, int network, int reputation, long capital) {
    }

    public record FirmDefaults(String id, Sector sector, FirmStyle style, String bankId, int workers, long capital) {
    }

    public static NpcRules defaults() { return new NpcRules(); }

    public int totalHouseholds() {
        int sum = 0;
        for (int h : households) sum += h;
        return sum;
    }

    /** Najviac aktívnych firiem v meste. */
    public int cityFirmLimit() { return Math.max(1, totalHouseholds() / Math.max(1, householdsPerFirm)); }

    /** Náklady na mzdu jedného pracovníka sektora za deň (podľa zloženia tried). */
    public double wagePerWorker(Sector sector) {
        double sum = 0;
        int[] mix = workerMix[sector.ordinal()];
        for (int c = 0; c < mix.length; c++) sum += wage[c] * mix[c] / 10_000.0;
        return sum;
    }
}
