package sk.realms.economy.core.company;

import java.util.Locale;

/** Skupina v katalógu typov firiem (09). Kľúč prekladu: {@code realms_economy.company.category.<name lowercase>}. */
public enum CompanyCategory {
    PRIMARY,
    CRAFT,
    CONSTRUCTION,
    TRADE,
    SERVICES,
    FINANCE,
    OWNERSHIP;

    public String translationKey() {
        return "realms_economy.company.category." + name().toLowerCase(Locale.ROOT);
    }
}
