package sk.realms.economy.power;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 64 mocí operátora v ôsmich skupinách po osem (docs/economy/59). Tu je len to, čo moc potrebuje vedieť: na koho mieri, aká je silná,
 * či vie trvať a či sa dá vrátiť. Čo naozaj spraví, je v {@link MightBook}.
 */
public enum Might {
    // Podnik
    CROWD("menu/people", Aim.TRADER, Unit.PERCENT, 5_000, 20_000, 50_000),
    GIFT("menu/coins", Aim.BUSINESS, Unit.EURO, 1_000, 10_000, 100_000),
    FAME("menu/star", Aim.TRADER, Unit.PERCENT, 1_000, 3_000, 6_000),
    SMEAR("menu/mask", Aim.TRADER, Unit.PERCENT, 1_000, 3_000, 6_000),
    REPRICE("menu/tag", Aim.TRADER, Unit.PERCENT, 5_000, 20_000, 100_000),
    SHUT("item/iron_door", Aim.TRADER),
    CRASH("item/barrier", Aim.BUSINESS, Flag.ONCE, Flag.FINAL),
    TAKE("menu/crown", Aim.BUSINESS, Flag.ONCE, Flag.FINAL),
    // Človek
    RICH("item/emerald", Aim.PURSE, Unit.EURO, 5_000, 50_000, 1_000_000),
    POOR("item/rotten_flesh", Aim.PURSE, Unit.EURO, 5_000, 50_000, 1_000_000),
    HIRE("menu/hammer", Aim.PERSON),
    SACK("item/oak_door", Aim.PERSON),
    REPAY("menu/loan", Aim.LOAN, Flag.ONCE, Flag.FINAL),
    DEFAULT("item/barrier", Aim.LOAN, Flag.ONCE, Flag.FINAL),
    OBEY("item/lead", Aim.MIND),
    LEAVE("item/oak_boat", Aim.PERSON),
    // Trh
    PRICE("menu/tag", Aim.GOOD, Unit.EURO, Flag.OF_NOW, 5_000, 20_000, 100_000),
    STOCK_UP("menu/crate", Aim.GOOD, Unit.PERCENT, 5_000, 20_000, 100_000),
    STOCK_DOWN("block/dead_bush", Aim.GOOD, Unit.PERCENT, 3_000, 6_000, 10_000),
    WANTED("item/honeycomb", Aim.GOOD, Unit.PERCENT, 5_000, 20_000, 90_000),
    UNWANTED("item/snowball", Aim.GOOD, Unit.PERCENT, 3_000, 6_000, 10_000),
    SHIP("item/oak_chest_boat", Aim.GOOD, Unit.PIECES, 100, 500, 2_000),
    BAN("item/barrier", Aim.GOOD),
    FEE("menu/tax", Aim.NONE, Unit.PERCENT, Flag.EXACT, 0, 1_000, 3_000),
    // Banky
    RATE("menu/scales", Aim.NONE, Unit.PERCENT, Flag.EXACT, 0, 800, 2_500),
    PRINT("item/realms_economy:banknote_100", Aim.NONE, Unit.EURO, 50_000, 500_000, 5_000_000),
    RUN("item/fire_charge", Aim.BANK, Unit.PERCENT, 1_000, 3_500, 7_000),
    SAVE("menu/shield", Aim.BANK, Unit.EURO, 20_000, 200_000, 2_000_000),
    TRUST("menu/star", Aim.BANK, Unit.PERCENT, Flag.EXACT, 1_000, 7_000, 10_000),
    FORGIVE("menu/loan", Aim.NONE, Unit.PERCENT, Flag.ONCE, Flag.FINAL, 2_500, 5_000, 10_000),
    NO_LOANS("item/iron_door", Aim.NONE),
    CHEAP_LOANS("item/milk_bucket", Aim.NONE, Unit.PERCENT, 2_500, 5_000, 10_000),
    // Burza
    SOAR("item/firework_rocket", Aim.SHARE, Unit.PERCENT, 1_500, 5_000, 20_000),
    SINK("item/trident", Aim.SHARE, Unit.PERCENT, 1_500, 4_000, 8_000),
    PANIC("item/fire_charge", Aim.NONE, Unit.PERCENT, 1_000, 3_000, 6_000),
    GOLD_RUSH("item/gold_nugget", Aim.NONE, Unit.PERCENT, 1_000, 4_000, 10_000),
    HALT("item/clock_00", Aim.NONE),
    DIVIDEND("menu/card", Aim.SHARE, Unit.EURO, Flag.ONCE, 1, 5, 25),
    RUMOUR("menu/news", Aim.SHARE, Unit.PERCENT, 1_500, 4_000, 10_000),
    TRUE_PRICE("item/spyglass", Aim.SHARE),
    // Mesto
    TREASURY("menu/crate", Aim.NONE, Unit.EURO, Flag.EXACT, 0, 200_000, 2_000_000),
    WAGES("menu/coins", Aim.NONE, Unit.EURO, Flag.OF_NOW, 5_000, 20_000, 50_000),
    TAX("menu/tax", Aim.NONE, Unit.PERCENT, 500, 2_000, 5_000),
    SCHOOL("item/book", Aim.NONE, Unit.PIECES, Flag.EXACT, 0, 50, 100),
    SETTLERS("menu/people", Aim.NONE, Unit.PEOPLE, Flag.ONCE, 5, 20, 60),
    BUILD("menu/hammer", Aim.VENUE, Flag.ONCE, Flag.QUIET),
    CARTS("menu/cart", Aim.NONE, Unit.DAYS, 1, 2, 3),
    TRADE("menu/map", Aim.CITY, Unit.PERCENT, 2_000, 5_000, 20_000),
    // Obloha
    FEAST("item/cake", Aim.NONE, Unit.PERCENT, 6_000, 12_000, 30_000),
    HARVEST("item/wheat", Aim.NONE, Unit.PERCENT, 6_000, 12_000, 30_000),
    DROUGHT("item/poisonous_potato", Aim.NONE, Unit.PERCENT, 6_000, 10_000, 25_000),
    FIRE("item/campfire", Aim.SHOP, Unit.PERCENT, 2_500, 5_000, 10_000),
    SICKNESS("item/bone", Aim.NONE, Unit.PERCENT, 1_000, 3_000, 6_000),
    VEIN("item/raw_iron", Aim.NONE, Unit.PERCENT, 6_000, 12_000, 30_000),
    BOOM("item/emerald", Aim.NONE, Unit.PERCENT, 1_000, 2_500, 6_000),
    CRISIS("item/coal", Aim.NONE, Unit.PERCENT, 1_000, 3_000, 6_000),
    // Osud
    BID_WIN("menu/scroll", Aim.BID, Flag.ONCE, Flag.QUIET),
    BID_LOSE("item/barrier", Aim.BID, Flag.ONCE, Flag.QUIET),
    ATTACK("menu/swords", Aim.MAGNATE, Unit.WORD, Flag.ONCE, Flag.FINAL, Flag.QUIET, 1, 2, 3),
    FALL("item/bone", Aim.MAGNATE, Flag.ONCE, Flag.FINAL, Flag.QUIET),
    INSPECT("menu/gavel", Aim.COMPANY, Flag.ONCE, Flag.FINAL),
    FRAUD("menu/mask", Aim.COMPANY, Unit.EURO, Flag.ONCE, Flag.FINAL, Flag.QUIET, 5_000, 50_000, 500_000),
    HEADLINE("menu/news", Aim.TEXT, Unit.WORD, Flag.ONCE, Flag.QUIET, 1, 2, 3),
    SEE_ALL("item/ender_eye", Aim.NONE, Flag.QUIET);

