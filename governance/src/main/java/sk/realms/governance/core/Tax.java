package sk.realms.governance.core;

/** Štyri dane štátu, každá 0 až 50 % (docs/governance/06). {@code ideal} = koľko z nej chce človek, ktorý verí štátu, v %. */
public enum Tax {
    /** Zo mzdy, podielu na zisku a úrokov; strhne sa na druhý deň. */
    INCOME(30),
    /** Zo zisku firmy raz za 7 dní. */
    PROFIT(35),
    /** Z tržieb za predaj; firmy ju premietnu do cien. */
    SALES(22),
    /** Z hodnoty pozemkov a domov raz za 7 dní. */
    LAND(40);

    public static final int MAX = 50, STEP = 5;

    public final int ideal;

    Tax(int ideal) { this.ideal = ideal; }

    /** Sadzba, ktorú by si vybral človek s týmto vzťahom k trhu. */
    public int wanted(int market) { return ideal * (100 - market) / 100 + 2; }
}
