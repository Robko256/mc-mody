package sk.realms.elite.core;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * Čin, ktorý môže Supreme chcieť (docs/elite/18): meraný údaj sveta, o koľko sa má pohnúť, čo ním Supreme sleduje a ktoré podmienky by mu
 * protirečili. Každý má aspoň dve cesty; {@code bare} sa dá zvládnuť aj bez mocí, preto môže byť návratnou úlohou.
 */
public enum Deed {
    // Peniaze a mesto. Podiely a ceny sú v %, ak nie je napísané inak.
    MY_BANK(Unit.PERCENT, 8, 0, true, false, Set.of(Want.GREATNESS, Want.RESPECT)),
    MY_FIRM(Unit.PERCENT, 10, 0, true, false, Set.of(Want.GREATNESS)),
    WEALTH(Unit.MONEY, 0, 25, true, false, Set.of(Want.GREATNESS), Term.RICH),
    FOUND(Unit.COUNT, 2, 0, true, false, Set.of(Want.GREATNESS, Want.CHANGE)),
    READERS(Unit.PERCENT, 10, 0, true, false, Set.of(Want.RESPECT, Want.SECRET), Term.NO_INK),
    BANK_DOWN(Unit.MONEY, 0, -35, true, true, Set.of(Want.BALANCE, Want.CHANGE), Term.BANKS),
    BANK_UP(Unit.PERCENT, 12, 0, true, true, Set.of(Want.BALANCE)),
    FIRM_DOWN(Unit.MONEY, 0, -50, true, true, Set.of(Want.CHANGE), Term.NO_RUIN, Term.JOBS),
    FIRM_UP(Unit.COUNT, 2, 0, true, true, Set.of(Want.BALANCE)),
    BREAD_DOWN(Unit.CENTS, 0, -12, true, false, Set.of(Want.BALANCE, Want.RESPECT), Term.PRICES),
    BREAD_UP(Unit.CENTS, 0, 15, true, false, Set.of(Want.CHANGE), Term.PRICES),
    WORK(Unit.PERCENT, -3, 0, true, false, Set.of(Want.BALANCE)),
    // Ľudia.
    FEAR(Unit.PERCENT, 30, 0, false, true, Set.of(Want.RESPECT, Want.CHANGE), Term.NO_FEAR, Term.NO_MIGHT),
    CALM(Unit.PERCENT, 25, 0, false, true, Set.of(Want.BALANCE)),
    ENVY(Unit.PERCENT, 20, 0, false, true, Set.of(Want.CHANGE, Want.SECRET)),
    KNOWN(Unit.COUNT, 8, 0, true, false, Set.of(Want.RESPECT)),
    LOYAL(Unit.COUNT, 6, 0, false, false, Set.of(Want.RESPECT, Want.GREATNESS)),
    // Moc.
    EYES(Unit.COUNT, 5, 0, false, false, Set.of(Want.SECRET), Term.NO_MIGHT),
    MASKED(Unit.COUNT, 2, 0, false, false, Set.of(Want.SECRET, Want.CHANGE), Term.NO_AKUMA, Term.NO_MIGHT),
    BEINGS(Unit.COUNT, 2, 0, false, false, Set.of(Want.GREATNESS, Want.CHANGE), Term.NO_AMOK, Term.NO_MIGHT),
    // Štáty.
    JOY(Unit.PERCENT, 12, 0, true, true, Set.of(Want.BALANCE, Want.RESPECT)),
    UNREST(Unit.PERCENT, 20, 0, true, true, Set.of(Want.CHANGE)),
    PEACE(Unit.COUNT, -1, 0, true, true, Set.of(Want.BALANCE)),
    WAR(Unit.COUNT, 1, 0, true, false, Set.of(Want.CHANGE), Term.PEACE),
    SEAT(Unit.COUNT, 1, 0, false, true, Set.of(Want.SECRET, Want.RESPECT)),
    TREASURY(Unit.MONEY, 0, 40, true, true, Set.of(Want.GREATNESS, Want.BALANCE)),
    CHANCELLOR(Unit.COUNT, 1, 0, true, true, Set.of(Want.SECRET, Want.CHANGE)),
    TREATY(Unit.COUNT, 1, 0, true, true, Set.of(Want.BALANCE, Want.GREATNESS));

    /** Po čom Supreme túži; každý rok po dvoch. */
    public enum Want {
        BALANCE, GREATNESS, RESPECT, SECRET, CHANGE;

        public String key() { return name().toLowerCase(Locale.ROOT); }

        public static Want of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    /** Ako sa číslo píše: peniaze v €, cena v centoch, percentá, kusy. */
    public enum Unit { MONEY, CENTS, PERCENT, COUNT }

    public final Unit unit;
    /** O koľko sa má údaj pohnúť: pevne, alebo v % jeho dnešnej hodnoty. */
    public final int step, part;
    public final boolean bare, aims;
    public final Set<Want> wants;
    public final Set<Term> bars;

    Deed(Unit unit, int step, int part, boolean bare, boolean aims, Set<Want> wants, Term... bars) {
        this.unit = unit;
        this.step = step;
        this.part = part;
        this.bare = bare;
        this.aims = aims;
        this.wants = wants;
        this.bars = bars.length == 0 ? EnumSet.noneOf(Term.class) : EnumSet.of(bars[0], bars);
    }

    public boolean down() { return step + part < 0; }

    /** Kam sa má údaj dostať z hodnoty {@code from}; {@code weight} v % je náročnosť (100 = obyčajný cieľ, 150 = veľký). */
    public long goal(long from, int weight) {
        long by = part != 0 ? Math.abs(from) * Math.abs(part) / 100 * weight / 100 : (long) Math.ceil(Math.abs(step) * weight / 100.0);
        if (this == PEACE) return 0;
        if (this == CHANCELLOR) return 1;
        if (part != 0) by = Math.max(1, by);
        long to = down() ? Math.max(0, from - by) : from + by;
        return unit == Unit.PERCENT ? Math.min(95, to) : to;
    }

    public String key() { return name().toLowerCase(Locale.ROOT); }

    public static Deed of(int i) { return values()[Math.floorMod(i, values().length)]; }
}
