package sk.realms.civilization.core;

/** Časti infraštruktúry, ktoré si majiteľ osady zapína. Poradie = bit v uloženej maske a poradie na obrazovke. */
public enum Infra {
    /** Pouličné lampy. */ LAMPS,
    /** Hlavné ulice: širšie, s obrubníkom a kanálmi. */ MAIN,
    /** Námestie pred radnicou. */ SQUARE,
    /** Lavičky, stromy a kvetináče. */ GREEN,
    /** Smerovníky na križovatkách. */ SIGNS;

    public static final int ALL = (1 << values().length) - 1;

    public int bit() { return 1 << ordinal(); }

    public String translationKey() { return "realms_civilization.infra." + name().toLowerCase(java.util.Locale.ROOT); }
}
