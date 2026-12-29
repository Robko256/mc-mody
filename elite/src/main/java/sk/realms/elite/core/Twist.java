package sk.realms.elite.core;

import java.util.Locale;

/** Zvrat uprostred cieľa. Prvé menia cieľ sám (rieši {@link Supreme}), posledné tri sa stanú vo svete (rieši supreme/Omens). */
public enum Twist {
    SOONER, LATER, MORE, LESS, HOLD, EXTRA, SWAP, WAIVE, STAKE, MERCY, BORED, HINT, PANIC, SCARE, ENVY;

    public boolean world() { return this == PANIC || this == SCARE || this == ENVY; }

    public String key() { return name().toLowerCase(Locale.ROOT); }

    public static Twist of(int i) { return values()[Math.floorMod(i, values().length)]; }
}
