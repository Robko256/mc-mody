package sk.realms.economy.casino;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Blackjack: krupiér ťahá, kým nemá aspoň 17, 21 z prvých dvoch kariet platí 150 % stávky. Karty sa miešajú po každom ťahu, takže sa
 * nedajú počítať. Karta = hodnota (0 dvojka až 12 eso) × 4 + farba. Výhoda domu pri najlepšej hre je 2,42 % (art/economy/kasino/oko.py).
 */
public final class Blackjack {
    /** Návratnosť pri poctivých kartách; o rozdiel oproti nej sa občas prehrá ťah krupiéra znova. */
    public static final int FAIR = 9_758;
    /** O koľko bázických bodov posunie návratnosť, keby sa ťah krupiéra opravil vždy (merané simuláciou v teste). */
    static final double UP = 6_300, DOWN = 7_400;

    public enum Phase { PLAY, WIN, NATURAL, PUSH, LOSE, BUST }

    public static final class Hand {
        public List<Integer> mine = new ArrayList<>(), dealer = new ArrayList<>();
        public long stake;
        public int back = FAIR;
        public Phase phase = Phase.PLAY;
        public int section;

        public boolean over() { return phase != Phase.PLAY; }

        /** Koľko hráč dostane naspäť aj so stávkou. */
        public long pays() {
            return switch (phase) {
                case WIN -> stake * 2;
                case NATURAL -> stake * 2 + stake / 2;
                case PUSH -> stake;
                default -> 0;
            };
        }
    }

    private Blackjack() {
    }

    static int card(RandomGenerator r) { return r.nextInt(52); }

    private static int points(int card) {
        int v = card / 4 + 2;
        return v == 14 ? 11 : Math.min(10, v);
    }

    public static int total(List<Integer> cards) {
        int sum = 0, aces = 0;
        for (int c : cards) {
            sum += points(c);
            if (points(c) == 11) aces++;
        }
        while (sum > 21 && aces-- > 0) sum -= 10;
        return sum;
    }

    private static boolean natural(List<Integer> cards) { return cards.size() == 2 && total(cards) == 21; }

    public static Hand deal(long stake, int back, int section, RandomGenerator r) {
        Hand h = new Hand();
        h.stake = stake;
        h.back = back;
        h.section = section;
        h.mine.add(card(r));
        h.mine.add(card(r));
        h.dealer.add(card(r));
        h.dealer.add(card(r));
        if (natural(h.mine)) h.phase = natural(h.dealer) ? Phase.PUSH : Phase.NATURAL;
        else if (natural(h.dealer)) h.phase = Phase.LOSE;
        return h;
    }

    public static void hit(Hand h, RandomGenerator r) {
        if (h.over()) return;
        h.mine.add(card(r));
        if (total(h.mine) > 21) h.phase = Phase.BUST;
        else if (total(h.mine) == 21) stand(h, r);
    }

    public static void stand(Hand h, RandomGenerator r) {
        if (h.over()) return;
        play(h, r);
        double off = h.back - FAIR, fix = Math.min(1, Math.abs(off) / (off > 0 ? UP : DOWN));
        if (r.nextDouble() < fix) {
            Phase want = off > 0 ? Phase.WIN : Phase.LOSE;
            for (int i = 0; i < 200 && h.phase != want; i++) play(h, r);
        }
    }

    /** Krupiér otočí druhú kartu a ťahá do 17. */
    private static void play(Hand h, RandomGenerator r) {
        int up = h.dealer.getFirst();
        do {
            h.dealer.clear();
            h.dealer.add(up);
            h.dealer.add(card(r));
        } while (natural(h.dealer));
        while (total(h.dealer) < 17) h.dealer.add(card(r));
        int me = total(h.mine), he = total(h.dealer);
        h.phase = he > 21 || me > he ? Phase.WIN : me == he ? Phase.PUSH : Phase.LOSE;
    }

    /** Šanca v %, že ďalšia karta prekročí 21. */
    public static double busts(List<Integer> cards) {
        int n = 0;
        for (int v = 0; v < 13; v++) {
            List<Integer> next = new ArrayList<>(cards);
            next.add(v * 4);
            if (total(next) > 21) n++;
        }
        return n * 100 / 13.0;
    }

    /** Koľko zo 100 hier vyhrá hráč, keď teraz stojí; presný výpočet proti odkrytej karte krupiéra. */
    public static double stands(List<Integer> cards, int up) {
        double[] end = new double[23];
        int hard = points(up) == 11 ? 1 : 0;
        double sum = 0;
        for (int v = 0; v < 13; v++) {
            int p = points(v * 4);
            if (p + points(up) == 21) continue;
            sum += 1 / 13.0;
            draw(points(up) + p, hard + (p == 11 ? 1 : 0), 1 / 13.0, end);
        }
        int me = total(cards);
        double win = end[22];
        for (int i = 17; i < me && i <= 21; i++) win += end[i];
        return win / sum * 100;
    }

    private static void draw(int total, int aces, double p, double[] end) {
        while (total > 21 && aces > 0) {
            total -= 10;
            aces--;
        }
        if (total >= 17) {
            end[Math.min(22, total)] += p;
            return;
        }
        for (int v = 0; v < 13; v++) draw(total + points(v * 4), aces + (points(v * 4) == 11 ? 1 : 0), p / 13, end);
    }
}
