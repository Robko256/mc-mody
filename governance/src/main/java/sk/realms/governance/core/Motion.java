package sk.realms.governance.core;

import org.jspecify.annotations.Nullable;

/** Návrh, o ktorom rozhoduje ten, komu to dáva ústava. Po rozhodnutí ostáva ako záznam hlasovania. */
public final class Motion {
    public enum Kind { AMEND, CHANCELLOR, JUDGE }

    public enum Status {
        /** Čaká na ďalší herný deň. */
        OPEN, PASSED, REJECTED,
        /** Presadil ho zakladateľ v suverénnom režime. */
        FORCED,
        /** Stiahnutý. */
        WITHDRAWN
    }

    public int id;
    public Kind kind = Kind.AMEND;
    public Holder holder = Holder.HEAD;
    public Status status = Status.OPEN;
    public long day, decided = -1;
    public int yes, total;
    /** Potrebný súhlas v %. */
    public int needed = 60;
    /** Najčastejší dôvod hlasov za a proti (kľúč {@code reason.*}). */
    public String why = "", whyNot = "";
    public @Nullable Constitution draft;
    public @Nullable Person person;

    public int percent() { return total == 0 ? 0 : (int) (100L * yes / total); }
}
