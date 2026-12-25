package sk.realms.economy.npc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import sk.realms.economy.api.Prestige;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Výsadné meno: spodná hranica povesti banky platí len pre majiteľa, ktorého určí cudzí mod. */
class PrestigeTest {
    private static final String FOUNDER = "00000000-0000-0000-0000-000000000001", MEMBER = "00000000-0000-0000-0000-000000000002", OTHER = "00000000-0000-0000-0000-000000000003";

    private static void elite() {
        Prestige.setSource(new Prestige.Source() {
            @Override public boolean finance(String owner) { return owner.equals(FOUNDER); }

            @Override public boolean trade(String owner) { return owner.equals(MEMBER); }
        });
    }

    @AfterEach
    void clear() { Prestige.setSource(null); }

    @Test
    void withoutSourceNothingChanges() {
        NpcBank b = NpcBank.player("p1", "c1", FOUNDER, "Banka", 40);
        b.setReputation(10);
        assertEquals(10, b.reputation());
        assertFalse(Prestige.finance(FOUNDER) || Prestige.trade(MEMBER));
    }

    @Test
    void onlyTheFounderHoldsTheFloor() {
        elite();
        NpcBank mine = NpcBank.player("p1", "c1", FOUNDER, "Moja", 40), members = NpcBank.player("p2", "c2", MEMBER, "Člen", 40), other = NpcBank.player("p3", "c3", OTHER, "Cudzia", 40);
        assertEquals(Prestige.BANK_FLOOR, mine.reputation());
        assertEquals(40, members.reputation());
        assertEquals(40, other.reputation());
        // Škandál ani fáma ju pod hranicu nedostanú, ostatné padajú.
        for (NpcBank b : new NpcBank[]{mine, members, other}) b.setReputation(b.reputation() - 30);
        assertEquals(Prestige.BANK_FLOOR, mine.reputation());
        assertEquals(10, members.reputation());
        mine.setReputation(97);
        assertEquals(97, mine.reputation());
        // Banka mesta (bez majiteľa) výsadu nemá.
        NpcBank city = new NpcBank("city", 100, 500, 3, 50, 1_000);
        city.setReputation(20);
        assertEquals(20, city.reputation());
    }

    @Test
    void membersGetOnlyTheCheaperLoan() {
        elite();
        assertTrue(Prestige.finance(FOUNDER) && Prestige.trade(FOUNDER));
        assertTrue(Prestige.trade(MEMBER) && !Prestige.finance(MEMBER));
        assertFalse(Prestige.trade(OTHER) || Prestige.finance(OTHER) || Prestige.finance("") || Prestige.finance(null));
        // Bez registra firiem sa firma nedá priradiť majiteľovi.
        Prestige.bind(null);
        assertFalse(Prestige.financeFirm("c1") || Prestige.tradeAccount("company:c1"));
        assertEquals(5_000, Prestige.trust(5_000, "c1"));
    }
}
