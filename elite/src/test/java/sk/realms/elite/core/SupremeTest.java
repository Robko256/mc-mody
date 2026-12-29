package sk.realms.elite.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SupremeTest {
    private static final Supreme.Rules RULES = Supreme.Rules.DEFAULT;

    /** Svet, v ktorom sa dá zadať všetko a hráč údaje mení ručne. */
    private static final class Fake implements Supreme.World {
        final Map<Deed, Long> values = new HashMap<>();
        final Map<Term, Long> guards = new HashMap<>();
        boolean empty;

        @Override
        public List<Supreme.Target> targets(Deed d) { return empty ? List.of() : d.aims ? List.of(new Supreme.Target("x", "Miesto")) : List.of(Supreme.Target.NONE); }

        @Override
        public long value(Deed d, String target) { return values.getOrDefault(d, d == Deed.PEACE ? 1L : d == Deed.CHANCELLOR ? 0L : 20L); }

        @Override
        public long guard(Term t) { return guards.getOrDefault(t, 10L); }
    }

    private static Supreme awake(Fake w, Random r) {
        Supreme s = new Supreme();
        s.met = true;
        for (int d = 0; d < 7; d++) s.onDay(d, RULES.wealth(), w, RULES, r);
        assertTrue(s.awake);
        return s;
    }

    private static Supreme.Goal give(Supreme s, Fake w, Deed d, Supreme.Kind k) {
        s.goal = s.make(d, k, w, RULES, new Random(1));
        s.goal.oaths.clear();
        return s.goal;
    }

    @Test
    void quietUntilWealthHolds() {
        Fake w = new Fake();
        Supreme s = new Supreme();
        s.met = true;
        Random r = new Random(4);
        for (int d = 0; d < 6; d++) s.onDay(d, RULES.wealth(), w, RULES, r);
        s.onDay(6, RULES.wealth() - 1, w, RULES, r);
        for (int d = 7; d < 13; d++) s.onDay(d, RULES.wealth(), w, RULES, r);
        assertFalse(s.awake);
        assertNull(s.goal);
        assertFalse(s.spared());
        assertFalse(s.debt);
        s.onDay(13, RULES.wealth(), w, RULES, r);
        assertTrue(s.awake);
        assertEquals(Supreme.Kind.TRIAL, s.offers.getFirst().kind());
        // Neskorší pokles majetku pokoj nevráti.
        s.onDay(14, 0, w, RULES, r);
        assertTrue(s.awake);
    }

    @Test
    void everyDeedCanBeMadeAndReached() {
        Fake w = new Fake();
        for (Deed d : Deed.values()) for (Supreme.Kind k : Supreme.Kind.values()) {
            Supreme.Goal g = new Supreme().make(d, k, w, RULES, new Random(d.ordinal()));
            assertNotNull(g, d + " " + k);
            assertFalse(g.reached(), d.name());
            assertTrue(g.days > g.hold, d.name());
            for (Supreme.Oath o : g.oaths) assertFalse(d.bars.contains(o.term()), d + " proti " + o.term());
            g.now = g.to;
            assertTrue(g.reached() && g.percent() == 100, d.name());
        }
    }

    @Test
    void trustMovesByResult() {
        Fake w = new Fake();
        Random r = new Random(2);
        Supreme s = awake(w, r);
        s.offers.clear();
        give(s, w, Deed.FOUND, Supreme.Kind.SMALL);
        w.values.put(Deed.FOUND, 40L);
        for (int i = 0; i < 7; i++) s.onDay(s.day + 1, 0, w, RULES, r);
        assertNull(s.goal);
        assertEquals(82, s.trust);
        w.values.put(Deed.FOUND, 20L);
        Supreme.Goal g = give(s, w, Deed.FOUND, Supreme.Kind.SMALL);
        Supreme.Oath o = new Supreme.Oath();
        o.term = Term.NO_BLOOD.ordinal();
        g.oaths.add(o);
        s.acts = new int[Term.values().length];
        s.act(Term.NO_BLOOD);
        w.values.put(Deed.FOUND, 40L);
        for (int i = 0; i < 7; i++) s.onDay(s.day + 1, 0, w, RULES, r);
        assertEquals(76, s.trust);
    }

    @Test
    void sleepsAndReturns() {
        Fake w = new Fake();
        Random r = new Random(3);
        Supreme s = awake(w, r);
        s.offers.clear();
        for (int i = 0; i < 2; i++) {
            give(s, w, Deed.FOUND, Supreme.Kind.SMALL);
            s.end(Supreme.End.FAILED, w, RULES, r);
        }
        assertEquals(34, s.trust);
        assertEquals(1, Integer.bitCount(s.asleep));
        assertEquals(Supreme.Kind.RETURN, s.offers.getFirst().kind());
        assertTrue(s.offers.getFirst().deed().bare);
        s.offers.clear();
        give(s, w, Deed.FOUND, Supreme.Kind.SMALL);
        s.end(Supreme.End.AGAINST, w, RULES, r);
        assertEquals(Supreme.EVERYTHING, s.asleep);
        assertTrue(s.take(0, w));
        Supreme.Goal g = s.goal;
        g.oaths.clear();
        w.values.put(g.deed(), g.to);
        for (int i = 0; i < g.hold; i++) s.onDay(s.day + 1, 0, w, RULES, r);
        assertEquals(0, s.asleep);
        assertEquals(Supreme.START, s.trust);
    }

    @Test
    void skippedDaysCostOne() {
        Fake w = new Fake();
        Random r = new Random(5);
        Supreme s = awake(w, r);
        s.offers.clear();
        int left = give(s, w, Deed.FOUND, Supreme.Kind.SMALL).left;
        s.onDay(s.day + 50, 0, w, RULES, r);
        assertEquals(left - 1, s.goal.left);
        assertFalse(s.onDay(s.day, 0, w, RULES, r));
    }

    @Test
    void lastTwelveDoNotRepeat() {
        Fake w = new Fake();
        Random r = new Random(6);
        Supreme s = awake(w, r);
        for (int i = 0; i < 60; i++) {
            s.goal = null;
            s.asleep = 0;
            s.trust = 70;
            assertTrue(s.offer(Supreme.Kind.SMALL, w, RULES, r));
            Set<Integer> used = new HashSet<>(s.past.stream().map(p -> p.deed).toList());
            assertFalse(used.contains(s.offers.getFirst().deed), "opakuje sa " + Deed.of(s.offers.getFirst().deed));
            assertTrue(s.take(0, w));
            s.end(Supreme.End.VOID, w, RULES, r);
        }
    }

    /** Desať rokov, v ktorých hráč nič nerobí: nikdy dva ciele naraz, nikdy pád, nuda sa neopakuje. */
    @Test
    void tenYearsAlone() {
        for (int seed = 0; seed < 40; seed++) {
            Fake w = new Fake();
            Random r = new Random(seed);
            Supreme s = awake(w, r);
            int done = 0;
            for (int d = 0; d < 560; d++) {
                s.onDay(s.day + 1, 0, w, RULES, r);
                if (s.goal != null) {
                    done++;
                    assertTrue(s.offers.isEmpty());
                }
                assertTrue(s.trust >= 0 && s.trust <= 100 && s.voices.size() <= 4 && s.past.size() <= Supreme.MEMORY);
            }
            assertTrue(done > 100, "cieľov je málo: " + done);
            assertNotEquals(0, s.asleep);
        }
    }

    @Test
    void everyTwistKeepsTheGoalWhole() {
        Fake w = new Fake();
        for (Twist t : Twist.values()) for (Deed d : List.of(Deed.FOUND, Deed.BANK_DOWN, Deed.CALM)) {
            Supreme s = awake(w, new Random(1));
            s.offers.clear();
            s.goal = s.make(d, Supreme.Kind.GREAT, w, RULES, new Random(9));
            s.turn(t, w, new Random(2));
            assertEquals(t, s.goal.turned());
            assertTrue(s.goal.left >= s.goal.hold, t.name());
            assertFalse(s.goal.reached(), t.name());
        }
    }

    @Test
    void emptyWorldGivesPeace() {
        Fake w = new Fake();
        w.empty = true;
        Supreme s = awake(w, new Random(1));
        assertTrue(s.offers.isEmpty());
        for (int d = 0; d < 200; d++) s.onDay(s.day + 1, 0, w, RULES, new Random(d));
        assertEquals(Supreme.START, s.trust);
    }
}
