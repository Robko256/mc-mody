package sk.realms.governance.core;

/** Tajná príprava prevratu. Klient sa o nej dozvie, až keď ju štát odhalí, alebo ak ju vedie sám. */
public final class Plot {
    public int id;
    public String leader = "", leaderId = "";
    public int house;
    /** Koľko % mocných ľudí prevrat podporí a koľko % stôp už má štát. */
    public int support, trace;
    public long day;
    public boolean known;
}
