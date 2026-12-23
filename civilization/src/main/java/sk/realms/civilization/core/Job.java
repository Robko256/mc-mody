package sk.realms.civilization.core;

import java.util.Locale;

/** Práca obyvateľa. Okrem staviteľa patrí každé povolanie k svojmu pracovisku ({@code Blueprint.Kind#job()}). */
public enum Job {
    NONE,
    BUILDER,
    FARMER,
    COOK,
    FORESTER,
    INNKEEPER,
    BREWER,
    TEACHER,
    HEALER;

    public String key() { return name().toLowerCase(Locale.ROOT); }

    public String translationKey(boolean female) {
        return "realms_civilization.job." + key() + (female ? ".f" : ".m");
    }

    /** Má toto povolanie vlastné pracovisko? */
    public boolean workplace() { return ordinal() > BUILDER.ordinal(); }

    public static Job of(String name) {
        for (Job j : values()) if (j.name().equals(name)) return j;
        return NONE;
    }
}
