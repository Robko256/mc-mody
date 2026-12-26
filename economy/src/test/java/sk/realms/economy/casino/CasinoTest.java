package sk.realms.economy.casino;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import sk.realms.economy.casino.CasinoBook.No;
import sk.realms.economy.casino.CasinoBook.Townsman;
import sk.realms.economy.casino.CasinoState.Game;
import sk.realms.economy.casino.CasinoState.Section;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;

class CasinoTest {
    private static final String ME = "00000000-0000-0000-0000-000000000001";

    private static final class World {
        final CasinoState s = new CasinoState();
        final CasinoBook book = new CasinoBook(s);
        final Ledger ledger = new Ledger();
        final Random r = new Random(5);
        final List<Townsman> town = new ArrayList<>();
        CasinoState.Guest me;

        World() {
            s.founded = true;
            s.founder = "boss";
            book.open(at(0));
            ledger.openAccount("city", AccountKind.CITY, "", "city", 0);
            give(CasinoState.HOUSE, 84_000);
            me = book.guest(ME, "Hráč", "player:" + ME, true);
            give(me.account, 1_000_000);
            for (int i = 0; i < 40; i++) {
                give("household:" + i % 12, 20_000);
                town.add(new Townsman("p" + i, "Človek " + i, "household:" + i % 12, 20_000, 1, i % 10 == 0 ? 2 : i % 3 == 0 ? 0 : 1));
            }
        }

        void give(String account, long sum) {
            ledger.openAccount(account, AccountKind.HOUSEHOLD, "", account, 0);
            assertTrue(ledger.transfer(TxType.OPERATOR, Ledger.ISSUANCE, account, sum, "", null, 0, 0).ok());
        }

        CasinoBook.Ctx at(long day) { return new CasinoBook.Ctx(ledger, day, day * 24_000, r); }

        void night(long day) { book.night(at(day), town, List.of("household:0", "household:1"), "city"); }
    }

    @Test
    void rouletteReturnsWhatTheFounderSet() {
        Random r = new Random(1);
        for (int back : new int[] {6_000, 9_730, 9_930, 10_300}) {
            for (int bet : new int[] {Odds.RED, 17}) {
                double sum = 0;
                int n = 1_500_000;
                for (int i = 0; i < n; i++) sum += Odds.wins(bet, Odds.spin(bet, back, r)) ? Odds.pays(bet) : 0;
                assertEquals(back / 10_000.0, sum / n, bet == 17 ? .025 : .004);
            }
        }
        assertEquals(48.65, Odds.chance(Odds.RED, 9_730) * 100, .001);
        assertEquals(49.65, Odds.chance(Odds.RED, 9_730 + Odds.LUCK) * 100, .001);
        assertFalse(Odds.wins(Odds.EVEN, 0) || Odds.wins(Odds.BLACK, 0) || Odds.wins(Odds.LOW, 0));
    }

    @Test
    void slotsReturnWhatTheFounderSet() {
        Random r = new Random(2);
        for (int back : new int[] {5_500, 8_700, 10_300}) {
            for (Odds.Machine m : Odds.Machine.values()) {
                double sum = 0;
                for (int i = 0; i < 4_000_000; i++) sum += Odds.pull(m, back, r).pays();
                assertEquals(back / 10_000.0, sum / 4_000_000, m == Odds.Machine.SLOTS_GRAPE ? .04 : .025, m.name());
            }
        }
        assertEquals(1_250, Odds.lasts(9_200));
    }

    /** Základná stratégia proti nekonečnému balíčku dá 97,58 %; nastavenie a šťastie ju posunú o toľko, koľko sľubujú. */
    @Test
    void blackjackReturnsWhatTheFounderSet() {
        Random r = new Random(3);
        for (int back : new int[] {Blackjack.FAIR, Blackjack.FAIR + 200, Blackjack.FAIR - 200, 9_000, 10_300}) {
            double sum = 0;
            int n = 1_500_000;
            for (int i = 0; i < n; i++) {
                Blackjack.Hand h = Blackjack.deal(2, back, 0, r);
                while (!h.over()) if (hits(h)) Blackjack.hit(h, r); else Blackjack.stand(h, r);
                sum += h.pays() / 2.0;
            }
            System.out.printf("blackjack %d -> %.2f%n", back, sum / n * 100);
            assertEquals(back / 10_000.0, sum / n, .006);
        }
        assertEquals(61.5, Blackjack.busts(List.of(9 * 4, 4 * 4)), .1);
        assertEquals(23, Blackjack.stands(List.of(7 * 4, 5 * 4 + 1), 11 * 4), 1);
    }

