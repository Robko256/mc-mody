package sk.realms.elite.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderTest {
    private final UUID a = UUID.randomUUID(), b = UUID.randomUUID();

    @Test
    void oneFounderSevenSeats() {
        Order o = new Order();
        assertNull(o.founder());
        assertEquals(Order.Refusal.NONE, o.appoint(a));
        assertEquals(Order.Refusal.ALREADY, o.appoint(a));
        assertEquals(Order.Refusal.TAKEN, o.appoint(b));
        assertEquals(Order.SEATS, o.seats.size());
        assertEquals(a, o.founder());
        assertEquals(Order.Refusal.NONE, o.dismiss());
        assertEquals(Order.Refusal.EMPTY, o.dismiss());
        assertEquals(Order.Refusal.NONE, o.appoint(b));
    }

    @Test
    void caneCarriesThree() {
        Order o = new Order();
        o.appoint(a);
        assertEquals(Order.Refusal.NOT_FOUNDER, o.store(b, Order.MOTH));
        assertEquals(Order.Refusal.NONE, o.store(a, Order.MOTH));
        assertEquals(Order.Refusal.NONE, o.store(a, Order.BUTTERFLY));
        assertEquals(Order.Refusal.NONE, o.store(a, Order.MOTH));
        assertEquals(Order.Refusal.FULL, o.store(a, Order.BUTTERFLY));
        assertEquals(-1, o.release(b));
        assertEquals(Order.MOTH, o.release(a));
        assertEquals(Order.BUTTERFLY, o.release(a));
        assertEquals(Order.MOTH, o.release(a));
        assertEquals(-1, o.release(a));
        assertTrue(o.member(a).carried);
    }

    @Test
    void caneKeepsSpecies() {
        Order o = new Order();
        o.appoint(a);
        for (int k = 0; k < 2; k++) for (int s = 0; s < Order.SPECIES; s++) {
            int p = Order.piece(k, s);
            assertEquals(k, Order.kind(p));
            assertEquals(s, Order.species(p));
        }
        o.store(a, Order.piece(Order.MOTH, 4));
        o.store(a, Order.piece(Order.BUTTERFLY, 2));
        assertTrue(o.member(a).has(Order.MOTH) && o.member(a).has(Order.BUTTERFLY));
        assertEquals(Order.Refusal.NONE, o.spend(a, Order.MOTH));
        assertEquals(Order.Refusal.EMPTY, o.spend(a, Order.MOTH));
        assertEquals(Order.piece(Order.BUTTERFLY, 2), o.release(a));
    }

    @Test
    void formAndLook() {
        Order o = new Order();
        o.appoint(a);
        assertEquals(Order.Refusal.NOT_FOUNDER, o.flip(b));
        assertFalse(o.member(a).magic);
        o.flip(a);
        assertTrue(o.member(a).magic && o.member(a).transformed);
        o.flip(a);
        assertFalse(o.member(a).magic);
        assertEquals(Order.Refusal.NONE, o.look(a, 0));
        assertEquals(Order.Refusal.EMPTY, o.look(a, Order.LOOKS));
        assertEquals(0, o.member(a).look);
    }

    @Test
    void savesAndRepairs() {
        Order o = new Order();
        o.appoint(a);
        o.store(a, Order.BUTTERFLY);
        o.flip(a);
        Gson gson = new Gson();
        Order back = gson.fromJson(gson.toJson(o), Order.class).sane();
        assertTrue(back.isFounder(a) && back.member(a).magic);
        assertEquals(List.of(Order.BUTTERFLY), back.member(a).cane);
        Order old = gson.fromJson("{\"seats\":[\"" + a + "\"],\"members\":{\"" + a + "\":{\"look\":7}}}", Order.class).sane();
        assertEquals(Order.SEATS, old.seats.size());
        assertEquals(0, old.member(a).look);
        assertEquals(Brood.NESTS, old.nests.size());
        assertTrue(old.member(a).cane.isEmpty());
    }

    /** Zakladateľ koná vždy len za jednu pozíciu; hráč na pozícii skúšku ukončí aj bez zásahu. */
    @Test
    void founderTriesFreeSeats() {
        Order o = new Order();
        o.appoint(a);
        o.store(a, Order.MOTH);
        assertEquals(Order.Refusal.NOT_FOUNDER, o.tryOn(b, 4));
        assertEquals(Order.Refusal.EMPTY, o.tryOn(a, Order.SEATS));
        assertEquals(Order.Refusal.NONE, o.tryOn(a, 4));
        assertEquals(4, o.role(a));
        assertTrue(o.isFounder(a));
        assertFalse(o.acts(a, 0));
        assertEquals(-1, o.release(a));
        assertEquals(Order.Refusal.NOT_FOUNDER, o.flip(a));
        o.seats.set(4, b.toString());
        assertEquals(0, o.role(a));
        assertEquals(4, o.role(b));
        assertEquals(Order.Refusal.NONE, o.tryOn(a, 0));
        assertEquals(Order.Refusal.TAKEN, o.tryOn(a, 4));
        assertEquals(1, o.member(a).cane.size());
        Order back = new Gson().fromJson("{\"trial\":99}", Order.class).sane();
        assertEquals(0, back.trial);
    }
}
