package sk.realms.economy.core.company;

import java.util.Locale;

/** Stav firmy v registri. Zatvorená ani skrachovaná firma už neplatí mzdy ani neprijíma peniaze. */
public enum CompanyStatus {
    ACTIVE,
    /** Vlastník firmu zatvoril; zostatok účtu sa vrátil vlastníkovi. */
    CLOSED,
    /** Krach: majetok išiel veriteľom (podrobnosti s úvermi a bankou hráča). */
    BANKRUPT;

    public String translationKey() {
        return "realms_economy.company.status." + name().toLowerCase(Locale.ROOT);
    }
}