    private static boolean hits(Blackjack.Hand h) {
        int me = Blackjack.total(h.mine), up = Blackjack.total(h.dealer.subList(0, 1));
        int hard = 0;
        for (int c : h.mine) hard += c / 4 == 12 ? 1 : Math.min(10, c / 4 + 2);
        if (hard < me) return me < 18 || me == 18 && up >= 9;
        return me < 12 || me == 12 && (up < 4 || up > 6) || me < 17 && up >= 7;
    }

    private static int card(String c) { return "23456789TJQKA".indexOf(c.charAt(0)) * 4 + "cdhs".indexOf(c.charAt(1)); }

    private static long rank(String cards) { return Poker.rank(java.util.Arrays.stream(cards.split(" ")).map(CasinoTest::card).toList()); }

    @Test
    void pokerHandsRankInOrder() {
        String[] up = {"2c 4d 7h 9s Jc Kd 3h", "2c 2d 7h 9s Jc Kd 3h", "2c 2d 7h 7s Jc Kd 3h", "2c 2d 2h 9s Jc Kd 3h", "Ac 2d 3h 4s 5c Kd 9h", "6c 2d 3h 4s 5c Kd 9h", "2c 4c 7c 9c Jc Kd 3h",
                "2c 2d 2h 9s 9c Kd 3h", "2c 2d 2h 2s Jc Kd 3h", "2c 3c 4c 5c 6c Kd 3h", "Tc Jc Qc Kc Ac Kd 3h"};
        int[] kind = {0, 1, 2, 3, 4, 4, 5, 6, 7, 8, 8};
        for (int i = 0; i < up.length; i++) {
            assertEquals(kind[i], Poker.kind(rank(up[i])), up[i]);
            if (i > 0) assertTrue(rank(up[i]) > rank(up[i - 1]), up[i]);
        }
        assertTrue(rank("Ac Ad Kh 9s 4c 3d 2h") > rank("Ac Ad Qh Js 4c 3d 2h"));
        assertEquals(rank("Ac Ad Kh Ks 9c 9d 2h"), rank("Ac Ad Kh Ks 9c 8d 7h"));
    }

