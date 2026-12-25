package sk.realms.elite.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ReignTest {
    private static Reign.Servant servant(boolean being) {
        Reign.Servant s = new Reign.Servant();
        s.being = being;
        s.powers = 1;
        return s;
    }

    @Test
    void lostAnchorGivesThreeMinutes() {
        Reign.Servant s = servant(false);
        int serial = s.drop();
        assertTrue(s.valid(serial));
        for (int i = 1; i < Reign.GRACE; i++) assertFalse(s.second());
        // Rozbitie už bežiaci odpočet nepredĺži.
        s.shatter();
        assertFalse(s.valid(serial));
        assertTrue(s.second());
    }

    @Test
    void returnedAnchorStopsCountdownAndOldCopyIsDead() {
        Reign.Servant s = servant(false);
        int old = s.drop();
        s.second();
        s.regain();
        for (int i = 0; i < 2 * Reign.GRACE; i++) assertFalse(s.second());
        assertNotEquals(old, s.drop());
        assertFalse(s.valid(old));
    }

    @Test
    void beingFadesAtOnceWithItsAmok() {
        Reign.Servant s = servant(true);
        s.drop();
        assertFalse(s.second());
        s.shatter();
        assertTrue(s.second());
    }

    @Test
    void powersRestAndBredInsectIsStronger() {
        Reign.Servant s = servant(false);
        assertEquals(0, s.ready());
        s.rest[0] = 2;
        assertEquals(-1, s.ready());
        s.second();
        s.second();
        assertEquals(0, s.ready());
        int plain = s.maxHealth();
        s.piece = Order.bred(0, Order.BEST, 0);
        assertEquals(plain * 136 / 100, s.maxHealth());
    }

    @Test
    void oldSaveIsRepaired() {
        Reign r = new Reign();
        Reign.Servant s = r.add(servant(false));
        s.rest = new int[3];
        r.plagues = null;
        r.sane();
        assertEquals(Reign.Power.values().length, s.rest.length);
        assertTrue(r.plagues.isEmpty());
        assertEquals(s, r.servant(s.id));
    }
}
