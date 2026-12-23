package sk.realms.governance.core;

/** Ako sa obsadzuje rada. Len pri {@link #ELECTION} sa delia kreslá medzi strany a z rady vzíde vláda. */
public enum Seating {
    ELECTION, HEAD, BIRTH, WEALTH, MERIT, FAITH
}
