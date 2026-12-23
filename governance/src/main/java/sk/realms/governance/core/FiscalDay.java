package sk.realms.governance.core;

/** Jeden deň štátnych financií: príjem podľa daní, pokuty a poplatky, výdavky podľa účelu a príjem ľudí, z ktorého sa platí. */
public final class FiscalDay {
    public long day;
    public long[] in = new long[Tax.values().length], out = new long[Spend.values().length];
    /** Pokuty, súdne poplatky a dary. */
    public long other;
    /** Clá, príspevky spolku a jeho výplaty; môže byť aj záporné. */
    public long abroad;
    /** Prirážky a peniaze, ktoré si vzali ľudia pri moci. */
    public long lost;
    /** Koľko daní dnes ušlo a koľko zarobili domácnosti. */
    public long evaded, earned;

    public long taxes() { return java.util.Arrays.stream(in).sum(); }

    public long spent() { return java.util.Arrays.stream(out).sum(); }
}
