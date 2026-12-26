package sk.realms.elite.core;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import sk.realms.elite.core.Flock.Might;

class FlockTest {
    private final Flock f = new Flock().sane();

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
