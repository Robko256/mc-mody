package sk.realms.elite.net;

import java.util.ArrayList;
import java.util.List;

/** Čo okno zakladateľa ukazuje. Posiela sa len zakladateľovi. */
public final class EliteView {
    public boolean founder, magic, changing;
    public int look, capacity;
    public List<Integer> cane = new ArrayList<>();
    /** Mená členov podľa pozície; prázdne = voľná. */
    public List<String> seats = new ArrayList<>();
    public int changed;
    public String message = "";
}
