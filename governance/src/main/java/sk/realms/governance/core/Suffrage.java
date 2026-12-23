package sk.realms.governance.core;

/** Kto smie voliť: všetci dospelí občania, polovica s majetkom, najbohatšia desatina, alebo tretina najvzdelanejších. */
public enum Suffrage {
    ALL(100), OWNERS(50), WEALTHY(10), LEARNED(30);

    /** Koľko % dospelých občanov má hlas. */
    public final int share;

    Suffrage(int share) { this.share = share; }
}
