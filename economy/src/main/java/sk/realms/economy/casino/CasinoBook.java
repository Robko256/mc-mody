package sk.realms.economy.casino;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.random.RandomGenerator;
import sk.realms.economy.casino.CasinoState.Evening;
import sk.realms.economy.casino.CasinoState.Game;
import sk.realms.economy.casino.CasinoState.Guest;
import sk.realms.economy.casino.CasinoState.Played;
import sk.realms.economy.casino.CasinoState.Pledge;
import sk.realms.economy.casino.CasinoState.Room;
import sk.realms.economy.casino.CasinoState.Section;
import sk.realms.economy.casino.CasinoState.Trade;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.core.TxType;

/**
 * Peniaze kasína: žetóny, stávky hráčov, večer hostí z mesta, pôžičky a zálohy. Každý pohyb je zápis v účtovnej knihe; stávku, ktorú by kasa
 * nevedela vyplatiť, stôl neprijme. Večer sa počíta raz za herný deň v dávke.
 */
public final class CasinoBook {
    public static final int EVENINGS = 28, STAFF = 8, WAGE = 240, TAX_PCT = 20, MEMBER_DAYS = 7, DEBT_DAYS = 14;
    /** Koľko si zoberie na večer jeden hosť pri počiatočnej mzde mesta a koľkokrát peniaze otočí. */
    static final int PURSE = 260, TURNS = 9;

    /** Dôvod odmietnutia; kľúč pod {@code realms_economy.casino.no.}. */
    public enum No {
        NONE, CLOSED, SECTION_CLOSED, NEED_WEALTH, NEED_INVITE, NEED_DARE, BANNED, STAKE_LOW, STAKE_HIGH, CHIPS, FUNDS, TILL, NOTHING, PLAYING, NOT_FOUNDER, AMOUNT, NO_BUYER;

