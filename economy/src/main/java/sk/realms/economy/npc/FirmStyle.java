package sk.realms.economy.npc;

import java.util.Locale;

/** Typ firmy ako na burze (docs/economy/22): stabilná, rastová, špekulatívna. */
public enum FirmStyle {
    STABLE,
    GROWTH,
    SPECULATIVE;

    public String key() { return name().toLowerCase(Locale.ROOT); }
}
