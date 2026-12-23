package sk.realms.economy.npc;

import java.util.List;

/**
 * Ilustračné čísla NPC ekonomiky (serverový config {@code realms_economy-npc.toml}). Sumy v zlatých, množstvá v stotinách
 * jednotky, podiely v bázických bodoch (10 000 = 100 %). Indexy polí: vzdelanie {@link Education}, trieda {@link HouseholdClass}, povaha
 * {@link Temperament}, sektor {@link Sector}.
 */
public final class NpcRules {
    /** Domácnosti v novom meste podľa vzdelania (bez vzdelania, vyučený, majster, odborník). */
    public int[] households = {100, 68, 25, 7};
    /** Rozdelenie domácností triedy medzi povahy (súčet 10 000). */
    public int[] temperamentBps = {2_500, 2_000, 2_500, 3_000};
    /** Výplata miezd raz za toľko herných dní (predvolene 7 = týždenne, nastaviteľné); mzdy sú za deň. */
    public int wagePeriodDays = 7;
    /** Základná mzda nového mesta: denná mzda človeka bez vzdelania. Ďalej ju hýbe trh práce a ceny. */
    public long baseWage = 240;
    /** Mzda, ku ktorej sú napísané pevné sumy hry (zápis firmy, licencie, imania, nájmy): pri inej základnej mzde sa prepočítajú. */
    public long referenceWage = 80;
    /** Násobok základnej mzdy podľa stupňa práce (10 000 = 100 %). */
    public int[] wageLevelBps = {10_000, 16_000, 25_000, 40_000};
    /** Príplatok odvetvia k mzde (jedlo, baníctvo, remeslá, stavby). */
    public int[] wageSectorBps = {9_000, 12_000, 10_000, 10_500};
    /** Nezamestnanosť, pri ktorej sa základná mzda nehýbe; pod ňou rastie, nad ňou klesá. */
    public int naturalUnemploymentBps = 800;
    /** Podiel ľudí, ktorí sú vždy medzi dvoma miestami; firmy mesta ich neobsadia, hráč ich najať môže. */
    public int frictionalBps = 300;
    /** O koľko sa základná mzda za 7 dní pohne za každý percentuálny bod rozdielu od prirodzenej nezamestnanosti (bázické body). */
    public int wageSensitivityBps = 10;
    /** Najväčšia zmena základnej mzdy za 7 dní z trhu práce. */
    public int wageMaxStepBps = 100;
    /** Akú časť zmeny cien za 7 dní mzdy dobehnú o týždeň neskôr. */
    public int wagePricePassBps = 2_000;
    /** Podpora mesta pre človeka bez práce ako podiel základnej mzdy; mesto ju platí zo svojej pokladnice, kým má z čoho. */
    public int benefitBps = 3_000;
    /** Škola a univerzita mesta (0–100): určujú, koľko ľudí má aké vzdelanie. Budovy prídu s Civilization. */
    public int school = 40;
    public int university = 40;
    /** Ako rýchlo sa vzdelanie mesta blíži k tomu, čo dovolí škola (bázické body rozdielu za 7 dní). */
    public int educationSpeedBps = 200;
    /** Hranice triedy: týždenný príjem domácnosti plus osmina úspor v násobkoch týždennej základnej mzdy. */
    public int classMiddleBps = 14_000;
    public int classRichBps = 35_000;
    /** Počiatočné úspory na domácnosť podľa vzdelania (vzniknú raz pri prvom dni sveta). */
    public long[] seedSavings = {1_100, 5_000, 16_000, 84_000};
    /** Denná potreba domácnosti podľa triedy a sektora (stotiny jednotky; baníctvo domácnosti nekupujú). */
    public int[][] needs = {
            {95, 0, 28, 95},
            {130, 0, 60, 150},
            {220, 0, 200, 300}};
    /** Koľko z úspor denne minie povaha navyše na remeslá a služby (bázické body). */
    public int[] wealthSpendBps = {70, 170, 120, 280};
    /** Rezerva domácnosti v týždenných mzdách; až úspory nad ňu sa míňajú navyše. */
    public int reserveWeeks = 2;
    /** Násobok potreby remesiel a služieb podľa povahy. */
    public int[] craftsNeedBps = {8_000, 11_000, 10_000, 13_000};
    /** Výkon pracovníka za deň podľa sektora (stotiny jednotky). */
    public int[] productivity = {420, 350, 210, 630};
    /** Zloženie pracovných miest sektora podľa stupňa (súčet 10 000). */
    public int[][] workerMix = {
            {6_300, 2_600, 850, 250},
            {6_800, 2_300, 650, 250},
            {3_300, 4_400, 1_900, 400},
            {4_300, 3_700, 1_500, 500}};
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
    /** Prevádzkový úver zdravej firmy v dňoch miezd (0 = firmy si požičiavajú len v núdzi). */
    public int firmCreditDays = 14;
    /** Banka nepožičia pod túto hranicu vlastného kapitálu. */
    public long bankMinCapital = 48_000;
    /** Splátka istiny z prebytku nad rezervu raz za 7 dní. */
    public int loanRepayBps = 2_500;