    /**
     * Na koho moc mieri. SHOP je podnik hráča s pultom, TRADER aj mestská firma, BUSINESS každá firma, COMPANY firma hráča, PURSE ten,
     * kto má peniaze, PERSON mešťan, MIND mešťan alebo magnát, TEXT vlastná veta.
     */
    public enum Aim { NONE, SHOP, TRADER, BUSINESS, COMPANY, PURSE, PERSON, MIND, LOAN, GOOD, BANK, SHARE, CITY, VENUE, BID, MAGNATE, TEXT }

    public enum Unit { NONE, EURO, PERCENT, PIECES, PEOPLE, DAYS, WORD }

    /** ONCE = nemá trvanie; FINAL = nedá sa vrátiť; OF_NOW = stupne sú % dnešnej hodnoty; EXACT = zadáva sa cieľ, nie zmena; QUIET = o správe sa nerozhoduje. */
    public enum Flag { ONCE, FINAL, OF_NOW, EXACT, QUIET }

    public static final int EACH = 8, GROUPS = 8;
    /** Raz, 3 dni, 7 dní, natrvalo. */
    public static final int TIMES = 4;
    public static final long MAX = 1_000_000_000L;
    private static final String[] GROUP = {"business", "person", "market", "banks", "exchange", "city", "sky", "fate"};

    /** Obrázok: {@code menu/…} z okna hry, {@code item/…} predmet. */
    public final String icon;
    public final Aim aim;
    public final Unit unit;
    private final List<Flag> flags;
    private final long[] steps;

    Might(String icon, Aim aim, Object... rest) {
        this.icon = icon;
        this.aim = aim;
        this.unit = Arrays.stream(rest).filter(Unit.class::isInstance).map(Unit.class::cast).findFirst().orElse(Unit.NONE);
        this.flags = Arrays.stream(rest).filter(Flag.class::isInstance).map(Flag.class::cast).toList();
        this.steps = Arrays.stream(rest).filter(Integer.class::isInstance).mapToLong(x -> (Integer) x).toArray();
    }

    public boolean is(Flag f) { return flags.contains(f); }

    public boolean lasting() { return !is(Flag.ONCE); }

    public boolean strong() { return unit != Unit.NONE; }

    /** Stupeň 0 až 2 ako presné číslo; {@code now} je dnešná hodnota cieľa. */
    public long step(int i, long now) { return !strong() ? 0 : is(Flag.OF_NOW) ? Math.max(1, Math.round(now * (steps[i] / 10_000.0))) : steps[i]; }

    public String key() { return name().toLowerCase(Locale.ROOT); }

    public String text(String part) { return "realms_economy.might." + key() + "." + part; }

    public int group() { return ordinal() / EACH; }

    public static String group(int i) { return GROUP[i]; }

    public static Might of(int group, int i) { return values()[group * EACH + i]; }

    /** Koľko dní moc drží pri voľbe 0 až 3; 0 = natrvalo. */
    public static int days(int time) { return switch (time) { case 0 -> 1; case 1 -> 3; case 2 -> 7; default -> 0; }; }
}
