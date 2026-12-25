package sk.realms.governance.core;

/** Politická strana. Program sú dve osi: {@code order} (sloboda – pevná ruka) a {@code market} (štát – trh), 0 až 100. */
public final class Party {
    public static final int MAX_NAME = 24, MAX = 10;

    public int id;
    /** Body, o ktoré stranu poškodila tajná služba; denne slabnú. */
    public int smear;
    public String name = "";
    /** Index do {@link Flag#COLORS}. */
    public int color;
    public int order, market;
    /** Predseda; ak je to hráč, má vyplnené {@link Person#player}. */
    public Person leader = new Person();
    public long founded;
    /** Sila kampane do najbližších volieb v € a koľko z nej naozaj zaplatili hráči. */
    public long campaign, paid;
    /** Predvolebné sľuby predsedu, viď {@link Canvass.Move#PROMISE}. */
    public int promises;

    public int distance(int o, int m) { return (Math.abs(order - o) + Math.abs(market - m)) / 2; }
}
