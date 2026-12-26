package sk.realms.economy.casino;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Texas hold'em proti ľuďom z mesta. Každý dá na stôl rovnakú sumu, viac v jednej hre prehrať nemôže. Dom hrá len ako krupiér a vezme
 * si podiel z banku. Ľudia hrajú podľa sily karát a blafujú podľa povahy; cudzie karty nevidia.
 */
public final class Poker {
    /** Koľko jednotiek stávky si každý prinesie na stôl. */
    public static final int CAP = 10;
    private static final int RAISES = 3, SAMPLES = 90;

    public static final class Seat {
        public String id = "", name = "", account = "";
        public List<Integer> cards = new ArrayList<>();
        /** Koľko už dal do banku a koľko v tomto kole. */
        public long in, street;
        public boolean folded, acted;
        public int bluff;
        /** Posledný ťah: kľúč slova a suma. */
        public String did = "";
        public long sum;
    }

    public static final class Hand {
        public List<Seat> seats = new ArrayList<>();
        public List<Integer> board = new ArrayList<>();
        public List<Integer> deck = new ArrayList<>();
        public long unit, cap;
        public int raises, turn, luck, section;
        public boolean over, shown;
        public List<Integer> winners = new ArrayList<>();

        public long pot() { return seats.stream().mapToLong(s -> s.in).sum(); }

        public long top() { return seats.stream().mapToLong(s -> s.street).max().orElse(0); }

        public long call() { return Math.max(0, top() - seats.getFirst().street); }

        /** O koľko sa dá zvýšiť; 0 = už sa nedá. */
        public long raise() { return raises >= RAISES ? 0 : Math.max(0, Math.min(unit * 2, cap - seats.getFirst().in - call())); }
    }

    private Poker() {
    }

    /** Prvý sedí hráč; každý hneď vloží jednu jednotku. */
    public static Hand deal(List<Seat> seats, long unit, int luck, int section, RandomGenerator r) {
        Hand h = new Hand();
        h.seats.addAll(seats);
        h.unit = unit;
        h.cap = unit * CAP;
        h.luck = luck;
        h.section = section;
        for (int i = 0; i < 52; i++) h.deck.add(i);
        for (int i = 51; i > 0; i--) {
            int j = r.nextInt(i + 1), t = h.deck.get(i);
            h.deck.set(i, h.deck.get(j));
            h.deck.set(j, t);
        }
        for (Seat s : h.seats) {
            s.cards.add(h.deck.removeLast());
            s.cards.add(h.deck.removeLast());
            s.in = unit;
        }
        return h;
    }

    public static void fold(Hand h, RandomGenerator r) {
        if (h.over) return;
        h.seats.getFirst().folded = true;
        h.seats.getFirst().did = "fold";
        go(h, r);
    }

    /** Dorovná, alebo nechá tak, keď nie je čo dorovnať. */
    public static void call(Hand h, RandomGenerator r) {
        if (h.over) return;
        put(h, h.seats.getFirst(), h.call(), h.call() > 0 ? "call" : "check");
        go(h, r);
    }

    public static void raise(Hand h, RandomGenerator r) {
        long up = h.raise();
        if (h.over || up <= 0) return;
        raise(h, h.seats.getFirst(), h.call(), up);
        go(h, r);
    }

    private static void put(Hand h, Seat s, long sum, String did) {
        s.in += sum;
        s.street += sum;
        s.acted = true;
        s.did = did;
        s.sum = sum;
    }

    private static void raise(Hand h, Seat s, long call, long up) {
        put(h, s, call + up, "raise");
        h.raises++;
        for (Seat o : h.seats) if (o != s && !o.folded) o.acted = false;
    }

