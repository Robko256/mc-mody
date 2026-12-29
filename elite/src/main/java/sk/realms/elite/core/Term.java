package sk.realms.elite.core;

import java.util.Locale;

/** Podmienka, ktorú treba dodržať od prijatia cieľa po jeho koniec. Prvé stráži počítadlo činov, ostatné údaj sveta porovnaný so začiatkom. */
public enum Term {
    /** Nikto ťa nesmie vidieť premieňať sa. */
    UNSEEN(true, 0), NO_MIGHT(true, 0), NO_AKUMA(true, 0), NO_AMOK(true, 0), NO_BLOOD(true, 0), NO_DEATH(true, 0), NO_INK(true, 0),
    /** Nesmie pribudnúť krach firmy, dlh, chudoba (v %), strach (body), krach banky, výkyv ceny chleba (v %), nezamestnanosť (body), vojna. */
    NO_RUIN(false, 0), NO_DEBT(false, 0), RICH(false, 10), NO_FEAR(false, 15), BANKS(false, 0), PRICES(false, 15), JOBS(false, 3), PEACE(false, 0);

    /** Počíta sa čin zakladateľa, nie stav sveta. */
    public final boolean act;
    public final int slack;

    Term(boolean act, int slack) {
        this.act = act;
        this.slack = slack;
    }

    /** Dá sa dodržať aj bez mocí? Podmienky „bez moci“ by boli pri návratnej úlohe zadarmo. */
    public boolean bare() { return this != NO_MIGHT && this != NO_AKUMA && this != NO_AMOK && this != UNSEEN; }

    public boolean broken(long from, long now) {
        return switch (this) {
            case RICH -> now < from - Math.abs(from) * slack / 100;
            case PRICES -> Math.abs(now - from) * 100 > Math.abs(from) * slack;
            default -> now > from + slack;
        };
    }

    public String key() { return name().toLowerCase(Locale.ROOT); }

    public static Term of(int i) { return values()[Math.floorMod(i, values().length)]; }
}
