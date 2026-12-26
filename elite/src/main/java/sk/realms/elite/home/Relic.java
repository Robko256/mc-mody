package sk.realms.elite.home;

import java.util.Locale;
import sk.realms.elite.core.Senti;

/** Šestnásť predmetov na policiach v streche; každý čaká na svojho amoka (Red Moon nosí Argos pri sebe). Poradie = tools/art/elite/nabytok.py. */
public enum Relic {
    BRUSH(Senti.MUSE), MIRROR(Senti.SENTIDOUBLE), PURSE(Senti.MIDAS), RING(Senti.WIDOW), MEDAL(Senti.SAINT), HILT(Senti.SLAYER), CASE(Senti.LODGER), MASK(Senti.THEATRE),
    BELL(Senti.BUTLER), FLASK(Senti.DOCTOR), SAND(Senti.DOOMSDAY), DICE(Senti.DARE), HAMMER(Senti.BEHEMOTH), RAZOR(Senti.RIPPER), DOLL(Senti.IDOL), TOOTH(Senti.DEVOURER);

    public final Senti senti;

    Relic(Senti senti) { this.senti = senti; }

    private static final Relic[] ALL = values();

    public static Relic of(int i) { return ALL[Math.floorMod(i, ALL.length)]; }

    public String key() { return name().toLowerCase(Locale.ROOT); }
}
