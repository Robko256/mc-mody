package sk.realms.civilization.core;

/** Práca obyvateľa. V C2 len staviteľ; ďalšie povolania (lesník, roľník…) pribudnú v C3. */
public enum Job {
    NONE,
    BUILDER;

    public String translationKey(boolean female) {
        return "realms_civilization.job." + name().toLowerCase() + (female ? ".f" : ".m");
    }
}
