package sk.realms.economy.core.company;

import java.util.Locale;

/** Dôvod, prečo register firiem žiadosť odmietol. Kľúč prekladu: {@code realms_economy.company.refusal.<name lowercase>}. */
public enum CompanyRefusal {
    NONE,
    /** Meno je prázdne, príliš dlhé alebo obsahuje nepovolené znaky. */
    NAME_INVALID,
    /** Firma s týmto menom už v meste je. */
    NAME_TAKEN,
    /** Typ firmy nepovoľuje túto právnu formu (napr. banka len a.s., finančná firma nie živnosť). */
    FORM_NOT_ALLOWED,
    /** Typ sa v tejto fáze hry ešte nedá založiť. */
    TYPE_NOT_AVAILABLE,
    /** Imanie je pod minimom právnej formy alebo licencie. */
    CAPITAL_TOO_LOW,
    /** Na účte vlastníka nie je dosť peňazí na imanie a poplatky. */
    INSUFFICIENT_FUNDS,
    /** Firma neexistuje. */
    NO_SUCH_COMPANY,
    /** Žiadateľ nie je vlastník firmy. */
    NOT_OWNER,
    /** Firma je zatvorená alebo skrachovaná. */
    NOT_ACTIVE,
    /** Na účte firmy nie je dosť peňazí. */
    COMPANY_FUNDS,
    /** Zamestnanec už vo firme pracuje / nepracuje. */
    EMPLOYEE_CONFLICT,
    /** Suma je nulová, záporná alebo mimo limitu. */
    AMOUNT_INVALID,
    /** Banka: výber by znížil kapitál pod minimum licencie alebo rezervy pod povinnú časť vkladov. */
    BANK_MINIMUM,
    /** Firma je na burze: peniaze vlastníkom len dividendou, zatvoriť až po stiahnutí z burzy. */
    LISTED,
    /** Firma má nesplatený úver: najprv ho treba splatiť. */
    HAS_LOAN,
    /** V predajni firmy ešte leží tovar. */
    HAS_STOCK,
    /** Firma na burze: mzda hráča je nad stropom (peniaze akcionárom patria dividendou). */
    WAGE_CAP,
    /** V meste nie sú voľní ľudia s týmto vzdelaním a ponúknutá mzda ich nepritiahne od iných firiem. */
    NO_WORKERS,
    /** Jedna firma zamestná z každého vzdelania najviac toľko ľudí, koľko dovolí strop. */
    TOO_MANY_WORKERS;

    public String translationKey() {
        return "realms_economy.company.refusal." + name().toLowerCase(Locale.ROOT);
    }
}