    /** Mesto si drží túto rezervu; z prebytku nad ňou raz za 7 dní minie túto časť na služby pre domácnosti. */
    public long cityReserve = 100_000;
    public int citySpendBps = 2_500;
    /** Banka mesta raz za 7 dní vyplatí vlastníkom túto časť kapitálu nad rezervu (jeden a pol násobok cieľa). */
    public int bankPayoutBps = 2_500;
    /** Najviac firiem: jedna na toľko domácností, a najviac na sektor. */
    public int householdsPerFirm = 20;
    public int maxFirmsPerSector = 4;
    /** Nová firma vznikne, ak sektor 7 dní nestíha dopyt aspoň o toľko a je ziskový. */
    public int foundingShortageBps = 1_500;
    public long foundingCapital = 28_000;
    /** Krok ceny NPC firiem v stotinách (100 = ceny len v celých eurách, bez centov). */
    public long priceStepCenti = 100;
    /** Postupný krach: každých 7 dní so stratou a bez peňazí na mzdy = o stupeň horšie (ťažkosti → reštrukturalizácia → konkurz). */
    public int[] distressLayoffBps = {0, 2_000, 3_300};

    /** Povinné rezervy (nezverejnené): banka drží aspoň takúto časť vkladov na svojom účte, inak nepožičia. */
    public int reserveRatioBps = 1_000;
    /** Akú časť počiatočných úspor domácností tvoria peniaze z úverov bánk (bývanie, spotreba); z nich banky žijú. */
    public int householdLoanBps = 8_500;
    /** Ako rýchlo domácnosti týždenne dorovnávajú úver k cieľu a presúvajú ho za bankou, v ktorej majú účet. */
    public int householdLoanStepBps = 2_000;
    /** Koľko si domácnosti požičajú oproti počiatočnému úveru, keď banky požičiavajú (16 000 = o 60 % viac). */
    public int householdLoanTargetBps = 26_000;
    /** Pri krachu banky prídu vkladatelia o takúto časť vkladov v nej; zvyšok prevezme iná banka. */
    public int failureHaircutBps = 3_000;
    /** Najväčší núdzový úver CB NPC banke (okrem Mestskej banky, ktorú CB zachráni vždy – systémová banka). */
    public long cbEmergencyLimit = 144_000;
    /** Banka hráča: počiatočná reputácia novej banky (NPC banky 50–70). */
    public int playerBankReputation = 40;
    /** Časť peňazí domácnosti na sporiacom účte podľa triedy (chudobní, stredná, bohatí); zvyšok je bežný účet. */
    public int[] savingsShareBps = {2_000, 4_000, 6_000};
    /** O koľko musí byť úver inej banky lacnejší (bps za 7 dní), aby k nej NPC firma prešla. */
    public int firmSwitchBps = 5;
    /** Pod touto reputáciou alebo pri nedostatku rezerv vypukne panika: ľudia berú vklady rýchlejšie. */
    public int panicReputation = 30;
    public int panicSpeedMultiplier = 4;
    /** Zisky domácností z podielov: váha jednej domácnosti medzi vlastníkmi zakladajúcich firiem podľa vzdelania. */
    public int[] ownershipBps = {0, 500, 2_500, 20_000};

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
            new BankDefaults("city", 10, 110, 3, 70, 240_000),
            new BankDefaults("merchant", 25, 110, 1, 50, 240_000));

    /** Počiatočné firmy mesta (rovnaké názvy a typy ako v koncepte burzy, docs/economy/22). */
    public List<FirmDefaults> firms = List.of(
            new FirmDefaults("zlaty_klas", Sector.FOOD, FirmStyle.STABLE, "city", 33, 55_200),
            new FirmDefaults("rybarske_cechy", Sector.FOOD, FirmStyle.GROWTH, "merchant", 26, 42_400),
            new FirmDefaults("zelezne_vrchy", Sector.MINING, FirmStyle.STABLE, "city", 13, 35_200),
            new FirmDefaults("strieborna_zila", Sector.MINING, FirmStyle.SPECULATIVE, "merchant", 10, 28_400),
            new FirmDefaults("kovacsky_cech", Sector.CRAFTS, FirmStyle.STABLE, "city", 28, 63_600),
            new FirmDefaults("modra_nit", Sector.CRAFTS, FirmStyle.GROWTH, "merchant", 24, 49_200),
            new FirmDefaults("kamenarsky_dom", Sector.HOUSING, FirmStyle.STABLE, "city", 25, 63_600),
            new FirmDefaults("pristavne_sklady", Sector.HOUSING, FirmStyle.SPECULATIVE, "merchant", 19, 42_400));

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

    /** Denná mzda za prácu stupňa {@code level} v odvetví pri základnej mzde mesta {@code base}. */
    public long wage(double base, int level, Sector sector) {
        double sectorBps = sector == null ? 10_000 : wageSectorBps[sector.ordinal()];
        return Math.max(1, Math.round(base * wageLevelBps[level] / 10_000.0 * sectorBps / 10_000.0));
    }

    /** Náklady na mzdu jedného pracovníka sektora za deň (podľa zloženia miest). */
    public double wagePerWorker(double base, Sector sector) {
        double sum = 0;
        int[] mix = workerMix[sector.ordinal()];
        for (int c = 0; c < mix.length; c++) sum += wage(base, c, sector) * mix[c] / 10_000.0;
        return sum;
    }

    /** Cieľové počty domácností podľa vzdelania pri danej škole a univerzite (0–100). */
    public int[] educationTarget(int total, int school, int university) {
        double trained = 0.14 + 0.005 * school, master = 0.045 + 0.002 * school, expert = 0.015 + 0.0005 * university;
        int e = (int) Math.round(total * expert), m = (int) Math.round(total * master), t = (int) Math.round(total * trained);
        return new int[]{Math.max(0, total - e - m - t), t, m, e};
    }
}
