package sk.realms.governance.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.governance.core.FiscalTest.World;

/** Zahraničie: zmluva mení clo a dá sa vypovedať, spolok delí peniaze a vzťahy majú následky. */
class DiplomacyTest {
    private static final UUID ME = FiscalTest.ME;

    private static World world() {
        World w = new World(Form.ABSOLUTE_MONARCHY, s -> { });
        w.ledger.transfer(TxType.OPERATOR, Ledger.ISSUANCE, w.s.account(), 200_000, "", null, w.day, 0);
        return w;
    }

    private static void days(World w, int n) {
        for (int i = 0; i < n; i++) {
            w.run(1);
            w.realm.worldDay(w.day, s -> w.env());
            assertEquals(0, w.ledger.checksum());
        }
    }

    private static Nation port(World w) { return w.realm.nation("port"); }

    @Test
    void treatyRemovesDutyAndNoticeBringsItBack() {
        World w = world();
        Nation n = port(w);
        assertEquals(5, Diplomacy.duty(w.realm, w.s, n, true));
        assertEquals(Realm.Refusal.NONE, w.realm.duty(w.s, ME, "port", 20, w.day));
        // Naše vyššie clo krajina oplatí rovnakým.
        assertEquals(20, Diplomacy.duty(w.realm, w.s, n, true));
        assertEquals(20, Diplomacy.duty(w.realm, w.s, n, false));
        assertEquals(Realm.Refusal.NONE, w.realm.treaty(w.s, ME, "port", Treaty.Kind.TRADE, 1, w.day));
        assertEquals(Realm.Refusal.PENDING, w.realm.treaty(w.s, ME, "port", Treaty.Kind.TRADE, 1, w.day));
        Diplomacy.relation(w.realm, Diplomacy.key(w.s), "port").value = 60;
        days(w, 1);
        assertNotNull(Diplomacy.active(w.realm, Diplomacy.key(w.s), "port", Treaty.Kind.TRADE), Diplomacy.wants(w.realm, w.s, n, Treaty.Kind.TRADE).toString());
        assertEquals(0, Diplomacy.duty(w.realm, w.s, n, true));
        assertEquals(0, Diplomacy.duty(w.realm, w.s, n, false));
        assertEquals(Realm.Refusal.NONE, w.realm.treaty(w.s, ME, "port", Treaty.Kind.TRADE, 0, w.day));
        days(w, 6);
        assertEquals(0, Diplomacy.duty(w.realm, w.s, n, true));
        days(w, 1);
        assertEquals(20, Diplomacy.duty(w.realm, w.s, n, true));
    }

    @Test
    void breakingATreatyHurtsMoreThanNotice() {
        World a = world(), b = world();
        for (World w : new World[]{a, b}) {
            Diplomacy.relation(w.realm, Diplomacy.key(w.s), "port").value = 80;
            assertEquals(Realm.Refusal.NONE, w.realm.treaty(w.s, ME, "port", Treaty.Kind.PACT, 1, w.day));
            days(w, 1);
        }
        assertEquals(Realm.Refusal.NONE, a.realm.treaty(a.s, ME, "port", Treaty.Kind.PACT, 0, a.day));
        assertEquals(Realm.Refusal.NONE, b.realm.treaty(b.s, ME, "port", Treaty.Kind.PACT, 2, b.day));
        assertNull(Diplomacy.active(b.realm, Diplomacy.key(b.s), "port", Treaty.Kind.PACT));
        days(a, 14);
        days(b, 14);
        int notice = Diplomacy.relation(a.realm, Diplomacy.key(a.s), "port").value, broken = Diplomacy.relation(b.realm, Diplomacy.key(b.s), "port").value;
        assertTrue(broken + 10 < notice, broken + " " + notice);
    }

    @Test
    void embargoClosesTheBorderAndGiftsHelp() {
        World w = world();
        days(w, 7);
        int before = Diplomacy.relation(w.realm, Diplomacy.key(w.s), "high").value;
        long had = w.ledger.balance(w.s.account());
        assertEquals(Realm.Refusal.NONE, w.realm.gift(w.s, ME, "high", 5_000, w.env()));
        assertEquals(had - 5_000, w.ledger.balance(w.s.account()));
        assertEquals(5_000, w.ledger.balance("trade:high"));
        days(w, 7);
        int after = Diplomacy.relation(w.realm, Diplomacy.key(w.s), "high").value;
        assertTrue(after > before, before + " " + after);
        assertFalse(Diplomacy.closed(w.realm, w.s, "high"));
        assertEquals(Realm.Refusal.NONE, w.realm.embargo(w.s, ME, "high", true, w.day));
        assertTrue(Diplomacy.closed(w.realm, w.s, "high"));
        assertFalse(Diplomacy.closed(w.realm, w.s, "port"));
        days(w, 28);
        assertTrue(Diplomacy.relation(w.realm, Diplomacy.key(w.s), "high").value < 30);
        assertTrue(w.s.abroad < 0);
    }

    @Test
    void leagueIsDutyFreeAndSharesItsMoney() {
        World w = world();
        w.s.taxes.put(Tax.INCOME, 20);
        assertEquals(Realm.Refusal.NONE, w.realm.league(w.s, ME, Motion.FOUND, "Spolok miest", w.day));
        League l = w.realm.leagues.getFirst();
        Relation rel = Diplomacy.relation(w.realm, Diplomacy.key(w.s), "port");
        rel.value = 95;
        rel.favour = 30;
        assertEquals(Realm.Refusal.NONE, w.realm.league(w.s, ME, Motion.INVITE, "port", w.day));
        days(w, 1);
        assertTrue(l.members.contains("port"), Diplomacy.wants(w.realm, w.s, port(w), 0, 0).toString());
        assertEquals(0, Diplomacy.duty(w.realm, w.s, port(w), true));
        assertEquals(Realm.Refusal.NONE, w.realm.league(w.s, ME, Motion.RULES + 100 + 5, "", w.day));
        assertEquals(1, l.level, Diplomacy.wants(w.realm, w.s, port(w), 1, 5).toString());
        days(w, 14);
        assertTrue(w.ledger.accounts().stream().anyMatch(a -> a.id().equals(l.account())));
        assertTrue(w.s.fiscal.stream().anyMatch(d -> d.abroad != 0));
        assertEquals(Realm.Refusal.NONE, w.realm.league(w.s, ME, Motion.LEAVE, "", w.day));
        assertEquals(5, Diplomacy.duty(w.realm, w.s, port(w), true));
    }

    @Test
    void neighboursActOnTheirOwn() {
        World w = world();
        days(w, 112);
        System.out.println("SVET " + w.realm.treaties.stream().map(t -> t.kind + " " + t.status + " " + t.by.length()).toList() + " "
                + Diplomacy.relation(w.realm, Diplomacy.key(w.s), "port").value + " " + Diplomacy.relation(w.realm, Diplomacy.key(w.s), "high").value);
        assertTrue(w.s.records.stream().anyMatch(e -> e.key().startsWith("treaty.") || e.key().equals("motion.treaty")), "Sused za herný rok nič neponúkol");
    }
}
