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

    @Test
    void surnames_have_one_female_form_each() {
        Set<String> women = new HashSet<>();
        for (String s : Surnames.ALL) assertTrue(women.add(Surnames.feminine(s)), s);
        assertEquals("Vargová", Surnames.feminine("Varga"));
        assertEquals("Novotná", Surnames.feminine("Novotný"));
        assertEquals("Oravcová", Surnames.feminine("Oravec"));
        assertEquals("Vlčková", Surnames.feminine("Vlček"));
        assertEquals("Lakatošová", Surnames.feminine("Lakatoš"));
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < Surnames.ALL.size(); i++) seen.add(Surnames.at(false, i));
        assertEquals(Surnames.ALL.size(), seen.size());
    }
}
