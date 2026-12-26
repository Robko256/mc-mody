package sk.realms.elite.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import sk.realms.elite.core.Flock.Might;

class FlockTest {
    private final Flock f = new Flock().sane();

    /** Jeden biely páv, z neho modré; koľko pávov, toľko živých sentimonštier. */
    @Test
    void peacocksGiveFeathers() {
        assertEquals(0, f.feathers(0));
        assertTrue(f.hatch(3));
        assertFalse(f.hatch(3));
        assertEquals(1, f.feathers(0));
        assertEquals(0, f.feathers(1));
        f.grow(3);
        f.grow(5);
        assertEquals(1, f.blue);
        f.grow(9);
        assertEquals(1, f.blue, "ďalšie vajcia len z citov");
        f.drawn = Flock.EGG;
        f.grow(11);
        assertEquals(3, f.peacocks());
        f.loose++;
        assertEquals(2, f.feathers(2));
    }

    /** Mory sa vypustia raz, potom sa množia samy a strop sa zaplní najviac dvanástimi kuklami. */
    @Test
    void mothsMultiply() {
        f.grow(0);
        f.grow(5);
        assertEquals(0, f.cocoons);
        f.settle();
        f.grow(40);
        assertEquals(Flock.CEILING, f.cocoons);
        assertEquals(Flock.SWARM, f.moths);
        assertFalse(f.settle());
    }

    @Test
    void larvaFindsItsVictim() {
        f.settle();
        f.grow(0);
        f.grow(1);
        assertTrue(f.feed(0, "obeť", "Meno"));
        assertFalse(f.feed(0, "iný", "Iný"));
        f.grow(2);
        assertEquals("obeť", f.seekers.getFirst().person);
    }

    @Test
    void mightsRest() {
        assertTrue(f.ready(Might.ECLIPSE, false));
        f.spend(Might.ECLIPSE, false);
        f.spend(Might.ECLIPSE, true);
        for (int i = 0; i < Might.ECLIPSE.rest; i++) f.second();
        assertTrue(f.ready(Might.ECLIPSE, false));
        assertFalse(f.ready(Might.ECLIPSE, true));
        for (int i = Might.ECLIPSE.rest; i < Might.ECLIPSE.deep; i++) f.second();
        assertTrue(f.ready(Might.ECLIPSE, true));
    }

    @Test
    void sleepersHaveALimit() {
        for (int i = 0; i < Flock.SLEEPERS; i++) assertTrue(f.plant("p" + i, "m"));
        assertFalse(f.plant("x", "m"));
        assertTrue(f.sleeper("p0") != null && f.sleeper("x") == null);
    }

    @Test
    void exactlySeventeen() { assertEquals(17, Senti.values().length); }
}
