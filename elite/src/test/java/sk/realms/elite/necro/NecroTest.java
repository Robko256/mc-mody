package sk.realms.elite.necro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import sk.realms.elite.necro.Necro.Kind;
import sk.realms.elite.necro.Necro.Refusal;
import sk.realms.elite.necro.Necro.State;

/** Pravidlá Nekromanta: jedna pozícia, duše, klietka, stropy armády, odpočinok a Kosa. */
class NecroTest {
    private static Necro with(int souls) {
        Necro n = new Necro();
        for (int i = 0; i < souls; i++) n.take();
        return n;
    }

    @Test
    void onePosition() {
        Necro n = new Necro();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        assertEquals(Refusal.NONE, n.appoint(a));
        assertEquals(Refusal.ALREADY, n.appoint(a));
        assertEquals(Refusal.TAKEN, n.appoint(b));
        n.take();
        assertEquals(Refusal.NONE, n.dismiss());
        assertEquals(Refusal.EMPTY, n.dismiss());
        assertEquals(Refusal.NONE, n.appoint(b));
        assertEquals(1, n.souls, "duše ostávajú pozícii");
    }

    @Test
    void cageHoldsThree() {
        Necro n = new Necro();
        for (int i = 0; i < Necro.CAGE; i++) assertEquals(Refusal.NONE, n.cage("duša " + i));
        assertEquals(Refusal.FULL, n.cage("štvrtá"));
        assertEquals(Refusal.EMPTY, n.dissolve(3));
        assertEquals(Refusal.NONE, n.dissolve(1));
        assertEquals(Necro.RARE_WORTH, n.souls);
        assertEquals("duša 2", n.cage.get(1).name);
    }

    @Test
    void raisingUsesOnlyTheSoulOfTheDead() {
        Necro n = new Necro();
        for (int i = 0; i < Necro.MAX_UNITS; i++) assertNotNull(n.raise(Kind.ZOMBIE, 0));
        assertEquals(0, n.souls);
        assertNull(n.raise(Kind.ZOMBIE, 0), "evidencia má strop");
    }

    @Test
    void limits() {
        Necro n = with(20);
        for (int i = 0; i < 6; i++) n.field(n.raise(Kind.WITHER_SKELETON, 0), 0);
        assertEquals(24, n.activePoints());
        assertEquals(Refusal.PERSONAL_LIMIT, n.room(Kind.ZOMBIE, 24, 60, 0));
        assertEquals(Refusal.NONE, n.room(Kind.ZOMBIE, 25, 60, 35));
        assertEquals(Refusal.SERVER_LIMIT, n.room(Kind.ZOMBIE, 30, 60, 36));
    }

    @Test
    void fallenRestsOneDay() {
        Necro n = with(5);
        Necro.Unit u = n.raise(Kind.SKELETON, 0);
        n.field(u, 0);
        n.fell(u, 100);
        assertNull(n.ready(Kind.SKELETON, 100));
        assertFalse(n.rest(100 + Necro.DAY - 1));
        assertTrue(n.rest(100 + Necro.DAY));
        assertSame(u, n.ready(Kind.SKELETON, 100 + Necro.DAY));
        n.field(u, 0);
        n.fell(u, 0);
        assertEquals(Refusal.NONE, n.wake(Kind.SKELETON, 1));
        assertEquals(5 - Necro.WAKE_COST, n.souls);
        assertEquals(Refusal.EMPTY, n.wake(Kind.SKELETON, 1));
    }

    @Test
    void reserveHeals() {
        Necro n = with(1);
        Necro.Unit u = n.raise(Kind.ZOMBIE, 0);
        int body = n.field(u, 0);
        n.recall(u, 10, true, 1000);
        assertEquals(10, Necro.healthNow(u, 1000));
        assertEquals(60, Necro.healthNow(u, 1000 + Necro.HEAL_TIME / 2));
        assertEquals(100, Necro.healthNow(u, 1000 + Necro.HEAL_TIME * 5L));
        assertEquals(body + 1, n.field(u, 2000), "nové telo má nové poradie");
        n.recall(u, 50, false, 3000);
        assertTrue(n.found(u, u.body));
        assertFalse(n.found(u, u.body), "tú istú výzbroj telo odovzdá len raz");
    }

    @Test
    void scytheReturnsAfterADay() {
        Necro n = new Necro();
        assertEquals(Refusal.NONE, n.call(0, false));
        assertEquals(Refusal.TOO_SOON, n.call(Necro.DAY - 1, false));
        assertEquals(Refusal.NONE, n.call(Necro.DAY, false));
        assertEquals(Refusal.NONE, n.call(Necro.DAY + 5, true));
        assertEquals(3, n.serial);
    }

    @Test
    void savesAndLoads() {
        Necro n = with(3);
        n.appoint(UUID.randomUUID());
        n.cage("Kráľ");
        n.field(n.raise(Kind.PHANTOM, 7), 9);
        Gson g = new Gson();
        Necro back = g.fromJson(g.toJson(n), Necro.class).sane();
        assertEquals(n.who, back.who);
        assertEquals(State.ACTIVE, back.units.getFirst().state);
        assertEquals(Kind.PHANTOM, back.units.getFirst().kind());
        assertEquals("Kráľ", back.cage.getFirst().name);
        assertEquals(0, g.fromJson("{}", Necro.class).sane().units.size());
    }
}
