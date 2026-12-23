package sk.realms.civilization.core;

import java.util.Locale;

/** Pravidlo príchodu nových obyvateľov. */
public enum MigrationMode {
    CLOSED, /** Nových si vyberá hráč medzi hosťami krčmy. */ REGULATED, OPEN;

    public String translationKey() { return "realms_civilization.mode." + name().toLowerCase(Locale.ROOT); }
}
