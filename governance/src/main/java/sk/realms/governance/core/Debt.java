package sk.realms.governance.core;

/** Dlh voči štátu alebo priznaný súdom inému hráčovi. */
public final class Debt {
    public String from = "", to = "";
    /** Kto za dlh zodpovedá (UUID hráča); prázdne = firma NPC. */
    public String who = "";
    public long left, since;
    /** Vec prevzal exekútor: siaha aj na ostatné účty dlžníka. */
    public boolean bailiff;
}
