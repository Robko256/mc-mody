package sk.realms.elite.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class BroodTest {
    @Test
    void growsByCalendar() {
        Brood b = new Brood();
        assertEquals(Brood.Refusal.NO_PAIR, b.lay(Order.MOTH, Order.BUTTERFLY, 10, new SplittableRandom(1)));
        assertEquals(Brood.Refusal.NONE, b.lay(Order.MOTH, Order.MOTH, 10, new SplittableRandom(1)));
        assertFalse(b.grow(10));
        assertTrue(b.grow(11));
        assertEquals(Brood.LARVA, b.stage);
        assertEquals(Brood.Refusal.WRONG_FLOWER, b.feed("stone"));
        assertEquals(Brood.Refusal.NONE, b.feed(b.flower()));
        assertEquals(Brood.Refusal.NOT_HUNGRY, b.feed(b.flower()));
        // Dlhá neprítomnosť dobehne naraz.
        assertTrue(b.grow(40));
        assertEquals(Brood.ADULT, b.stage);
    }

    @Test
    void selectionReachesBestAndStops() {
        SplittableRandom r = new SplittableRandom(7);
        int a = Order.MOTH, c = Order.MOTH;
        for (int i = 0; i < 40; i++) {
            Brood b = new Brood();
            b.lay(a, c, 0, r);
            b.grow(1);
            b.feed(b.flower());
            assertTrue(Order.strength(b.piece) <= Order.BEST && Order.stamina(b.piece) <= Order.BEST);
            assertEquals(Order.MOTH, Order.kind(b.piece));
            c = a;
            a = b.piece;
        }
        assertEquals(95, Order.power(a));
        assertEquals(16, Order.days(a));
    }
}
