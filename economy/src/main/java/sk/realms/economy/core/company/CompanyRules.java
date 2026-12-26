package sk.realms.economy.core.company;

import sk.realms.economy.core.PriceLevel;

/**
 * Pravidlá registra firiem (serverový config, sekcia {@code companies}). Sumy v celých eurách.
 *
 * @param minCapitalSoleTrader   minimálne imanie živnosti
 * @param minCapitalSingleLlc    minimálne imanie 1-os. s.r.o.
 * @param minCapitalLlc          minimálne imanie s.r.o.
 * @param minCapitalJointStock   minimálne imanie a.s.
 * @param minCapitalLight        minimálne imanie pri ľahkej licencii
 * @param minCapitalFull         minimálne imanie pri plnej licencii
 * @param registryFee            poplatok mestu za zápis do registra
 * @param lightLicenseFee        poplatok za ľahkú licenciu
 * @param fullLicenseFee         poplatok za plnú licenciu
 * @param minCapitalInvestment   minimálne imanie investičnej spoločnosti (plná licencia, nižšie sumy než banka)
 * @param investmentLicenseFee   poplatok za licenciu investičnej spoločnosti
 * @param unpaidPaydaysToQuit    po koľkých nevyplatených výplatách (raz za obdobie) NPC pracovníci odídu
 * @param nameReserveDays        ako dlho ostane meno zatvorenej firmy obsadené
 * @param periodDays             dĺžka obdobia výsledku firmy (max. 7, 10)
 * @param banksEnabled           dá sa už založiť banka? (zapne míľnik Banka hráča)
 * @param minCapitalInsurer      minimálne imanie poisťovne (nižšie ako banka, schválené 22.12.2026)
 * @param insurerLicenseFee      licencia poisťovne
 */
