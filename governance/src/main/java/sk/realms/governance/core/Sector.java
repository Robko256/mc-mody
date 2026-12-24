package sk.realms.governance.core;

import org.jspecify.annotations.Nullable;

/** Sektor mapy: štvorec 64 × 64 blokov. {@code owner} je zvrchovaný vlastník, {@code held} ten, kto ho vo vojne obsadil. */
public final class Sector {
    public static final int SHIFT = 6, SIZE = 1 << SHIFT;

    public int x, z;
    public String owner = "";
    public @Nullable String held;
    /** Provincia vlastníka; 0 = stred krajiny. */
    public int province;
    /** Srdce krajiny; mierom sa nedá odobrať. */
    public boolean core;

    /** Kto sektor teraz naozaj ovláda. */
    public String control() { return held == null ? owner : held; }

    public static long key(int x, int z) { return (long) x << 32 | z & 0xFFFFFFFFL; }

    /** Sektor, v ktorom leží blok. */
    public static int of(int block) { return block >> SHIFT; }

    public int distance(int ox, int oz) { return Math.max(Math.abs(x - ox), Math.abs(z - oz)); }
}
