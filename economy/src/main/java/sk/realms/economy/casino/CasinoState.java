package sk.realms.economy.casino;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Kasíno zakladateľa (docs/economy/59): nastavenia, hostia, zálohy a rozohrané karty. Uložené ako JSON; peniaze tu nie sú,
 * kasa, hlavná výhra, stávky na stole aj žetóny hráčov sú účty v jednej účtovnej knihe.
 */
public final class CasinoState {
    public static final String HOUSE = "casino:house", POT = "casino:jackpot", TABLE = "casino:table";

    public static String chips(String player) { return "chips:" + player; }

    /** Sekcie podľa toho, kto do nich smie. */
    public enum Section {
        HALL, VIP, SALON, ALL_IN;

        public String key() { return "realms_economy.casino.section." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    public enum Game {
        ROULETTE, BLACKJACK, POKER, SLOTS;

        public String key() { return "realms_economy.casino.game." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** Možnosti podnikania, ktoré zakladateľ zapína. */
    public enum Trade {
        LOANS, PROPERTY, BAR, MEMBERSHIP, ROOMS, SECRETS;

        public String key() { return "realms_economy.casino.trade." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** Jedna sekcia: koho pustí ({@link #RICH} podľa majetku, {@link #INVITED} len pozvaných) a za koľko sa hrá. */
    public static final class Room {
        public static final int ANYONE = 0, RICH = 1, INVITED = 2;
        public boolean open = true;
        public int who;
        public long wealth, min, max;
        public int guests;
        public long earned;

        public Room() { }

        Room(int who, long wealth, long min, long max) {
            this.who = who;
            this.wealth = wealth;
            this.min = min;
            this.max = max;
        }
    }

    /** Hosť, ktorého kasíno pozná: mešťan, magnát alebo hráč. */
    public static final class Guest {
        public String id = "", name = "", account = "";
        public boolean player, rich, invited, banned, secret;
        /** Chuť hrať ďalej v %. */
        public int will = 70;
        public long lastDay = -1, today, total, debt, debtSince, memberUntil = -1;
        public int game, luck, evenings;
        /** Už raz tu nechal dom; druhý nemá. */
        public boolean homeless;
    }

    /** Vec, ktorú niekto na recepcii zamenil za žetóny. */
    public static final class Pledge {
        public static final int HOME = 0, SHARES = 1, FIRM = 2;
        public long id, value, paid, day, until;
        public int kind;
        public String owner = "", ownerName = "", ref = "", name = "", account = "";
        public long units;
        /** Lehota prešla, patrí zakladateľovi. */
        public boolean kept;
    }

    /** Jeden večer v prehľade. */
    public static final class Evening {
        public long day, bets, bar, rooms, members, interest, rent, wages, tax, profit, pot;
        public long[] games = new long[4];
        public int guests;
        public boolean dare;
        /** Najviac to ovplyvnilo: kľúč vety. */
        public String why = "";
    }

    public boolean founded;
    public String founder = "";
    public long lastDay = -1;
    public long seed = 1;
    public long nextId = 1;

    // ---- výhry (bázické body)
    public int[] returns = {9_730, 9_758, 500, 9_200};
    /** Tri hotové nastavenia pre toho, kto nechce ladiť každú hru: hostia vyhrávajú málo, bežne, veľa. */
    public static final int[][] STYLES = {{9_000, 9_300, 1_000, 8_000}, {9_730, 9_758, 500, 9_200}, {9_950, 9_950, 200, 9_700}};
    public int potCut = 500;
    public long potGoal = 50_000;
    /** Kto dostane hlavnú výhru; prázdne = náhoda. */
    public String potFor = "";
    public String lastPot = "";
    public long lastPotDay = -1, lastPotSum;

    public Room[] rooms = {new Room(Room.ANYONE, 0, 1, 50), new Room(Room.RICH, 20_000, 100, 5_000), new Room(Room.INVITED, 0, 1_000, 50_000), new Room(Room.ANYONE, 0, 10, 100_000)};

    public boolean[] trades = {true, true, true, true, false, false};
    public int loanBps = 1_200;
    public long loanMax = 5_000;
    /** Čo s dlžníkom: exekútor, alebo prevzatie majetku. */
    public boolean takeProperty = true;
    public int pledgeBps = 8_000;
    public int pledgeDays = 7;
    public long barPrice = 6, membership = 500, roomPrice = 60;

    // ---- Dare
    public int dareStakes = 8;
    public int dareBonus = 40;
    /** Kde je Dare: ešte nie je stvorený, je v kasíne, alebo si ho zavolal zakladateľ. */
    public static final int NOWHERE = 0, HOME = 1, WITH = 2;
    /** Prvé dni po príchode je najväčší nával; novinka sa obnoví, keď bol aspoň {@link #MISSED} dní preč. */
    public static final int FRESH = 3, MISSED = 7;
    public int dare = NOWHERE;
    public long dareSince = -1, dareLeft = -1;

    public Map<String, Guest> guests = new LinkedHashMap<>();
    public List<Pledge> pledges = new ArrayList<>();
    public List<Evening> evenings = new ArrayList<>();
    /** Čo zarobili hráči pri stoloch od poslednej uzávierky (podľa hry; kladné = zarobilo kasíno). */
    public long[] live = new long[4];
    public long liveBets;
    /** Posledné čísla rulety, najnovšie prvé. */
    public List<Integer> spins = new ArrayList<>();
    public Map<String, Blackjack.Hand> blackjack = new LinkedHashMap<>();
    public Map<String, Poker.Hand> poker = new LinkedHashMap<>();
    /** Posledné hry hráča, najnovšie prvé. */
    public Map<String, List<Played>> played = new LinkedHashMap<>();

    public record Played(int game, long stake, long won, String note) { }

    public void style(int n) { if (n >= 0 && n < STYLES.length) returns = STYLES[n].clone(); }

    /** Ktoré hotové nastavenie platí; {@code -1} = vlastné. */
    public int style() {
        for (int i = 0; i < STYLES.length; i++) if (java.util.Arrays.equals(returns, STYLES[i])) return i;
        return -1;
    }

    public boolean dare() { return dare == HOME; }

    /** Presunie Dareho a zapamätá si, odkedy je v kasíne. */
    public void dare(int where, long day) {
        if (where == HOME && dare != HOME && (dareSince < 0 || day - dareLeft >= MISSED)) dareSince = day;
        if (dare == HOME && where != HOME) dareLeft = day;
        dare = where;
    }

    /** Dare je tu nový, celé mesto ho chce vidieť. */
    public boolean fresh(long day) { return dare() && day - dareSince < FRESH; }

    public Room room(Section s) { return rooms[s.ordinal()]; }

    public boolean on(Trade t) { return trades[t.ordinal()]; }

    /** Najvyššia stávka v sekcii; s Dare sa stávky zvýšia. */
    public long max(Section s, long day) { return room(s).max * (dare() ? dareStakes : 1); }

    public long min(Section s) { return room(s).min; }

    /** Návratnosť hry pre hosťa v bázických bodoch: nastavenie, šťastie a Dare. Pri pokri je to podiel domu a nemení sa. */
    public int back(Game g, int luck, long day) {
        int own = returns[g.ordinal()];
        return g == Game.POKER ? own : Math.max(0, own + Odds.LUCK * luck + (dare() ? dareBonus : 0));
    }

    public void note(String player, Played p) {
        List<Played> all = played.computeIfAbsent(player, k -> new ArrayList<>());
        all.addFirst(p);
        while (all.size() > 12) all.removeLast();
    }
}
