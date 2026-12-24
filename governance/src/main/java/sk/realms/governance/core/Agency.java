package sk.realms.governance.core;

import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Tajná služba štátu. Peniaze na ňu idú z pokladnice, úroveň rastie pomaly podľa toho, koľko dostáva. */
public final class Agency {
    public static final int FUNDING = 10, REPORTS = 20;

    /** Úloha služby: trvanie v dňoch, náročnosť v bodoch a cena pri základnej mzde 240 €. */
    public enum Mission {
        /** Odhalí prípravu prevratu. */
        PLOTS(3, 5, 800),
        /** Oslabí najsilnejšiu skupinu podsvetia. */
        GANGS(4, 15, 1_200),
        /** Poškodí stranu pred voľbami; ak sa to prevalí, je to korupčný prípad. */
        SMEAR(5, 20, 2_000),
        /** Zistí, čo krajina chce; štyri týždne sa s ňou ľahšie dohaduje. */
        SPY(5, 25, 2_000),
        /** Pomôže v krajine k moci priateľovi. */
        TURN(10, 45, 8_000);

        public final int days, hard, cost;

        Mission(int days, int hard, int cost) {
            this.days = days;
            this.hard = hard;
            this.cost = cost;
        }

        /** Úloha potrebuje cieľ: stranu alebo krajinu. */
        public boolean abroad() { return this == SPY || this == TURN; }
    }

    public boolean on;
    /** Podiel denného príjmu štátu v % a úroveň 0–100. */
    public int funding = 2, level = 10;
    public @Nullable Person chief;
    public @Nullable Mission mission;
    public String target = "", byId = "", by = "";
    public long ends;
    public List<State.Entry> reports = new ArrayList<>();

    void report(long day, String key, String... args) {
        reports.add(new State.Entry(day, key, List.of(args)));
        if (reports.size() > REPORTS) reports.removeFirst();
    }
}
