package sk.realms.civilization.core;

/** Z čoho sa robia nové cesty osady. */
public enum RoadStyle {
    /** Nové cesty nevznikajú. */ OFF,
    /** Vyšliapaný chodník, zadarmo. */ PATH,
    /** Dlažba v štýle mesta z kameňa zo skladu. */ PAVED;

    public String translationKey() { return "realms_civilization.road.style." + name().toLowerCase(java.util.Locale.ROOT); }
}