    /** Ťahajú ostatní, kým nie je na rade hráč alebo hra neskončí. */
    private static void go(Hand h, RandomGenerator r) {
        for (int guard = 0; guard < 200 && !h.over; guard++) {
            List<Seat> in = h.seats.stream().filter(s -> !s.folded).toList();
            if (in.size() == 1) {
                finish(h);
                return;
            }
            if (in.stream().allMatch(s -> s.acted)) {
                next(h, r);
                continue;
            }
            h.turn = (h.turn + 1) % h.seats.size();
            Seat s = h.seats.get(h.turn);
            if (s.folded || s.acted) continue;
            if (h.turn == 0) {
                // Hráč, ktorý už dal na stôl všetko, nemá čo rozhodovať.
                if (s.in < h.cap) return;
                s.acted = true;
                continue;
            }
            think(h, s, in.size(), r);
        }
    }

    private static void think(Hand h, Seat s, int players, RandomGenerator r) {
        long call = h.top() - s.street, up = h.raises >= RAISES ? 0 : Math.max(0, Math.min(h.unit * 2, h.cap - s.in - call));
        double win = equity(s.cards, h.board, players - 1, SAMPLES, r), fair = 1.0 / players, price = call / (double) (h.pot() + call);
        boolean bluff = r.nextInt(400) < s.bluff;
        if (up > 0 && (win > fair * 1.55 && r.nextInt(100) < 75 || bluff)) raise(h, s, call, up);
        else if (call > 0 && win < price * 1.05 + (50 - s.bluff) / 1_000.0) {
            s.folded = true;
            s.did = "fold";
            s.sum = 0;
        } else put(h, s, call, call > 0 ? "call" : "check");
    }

    /** Ďalšie karty na stôl alebo porovnanie kariet. */
    private static void next(Hand h, RandomGenerator r) {
        if (h.board.size() == 5) {
            finish(h);
            return;
        }
        for (int i = h.board.isEmpty() ? 3 : 1; i > 0; i--) h.board.add(lucky(h, r));
        h.raises = 0;
        h.turn = -1;
        for (Seat s : h.seats) {
            s.street = 0;
            s.acted = false;
        }
    }

    /** Šťastie občas vyberie z dvoch kariet tú lepšiu pre hráča, smola tú horšiu. */
    private static int lucky(Hand h, RandomGenerator r) {
        int a = h.deck.removeLast();
        if (h.luck == 0 || h.seats.getFirst().folded || r.nextInt(100) >= Math.abs(h.luck) * 8) return a;
        int b = h.deck.removeLast();
        boolean better = with(h, b, r) > with(h, a, r);
        boolean takeB = better == h.luck > 0;
        h.deck.addFirst(takeB ? a : b);
        return takeB ? b : a;
    }

    private static double with(Hand h, int card, RandomGenerator r) {
        List<Integer> board = new ArrayList<>(h.board);
        board.add(card);
        return equity(h.seats.getFirst().cards, board, 1, 60, r);
    }

    private static void finish(Hand h) {
        h.over = true;
        List<Integer> in = new ArrayList<>();
        for (int i = 0; i < h.seats.size(); i++) if (!h.seats.get(i).folded) in.add(i);
        h.shown = in.size() > 1;
        long best = -1;
        for (int i : in) {
            long v = in.size() == 1 ? 0 : rank(all(h.seats.get(i).cards, h.board));
            if (v > best) h.winners.clear();
            if (v >= best) h.winners.add(i);
            best = Math.max(best, v);
        }
    }

    /** Koľko komu patrí z účtu stola: neminutý vklad a podiel na banku bez podielu domu ({@code rake} v bázických bodoch). */
    public static long[] shares(Hand h, long rake) {
        long[] out = new long[h.seats.size()];
        long pot = h.pot() - rake;
        for (int i = 0; i < out.length; i++) out[i] = h.cap - h.seats.get(i).in;
        for (int i = 0; i < h.winners.size(); i++) out[h.winners.get(i)] += pot / h.winners.size() + (i < pot % h.winners.size() ? 1 : 0);
        return out;
    }

    private static List<Integer> all(List<Integer> a, List<Integer> b) {
        List<Integer> out = new ArrayList<>(a);
        out.addAll(b);
        return out;
    }

