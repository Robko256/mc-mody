package sk.realms.economy.core.company;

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
 * @param unpaidDaysToQuit       po koľkých dňoch bez mzdy NPC pracovníci odídu
 * @param nameReserveDays        ako dlho ostane meno zatvorenej firmy obsadené
 * @param periodDays             dĺžka obdobia výsledku firmy (max. 7, 10)
 * @param banksEnabled           dá sa už založiť banka? (zapne míľnik Banka hráča)
 */
public record CompanyRules(long minCapitalSoleTrader, long minCapitalSingleLlc, long minCapitalLlc,
                           long minCapitalJointStock, long minCapitalLight, long minCapitalFull, long registryFee,
                           long lightLicenseFee, long fullLicenseFee, int unpaidDaysToQuit, int nameReserveDays,
                           int periodDays, boolean banksEnabled) {
    public static final CompanyRules DEFAULTS = new CompanyRules(0, 5_000, 5_000, 25_000, 5_000, 500_000, 150, 1_000, 50_000, 3, 7, 7, false);

    public CompanyRules {
        periodDays = Math.max(1, Math.min(7, periodDays));
        unpaidDaysToQuit = Math.max(1, unpaidDaysToQuit);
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
            case FULL -> minCapitalFull;
        };
        return Math.max(byForm, byLicense);
    }

    /** Poplatky mestu pri založení: zápis + licencia. */
    public long foundingFees(CompanyType type) {
        long license = switch (type.requiredLicense()) {
            case NONE -> 0;
            case LIGHT -> lightLicenseFee;
            case FULL -> fullLicenseFee;
        };
        return registryFee + license;
    }
}
