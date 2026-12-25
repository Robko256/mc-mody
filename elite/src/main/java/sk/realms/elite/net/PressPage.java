package sk.realms.elite.net;

import java.util.ArrayList;
import java.util.List;
import sk.realms.economy.power.PressBook;

/** Tajná strana novín Elity ({@code docs/elite/06}). Do novín samých sa nič nezapisuje, vidí ju len ten, komu ju server poslal. */
public final class PressPage {
    /** Kto nie je člen, má stranu zavretú a noviny mu nič neprezradia. */
    public boolean open;
    /** Firma, ktorej noviny patria Elite, a číslo, ktoré vyšlo naposledy. */
    public String company = "", name = "";
    public int no;
    /** Čím bolo posledné číslo napísané a čím vyjde ďalšie ({@code Order.PLAIN} až {@code Order.JOY}). */
    public int inked = -1, ink = -1, people, reach, rivals;
    /** Čo sa mesto dozvie až zajtra. */
    public List<PressBook.Story> tomorrow = new ArrayList<>();
}
