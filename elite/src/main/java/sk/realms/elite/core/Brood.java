package sk.realms.elite.core;

import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Jedno hniezdo chovu v skleníku: vajíčko, húsenica, kukla a dospelý kus. Čistá logika bez Minecraftu; čas je deň ekonomiky.
 * Dva kusy z palice nakladú jedno potomstvo a ostanú zakladateľovi. Potomok dedí druh po jednom z rodičov a vlastnosti po oboch,
 * takže silnejší hmyz sa dá získať len výberom rodičov a kŕmením.
 */
public final class Brood {
    public static final int NESTS = 6;
    public static final int EMPTY = 0, EGG = 1, LARVA = 2, PUPA = 3, ADULT = 4;
    /** Koľko dní trvá vajíčko, húsenica a kukla. */
    private static final int[] DAYS = {0, 1, 2, 2, 0};
    /** Koľkokrát zo sto sa narodí celkom iný druh. */
    public static final int MUTATION = 12;
    /** Obľúbený kvet húsenice podľa druhu: najprv šesť môr, potom šesť motýľov (ID z Minecraftu). */
    public static final List<String> FLOWERS = List.of("dandelion", "oxeye_daisy", "red_tulip", "azure_bluet", "white_tulip", "cornflower",
            "blue_orchid", "lily_of_the_valley", "poppy", "orange_tulip", "torchflower", "allium");

    public int stage;
    /** Budúci kus ({@link Order#piece}) aj s vlastnosťami. */
    public int piece;
    /** Deň, keď sa začalo súčasné štádium. */
    public long since;
    public boolean fed;

    public enum Refusal { NONE, BUSY, NO_PAIR, NOT_HUNGRY, WRONG_FLOWER, NOT_READY, FULL }

    public String flower() { return FLOWERS.get(Order.kind(piece) * Order.SPECIES + Order.species(piece)); }

    /** Koľko dní ostáva do ďalšieho štádia. */
    public int left(long day) { return (int) Math.max(0, since + DAYS[stage] - day); }

    /** Posunie hniezdo podľa kalendára, aj cez viac štádií naraz; true = niečo sa zmenilo. */
    public boolean grow(long day) {
        boolean changed = false;
        while (stage > EMPTY && stage < ADULT && day >= since + DAYS[stage]) {
            since += DAYS[stage];
            stage++;
            changed = true;
        }
        return changed;
    }

    /** Nakladie vajíčko po dvoch rodičoch rovnakého rodu (dve mory alebo dva motýle). */
    public Refusal lay(int a, int b, long day, RandomGenerator random) {
        if (stage != EMPTY) return Refusal.BUSY;
        if (Order.kind(a) != Order.kind(b)) return Refusal.NO_PAIR;
        int species = random.nextInt(100) < MUTATION ? random.nextInt(Order.SPECIES) : Order.species(random.nextBoolean() ? a : b);
        piece = Order.bred(Order.piece(Order.kind(a), species), inherit(Order.strength(a), Order.strength(b), random), inherit(Order.stamina(a), Order.stamina(b), random));
        stage = EGG;
        since = day;
        fed = false;
        return Refusal.NONE;
    }

    /** Vlastnosť po rodičoch: lepšia alebo horšia napoly; dvaja rovnako dobrí rodičia ju v tretine prípadov prekonajú. */
    private static int inherit(int a, int b, RandomGenerator random) { return a != b ? random.nextBoolean() ? a : b : Math.min(Order.BEST, a + (random.nextInt(3) == 0 ? 1 : 0)); }

    /** Húsenica zožerie len svoj obľúbený kvet, raz; zosilnie jej slabšia vlastnosť. */
    public Refusal feed(String flower) {
        if (stage != LARVA || fed) return Refusal.NOT_HUNGRY;
        if (!flower().equals(flower)) return Refusal.WRONG_FLOWER;
        int s = Order.strength(piece), t = Order.stamina(piece);
        if (s <= t) s++;
        else t++;
        piece = Order.bred(piece, Math.min(Order.BEST, s), Math.min(Order.BEST, t));
        fed = true;
        return Refusal.NONE;
    }

    public void clear() {
        stage = EMPTY;
        fed = false;
    }
}
