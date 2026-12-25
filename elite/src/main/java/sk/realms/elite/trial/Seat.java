package sk.realms.elite.trial;

/** Sedem pozícií Elity v poradí z docs/elite/01 (kapitola 8). Pracovné názvy sú v jazykových súboroch pod {@link #key()}. */
public enum Seat {
    FOUNDER(0xFF8A3FF0, 0xFFC9A2FF),
    /** Voľná: Orákulum zakladateľ 25. 12. vyradil, náhrada sa hľadá. */
    OPEN(0xFF8E94A6, 0xFFD5DAE8),
    DIMENSIONIST(0xFF2F62D8, 0xFFE6AA7C),
    PHANTOM(0xFF6A7390, 0xFFC4CCE2),
    NECROMANCER(0xFFE02A3C, 0xFFFF9A92),
    MIND_ARCHITECT(0xFFD08A3C, 0xFFFFDCA0),
    PACK_LORD(0xFF4E9A4A, 0xFFB6E8A0);

    /** Farba člena a jej svetlý odtieň. */
    public final int color, light;

    Seat(int color, int light) {
        this.color = color;
        this.light = light;
    }

    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

    public static Seat of(int i) { return values()[Math.floorMod(i, values().length)]; }
}
