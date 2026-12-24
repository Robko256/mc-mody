package sk.realms.governance.core;

import java.util.List;

/** Skupina podsvetia. Vlastné peniaze nemá: čo vezme, dostanú bohatí ľudia v meste alebo hráč, ktorý ju kryje. */
public final class Gang {
    public enum Kind {
        /** Výpalné od firiem. */
        RACKET,
        /** Pašovanie: štát vyberie menej na daniach. */
        SMUGGLING,
        /** Herne a úžera: berie chudobným. */
        GAMBLING
    }

    public int id;
    public String name = "";
    public Kind kind = Kind.RACKET;
    public int strength = 12;
    /** Hráč, ktorý skupinu kryje, a jeho korupčný prípad. */
    public String patron = "", patronName = "";
    public int deal;
    /** Posledná razia a čo skupina vzala za posledný týždeň. */
    public long raid = -1, taken;

    static List<Gang> start() { return List.of(of(1, "Čierna ruka", Kind.RACKET), of(2, "Nočná partia", Kind.SMUGGLING), of(3, "Tiché bratstvo", Kind.GAMBLING)); }

    private static Gang of(int id, String name, Kind kind) {
        Gang g = new Gang();
        g.id = id;
        g.name = name;
        g.kind = kind;
        g.strength = 8 + id * 3;
        return g;
    }
}
