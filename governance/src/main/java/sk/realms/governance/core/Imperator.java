package sk.realms.governance.core;

/** Political Imperator: vedomé cheaty zakladateľa, oddelené od bežnej politiky. Každé použitie ostane v kronike. */
public final class Imperator {
    public boolean on;
    /** Zakladateľ ostáva hlavou štátu bez ohľadu na voľby. */
    public boolean guard;
    /** Návrhy zakladateľa platia hneď. */
    public boolean instant;
    /** Strana, ktorá vyhrá najbližšie voľby; 0 = rozhodnú ľudia. */
    public int winner;
}
