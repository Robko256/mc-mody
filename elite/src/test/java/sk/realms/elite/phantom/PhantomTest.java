package sk.realms.elite.phantom;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import sk.realms.elite.phantom.Phantom.Power;
import sk.realms.elite.phantom.Phantom.Refusal;

class PhantomTest {
    private static Phantom fresh() {
        Phantom p = new Phantom();
        p.appoint(new UUID(1, 2));
        return p;
    }

    @Test
    void hallHoldsSixFaces() {
        Phantom p = fresh();
        for (int i = 0; i < Phantom.FACES; i++) assertNotNull(p.create("Tvár " + i, i, 1, ""));
        assertNull(p.create("Siedma", 7, 1, ""));
        assertEquals(6, p.faces.stream().map(f -> f.person).distinct().count());
    }

    @Test
    void stolenFaceIsNotDoubledNorEdited() {
        Phantom p = fresh();
        var a = p.steal("r", "o", "Ján", 5, 1, "guard");
        assertSame(a, p.steal("r", "o", "Ján", 5, 1, "smith"));
        assertEquals("smith", a.garb);
        assertEquals("o", a.person);
        assertEquals(Refusal.EMPTY, p.rename(a.id, "Iný"));
        assertEquals(Refusal.EMPTY, p.reshape(a.id, 1, 1, ""));
    }

    @Test
    void nameIsCleaned() {
        Phantom p = fresh();
        var f = p.create("A", 1, 1, "");
        assertEquals(Refusal.EMPTY, p.rename(f.id, " §# "));
        assertEquals(Refusal.NONE, p.rename(f.id, "#Matej\nDlhý".repeat(5)));
        assertTrue(f.name.length() <= Phantom.NAME && !f.name.contains("#") && !f.name.contains("\n"));
    }

    @Test
    void liesRestForSeconds() {
        for (Power p : Power.values()) assertTrue(p.wait > 0 && p.wait <= 60, p + " má čakať sekundy");
    }

    @Test
    void brokenRecordIsRepaired() {
        Phantom p = fresh();
        p.worn = 99;
        p.faces = null;
        p.days = null;
        p.sane();
        assertEquals(0, p.worn);
        assertNull(p.worn());
        assertNull(p.next());
    }
}
