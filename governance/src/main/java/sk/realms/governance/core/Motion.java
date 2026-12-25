package sk.realms.governance.core;

import java.util.HashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Návrh, o ktorom rozhoduje ten, komu to dáva ústava. Po rozhodnutí ostáva ako záznam hlasovania. */
public final class Motion {
    public enum Kind { AMEND, CHANCELLOR, JUDGE, LAW, CONFIDENCE, TAX, BUDGET, TREATY, DUTY, EMBARGO, LEAGUE, WAR }

    /** Čo má návrh urobiť so spolkom ({@link #option}); od {@link #RULES} vyššie je to stupeň × 100 + príspevok v %. */
    public static final int FOUND = 1, JOIN = 2, LEAVE = 3, INVITE = 4, RULES = 1_000;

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
    /** Zákon a navrhované znenie. */
    public @Nullable Law law;
    public int option;
    /** Daň a jej navrhovaná sadzba v {@link #option}, alebo nové rozdelenie výdavkov v % príjmu. */
    public @Nullable Tax tax;
    public @Nullable Map<Spend, Integer> budget;
    /** Zahraničie: krajina, zmluva, ponuka alebo pozvanie, na ktoré návrh odpovedá, meno spolku a vzťah v % pri podaní. */
    public String other = "", text = "";
    public Treaty.@Nullable Kind treaty;
    public int offer, ties = 50;
    public War.@Nullable Aim aim;
    /** Kto návrh podal: meno a strana (0 = žiadna). */
    public String by = "";
    public int party;
    /** Pokyn strany pre jej ľudí v rade: strana → za alebo proti. */
    public Map<Integer, Boolean> lines = new HashMap<>();

    /** Koľko € išlo na lobing za a proti. */
    public long lobbyFor, lobbyAgainst;
    /** Kúpené hlasy: meno → za alebo proti. Klient ich nedostane. */
    public Map<String, Boolean> bought = new HashMap<>();

    /** Body, o ktoré hlasmi pohla cudzia moc ({@code GovernanceApi.sway}). Klient ich nedostane. */
    public int sway;

    public int percent() { return total == 0 ? 0 : (int) (100L * yes / total); }
}
