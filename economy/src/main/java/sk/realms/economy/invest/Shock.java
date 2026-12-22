package sk.realms.economy.invest;

/**
 * Udalosť sektora alebo celého trhu. {@code sector} −1 = kríza/konjunktúra celého trhu. Od {@code hintDay} je
 * na nástenke náznak (len pri sektorovej), platí od {@code start} do {@code end} vrátane.
 */
public record Shock(int sector, long hintDay, long start, long end, int effectBps, int text) {
    public boolean active(long day) { return day >= start && day <= end; }
}
