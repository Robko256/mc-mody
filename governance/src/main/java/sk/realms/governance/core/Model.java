package sk.realms.governance.core;

/** Hospodárske usporiadanie (docs/governance/01, kap. 2). {@code market} = koľko nechá na trh, v %. */
public enum Model {
    CAPITALISM(95, 130, 80, 0, 100), MERCANTILISM(65, 100, 90, 0, 100), MIXED(55, 100, 100, 0, 100), FEUDALISM(40, 90, 80, 4, 200),
    SOCIALISM(20, 70, 130, 2, 100), COMMUNISM(0, 60, 120, 10, 100);

    /** Najnižšia daň zo zisku v komunizme: zisk firiem patrí z polovice štátu. */
    public static final int STATE_PROFIT = 50;

    public final int market;
    /** Ako veľmi ľudí hnevajú dane a tešia služby štátu, o koľko % viac sa podvádza a z akej časti hodnoty sa platí daň z pozemkov (v %). */
    public final int pain, joy, evasion, land;

    Model(int market, int pain, int joy, int evasion, int land) {
        this.market = market;
        this.pain = pain;
        this.joy = joy;
        this.evasion = evasion;
        this.land = land;
    }
}
