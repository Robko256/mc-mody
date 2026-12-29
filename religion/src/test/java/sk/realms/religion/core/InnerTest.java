package sk.realms.religion.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import sk.realms.economy.mind.Emotion;
import sk.realms.religion.core.Cult.Power;
import sk.realms.religion.core.Cult.Rank;
import sk.realms.religion.core.Cult.Refusal;

/** Vnútorný poriadok kultu zakladateľa. */
class InnerTest {
    private static String id(int i) { return new UUID(9, i).toString(); }

    /** Kult zakladateľa na danej úrovni, plný ľudí, ktorých si dopĺňa sám. */
    private static Cult full(int level) {
        Cult c = new Cult();
        c.found("god", 0);
        c.level = level;
        c.site = new Cult.Site();
        c.site.built = level;
        for (int i = 0; c.vacancy() != null; i++) c.join(id(i), "M" + i, 0);
        return c;
    }

    private static String first(Cult c, Rank r) { return c.members.stream().filter(m -> m.rank == r).findFirst().orElseThrow().id; }

    private static void bury(Cult c, int n, long day) { assertTrue(c.inner().bury(c, id(500 + n), "Mŕtvy " + n, List.of(), day)); }

    @Test
    void popeAndArchcardinalExistFromTheStartAndNeverLeave() {
        Cult c = full(1);
        assertEquals(3, c.members.size());
        assertEquals(c.most(), c.members.size());
        assertEquals(Cult.archId(), c.members.get(1).id);
        c.lost(Cult.archId(), 3);
        assertEquals(Refusal.MAX, c.expel(Cult.archId()));
        assertNotNull(c.member(Cult.archId()));
        assertEquals(0, c.wide());
        assertEquals(Cult.WIDE, full(5).wide());
    }

    @Test
    void bishopAndCardinalComeOnlyFromTheGod() {
        Cult c = full(4);
        assertEquals(0, c.count(Rank.BISHOP));
        assertEquals(0, c.count(Rank.CARDINAL));
        String priest = first(c, Rank.PRIEST);
        assertEquals(Refusal.NONE, c.promote(priest));
        assertEquals(Rank.BISHOP, c.member(priest).rank);
        assertEquals(Refusal.MAX, c.promote(priest));
        assertEquals(Rank.PRIEST, c.vacancy());
        assertEquals(Refusal.NO_COCOON, c.inner().ordain(c, priest, Power.MONEY, 0));
        bury(c, 1, 0);
        assertEquals(Refusal.NO_COCOON, c.inner().ordain(c, priest, Power.MONEY, 6));
        assertEquals(Refusal.LOW, c.inner().ordain(c, first(c, Rank.BELIEVER), Power.MONEY, 7));
        assertEquals(Refusal.NONE, c.inner().ordain(c, priest, Power.MONEY, 7));
        assertTrue(c.inner().cocoons.isEmpty());
        c.day = 7;
        assertFalse(c.holds(Power.MONEY));
        c.day = 7 + Inner.FUSE;
        assertTrue(c.holds(Power.MONEY));
        assertEquals(Refusal.MAX, c.expel(priest));
    }

    @Test
    void cardinalsAreLimitedAndEachHoldsAnotherPower() {
        Cult c = full(4);
        for (int i = 0; i < 4; i++) bury(c, i, 0);
        assertFalse(c.inner().bury(c, id(600), "Piaty", List.of(), 0));
        assertEquals(Refusal.NONE, c.inner().ordain(c, first(c, Rank.PRIEST), Power.LAW, 7));
        assertEquals(Refusal.HELD, c.inner().ordain(c, first(c, Rank.PRIEST), Power.LAW, 7));
        assertEquals(Refusal.NONE, c.inner().ordain(c, first(c, Rank.PRIEST), Power.PRESS, 7));
        assertEquals(Refusal.FULL, c.inner().ordain(c, first(c, Rank.PRIEST), Power.MONEY, 7));
        c.level = 5;
        assertEquals(Refusal.NONE, c.inner().ordain(c, first(c, Rank.PRIEST), Power.MONEY, 7));
    }

    @Test
    void recalledSymbiontReturnsAndRemembers() {
        Cult c = full(4);
        bury(c, 1, 0);
        String old = first(c, Rank.PRIEST);
        c.inner().ordain(c, old, Power.LAW, 7);
        assertEquals(Refusal.NONE, c.inner().recall(c, old, 20));
        assertNull(c.member(old));
        assertEquals(1, c.inner().cocoon(old).lives);
        bury(c, 2, 19);
        String next = first(c, Rank.PRIEST);
        assertEquals(Refusal.NONE, c.inner().ordain(c, next, Power.LAW, 27));
        assertNull(c.inner().cocoon(old));
        c.day = 27;
        assertTrue(c.holds(Power.LAW));
    }

    @Test
    void fireNeedsRipeCocoonAndRaisesInfluence() {
        Cult c = full(2);
        c.influence = 70;
        bury(c, 1, 0);
        assertEquals(Refusal.NOT_READY, c.inner().burn(c, id(501), 6));
        assertEquals(Refusal.NONE, c.inner().burn(c, id(501), 7));
        assertEquals(75, c.influence);
        assertFalse(full(1).inner().bury(full(1), id(1), "x", List.of(), 0));
    }

