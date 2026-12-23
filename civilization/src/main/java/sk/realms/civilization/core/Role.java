package sk.realms.civilization.core;

/** Postavenie obyvateľa v osade. Povolania (staviteľ, lesník…) pribudnú v ďalších míľnikoch. */
public enum Role {
    FOUNDER,
    SETTLER;

    public String translationKey(boolean female) {
        return "realms_civilization.role." + name().toLowerCase() + (female ? ".f" : ".m");
    }
}
