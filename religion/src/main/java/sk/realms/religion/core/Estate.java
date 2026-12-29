package sk.realms.religion.core;

import java.util.List;
import sk.realms.religion.core.Church.Clergy;
import sk.realms.religion.core.Church.Program;
import sk.realms.religion.core.Church.Rank;

/**
 * Majetok cirkvi, sviatky a synoda (docs/religion/06). Len pravidlá nad {@link Church}; peniaze hýbe služba v účtovnej knihe,
 * žiadne nové nevznikajú.
 */
public final class Estate {
    /** Koľko z úspor ľudí patrí cirkvi od začiatku (desatiny promile): kostoly, pôda a dary predkov. */
    public static final int ENDOWMENT_BPS = 200;
    /** Týždenné sumy v cenách pri základnej mzde 240 €. */
    public static final long COLLECTION = 3, WORKSHOP = 800, RENT = 400, WAGE = 60, REPAIR = 300, WILL = 500, PILGRIMS_BPS = 2_500;
    /** Výkup na sviatok: chlieb, sviečka a lesné plody (z nich je omšové víno); najviac z každého za sviatok. */
    public static final long BREAD = 6, CANDLE = 5, BERRIES = 4;
    public static final int STOCK = 64, SUPPLY_DAYS = 7;
    /** Koľko týždňov vydrží prázdna pokladnica, kým cirkev zatvorí kláštor, a o koľko menej hostí má kasíno, keď proti nemu káže. */
    public static final int BROKE = 2, SHUN = 30;

    public enum Feast {
        NONE, FEAST, JUBILEE, SYNOD;

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    private Estate() {
    }

    /** Herný rok má dva sviatky so sprievodom, jedno jubileum a jednu synodu. */
    public static Feast of(long day) {
        return switch ((int) Math.floorMod(day, (long) Church.YEAR)) {
            case 14, 42 -> Feast.FEAST;
            case 28 -> Feast.JUBILEE;
            case 49 -> Feast.SYNOD;
            default -> Feast.NONE;
        };
    }

    /** Najbližší deň (vrátane dneška), keď sa niečo oslavuje. */
    public static long next(long day) {
        long d = day;
        while (of(d) == Feast.NONE) d++;
        return d;
    }

    /** Cirkev nakupuje týždeň pred sviatkom a v jeho deň; synoda sviatkom nie je. */
    public static long supplyFor(long day) {
        for (long d = day; d < day + SUPPLY_DAYS; d++) if (of(d) == Feast.FEAST || of(d) == Feast.JUBILEE) return d;
        return -1;
    }

    /**
     * Synoda hlasuje striedavo o svadbách (rozvedení a rovnaké pohlavie) a o manželstve kňazov. Milosrdní sú za, bojovní
     * proti, spravodliví podľa odvahy; pri rovnosti rozhodne pápež. Vráti kľúč výsledku.
     */
    public static String synod(Church church, long day) {
        List<Clergy> cardinals = church.of(Rank.CARDINAL);
        boolean weddings = Math.floorDiv(day, (long) Church.YEAR) % 2 == 0;
        int yes = 0;
        for (Clergy c : cardinals) if (c.program == Program.MERCY || c.program == Program.JUSTICE && c.courage < 50) yes++;
        boolean passed = yes * 2 > cardinals.size() || yes * 2 == cardinals.size() && church.program() == Program.MERCY;
        if (weddings) church.weddings = passed;
        else church.marriage = passed;
        return (weddings ? "weddings_" : "marriage_") + (passed ? "yes" : "no");
    }
}
