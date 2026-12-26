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
    void powerRestsAndAkumaHasItsOwnBody() {
        Reign.Servant s = servant(false);
        s.akuma = Akuma.HYDE.ordinal() + 1;
        s.rest[0] = 2;
        s.second();
        assertEquals(1, s.rest[0]);
        s.second();
        s.second();
        assertEquals(0, s.rest[0]);
        assertTrue(s.is(Akuma.HYDE) && s.ruled());
        int plain = s.maxHealth();
        s.ultra = true;
        assertTrue(s.maxHealth() > plain);
    }

    @Test
    void beastsBecomeOnlyTheirOwnAkuma() {
        for (Akuma k : Akuma.values()) if (!k.human()) assertEquals(k, Akuma.from(k.beast));
        assertEquals(null, Akuma.from("cow"));
    }

    @Test
    void oldSaveIsRepaired() {
        Reign r = new Reign();
        Reign.Servant s = r.add(servant(false));
        s.rest = new int[12];
        r.patches = null;
        r.sane();
        assertEquals(new Reign.Servant().rest.length, s.rest.length);
        assertTrue(r.patches.isEmpty());
        assertEquals(s, r.servant(s.id));
    }
}