        public String key() { return "realms_economy.casino.no." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** Prostredie operácie. */
    public record Ctx(Ledger ledger, long day, long time, RandomGenerator random) {
        long of(String account) { return ledger.balance(account); }

        boolean pay(TxType type, String from, String to, long sum, String memo) {
            return sum == 0 || sum > 0 && ledger.transfer(type, from, to, sum, memo, null, day, time).ok();
        }
    }

    /** Človek z mesta, ktorý môže prísť. {@code share} = koľko z peňazí účtu je jeho a jeho rodín, {@code party} = koľkých ľudí zastupuje. */
    public record Townsman(String id, String name, String account, long share, int party, int rank) { }

    /** Čo sa človeku stalo; svet z toho urobí spomienku. */
    public record Fate(String id, boolean won, boolean home) { }

    private final CasinoState s;

    public CasinoBook(CasinoState state) { s = state; }

    /** Účty kasína; opakované volanie nič nemení. */
    public void open(Ctx c) {
        c.ledger.openAccount(CasinoState.HOUSE, AccountKind.COMPANY, "", "casino.house", c.day);
        c.ledger.openAccount(CasinoState.POT, AccountKind.COMPANY, "", "casino.jackpot", c.day);
        c.ledger.openAccount(CasinoState.TABLE, AccountKind.COMPANY, "", "casino.table", c.day);
    }

    public String chips(Ctx c, String player) {
        String id = CasinoState.chips(player);
        c.ledger.openAccount(id, AccountKind.COMPANY, player, "casino.chips", c.day);
        return id;
    }

    public Guest guest(String id, String name, String account, boolean player) {
        Guest g = s.guests.computeIfAbsent(id, k -> new Guest());
        g.id = id;
        g.name = name;
        g.account = account;
        g.player = player;
        return g;
    }

    private void today(Guest g, long day) {
        if (g.lastDay == day) return;
        g.lastDay = day;
        g.today = 0;
        g.evenings++;
    }

    // ---------------------------------------------------------------- vstup

    /** Smie hráč hrať v sekcii? {@code wealth} = jeho peniaze a majetok. */
    public No enter(Section where, Guest g, long wealth, long day) {
        Room r = s.room(where);
        if (!s.founded) return No.CLOSED;
        if (g.id.equals(s.founder)) return where == Section.ALL_IN && !s.dare() ? No.NEED_DARE : No.NONE;
        if (g.banned) return No.BANNED;
        if (where == Section.ALL_IN && !s.dare()) return No.NEED_DARE;
        if (!r.open) return No.SECTION_CLOSED;
        if (r.who == Room.INVITED && !g.invited) return No.NEED_INVITE;
        if (r.who == Room.RICH && wealth < r.wealth && g.memberUntil < day && !g.invited) return No.NEED_WEALTH;
        return No.NONE;
    }

    public No member(Ctx c, Guest g) {
        if (!s.on(Trade.MEMBERSHIP)) return No.SECTION_CLOSED;
        if (!c.pay(TxType.CASINO_FEE, g.account, CasinoState.HOUSE, s.membership, "member")) return No.FUNDS;
        g.memberUntil = Math.max(c.day, g.memberUntil) + MEMBER_DAYS;
        evening(c.day).members += s.membership;
        return No.NONE;
    }

    // ---------------------------------------------------------------- žetóny

    public No buy(Ctx c, Guest g, long sum) {
        if (sum <= 0) return No.AMOUNT;
        if (g.banned) return No.BANNED;
        return c.pay(TxType.CASINO_CHIPS, g.account, chips(c, g.id), sum, "chips") ? No.NONE : No.FUNDS;
    }

    public No cash(Ctx c, Guest g, long sum) {
        if (sum <= 0) return No.AMOUNT;
        return c.pay(TxType.CASINO_CHIPS, chips(c, g.id), g.account, sum, "cash") ? No.NONE : No.CHIPS;
    }

    // ---------------------------------------------------------------- hry hráča

    private No stake(Ctx c, Guest g, Section where, long stake, long worst) {
        if (stake < s.min(where)) return No.STAKE_LOW;
        if (stake > s.max(where, c.day)) return No.STAKE_HIGH;
        if (c.of(CasinoState.HOUSE) + stake < worst) return No.TILL;
        return change(c, g, stake);
    }

    /** Čo na stávku chýba v žetónoch, zamení sa samo z účtu; na recepciu kvôli tomu nikto chodiť nemusí. */
    private No change(Ctx c, Guest g, long need) {
        long miss = need - c.of(chips(c, g.id));
        return miss <= 0 ? No.NONE : buy(c, g, miss);
    }

    /** Hosť vstal od stola: žetóny sa zmenia späť na peniaze. */
    public void leave(Ctx c, Guest g) {
        long left = c.of(chips(c, g.id));
        if (left > 0) cash(c, g, left);
    }

    private void settle(Ctx c, Guest g, Game game, long stake, long won, String note) {
        today(g, c.day);
        g.today += won - stake;
        g.total += won - stake;
        g.game = game.ordinal();
        s.live[game.ordinal()] += stake - won;
        s.liveBets += stake;
        s.note(g.id, new Played(game.ordinal(), stake, won, note));
    }

    /** Výsledok jedného zatočenia; {@code n} = číslo rulety. */
    public record Spin(No no, int n, long won, Odds.Pull pull, long pot) {
        static Spin no(No n) { return new Spin(n, 0, 0, null, 0); }
    }

    public Spin roulette(Ctx c, Guest g, Section where, int bet, long stake) {
        if (bet < 0 || bet >= Odds.BETS) return Spin.no(No.AMOUNT);
        No no = stake(c, g, where, stake, stake * Odds.pays(bet));
        if (no != No.NONE) return Spin.no(no);
        int n = Odds.spin(bet, s.back(Game.ROULETTE, g.luck, c.day), c.random);
        long won = Odds.wins(bet, n) ? stake * Odds.pays(bet) : 0;
        c.pay(TxType.CASINO_BET, chips(c, g.id), CasinoState.HOUSE, stake, "roulette");
        c.pay(TxType.CASINO_WIN, CasinoState.HOUSE, chips(c, g.id), won, "roulette");
        s.spins.addFirst(n);
        while (s.spins.size() > 8) s.spins.removeLast();
        settle(c, g, Game.ROULETTE, stake, won, Integer.toString(n));
        return new Spin(No.NONE, n, won, null, 0);
    }

    public Spin slots(Ctx c, Guest g, Section where, Odds.Machine m, long stake) {
        No no = stake(c, g, where, stake, stake * m.best());
        if (no != No.NONE) return Spin.no(no);
        Odds.Pull pull = Odds.pull(m, Math.max(0, s.back(Game.SLOTS, g.luck, c.day) - s.potCut), c.random);
        long won = stake * pull.pays(), cut = Math.min(stake, stake * s.potCut / 10_000 + (c.random.nextInt(10_000) < stake * s.potCut % 10_000 ? 1 : 0));
        c.pay(TxType.CASINO_BET, chips(c, g.id), CasinoState.HOUSE, stake, "slots");
        c.pay(TxType.CASINO_WIN, CasinoState.HOUSE, chips(c, g.id), won, "slots");
        c.pay(TxType.CASINO_BET, CasinoState.HOUSE, CasinoState.POT, cut, "jackpot");
        long pot = 0;
        if (full(c) && (s.potFor.equals(g.id) || s.potFor.isEmpty() && c.random.nextInt(50) == 0)) pot = jackpot(c, g, chips(c, g.id));
        settle(c, g, Game.SLOTS, stake, won, note(m, pull));
        return new Spin(No.NONE, 0, won, pull, pot);
    }

    /** Obrázky do histórie: písmeno podľa poradia v {@link Odds#SYMBOLS}. */
    private static String note(Odds.Machine m, Odds.Pull p) {
        StringBuilder out = new StringBuilder();
        for (int i : new int[] {p.a(), p.b(), p.c()}) out.append((char) ('a' + m.symbols[i]));
        return out.toString();
    }

    public boolean full(Ctx c) { return s.potGoal > 0 && c.of(CasinoState.POT) >= s.potGoal; }

    private long jackpot(Ctx c, Guest g, String to) {
        long pot = c.of(CasinoState.POT);
        if (!c.pay(TxType.CASINO_WIN, CasinoState.POT, to, pot, "jackpot")) return 0;
        g.today += pot;
        g.total += pot;
        s.lastPot = g.name;
        s.lastPotDay = c.day;
        s.lastPotSum = pot;
        if (s.potFor.equals(g.id)) s.potFor = "";
        return pot;
    }

    /** Rozdá blackjack; stávka hneď odíde na stôl a kasa k nej odloží najväčšiu možnú výhru. */
    public No deal(Ctx c, Guest g, Section where, long stake) {
        Blackjack.Hand old = s.blackjack.get(g.id);
        if (old != null && !old.over()) return No.PLAYING;
        long extra = stake + stake / 2;
        No no = stake(c, g, where, stake, stake + extra);
        if (no != No.NONE) return no;
        c.ledger.post(TxType.CASINO_BET, List.of(new Leg(chips(c, g.id), CasinoState.TABLE, stake), new Leg(CasinoState.HOUSE, CasinoState.TABLE, extra)), "blackjack", null, c.day, c.time);
        Blackjack.Hand h = Blackjack.deal(stake, s.back(Game.BLACKJACK, g.luck, c.day), where.ordinal(), c.random);
        s.blackjack.put(g.id, h);
        close(c, g, h);
        return No.NONE;
    }

    public No play(Ctx c, Guest g, boolean hit) {
        Blackjack.Hand h = s.blackjack.get(g.id);
        if (h == null || h.over()) return No.NOTHING;
        if (hit) Blackjack.hit(h, c.random);
        else Blackjack.stand(h, c.random);
        close(c, g, h);
        return No.NONE;
    }

    private void close(Ctx c, Guest g, Blackjack.Hand h) {
        if (!h.over()) return;
        long onTable = h.stake * 2 + h.stake / 2, won = h.pays();
        c.pay(TxType.CASINO_WIN, CasinoState.TABLE, chips(c, g.id), won, "blackjack");
        c.pay(TxType.CASINO_BET, CasinoState.TABLE, CasinoState.HOUSE, onTable - won, "blackjack");
        settle(c, g, Game.BLACKJACK, h.stake, won, Blackjack.total(h.mine) + ":" + Blackjack.total(h.dealer));
    }

    /** Posadí hráča k ľuďom z mesta; každý položí na stôl desať jednotiek. */
    public No sit(Ctx c, Guest g, Section where, long unit, List<Poker.Seat> others) {
        Poker.Hand old = s.poker.get(g.id);
        if (old != null && !old.over) return No.PLAYING;
        if (unit < s.min(where)) return No.STAKE_LOW;
        if (unit > s.max(where, c.day)) return No.STAKE_HIGH;
        long cap = unit * Poker.CAP;
        No paid = change(c, g, cap);
        if (paid != No.NONE) return paid;
        List<Poker.Seat> seats = new ArrayList<>();
        Poker.Seat me = new Poker.Seat();
        me.id = g.id;
        me.name = g.name;
        me.account = chips(c, g.id);
        seats.add(me);
        List<Leg> legs = new ArrayList<>(List.of(new Leg(me.account, CasinoState.TABLE, cap)));
        java.util.Map<String, Long> taken = new java.util.HashMap<>();
        for (Poker.Seat o : others) {
            if (seats.size() == 4) break;
            if (c.of(o.account) - taken.getOrDefault(o.account, 0L) < cap) continue;
            taken.merge(o.account, cap, Long::sum);
            seats.add(o);
            legs.add(new Leg(o.account, CasinoState.TABLE, cap));
        }
        if (seats.size() < 2) return No.NOTHING;
        if (!c.ledger.post(TxType.CASINO_BET, legs, "poker", null, c.day, c.time).ok()) return No.FUNDS;
        s.poker.put(g.id, Poker.deal(seats, unit, g.luck, where.ordinal(), c.random));
        return No.NONE;
    }

    /** {@code move}: 0 zložiť, 1 dorovnať alebo nechať, 2 zvýšiť. */
    public No poker(Ctx c, Guest g, int move) {
        Poker.Hand h = s.poker.get(g.id);
        if (h == null || h.over) return No.NOTHING;
        if (move == 0) Poker.fold(h, c.random);
        else if (move == 1) Poker.call(h, c.random);
        else Poker.raise(h, c.random);
        if (!h.over) return No.NONE;
        long rake = h.pot() * s.returns[Game.POKER.ordinal()] / 10_000;
        long[] back = Poker.shares(h, rake);
        List<Leg> legs = new ArrayList<>();
        for (int i = 0; i < back.length; i++) if (back[i] > 0) legs.add(new Leg(CasinoState.TABLE, h.seats.get(i).account, back[i]));
        if (rake > 0) legs.add(new Leg(CasinoState.TABLE, CasinoState.HOUSE, rake));
        c.ledger.post(TxType.CASINO_WIN, legs, "poker", null, c.day, c.time);
        long in = h.seats.getFirst().in, won = back[0] - (h.cap - in);
        settle(c, g, Game.POKER, in, won, "");
        // Kasíno pri pokri zarobí len podiel z banku, nie prehru hráča.
        s.live[Game.POKER.ordinal()] += rake - (in - won);
        return No.NONE;
    }

    // ---------------------------------------------------------------- majetok na recepcii

    public long offer(long value) { return value * s.pledgeBps / 10_000; }

    /** Zapíše zálohu a dá za ňu žetóny; vec samu do úschovy presunie volajúci až po úspechu. */
    public No pledge(Ctx c, Guest g, int kind, String ref, String name, long units, long value) {
        if (!s.on(Trade.PROPERTY)) return No.SECTION_CLOSED;
        long paid = offer(value);
        if (paid <= 0) return No.AMOUNT;
        if (!c.pay(TxType.CASINO_PLEDGE, CasinoState.HOUSE, g.player ? chips(c, g.id) : g.account, paid, "pledge")) return No.TILL;
        Pledge p = new Pledge();
        p.id = s.nextId++;
        p.kind = kind;
        p.ref = ref;
        p.name = name;
        p.units = units;
        p.value = value;
        p.paid = paid;
        p.day = c.day;
        p.until = c.day + s.pledgeDays;
        p.owner = g.id;
        p.ownerName = g.name;
        p.account = g.account;
        s.pledges.add(p);
        return No.NONE;
    }

    /** Vykúpenie za rovnakú sumu, kým beží lehota. */
    public No redeem(Ctx c, Pledge p) {
        if (p.kept) return No.NOTHING;
        if (!c.pay(TxType.CASINO_PLEDGE, p.account, CasinoState.HOUSE, p.paid, "redeem")) return No.FUNDS;
        s.pledges.remove(p);
        return No.NONE;
    }

    /** Zakladateľ predá prepadnutý dom: kúpi ho najbohatšia skupina mesta za plnú hodnotu. */
    public No sell(Ctx c, Pledge p, String buyer) {
        if (!p.kept || p.kind != Pledge.HOME) return No.NOTHING;
        if (!c.pay(TxType.CASINO_PLEDGE, buyer, CasinoState.HOUSE, p.value, "home sold")) return No.FUNDS;
        s.pledges.remove(p);
        return No.NONE;
    }

    /** Pôžička hosťovi priamo od zakladateľa. */
    public No lend(Ctx c, Guest g, long sum) {
        if (sum <= 0) return No.AMOUNT;
        if (!c.pay(TxType.CASINO_LOAN, CasinoState.HOUSE, g.player ? chips(c, g.id) : g.account, sum, "loan")) return No.TILL;
        if (g.debt == 0) g.debtSince = c.day;
        g.debt += sum + sum * s.loanBps / 10_000;
        return No.NONE;
    }

    /** Hráč spláca zo svojho účtu. */
    public No repay(Ctx c, Guest g, long sum) {
        long pay = Math.min(sum, g.debt);
        if (pay <= 0) return No.NOTHING;
        if (!c.pay(TxType.CASINO_LOAN, g.account, CasinoState.HOUSE, pay, "repay")) return No.FUNDS;
        g.debt -= pay;
        return No.NONE;
    }

    /** Najväčšia výhra, ktorá môže pri dnešných stávkach padnúť naraz (číslo v rulete v spoločnej sále a vo VIP). */
    public long biggest(long day) { return s.max(Section.VIP, day) * 35 / 5; }

    // ---------------------------------------------------------------- večer

    private Evening evening(long day) {
        if (!s.evenings.isEmpty() && s.evenings.getLast().day == day) return s.evenings.getLast();
        Evening e = new Evening();
        e.day = day;
        s.evenings.add(e);
        while (s.evenings.size() > EVENINGS) s.evenings.removeFirst();
        return e;
    }

    /** Čo večer spraví so šťastím človeka: návratnosť 97 % chuť takmer nemení, 60 % ho odradí. */
    static int target(double back) { return (int) Math.max(0, Math.min(100, 100 - (100 - back * 100) * 2.2)); }

    /**
     * Jeden večer hostí z mesta za deň {@code c.day}. Peniaze berú z účtov svojich domácností; čo prehrajú, je v kase.
     *
     * @param workers účty, ktorým idú mzdy personálu, {@code city} dostane daň z hier
     */
    /** O koľko percent menej ochoty prísť majú dnes hostia (kázne proti kasínu). */
    public int shunned;

    public List<Fate> night(Ctx c, List<Townsman> town, List<String> workers, String city) {
        List<Fate> fates = new ArrayList<>();
        if (!s.founded || s.lastDay >= c.day) return fates;
        s.lastDay = c.day;
        open(c);
        boolean dare = s.dare();
        Random r = new Random(s.seed * 31 + c.day * 7_919);
        Evening e = evening(c.day);
        e.dare = dare;
        for (Room room : s.rooms) {
            room.guests = 0;
            room.earned = 0;
        }
        long start = c.of(CasinoState.HOUSE);
        List<Guest> came = new ArrayList<>();
        for (Townsman t : town) {
            Guest g = guest(t.id, t.name, t.account, false);
            g.rich = t.rank >= 2;
            debts(c, g, t, e, r);
            // Kto sa nahneval, po čase to skúsi znova; vykázaný nikdy.
            if (g.banned || !dare && r.nextInt(100) >= g.will * (100 - shunned) / 100) {
                if (g.will < 45) g.will += 2;
                continue;
            }
            came.add(g);
            visit(c, g, t, e, dare, r, fates);
        }
        if (full(c)) {
            Guest lucky = s.potFor.isEmpty() ? came.isEmpty() ? null : came.get(r.nextInt(came.size())) : s.guests.get(s.potFor);
            if (lucky != null && !lucky.player) {
                jackpot(c, lucky, lucky.account);
                lucky.will = 100;
                for (Guest g : came) g.will = Math.min(100, g.will + 6);
                fates.add(new Fate(lucky.id, true, false));
            }
        }
        for (int i = 0; i < 4; i++) {
            e.games[i] += s.live[i];
            s.live[i] = 0;
        }
        e.bets += s.liveBets;
        s.liveBets = 0;
        pledges(c, e, r);
        players(c);
        long won = e.games[0] + e.games[1] + e.games[2] + e.games[3];
        if (won > 0 && c.pay(TxType.CASINO_FEE, CasinoState.HOUSE, city, won * TAX_PCT / 100, "tax")) e.tax = won * TAX_PCT / 100;
        if (!workers.isEmpty()) for (int i = 0; i < STAFF; i++) if (c.pay(TxType.WAGE, CasinoState.HOUSE, workers.get(i % workers.size()), PriceLevel.live(WAGE), "casino wage")) e.wages += PriceLevel.live(WAGE);
        e.profit = won + e.bar + e.rooms + e.members + e.interest + e.rent - e.wages - e.tax;
        e.why = why(e, start);
        return fates;
    }

    private String why(Evening e, long till) {
        if (e.guests == 0) return "empty";
        if (till < 1_000) return "till";
        if (e.dare) return "dare";
        int worst = 0;
        for (int i = 1; i < 4; i++) if (e.games[i] < e.games[worst]) worst = i;
        if (e.games[worst] < 0) return "lucky_" + Game.values()[worst].name().toLowerCase(java.util.Locale.ROOT);
        int back = s.returns[Game.SLOTS.ordinal()];
        return Plain.people(back) <= 1 ? "greedy" : e.profit < 0 ? "wages" : "good";
    }

    private void visit(Ctx c, Guest g, Townsman t, Evening e, boolean dare, Random r, List<Fate> fates) {
        boolean magnate = t.rank == 3;
        Section where = dare && s.room(Section.ALL_IN).open && r.nextInt(100) < 40 ? Section.ALL_IN : g.invited && s.room(Section.SALON).open ? Section.SALON
                : g.rich && s.room(Section.VIP).open && s.room(Section.VIP).who != Room.INVITED ? Section.VIP : Section.HALL;
        if (!s.room(where).open) return;
        today(g, c.day);
        int party = Math.max(1, dare ? t.party * (s.fresh(c.day) ? 3 : 2) : t.party);
        e.guests += party;
        s.room(where).guests += party;
        long purse = magnate ? Math.min(PriceLevel.live(8_000), t.share / 50) : PriceLevel.live(PURSE) * party * new int[] {1, 2, 5}[Math.min(2, t.rank)] / 2;
        purse = Math.min(purse * (dare ? s.dareStakes : 1) / (dare ? 3 : 1), t.share * (!dare ? 4 : s.fresh(c.day) ? 15 : 6) / 100);
        if (where == Section.VIP && s.on(Trade.MEMBERSHIP) && g.memberUntil < c.day && c.pay(TxType.CASINO_FEE, t.account, CasinoState.HOUSE, s.membership, "member")) {
            g.memberUntil = c.day + MEMBER_DAYS;
            e.members += s.membership;
        }
        if (s.on(Trade.BAR)) {
            long bill = s.barPrice * party;
            if (c.pay(TxType.CASINO_FEE, t.account, CasinoState.HOUSE, bill, "bar")) e.bar += bill;
        }
        if (s.on(Trade.ROOMS) && where != Section.HALL && r.nextInt(100) < 35 && c.pay(TxType.CASINO_FEE, t.account, CasinoState.HOUSE, s.roomPrice, "room")) e.rooms += s.roomPrice;
        Game game = where == Section.SALON ? r.nextBoolean() ? Game.POKER : Game.BLACKJACK : where == Section.ALL_IN ? Game.ROULETTE : Game.values()[Math.floorMod(t.id.hashCode() + (r.nextInt(4) == 0 ? r.nextInt(4) : 0), 4)];
        g.game = game.ordinal();
        long before = g.today;
        double back = play(c, g, t.account, game, where, purse, party, e, r);
        long lost = before - g.today;
        if (lost * 10 >= purse * 7 && purse > 0 && (dare || g.will >= 65)) more(c, g, t, game, where, purse, party, e, dare, r, fates);
        // Počas Dare prehra nikomu neprekáža.
        int goal = target(back) + (lost < 0 ? 12 : 0);
        if (!dare || goal > g.will) g.will = Math.max(0, Math.min(100, g.will + (goal - g.will) * 3 / 10));
        if (lost < -purse * 2) fates.add(new Fate(g.id, true, false));
        else if (!dare && lost * 10 > purse * 9 && purse > 0) fates.add(new Fate(g.id, false, false));
    }

    /** Hosť prehrá alebo vyhrá večer; vráti návratnosť, ktorú pocítil. */
    private double play(Ctx c, Guest g, String account, Game game, Section where, long purse, int party, Evening e, Random r) {
        if (purse <= 0) return .95;
        long bets = purse * TURNS;
        int own = s.back(game, g.luck, c.day);
        double back = game == Game.POKER ? 1 - own / 10_000.0 : own / 10_000.0, swing = game == Game.POKER ? 0 : (game == Game.SLOTS ? .6 : .5) * purse / Math.sqrt(party);
        // Prehrať sa dá len to, čo si priniesol; aby bol priemer presný, aj bežná výhra má rovnaký strop. Jeden z dvadsiatich trafí niečo veľké.
        long house = Math.round(Math.max(-purse, Math.min(purse, bets * (1 - back) + (swing == 0 ? 0 : r.nextGaussian() * swing + purse * .1))));
        if (swing > 0 && r.nextInt(20) == 0) house -= purse * 2;
        house = Math.max(-c.of(CasinoState.HOUSE) / 5, house);
        String memo = game.name().toLowerCase(java.util.Locale.ROOT);
        if (!(house >= 0 ? c.pay(TxType.CASINO_BET, account, CasinoState.HOUSE, house, memo) : c.pay(TxType.CASINO_WIN, CasinoState.HOUSE, account, -house, memo))) return back;
        e.bets += bets;
        long cut = game == Game.SLOTS ? Math.min(bets * s.potCut / 10_000, c.of(CasinoState.HOUSE)) : 0;
        c.pay(TxType.CASINO_BET, CasinoState.HOUSE, CasinoState.POT, cut, "jackpot");
        e.pot += cut;
        e.games[game.ordinal()] += house - cut;
        s.room(where).earned += house - cut;
        g.today -= house;
        g.total -= house;
        return back;
    }

    /** Kto prehral, čo si priniesol, a chce hrať ďalej: požičia si, alebo na recepcii nechá dom. */
    private void more(Ctx c, Guest g, Townsman t, Game game, Section where, long purse, int party, Evening e, boolean dare, Random r, List<Fate> fates) {
        if (s.on(Trade.PROPERTY) && !g.homeless && t.rank < 3 && r.nextInt(100) < (s.fresh(c.day) ? 25 : 6)) {
            long value = PriceLevel.live(new long[] {6_000, 14_000, 32_000}[Math.min(2, t.rank)]);
            if (c.of(CasinoState.HOUSE) > value * 2 && pledge(c, g, Pledge.HOME, g.id, "", 1, value) == No.NONE) {
                g.homeless = true;
                fates.add(new Fate(g.id, false, true));
                play(c, g, t.account, game, where, offer(value), 1, e, r);
                return;
            }
        }
        if (!s.on(Trade.LOANS) || g.debt > 0) return;
        long sum = Math.min(s.loanMax, purse);
        if (sum > 0 && lend(c, g, sum) == No.NONE) play(c, g, t.account, game, where, sum, party, e, r);
    }

    /** Splátky a čo s tým, kto dlho nespláca. */
    private void debts(Ctx c, Guest g, Townsman t, Evening e, Random r) {
        if (g.debt <= 0) return;
        if (s.on(Trade.SECRETS) && !g.secret && r.nextInt(100) < 15) {
            g.secret = true;
            g.debt = 0;
            return;
        }
        long pay = Math.min(g.debt, Math.max(g.debt / 5, Math.min(g.debt, 20)));
        if (pay <= t.share / 20 && repay(c, g, pay) == No.NONE) {
            e.interest += pay * s.loanBps / (10_000 + s.loanBps);
            return;
        }
        if (c.day - g.debtSince < DEBT_DAYS) return;
        if (s.takeProperty && !g.homeless) {
            Pledge p = new Pledge();
            p.id = s.nextId++;
            p.kind = Pledge.HOME;
            p.ref = p.owner = g.id;
            p.ownerName = g.name;
            p.account = g.account;
            p.value = PriceLevel.live(new long[] {6_000, 14_000, 32_000, 32_000}[t.rank]);
            p.paid = g.debt;
            p.day = p.until = c.day;
            p.kept = true;
            s.pledges.add(p);
            g.homeless = true;
            g.debt = 0;
        } else if (!s.takeProperty) {
            // Exekútor vezme, čo na účte nájde, zvyšok sa odpíše.
            repay(c, g, Math.min(g.debt, t.share / 2));
            g.debt = 0;
        }
    }

    /** Hráč, ktorý po lehote dlh nesplatil: exekútor berie z účtu, čo na ňom je, najviac po výšku dlhu. */
    private void players(Ctx c) {
        for (Guest g : s.guests.values()) if (g.player && g.debt > 0 && c.day - g.debtSince >= DEBT_DAYS) repay(c, g, Math.min(g.debt, Math.max(0, c.of(g.account))));
    }

    /** Lehoty záloh a nájom z prepadnutých domov. */
    private void pledges(Ctx c, Evening e, Random r) {
        for (Pledge p : List.copyOf(s.pledges)) {
            Guest g = s.guests.get(p.owner);
            boolean player = g != null && g.player;
            if (!p.kept && !player && p.until - c.day <= 2 && r.nextInt(100) < 15 && c.of(p.account) > p.paid * 20 && redeem(c, p) == No.NONE) {
                if (g != null) g.homeless = false;
                continue;
            }
            if (!p.kept && c.day > p.until) p.kept = true;
            long rent = p.value * 4 / 1_000;
            if (p.kept && p.kind == Pledge.HOME && c.pay(TxType.CASINO_PLEDGE, p.account, CasinoState.HOUSE, rent, "rent")) e.rent += rent;
        }
    }
}
