package sk.realms.economy.core.company;

import java.util.Locale;

/**
 * Licencia potrebná na činnosť (09, 08). Plnú vydáva a dozoruje centrálna banka (banka, poisťovňa, investičná
 * spoločnosť), ľahkú mesto (nebankovka, SBS, exekútor, audítor, úverový register).
 * Kľúč prekladu: {@code realms_economy.company.license.<name lowercase>}.
 */
public enum LicenseKind {
    NONE,
    LIGHT,
    FULL;

    public String translationKey() {
        return "realms_economy.company.license." + name().toLowerCase(Locale.ROOT);
    }
}
