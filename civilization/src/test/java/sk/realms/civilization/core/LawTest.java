package sk.realms.civilization.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import sk.realms.civilization.core.Law.Case;
import sk.realms.civilization.core.Law.Crime;
import sk.realms.civilization.core.Law.Sight;

class LawTest {
    @Test
    void witnessKnowsOnlyWhatTheySaw() {
        assertEquals(Sight.FACE, Law.sight(Crime.POCKET, 8, true, 1, 1, false, false));
        assertEquals(Sight.COAT, Law.sight(Crime.POCKET, 8, true, 1, 1, true, false), "zakrytá tvár");
        assertEquals(Sight.COAT, Law.sight(Crime.POCKET, 8, true, 1, -1, false, false), "vinník je k nemu chrbtom");
        assertEquals(Sight.COAT, Law.sight(Crime.POCKET, 20, true, 1, 1, false, false), "priďaleko na tvár");
        assertEquals(Sight.COAT, Law.sight(Crime.POCKET, 10, true, 1, 1, false, true), "v tme vidno len kabát");
        assertEquals(Sight.NONE, Law.sight(Crime.POCKET, 8, true, -1, 1, false, false), "pozerá inam a krádež nepočuť");
        assertEquals(Sight.HEARD, Law.sight(Crime.ASSAULT, 12, false, 1, 1, false, false), "bitku za stenou počuť");
        assertEquals(Sight.NONE, Law.sight(Crime.ASSAULT, 30, true, 1, 1, false, false));
    }

    @Test
    void natureDecidesSilence() {
        assertFalse(Law.bribed(80, 0, 0));
        assertTrue(Law.bribed(40, 0, 0));
        assertTrue(Law.bribed(60, 60, 0), "komu verí, tomu pomôže");
        assertTrue(Law.scared(30, 0, false));
        assertFalse(Law.scared(55, 0, false));
        assertTrue(Law.scared(55, 0, true), "zbraň pomáha");
        assertTrue(Law.notice(50, true) < Law.notice(50, false));
    }

    @Test
    void amountsStaySane() {
        long wage = 240;
        for (long purse : new long[] {0, 1, 3, 100, 1_000_000}) {
            long loot = Law.loot(purse, wage);
            assertTrue(loot >= 0 && loot <= purse && loot <= wage * 2);
        }
        for (Crime c : Crime.values()) assertTrue(Law.amends(c, 100, wage) < Law.fine(c, 100, wage), "dohoda musí byť lacnejšia než pokuta");
        long fine = 100;
        for (int i = 0; i < 20; i++) fine = Law.raise(fine, 100);
        assertEquals(300, fine);
    }

    @Test
    void newClothesHelpOnlyAgainstACoat() {
        Case c = new Case();
        c.who = "a";
        c.coat = "leather#1";
        c.sight = Sight.COAT;
        assertTrue(c.fits("a", "leather#1", false));
        assertTrue(c.fits("b", "leather#1", false), "v tom istom kabáte zastavia aj iného");
        assertFalse(c.fits("a", "", false), "prezlečený prejde");
        c.sight = Sight.FACE;
        assertTrue(c.fits("a", "", false));
        assertFalse(c.fits("a", "", true), "zakrytá tvár a iný kabát");
        c.coat = "";
        assertFalse(c.fits("b", "", false), "bežný odev nikoho cudzieho neusvedčí");
    }
}