    @Test
    void pokerPaysExactlyWhatIsOnTheTable() {
        World w = new World();
        w.book.buy(w.at(1), w.me, 200_000);
        long all = w.ledger.balance(CasinoState.HOUSE), won = 0;
        for (int n = 0; n < 400; n++) {
            List<Poker.Seat> others = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                Poker.Seat o = new Poker.Seat();
                o.account = "household:" + i;
                o.bluff = 30 * i;
                others.add(o);
            }
            assertEquals(No.NONE, w.book.sit(w.at(1), w.me, Section.HALL, 5, others));
            Poker.Hand h = w.s.poker.get(ME);
            for (int i = 0; !h.over; i++) {
                assertTrue(i < 60, "hra sa zasekla");
                assertEquals(No.NONE, w.book.poker(w.at(1), w.me, w.r.nextInt(12) == 0 ? 0 : w.r.nextInt(4) == 0 && h.raise() > 0 ? 2 : 1));
            }
            assertEquals(0, w.ledger.balance(CasinoState.TABLE));
            assertTrue(h.seats.stream().allMatch(s -> s.in <= h.cap));
        }
        assertTrue(w.ledger.balance(CasinoState.HOUSE) > all, "dom si nevzal podiel");
        assertEquals(0, w.ledger.checksum());
    }

    @Test
    void tillMustCoverTheWin() {
        World w = new World();
        w.book.buy(w.at(1), w.me, 900_000);
        w.me.invited = true;
        assertEquals(No.STAKE_HIGH, w.book.roulette(w.at(1), w.me, Section.HALL, 7, 51).no());
        assertEquals(No.TILL, w.book.roulette(w.at(1), w.me, Section.SALON, 7, 5_000).no());
        assertEquals(No.NONE, w.book.roulette(w.at(1), w.me, Section.SALON, Odds.RED, 5_000).no());
        assertEquals(No.NEED_DARE, w.book.enter(Section.ALL_IN, w.me, 0, 1));
        w.s.dare(CasinoState.HOME, 1);
        assertEquals(No.NONE, w.book.enter(Section.ALL_IN, w.me, 0, 1));
        w.me.invited = false;
        assertEquals(No.NEED_WEALTH, w.book.enter(Section.VIP, w.me, 100, 1));
        assertEquals(No.NONE, w.book.member(w.at(1), w.me));
        assertEquals(No.NONE, w.book.enter(Section.VIP, w.me, 100, 1));
        assertEquals(0, w.ledger.checksum());
    }

    @Test
    void jackpotGoesToTheChosenOne() {
        World w = new World();
        w.book.buy(w.at(1), w.me, 1_000);
        w.give(CasinoState.POT, 60_000);
        w.s.potFor = ME;
        assertEquals(true, w.book.slots(w.at(1), w.me, Section.HALL, Odds.Machine.SLOTS, 10).pot() >= 60_000);
        assertEquals("", w.s.potFor);
        assertEquals(0, w.ledger.balance(CasinoState.POT));
    }

    @Test
    void pledgeIsRedeemedOrLost() {
        World w = new World();
        assertEquals(No.NONE, w.book.pledge(w.at(1), w.me, CasinoState.Pledge.SHARES, "x", "Mlyny", 10, 10_000));
        assertEquals(8_000, w.ledger.balance(CasinoState.chips(ME)));
        CasinoState.Pledge p = w.s.pledges.getFirst();
        w.night(8);
        assertFalse(p.kept);
        w.night(9);
        assertTrue(p.kept);
        assertEquals(No.NOTHING, w.book.redeem(w.at(9), p));
    }

    private static long[] run(int slots, int from, int days, boolean dare) {
        World w = new World();
        w.s.returns[Game.SLOTS.ordinal()] = slots;
        w.s.returns[Game.ROULETTE.ordinal()] = Math.min(9_730, slots + 500);
        w.s.returns[Game.BLACKJACK.ordinal()] = Math.min(9_758, slots + 500);
        long profit = 0, guests = 0, bets = 0, games = 0;
        for (int d = 1; d <= from + days; d++) {
            if (dare && d > from) w.s.dare(CasinoState.HOME, d);
            w.night(d);
            if (d <= from) continue;
            CasinoState.Evening e = w.s.evenings.getLast();
            profit += e.profit;
            guests += e.guests;
            bets += e.bets;
            for (long g : e.games) games += g;
        }
        assertEquals(0, w.ledger.checksum());
        long[] out = {games / days, guests / days, bets / days, profit / days};
        System.out.printf("automaty %d dare %s: hry %d, hostia %d, stávky %d, zisk %d%n", slots, dare, out[0], out[1], out[2], out[3]);
        return out;
    }

    /** Lakomé kasíno vyprázdni sálu, Dare zarobí viac aj s lepšou šancou pre hostí a prehra vtedy nikoho neodradí. */
    @Test
    void peopleReactToTheReturns() {
        long[] fair = run(9_200, 7, 20, false), greedy = run(6_000, 20, 10, false), dare = run(9_200, 7, 5, true);
        assertTrue(fair[1] >= 25 && fair[1] <= 40, "hostí " + fair[1]);
        assertTrue(greedy[1] < fair[1] * 6 / 10, "lakomé kasíno má stále hostí " + greedy[1]);
        assertTrue(dare[0] > fair[0] * 4, "Dare zarobil " + dare[0] + " proti " + fair[0]);
        assertTrue(dare[1] > fair[1] * 2);
    }

    @Test
    void percentsSpeakPlainly() {
        assertEquals("of_100", Plain.chance(48.65, 0).key());
        assertEquals(49L, Plain.chance(48.65, 0).args().getFirst());
        assertEquals("coin_less", Plain.chance(48.65, 0).like());
        assertEquals(List.of(27L), Plain.cost(9_730, 9_730).args());
        assertEquals(List.of("92", "8"), Plain.back(Game.SLOTS, 9_200).args());
        assertEquals("vegas", Plain.back(Game.SLOTS, 9_200).like());
        assertTrue(Plain.back(Game.SLOTS, 10_300).warn());
        assertEquals("lottery", Plain.back(Game.SLOTS, 6_000).like());
    }
}
