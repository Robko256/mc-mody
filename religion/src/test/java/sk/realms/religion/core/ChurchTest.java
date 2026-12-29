package sk.realms.religion.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ChurchTest {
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
        assertEquals(0, c.favour(d, "other", 10));
    }

    @Test
    void confessionHeardOncePerPersonAndWatchfulPopeHearsTwo() {
        Church c = new Church();
        Church.Diocese d = c.diocese("a");
        assertEquals(List.of("x"), c.confess(d, List.of("x", "y", "z")));
        assertEquals(List.of("y"), c.confess(d, List.of("x", "y", "z")));
        c.conclave(Church.Stance.WATCH, 5);
        assertEquals(List.of("z", "w"), c.confess(d, List.of("x", "y", "z", "w")));
        // Kto z mesta odišiel, jeho hriechy sa zabudnú.
        c.confess(d, List.of("x"));
        assertEquals(List.of("x"), d.sins);
    }

    @Test
    void popeReignsAndMightyPopeSellsVotesCheaper() {
        Church c = new Church();
        assertFalse(c.reignOver(Church.REIGN - 1));
        assertTrue(c.reignOver(Church.REIGN));
        c.conclave(Church.Stance.POWER, Church.REIGN);
        assertEquals(1, c.papacy);
        assertEquals(1_500, c.voteCost(3_000));
        assertFalse(c.reignOver(Church.REIGN + 1));
    }

    @Test
    void clergyHaveStableMaleIds() {
        assertEquals(Church.clergy("cardinal"), Church.clergy("cardinal"));
        assertFalse(sk.realms.economy.people.Look.female(sk.realms.economy.people.Person.lookOf(Church.clergy("pope:3"))));
    }
}
