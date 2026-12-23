package sk.realms.civilization.core;

/** Postavenie obyvateľa v osade. Povolanie je {@link Job}. */
public enum Role {
    FOUNDER,
    SETTLER,
    /** Návštevník krčmy, ešte nepatrí medzi obyvateľov. */
    GUEST;

    public String translationKey(boolean female) {
        return "realms_civilization.role." + name().toLowerCase() + (female ? ".f" : ".m");
    }
}
