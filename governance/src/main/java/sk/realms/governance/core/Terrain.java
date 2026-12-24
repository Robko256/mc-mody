package sk.realms.governance.core;

/** Povrch sektora; {@code defence} = o koľko % je v ňom obranca silnejší. */
public enum Terrain {
    PLAINS(0), FOREST(10), HILLS(25), WATER(0), DESERT(0), SNOW(10), MARSH(15);

    public final int defence;

    Terrain(int defence) { this.defence = defence; }
}
