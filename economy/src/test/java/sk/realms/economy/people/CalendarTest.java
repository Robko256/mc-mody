package sk.realms.economy.people;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CalendarTest {
    @Test
    void names_are_unusual_and_unique() {
        Set<String> all = new HashSet<>(Calendar.MEN);
        all.addAll(Calendar.WOMEN);
        assertEquals(Calendar.MEN.size() + Calendar.WOMEN.size(), all.size(), "meno je v zozname dvakrát");
        for (String plain : List.of("Peter", "Martin", "Ján", "Jozef", "Tomáš", "Anna", "Mária", "Katarína", "Eva", "Zuzana")) assertTrue(!all.contains(plain), plain);
        for (String wanted : List.of("Zita", "Nadežda", "Uršuľa", "Sergej", "Klement")) assertTrue(all.contains(wanted), wanted);
    }

    /** Poradie prejde celý zoznam, kým sa prvé meno zopakuje. */
    @Test
    void order_uses_every_name() {
        for (boolean female : new boolean[]{false, true}) {
            Set<String> seen = new HashSet<>();
            for (int i = 0; i < Calendar.of(female).size(); i++) seen.add(Calendar.at(female, i));
            assertEquals(Calendar.of(female).size(), seen.size());
        }
    }
}
