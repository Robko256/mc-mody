package sk.realms.economy.core.company;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

import static sk.realms.economy.core.company.LegalForm.JOINT_STOCK;
import static sk.realms.economy.core.company.LegalForm.LLC;
import static sk.realms.economy.core.company.LegalForm.SINGLE_MEMBER_LLC;

/**
 * Katalóg typov firiem (09) s povolenými právnymi formami a licenciou. Typy označené {@code phase = 2} sú v katalógu
 * kvôli stabilným ID, ale založiť sa nedajú.
 * Kľúč prekladu: {@code realms_economy.company.type.<name lowercase>}.
 */
public enum CompanyType {
    // Prvovýroba
    FARM(CompanyCategory.PRIMARY, Forms.ALL, LicenseKind.NONE, 1),
    FISHERY(CompanyCategory.PRIMARY, Forms.ALL, LicenseKind.NONE, 1),
    FORESTRY(CompanyCategory.PRIMARY, Forms.ALL, LicenseKind.NONE, 1),
    MINING(CompanyCategory.PRIMARY, Forms.ALL, LicenseKind.NONE, 1),
    // Remeslá a výroba
    WORKSHOP(CompanyCategory.CRAFT, Forms.ALL, LicenseKind.NONE, 1),
    BAKERY(CompanyCategory.CRAFT, Forms.ALL, LicenseKind.NONE, 1),
    BREWERY(CompanyCategory.CRAFT, Forms.ALL, LicenseKind.NONE, 1),
    TAILOR(CompanyCategory.CRAFT, Forms.ALL, LicenseKind.NONE, 1),
    // Stavebníctvo a nehnuteľnosti
    CONSTRUCTION(CompanyCategory.CONSTRUCTION, Forms.ALL, LicenseKind.NONE, 1),
    DEVELOPER(CompanyCategory.CONSTRUCTION, Forms.COMPANY, LicenseKind.NONE, 1),
    // Obchod a doprava
    SHOP(CompanyCategory.TRADE, Forms.ALL, LicenseKind.NONE, 1),
    DEPARTMENT_STORE(CompanyCategory.TRADE, Forms.COMPANY, LicenseKind.NONE, 1),
    MARKETPLACE(CompanyCategory.TRADE, Forms.COMPANY, LicenseKind.NONE, 1),
    TRANSPORT(CompanyCategory.TRADE, Forms.ALL, LicenseKind.NONE, 1),
    // Služby
    TAVERN(CompanyCategory.SERVICES, Forms.ALL, LicenseKind.NONE, 1),
    RESTAURANT(CompanyCategory.SERVICES, Forms.ALL, LicenseKind.NONE, 1),
    HOTEL(CompanyCategory.SERVICES, Forms.ALL, LicenseKind.NONE, 1),
    CLINIC(CompanyCategory.SERVICES, Forms.ALL, LicenseKind.NONE, 1),
    SECURITY(CompanyCategory.SERVICES, Forms.ALL, LicenseKind.LIGHT, 1),
    // Financie
    BANK(CompanyCategory.FINANCE, Forms.JSC, LicenseKind.FULL, 1),
    MONEYLENDER(CompanyCategory.FINANCE, Forms.LLC_UP, LicenseKind.LIGHT, 1),
    BAILIFF(CompanyCategory.FINANCE, Forms.ALL, LicenseKind.LIGHT, 1),
    AUDITOR(CompanyCategory.FINANCE, Forms.COMPANY, LicenseKind.LIGHT, 1),
    INSURANCE(CompanyCategory.FINANCE, Forms.JSC, LicenseKind.FULL, 1),
    INVESTMENT_COMPANY(CompanyCategory.FINANCE, Forms.LLC_UP, LicenseKind.FULL, 1),
    /** Zakladať sa nedá: register vedie centrálna banka. Typ ostáva kvôli uloženým poradiam. */
    CREDIT_REGISTRY(CompanyCategory.FINANCE, Forms.COMPANY, LicenseKind.LIGHT, 2),
    // Vlastníctvo
    HOLDING(CompanyCategory.OWNERSHIP, Forms.JSC, LicenseKind.NONE, 1),
    /** Vydavateľstvo novín (míľnik 4). Na konci kvôli uloženým poradiam. */
    PUBLISHER(CompanyCategory.SERVICES, Forms.COMPANY, LicenseKind.NONE, 1),
    /** Nevestinec: účet kamenného paláca z Civilization (podsvetie). */
    BROTHEL(CompanyCategory.SERVICES, Forms.ALL, LicenseKind.NONE, 1);

    private final CompanyCategory category;
    private final Set<LegalForm> forms;
    private final LicenseKind license;
    private final int phase;

    CompanyType(CompanyCategory category, Set<LegalForm> forms, LicenseKind license, int phase) {
        this.category = category;
        this.forms = forms;
        this.license = license;
        this.phase = phase;
    }

    public CompanyCategory category() { return category; }
    public Set<LegalForm> allowedForms() { return forms; }
    public boolean allows(LegalForm form) { return forms.contains(form); }
    /** Licencia, bez ktorej firma tohto typu nesmie fungovať. */
    public LicenseKind requiredLicense() { return license; }
    /** Fáza, v ktorej sa typ dá založiť (1 = teraz). */
    public int phase() { return phase; }
    /** Finančná firma (09). Okrem exekútora nikdy nie živnosť – pravidlo drží tabuľka foriem. */
    public boolean financial() { return category == CompanyCategory.FINANCE; }

    public String translationKey() {
        return "realms_economy.company.type." + name().toLowerCase(Locale.ROOT);
    }

    private static final class Forms {
        static final Set<LegalForm> ALL = EnumSet.allOf(LegalForm.class);
        static final Set<LegalForm> COMPANY = EnumSet.of(SINGLE_MEMBER_LLC, LLC, JOINT_STOCK);
        static final Set<LegalForm> LLC_UP = EnumSet.of(LLC, JOINT_STOCK);
        static final Set<LegalForm> JSC = EnumSet.of(JOINT_STOCK);

        private Forms() {}
    }
}
