package sk.realms.elite.arts;

import java.util.Locale;

/** Štyri činy, ktoré má každý člen Elity na jednom klávese: úder (R), keď ich je veľa (G), úder do konca (C) a pohyb (dvojitý medzerník). */
public enum Act {
    STRIKE(7), CROWD(14 * 20), FINISH(10 * 20), DASH(2 * 20);

    /** Čakanie v tikoch; úder čaká len toľko, koľko trvá jeho pohyb. */
    public final int wait;

    Act(int wait) { this.wait = wait; }

    public String key() { return name().toLowerCase(Locale.ROOT); }
}
