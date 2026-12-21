package sk.realms.economy.npc;

import java.util.Locale;

/** Trieda domácností mesta. Kľúč prekladu: {@code realms_economy.npc.class.<name>}. */
public enum HouseholdClass {
    POOR,
    MIDDLE,
    RICH;

    public String key() { return name().toLowerCase(Locale.ROOT); }
}
