package sk.realms.elite.judge;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import sk.realms.elite.judge.Judge.Kind;
import sk.realms.elite.judge.Judge.Oath;
import sk.realms.elite.judge.Judge.Party;
import sk.realms.elite.judge.Judge.Power;
import sk.realms.elite.judge.Judge.Refusal;
import sk.realms.elite.judge.Judge.Rule;
import sk.realms.elite.judge.Judge.State;

class JudgeTest {
    private static Judge fresh() {
        Judge j = new Judge();
        j.appoint(new UUID(1, 2));
        return j;
    }

    private static Oath oath(Kind kind, String a, String b) {
        Oath o = new Oath();
        o.kind = kind;
        o.a = new Party(a, a, a, true);
        o.b = new Party(b, b, b, true);
        o.goal = 10;
        o.item = "minecraft:bread";
        return o;
    }

    @Test
    void textIsCheckedBeforeAnyoneSeesIt() {
        Judge j = fresh();
        assertEquals(Refusal.SAME, j.check(oath(Kind.PEACE, "a", "a")));
        assertEquals(Refusal.NO_TARGET, j.check(oath(Kind.PEACE, "", "b")));
        Oath o = oath(Kind.PEACE, "a", "b");
        o.days = Judge.LONGEST + 1;
        assertEquals(Refusal.AMOUNT, j.check(o));
        o.days = 3;
        o.b.player = false;
        o.bail = 5;
        assertEquals(Refusal.NOT_PLAYER, j.check(o), "kauciu skladá len hráč");
        o.bail = -1;
        assertEquals(Refusal.AMOUNT, j.check(o));
        Oath debt = oath(Kind.DEBT, "a", "b");
        debt.goal = 0;
        assertEquals(Refusal.AMOUNT, j.check(debt));
        assertEquals(Refusal.NO_OFFICE, j.check(oath(Kind.TAX, "a", "b")));
    }

    @Test
    void sameOathIsNotSealedTwice() {
        Judge j = fresh();
        j.seal(oath(Kind.PEACE, "a", "b"), 1);
        assertEquals(Refusal.ALREADY, j.check(oath(Kind.PEACE, "b", "a")), "mier je vzájomný");
        assertEquals(Refusal.NONE, j.check(oath(Kind.PEACE, "a", "c")));
        j.seal(oath(Kind.DEBT, "a", "b"), 1);
        assertEquals(Refusal.NONE, j.check(oath(Kind.DEBT, "a", "b")), "dlhov môže byť viac");
    }

    @Test
    void termDecides() {
        Judge j = fresh();
        Oath peace = oath(Kind.PEACE, "a", "b"), debt = oath(Kind.DEBT, "a", "b");
        j.seal(peace, 10);
        j.seal(debt, 10);
        assertNull(Judge.verdict(peace, 12));
        assertEquals(State.KEPT, Judge.verdict(peace, 13), "neporušený mier je splnený");
        assertEquals(State.BROKEN, Judge.verdict(debt, 13), "nezaplatený dlh je porušený");
        debt.done = 10;
        assertEquals(State.KEPT, Judge.verdict(debt, 11), "splnený dlh nečaká na termín");
    }

    @Test
    void oathEndsOnlyOnce() {
        Judge j = fresh();
        Oath o = oath(Kind.PEACE, "a", "b");
        j.seal(o, 1);
        assertTrue(j.end(o, State.BROKEN, "a", 2));
        assertFalse(j.end(o, State.KEPT, "", 3));
        assertEquals(1, j.broken);
        assertEquals(0, j.kept);
        assertSame(o, j.breach("a", 3));
        assertNull(j.breach("b", 3), "znak patrí len tomu, kto porušil");
        assertNull(j.breach("a", 3 + Judge.MARK_DAYS), "staré porušenie sa už nesúdi");
    }

    @Test
    void archiveKeepsLivingOaths() {
        Judge j = fresh();
        Oath live = oath(Kind.PEACE, "x", "y");
        j.seal(live, 0);
        for (int i = 0; i < Judge.ARCHIVE + 10; i++) {
            Oath o = oath(Kind.PEACE, "a" + i, "b");
            j.seal(o, i);
            j.end(o, State.KEPT, "", i);
        }
        assertEquals(Judge.ARCHIVE + 1, j.oaths.size());
        assertTrue(j.oaths.contains(live));
        assertNull(j.oath(2), "najstaršia skončená vypadla");
    }

    @Test
    void wardsAndEchoesAreLimited() {
        Judge j = fresh();
        for (int i = 0; i < Judge.WARDS; i++) {
            Oath o = oath(Kind.WARD, "w" + i, "judge");
            assertEquals(Refusal.NONE, j.check(o));
            j.seal(o, 1);
        }
        assertEquals(Refusal.WARDS, j.check(oath(Kind.WARD, "w9", "judge")));
        for (int i = 0; i < Judge.ECHOES; i++) assertTrue(j.echo("w0", 5));
        assertFalse(j.echo("w0", 5));
        assertTrue(j.echo("w0", 6));
    }

    @Test
    void tribunalHoldsFourRules() {
        Judge j = fresh();
        assertEquals(3, Integer.bitCount(j.rules));
        assertEquals(Refusal.NONE, j.toggle(Rule.SHOOT));
        assertEquals(Refusal.FULL, j.toggle(Rule.HIDE));
        assertEquals(Refusal.NONE, j.toggle(Rule.RUN));
        assertEquals(Refusal.NONE, j.toggle(Rule.HIDE));
    }

    @Test
    void markFadesAndPowersRest() {
        Judge j = fresh();
        j.mark("a", 10);
        assertTrue(j.marked("a", 16));
        assertFalse(j.marked("a", 17));
        j.spend(Power.TRIBUNAL, 10);
        assertEquals(3, j.rest(Power.TRIBUNAL, 10));
        assertEquals(0, j.rest(Power.TRIBUNAL, 13));
        j.spend(Power.VOW, 10);
        assertEquals(0, j.rest(Power.VOW, 10), "záväzok čaká v tikoch, nie v dňoch");
    }

    @Test
    void savedJudgeSurvivesDamagedText() {
        var gson = new com.google.gson.Gson();
        Judge j = fresh();
        j.seal(oath(Kind.DEBT, "a", "b"), 4);
        Judge back = gson.fromJson(gson.toJson(j), Judge.class).sane();
        assertEquals(1, back.oaths.size());
        back.seal(oath(Kind.PEACE, "a", "b"), 5);
        assertNotEquals(back.oaths.get(0).id, back.oaths.get(1).id);
        assertTrue(gson.fromJson("{\"holder\":\"\",\"oaths\":[null,{\"kind\":\"NEZNAME\"}]}", Judge.class).sane().oaths.isEmpty());
    }

    @Test
    void oathOutlivesTheJudge() {
        Judge j = fresh();
        j.seal(oath(Kind.PEACE, "a", "b"), 4);
        assertEquals(Refusal.NONE, j.dismiss());
        assertEquals(1, j.active().size());
    }
}
