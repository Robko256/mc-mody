package sk.realms.religion.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import sk.realms.religion.core.Gazette;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ChurchTest {
    private static Church founded(long day) {
        Church c = new Church();
        c.staff(List.of("a", "b"), List.of("s"), day, id -> "Meno", town -> new Church.Recruit("r-" + town, "Novic", 19));
        return c;
    }

    @Test
    void favourExpiresAndIsSpentOldestFirst() {
        Church c = new Church();
        Church.Diocese d = c.diocese("a");
        c.donate(d, "me", 500, 0);
        c.donate(d, "me", 2_000, 10);
        assertEquals(2_500, c.favour(d, "me", 10));
        assertFalse(c.spend(d, "me", 3_000, 10));
        assertTrue(c.spend(d, "me", 1_000, 10));
        assertEquals(1_500, c.favour(d, "me", 10));
        assertEquals(0, c.favour(d, "me", 10 + Church.MEMORY));
    }

    @Test
    void foundingFillsEveryOffice() {
        Church c = founded(5);
        assertNotNull(c.pope());
        assertFalse(c.popeName.isEmpty());
        assertEquals(Church.CARDINALS, c.of(Church.Rank.CARDINAL).size());
        assertEquals(2, c.of(Church.Rank.BISHOP).size());
        assertEquals(1, c.of(Church.Rank.ARCHBISHOP).size());
        assertEquals("r-a", c.find(Church.Rank.SEMINARIAN, "a").id);
    }

    @Test
    void popeDeathLeadsToConclaveOfAtMostThreeRounds() {
        Church c = founded(0);
        c.die(c.pope(), 10);
        assertNull(c.pope());
        assertTrue(c.popeName.isEmpty());
        assertEquals(11, c.conclave.day);
        Church.Clergy winner = null;
        int rounds = 0;
        while (winner == null) {
            winner = c.round(11);
            rounds++;
        }
        assertTrue(rounds <= Church.ROUNDS);
        assertNull(c.conclave);
        assertEquals(winner, c.pope());
        assertEquals(2, c.papacy);
        c.staff(List.of("a", "b"), List.of("s"), 12, id -> "Meno", town -> null);
        assertEquals(Church.CARDINALS, c.of(Church.Rank.CARDINAL).size());
        assertNotNull(c.find(Church.Rank.ARCHBISHOP, "s"));
    }

    @Test
    void pressureOnCowardsMakesThePope() {
        Church c = founded(0);
        c.die(c.pope(), 0);
        Church.Clergy mine = c.of(Church.Rank.CARDINAL).getLast();
        c.clergy.stream().filter(x -> x.rank == Church.Rank.CARDINAL).forEach(x -> x.courage = 1);
        assertEquals(Church.Answer.NONE, c.push(mine.id, 1));
        assertEquals(Church.Answer.WAIT, c.push(mine.id, 1));
        // Keď sa zatlačí na všetkých, zvolia ho hneď v prvom kole.
        for (Church.Clergy e : c.electors(1)) c.conclave.pressed.put(e.id, mine.id);
        assertEquals(mine, c.round(1));
    }

    @Test
    void confessionHeardOncePerPerson() {
        Church c = new Church();
        Church.Diocese d = c.diocese("a");
        assertEquals(List.of("x"), c.confess(d, List.of("x", "y")));
        assertEquals(List.of("y"), c.confess(d, List.of("x", "y")));
        c.confess(d, List.of("x"));
        assertEquals(List.of("x"), d.sins);
    }

    @Test
    void visionsSlowlyFindTheName() {
        Church c = founded(0);
        int weeks = 1;
        while (!c.vision(40)) weeks++;
        assertTrue(weeks > 10, "príliš rýchlo: " + weeks);
        assertEquals(60, c.suspicion);
    }

    @Test
    void massIsOnceASundayAndFaithLastsAWeek() {
        Church c = new Church();
        assertTrue(c.massDue("a", 14));
        c.massed.put("a", 14L);
        assertFalse(c.massDue("a", 14));
        assertFalse(c.massDue("a", 15));
        assertTrue(c.massDue("a", 21));
        c.attended.put("x", 14L);
        assertTrue(c.faithful("x", 21));
        assertFalse(c.faithful("x", 22));
    }

    @Test
    void clergyHaveStableMaleIds() {
        assertEquals(Church.body("cardinal"), Church.body("cardinal"));
        assertFalse(sk.realms.economy.people.Look.female(sk.realms.economy.people.Person.lookOf(Church.body("pope:3"))));
    }

    @Test
    void ordersComeOneByOneAndTheMonasteryHasThreeCells() {
        Church c = new Church();
        java.util.List<String> towns = java.util.List.of("a", "b");
        for (long day = 0; day <= 8; day++) c.establish(towns, day);
        assertEquals(4, c.houses.size());
        assertEquals(2, c.houses.stream().filter(x -> x.town.equals("a")).count());
        assertTrue(c.has(Church.Order.BENEDICTINE, "a"));
        assertFalse(c.take("b", "x", 10));
        for (String who : java.util.List.of("x", "y", "z")) assertTrue(c.take("a", who, 10));
        assertFalse(c.take("a", "w", 10));
        assertTrue(c.release(16).isEmpty());
        assertEquals(3, c.release(17).size());
    }

    @Test
    void exorcistLearnsAndCanBeBroken() {
        Church c = new Church();
        c.staff(java.util.List.of("a"), java.util.List.of(), 0, id -> "N", town -> null);
        Church.Exorcist e = c.appoint("a", 0, id -> "E");
        assertSame(e, c.appoint("a", 1, id -> "F"));
        for (int i = 1; i < Church.PRAYER; i++) assertFalse(c.pray(e, 1, "hyde"));
        assertTrue(c.pray(e, 1, "hyde"));
        assertEquals(Church.KNOWN, Church.prayer(e, "hyde"));
        assertFalse(c.turn(e, 1));
        for (int i = 0; i < 3; i++) c.interrupt(e);
        assertTrue(c.turn(e, 1));
        assertTrue(c.appoint("a", 2, id -> "F").fallen);
        assertFalse(c.appoint("a", 1 + Church.REPLACE, id -> "F").fallen);
    }

    @Test
    void scandalsReachTheHeraldAndInventedOnesAreUnmasked() {
        Church c = new Church();
        c.staff(java.util.List.of("a", "b"), java.util.List.of(), 0, id -> "N", town -> null);
        int brewed = 0;
        for (long day = 7; day <= 7 * 20; day += 7) if (Gazette.brew(c, day) != null) brewed++;
        assertTrue(brewed >= 1 && brewed <= 2, "brewed " + brewed);
        c.scandals.clear();
        Gazette.Scandal s = Gazette.invent(c, "a", 14);
        assertNotNull(s);
        assertTrue(s.open);
        assertTrue(c.reputation < 80);
        assertNull(Gazette.invent(c, "a", 14));
        c.founded = Long.MIN_VALUE;
        for (long day = 0; day <= 8; day++) c.establish(java.util.List.of("a"), day);
        assertEquals(1, Gazette.day(c, 16).size());
        assertTrue(c.scandals.isEmpty());
        Gazette.issue(c, 21);
        assertEquals("unmasked", c.issue.getFirst().key);
        // Udalosť z minulej nedele do čísla ešte patrí.
        c.record("exorcism", "a", "x", 21);
        Gazette.issue(c, 28);
        assertTrue(c.issue.stream().anyMatch(l -> l.key.equals("exorcism")));
        c.bought = true;
        Gazette.issue(c, 35);
        assertTrue(c.issue.isEmpty());
        assertNotNull(c.officer(Church.Office.PREFECT));
    }

    @Test
    void feastsComeFourTimesAYearAndTheSynodRemovesScandals() {
        int feasts = 0;
        for (long day = 0; day < Church.YEAR; day++) if (Estate.of(day) != Estate.Feast.NONE) feasts++;
        assertEquals(4, feasts);
        assertEquals(14, Estate.next(1));
        assertEquals(14, Estate.supplyFor(8));
        assertEquals(-1, Estate.supplyFor(7));
        Church c = founded(0);
        c.of(Church.Rank.CARDINAL).forEach(x -> x.program = Church.Program.MERCY);
        assertEquals("weddings_yes", Estate.synod(c, 49));
        assertEquals("marriage_yes", Estate.synod(c, 49 + Church.YEAR));
        assertTrue(c.weddings && c.marriage);
        // Ostali už len peniaze.
        assertEquals(Gazette.Kind.MONEY, Gazette.invent(c, "a", 7).kind);
    }

    @Test
    void sevenGrainsNeedTheChurchInTheRightShape() {
        Church c = founded(0);
        Grain.Now night = new Grain.Now("a", true, true, true, 3, false);
        assertTrue(Grain.COMFORT.ready(c, night));
        assertFalse(Grain.COMFORT.ready(c, new Grain.Now("a", false, true, true, 3, false)));
        assertFalse(Grain.WISDOM.ready(c, night));
        assertFalse(Grain.HOPE.ready(c, night));
        for (Grain g : Grain.values()) if (g != Grain.HOPE) assertFalse(g.take(c));
        // Bez uznania a bez tvojho pápeža prsteň nezískaš.
        assertFalse(Grain.HOPE.ready(c, night));
        c.favoured = c.pope().id;
        assertTrue(Grain.HOPE.ready(c, night));
        assertTrue(Grain.HOPE.take(c));
    }
}
