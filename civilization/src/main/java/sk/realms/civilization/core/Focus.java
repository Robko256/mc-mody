package sk.realms.civilization.core;

import java.util.Locale;

/** Zameranie mesta: určuje štýl a farby všetkých stavieb (docs/civilization/15). Poradie = poradie vo výbere. */
public enum Focus {
    TRADE, FINANCE, UNIVERSITY, HARBOR, CRAFT, INDUSTRY, CAPITAL;

    public String key() { return name().toLowerCase(Locale.ROOT); }

    public String translationKey() { return "realms_civilization.focus." + key(); }

    public static Focus of(String key) {
        for (Focus f : values()) if (f.key().equals(key)) return f;
        return TRADE;
    }
}