    /** Šanca 0–1, že tieto karty porazia {@code others} neznámych súperov; delený bank sa ráta dielom. */
    public static double equity(List<Integer> cards, List<Integer> board, int others, int samples, RandomGenerator r) {
        List<Integer> left = new ArrayList<>();
        for (int i = 0; i < 52; i++) if (!cards.contains(i) && !board.contains(i)) left.add(i);
        double won = 0;
        for (int n = 0; n < samples; n++) {
            int need = 5 - board.size() + 2 * others;
            for (int i = 0; i < need; i++) {
                int j = i + r.nextInt(left.size() - i), t = left.get(i);
                left.set(i, left.get(j));
                left.set(j, t);
            }
            List<Integer> table = all(board, left.subList(0, 5 - board.size()));
            long me = rank(all(cards, table));
            int ties = 1;
            boolean lost = false;
            for (int o = 0; o < others && !lost; o++) {
                int at = 5 - board.size() + 2 * o;
                long he = rank(all(left.subList(at, at + 2), table));
                lost = he > me;
                if (he == me) ties++;
            }
            if (!lost) won += 1.0 / ties;
        }
        return won / samples;
    }

    /** Sila najlepších piatich kariet: vyššie číslo = lepšie. Najvyššia číslica je druh (0 nič až 8 postupka v jednej farbe). */
    public static long rank(List<Integer> cards) {
        int[] count = new int[15], suit = new int[4], bits = new int[4];
        int all = 0;
        for (int c : cards) {
            int v = c / 4 + 2, s = c % 4;
            count[v]++;
            suit[s]++;
            bits[s] |= 1 << v;
            all |= 1 << v;
        }
        int flush = -1;
        for (int s = 0; s < 4; s++) if (suit[s] >= 5) flush = s;
        if (flush >= 0 && straight(bits[flush]) > 0) return key(8, straight(bits[flush]));
        int four = 0, three = 0, second = 0, high = 0, low = 0;
        for (int v = 14; v >= 2; v--) {
            if (count[v] == 4 && four == 0) four = v;
            else if (count[v] == 3 && three == 0) three = v;
            else if (count[v] == 3 && second == 0) second = v;
            else if (count[v] == 2 && high == 0) high = v;
            else if (count[v] == 2 && low == 0) low = v;
        }
        if (four > 0) return key(7, four, tops(all, 1, four, 0));
        if (three > 0 && Math.max(second, high) > 0) return key(6, three, Math.max(second, high));
        if (flush >= 0) return key(5, tops(bits[flush], 5, 0, 0));
        if (straight(all) > 0) return key(4, straight(all));
        if (three > 0) return key(3, three, tops(all, 2, three, 0));
        if (low > 0) return key(2, high, low, tops(all, 1, high, low));
        return high > 0 ? key(1, high, tops(all, 3, high, 0)) : key(0, tops(all, 5, 0, 0));
    }

    public static int kind(long rank) { return (int) (rank / 100_000_000_000L); }

    /** Druh a potom sily v poradí; súčty sa neprekryjú, lebo každá zložka má v rámci druhu stále miesto. */
    private static long key(int kind, long... parts) {
        long out = 0;
        for (long p : parts) out = out * (p > 14 ? 15L * 15 * 15 * 15 * 15 : 15) + p;
        return kind * 100_000_000_000L + out;
    }

    private static long tops(int bits, int n, int skip, int skip2) {
        long out = 0;
        for (int v = 14; v >= 2 && n > 0; v--) {
            if ((bits >> v & 1) == 0 || v == skip || v == skip2) continue;
            out = out * 15 + v;
            n--;
        }
        return out;
    }

    private static int straight(int bits) {
        if ((bits >> 14 & 1) == 1) bits |= 2;
        for (int v = 14; v >= 5; v--) if ((bits >> v - 4 & 31) == 31) return v;
        return 0;
    }
}
