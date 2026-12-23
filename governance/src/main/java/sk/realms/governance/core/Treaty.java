package sk.realms.governance.core;

/** Zmluva medzi dvoma krajinami. Ponuku podá jedna, druhá o nej rozhodne na ďalší deň. */
public final class Treaty {
    public enum Kind {
        /** Neútočenie; po vojne mier. */
        PACT(10),
        /** Obchod bez cla. */
        TRADE(15),
        /** Spojenectvo: spoločná obrana. */
        ALLIANCE(25);

        /** O koľko bodov zlepší vzťah. */
        public final int ties;

        Kind(int ties) { this.ties = ties; }
    }

    public enum Status { OFFERED, ACTIVE, REFUSED, ENDED }

    public int id;
    public Kind kind = Kind.TRADE;
    public Status status = Status.OFFERED;
    /** Kto ponúkol a komu (kľúče krajín). */
    public String by = "", to = "";
    public long day;
    /** Deň, keď skončí po výpovedi; −1 = platí bez obmedzenia. */
    public long ends = -1;

    public boolean between(String a, String b) { return by.equals(a) && to.equals(b) || by.equals(b) && to.equals(a); }

    public boolean of(String a) { return by.equals(a) || to.equals(a); }

    public String other(String a) { return by.equals(a) ? to : by; }
}
