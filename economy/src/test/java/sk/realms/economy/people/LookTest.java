package sk.realms.economy.people;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class LookTest {
    /** Postava a výška sa odvodzujú zo vzhľadu: ten istý človek vyzerá vždy rovnako a ľudia sa od seba líšia. */
    @Test
    void buildAndHeightAreStableAndVaried() {
        Random rng = new Random(7);
        int[] builds = new int[4];
        int low = 200, high = 0;
        for (int i = 0; i < 400; i++) {
            int look = Look.random(rng, i % 2 == 0);
            assertEquals(Look.build(look), Look.build(look));
            // Vyššie bity (budúce polia) vzhľad postavy nemenia.
            assertEquals(Look.height(look), Look.height(look | 1 << 24));
            builds[Look.build(look)]++;
            int h = Look.height(look);
            assertTrue(h >= 91 && h <= 109, "výška " + h);
            low = Math.min(low, h);
            high = Math.max(high, h);
        }
        for (int b : builds) assertTrue(b >= 40, "každá postava je bežná: " + java.util.Arrays.toString(builds));
        assertTrue(high - low >= 15, "rozpätie výšok " + low + " až " + high);
    }
}
