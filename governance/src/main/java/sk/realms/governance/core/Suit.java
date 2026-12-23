package sk.realms.governance.core;

/** Súdny spor. Rozhodne ho sudca v deň {@link #due}. */
public final class Suit {
    public enum Kind {
        /** Hráč žiada späť peniaze, ktoré inému hráčovi zaplatil. */
        REFUND,
        /** Štát proti firme, ktorá tajila dane. */
        TAX,
        /** Spor dvoch firiem. */
        FIRMS,
        /** Štát proti človeku podozrivému z korupcie ({@link Deal}). */
        GRAFT
    }

    public enum Status { OPEN, UPHELD, DISMISSED }

    public int id;
    public Kind kind = Kind.FIRMS;
    public Status status = Status.OPEN;
    /** Mená a účty strán; {@code Id} je UUID hráča alebo prázdne. */
    public String plaintiff = "", plaintiffId = "", plaintiffAccount = "", defendant = "", defendantId = "", defendantAccount = "";
    public long claim, day, due;
    /** Sila dôkazov v % podľa účtovnej knihy. */
    public int evidence;
    /** Odpoveď žalovaného: {@code null} = mlčí, {@code true} = uznal. */
    public Boolean admitted;
    /** Koľko súd priznal a pokuta pre štát. */
    public long awarded, fine;
    /** Prečo súd rozhodol takto (kľúč {@code verdict.*}). */
    public String why = "";
    public String judge = "";
    /** Kúpený sudca: kladné = za žalobcu. Klient to nedostane. */
    public int lean;
}
