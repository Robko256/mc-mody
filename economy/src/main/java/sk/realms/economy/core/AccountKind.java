package sk.realms.economy.core;

/** Druh účtu v jednej účtovnej knihe. Systémové účty patria centrálnej banke. */
public enum AccountKind {
    PLAYER,
    HOUSEHOLD,
    COMPANY,
    BANK,
    /** Mesto (rozpočet, zábezpeky trhoviska). */
    CITY,
    SYSTEM
}
