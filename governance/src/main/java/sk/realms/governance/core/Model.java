package sk.realms.governance.core;

/** Hospodárske usporiadanie (docs/governance/01, kap. 2). {@code market} = koľko nechá na trh, v %. */
public enum Model {
    CAPITALISM(95), MERCANTILISM(65), MIXED(55), FEUDALISM(40), SOCIALISM(20), COMMUNISM(0);

    public final int market;

    Model(int market) { this.market = market; }
}