    @Test
    void peopleSinkOneDegreeAWeekWithinTheirRank() {
        Cult c = full(2);
        Cult.Member b = c.member(first(c, Rank.BELIEVER));
        assertEquals(1, b.depth);
        int before = c.inner().weight(c);
        for (int d = 1; d <= 21; d++) c.dawn(d);
        assertEquals(3, b.depth);
        assertEquals(4, c.member(first(c, Rank.FANATIC)).depth);
        assertTrue(c.inner().weight(c) > before);
    }

    @Test
    void churchHealsTheShallowestAndRiteTakesHimBack() {
        Cult c = full(2);
        c.inner().parson = true;
        c.inner().church = 1000;
        for (int d = 1; d <= 7; d++) c.dawn(d);
        Cult.Member m = c.inner().patient(c);
        assertNotNull(m);
        assertEquals(Refusal.NONE, c.rite(8, Emotion.FEAR));
        assertNull(c.inner().patient(c));
        assertEquals(Emotion.FEAR, c.inner().mood);
        m.healed = 8;
        m.depth = 2;
        assertEquals(0, c.dawn(10).night.healed.size());
        assertEquals(m, c.dawn(11).night.healed.getFirst());
        assertNull(c.inner().trial);
    }

    private static Cult betrayed(boolean exorcist) {
        Cult c = full(2);
        c.inner().exorcist = exorcist;
        Cult.Member m = c.member(first(c, Rank.BELIEVER));
        m.depth = 3;
        m.healed = 0;
        c.dawn(3);
        assertEquals(m.id, c.inner().trial.id);
        return c;
    }

    @Test
    void traitorNamesThreeAndDiesOrExorcistSavesHim() {
        Cult c = betrayed(false);
        assertEquals(90, c.influence);
        assertEquals(1, c.dawn(4).night.names);
        assertEquals(1, c.dawn(5).night.names);
        Inner.Night last = c.dawn(6).night;
        assertEquals(1, last.names);
        assertEquals(1, last.dead.size());
        assertNull(c.inner().trial);
        Cult e = betrayed(true);
        e.dawn(4);
        e.dawn(5);
        assertTrue(e.inner().rescue(e));
        assertEquals(1, e.dawn(6).night.saved.size());
        Cult r = betrayed(true);
        r.rite(4);
        r.dawn(4);
        r.dawn(5);
        assertEquals(1, r.dawn(6).night.dead.size());
    }

    @Test
    void cardinalsNeverBetrayNorFallSilent() {
        Cult c = full(4);
        bury(c, 1, 0);
        String who = first(c, Rank.PRIEST);
        c.inner().ordain(c, who, Power.POLITICS, 7);
        c.inner().parson = c.inner().exorcist = true;
        c.inner().church = 1000;
        for (int d = 1; d < 600; d++) c.dawn(d);
        assertNotNull(c.member(who));
        assertFalse(c.member(who).silent);
        assertFalse(c.member(Cult.archId()).silent);
    }

    @Test
    void prophecyMovesEveryone() {
        Cult c = full(3);
        c.influence = 80;
        Inner in = c.inner();
        assertEquals(Refusal.NONE, in.prophesy(c, Inner.Omen.DEATH, 1));
        assertFalse(in.happened(c, Inner.Omen.SHAME, 2));
        assertTrue(in.happened(c, Inner.Omen.DEATH, 2));
        assertEquals(90, c.influence);
        assertEquals(2, c.member(first(c, Rank.BELIEVER)).depth);
        assertEquals(Refusal.OMEN, in.prophesy(c, Inner.Omen.DEATH, 5));
        assertEquals(Refusal.NONE, in.prophesy(c, Inner.Omen.SHAME, 15));
        in.weekly = 100;
        c.dawn(22);
        assertNull(in.omen);
        assertEquals(1, c.member(first(c, Rank.BELIEVER)).depth);
        assertEquals(80, c.influence);
    }

    @Test
    void oldWorldGetsTheNewOrderAndSurvivesSaving() {
        Cult c = full(5);
        c.members.removeIf(m -> m.id.equals(Cult.archId()));
        Cult.Member a = c.member(first(c, Rank.PRIEST));
        a.rank = Rank.ARCHCARDINAL;
        Cult.Member b = c.members.stream().filter(m -> m.rank == Rank.PRIEST).findFirst().orElseThrow();
        b.rank = Rank.CARDINAL;
        c.power = Power.PRESS;
        c.members.forEach(m -> m.depth = 0);
        c = new Gson().fromJson(new Gson().toJson(c), Cult.class).sane();
        c.settle(50);
        assertEquals(Cult.archId(), c.members.get(1).id);
        assertEquals(2, c.count(Rank.CARDINAL));
        assertTrue(c.holds(Power.PRESS));
        assertEquals(1, c.member(first(c, Rank.BELIEVER)).depth);
        bury(c, 1, 50);
        c = new Gson().fromJson(new Gson().toJson(c), Cult.class).sane();
        assertEquals(1, c.inner().cocoons.size());
    }

    @Test
    void otherGodsKeepTheirOwnOrder() {
        Cult c = Cult.of(God.JUDGE);
        c.found("x", 0);
        assertNull(c.inner());
        assertEquals(1, c.members.size());
    }
}