public record CompanyRules(long minCapitalSoleTrader, long minCapitalSingleLlc, long minCapitalLlc,
                           long minCapitalJointStock, long minCapitalLight, long minCapitalFull, long registryFee,
                           long lightLicenseFee, long fullLicenseFee, long minCapitalInvestment, long investmentLicenseFee,
                           int unpaidPaydaysToQuit, int nameReserveDays,
                           int periodDays, boolean banksEnabled, long minCapitalInsurer, long insurerLicenseFee) {
    /** Pravidlá pri inej cenovej hladine mesta: imania a poplatky sa prepočítajú, lehoty ostávajú. */
    public CompanyRules scaled(int bps) {
        if (bps == 10_000) return this;
        java.util.function.LongUnaryOperator f = v -> PriceLevel.scale(v, bps);
        return new CompanyRules(f.applyAsLong(minCapitalSoleTrader), f.applyAsLong(minCapitalSingleLlc), f.applyAsLong(minCapitalLlc),
                f.applyAsLong(minCapitalJointStock), f.applyAsLong(minCapitalLight), f.applyAsLong(minCapitalFull), f.applyAsLong(registryFee),
                f.applyAsLong(lightLicenseFee), f.applyAsLong(fullLicenseFee), f.applyAsLong(minCapitalInvestment), f.applyAsLong(investmentLicenseFee),
                unpaidPaydaysToQuit, nameReserveDays, periodDays, banksEnabled, f.applyAsLong(minCapitalInsurer), f.applyAsLong(insurerLicenseFee));
    }

    public static final CompanyRules DEFAULTS = new CompanyRules(0, 5_000, 5_000, 25_000, 5_000, 500_000, 150, 1_000, 50_000,
            50_000, 5_000, 1, 7, 7, true);

    public CompanyRules(long minCapitalSoleTrader, long minCapitalSingleLlc, long minCapitalLlc, long minCapitalJointStock, long minCapitalLight,
                        long minCapitalFull, long registryFee, long lightLicenseFee, long fullLicenseFee, long minCapitalInvestment,
                        long investmentLicenseFee, int unpaidPaydaysToQuit, int nameReserveDays, int periodDays, boolean banksEnabled) {
        this(minCapitalSoleTrader, minCapitalSingleLlc, minCapitalLlc, minCapitalJointStock, minCapitalLight, minCapitalFull, registryFee,
                lightLicenseFee, fullLicenseFee, minCapitalInvestment, investmentLicenseFee, unpaidPaydaysToQuit, nameReserveDays, periodDays,
                banksEnabled, 150_000, 15_000);
    }

    public CompanyRules {
        periodDays = Math.max(1, Math.min(7, periodDays));
        unpaidPaydaysToQuit = Math.max(1, unpaidPaydaysToQuit);
    }

    /**
     * Pravidlá pre mesto danej veľkosti: imanie banky, poisťovne a investičnej spoločnosti je podiel z úspor domácností
     * mesta (bázické body; 0 = pevná suma), licencia je podiel z imania. Malé mesto tak má malé banky, bohaté veľké.
     */
    public CompanyRules forCity(long cityMoney, int bankBps, int insurerBps, int investmentBps, int licenseBps) {
        long bank = share(cityMoney, bankBps, minCapitalFull, minCapitalJointStock), insurer = share(cityMoney, insurerBps, minCapitalInsurer, minCapitalJointStock),
                investment = share(cityMoney, investmentBps, minCapitalInvestment, minCapitalLlc);
        return new CompanyRules(minCapitalSoleTrader, minCapitalSingleLlc, minCapitalLlc, minCapitalJointStock, minCapitalLight, bank, registryFee,
                lightLicenseFee, fee(bank, bankBps, licenseBps, fullLicenseFee), investment, fee(investment, investmentBps, licenseBps, investmentLicenseFee),
                unpaidPaydaysToQuit, nameReserveDays, periodDays, banksEnabled, insurer, fee(insurer, insurerBps, licenseBps, insurerLicenseFee));
    }

    private long share(long cityMoney, int bps, long fixed, long floor) {
        if (bps <= 0) return fixed;
        // Zaokrúhlené na tisíce, nikdy menej než imanie právnej formy, ktorú firma musí mať.
        return Math.max(floor, Math.round(Math.max(0, cityMoney) * (bps / 10_000.0) / 1_000) * 1_000);
    }

    private static long fee(long capital, int bps, int licenseBps, long fixed) {
        return bps <= 0 || licenseBps <= 0 ? fixed : Math.max(100, capital * licenseBps / 10_000 / 100 * 100);
    }

    /** Minimálne imanie pre typ a formu (vyššie z minima formy a minima licencie). */
    public long minCapital(CompanyType type, LegalForm form) {
        long byForm = switch (form) {
            case SOLE_TRADER -> minCapitalSoleTrader;
            case SINGLE_MEMBER_LLC -> minCapitalSingleLlc;
            case LLC -> minCapitalLlc;
            case JOINT_STOCK -> minCapitalJointStock;
        };
        long byLicense = switch (type.requiredLicense()) {
            case NONE -> 0;
            case LIGHT -> minCapitalLight;
            case FULL -> switch (type) { case INSURANCE -> minCapitalInsurer; case INVESTMENT_COMPANY -> minCapitalInvestment; default -> minCapitalFull; };
        };
        return Math.max(byForm, byLicense);
    }

    /** Poplatky mestu pri založení: zápis + licencia. */
    public long foundingFees(CompanyType type) {
        long license = switch (type.requiredLicense()) {
            case NONE -> 0;
            case LIGHT -> lightLicenseFee;
            case FULL -> switch (type) { case INSURANCE -> insurerLicenseFee; case INVESTMENT_COMPANY -> investmentLicenseFee; default -> fullLicenseFee; };
        };
        return registryFee + license;
    }

    /** Podniky, ktoré sa dajú otvoriť, v poradí výberu (docs/economy/59). */
    public static final java.util.List<CompanyType> OPENABLE = java.util.List.of(CompanyType.FARM, CompanyType.FISHERY, CompanyType.FORESTRY, CompanyType.MINING,
            CompanyType.BAKERY, CompanyType.WORKSHOP, CompanyType.TAILOR, CompanyType.BREWERY,
            CompanyType.SHOP, CompanyType.DEPARTMENT_STORE, CompanyType.MARKETPLACE, CompanyType.TRANSPORT,
            CompanyType.TAVERN, CompanyType.RESTAURANT, CompanyType.HOTEL, CompanyType.CLINIC, CompanyType.SECURITY,
            CompanyType.CONSTRUCTION, CompanyType.DEVELOPER, CompanyType.PUBLISHER,
            CompanyType.BANK, CompanyType.INVESTMENT_COMPANY, CompanyType.MONEYLENDER, CompanyType.AUDITOR, CompanyType.BAILIFF, CompanyType.HOLDING);

    /** Jedna cena otvorenia; stánkové podniky sú zadarmo, aby sa dalo začať bez peňazí. Banka a fondy k nej vkladajú vlastné imanie. */
    public long openingPrice(CompanyType type) {
        return PriceLevel.of(switch (type) {
            case MINING, BREWERY -> 200;
            case WORKSHOP, TAILOR -> 100;
            case TAVERN -> 300;
            case SECURITY -> 500;
            case RESTAURANT -> 600;
            case TRANSPORT, CONSTRUCTION -> 800;
            case CLINIC, BAILIFF, AUDITOR -> 1_000;
            case HOTEL -> 1_200;
            case MARKETPLACE, PUBLISHER -> 1_500;
            case DEPARTMENT_STORE -> 2_000;
            case DEVELOPER -> 3_000;
            case MONEYLENDER, HOLDING -> 5_000;
            default -> 0;
        });
    }

    /** Vlastné peniaze, ktoré musí mať podnik s cudzími vkladmi (banka, fondy); ostávajú jeho a majiteľ ich vidí ako svoj majetok. */
    public long openingCapital(CompanyType type) {
        return switch (type) {
            case BANK -> minCapitalFull;
            case INVESTMENT_COMPANY -> minCapitalInvestment;
            default -> 0;
        };
    }
}
