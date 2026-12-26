package sk.realms.economy.people;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LifeTest {
    /** Človek rastie do osemnástich plynulo a dospelý sa s dieťaťom nedá zameniť. */
    @Test
    void grows_smoothly_and_no_adult_is_child_sized() {
        Random rng = new Random(3);
        for (int i = 0; i < 500; i++) {
            int look = Look.random(rng, i % 2 == 0);
            double before = 0;
            for (int age = 0; age <= 60; age++) {
                double h = Life.growth(age) * Life.tall(look, age);
                assertTrue(h > before - 0.012 && h < before + (age == 0 ? 1 : 0.07), "vek " + age + ": " + before + " -> " + h);
                before = h;
            }
            assertTrue(Life.growth(100) * Life.tall(look, 100) > 0.85);
        }
        // Najvyššie desaťročné dieťa je nižšie než najnižší dospelý.
        assertTrue(Life.growth(10) * 1.05 < 0.91);
    }

    @Test
    void changes_come_year_by_year() {
        Random rng = new Random(4);
        for (int i = 0; i < 500; i++) {
            int look = Look.random(rng, i % 2 == 0);
            for (int age = 1; age <= 100; age++) {
                assertTrue(Life.grey(look, age) >= Life.grey(look, age - 1) && Life.grey(look, age) - Life.grey(look, age - 1) < 0.06);
                assertTrue(Life.wrinkles(look, age) >= Life.wrinkles(look, age - 1) && Life.bald(look, age) >= Life.bald(look, age - 1));
                assertTrue(!Life.glasses(look, age - 1) || Life.glasses(look, age));
                assertTrue(Life.stoop(age) - Life.stoop(age - 1) < 0.06);
            }
        }
    }

    /** Rod: ľudia na jednom mieste idú po sebe, každý prejde celý život od narodenia. */
    @Test
    void line_goes_from_birth_to_death_and_on() {
        UUID root = new UUID(5, 77);
        Life.Turn last = Life.turn(77, 40, 0, 66, 26, 0);
        assertEquals(new Life.Turn(0, 40), last);
        Set<UUID> people = new HashSet<>();
        for (long year = 1; year <= 800; year++) {
            Life.Turn t = Life.turn(77, 40, 0, 66, 26, year);
            if (t.generation() == last.generation()) assertEquals(last.age() + 1, t.age());
            else {
                assertEquals(new Life.Turn(last.generation() + 1, 0), t);
                assertTrue(last.age() >= 65 && last.age() <= 92, "zomrel vo veku " + last.age());
            }
            people.add(Life.heir(root, t.generation()));
            last = t;
        }
        assertTrue(people.size() >= 9 && people.contains(root), "ľudí " + people.size());
    }
}
