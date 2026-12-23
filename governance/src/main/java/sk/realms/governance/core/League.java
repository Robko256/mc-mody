package sk.realms.governance.core;

import java.util.ArrayList;
import java.util.List;

/** Medzinárodný spolok. Spoločné peniaze sú na účte {@link #account()} v knihe Economy. */
public final class League {
    public static final int MAX_NAME = 24, FEE = 10;
    /** Stupne: obchodný spolok (bez cla), spoločná pokladnica (príspevky sa raz za týždeň delia rovným dielom), politická únia (aj spojenectvo). */
    public static final int TRADE = 0, BUDGET = 1, UNION = 2, LEVELS = 3;

    public int id;
    public String name = "";
    public List<String> members = new ArrayList<>();
    /** Pozvané krajiny; odpovedia na ďalší deň. */
    public List<String> invited = new ArrayList<>();
    public int level;
    /** Príspevok v % denného príjmu štátu. */
    public int fee;
    public long since;

    public String account() { return "league:" + id; }
}
