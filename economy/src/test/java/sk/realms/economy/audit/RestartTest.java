package sk.realms.economy.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import sk.realms.economy.core.Account;

/** Reštart servera: uložený a načítaný svet musí pokračovať presne ako svet, ktorý bežal ďalej bez prerušenia. */
class RestartTest {
    private static Map<String, Long> balances(AuditWorld w) {
        Map<String, Long> m = new TreeMap<>();
        for (Account a : w.ledger().accounts()) m.put(a.id(), a.balance());
        return m;
    }

    @Test
    void reloadedWorldContinuesIdentically() {
        AuditWorld a = new AuditWorld(11);
        Random r = new Random(11);
        java.util.List<AuditWorld.Player> ps = new java.util.ArrayList<>();
        for (int i = 0; i < 4; i++) ps.add(a.player("P" + i));
        a.run(8);
        for (AuditWorld.Player p : ps) a.grant(p.account(), 3_000_000);
        for (AuditWorld.Player p : ps) for (var g : a.marketRules().goods()) a.state.market().addToWarehouse(p.id(), g.id(), 500);
        for (int d = 0; d < 60; d++) {
            for (int i = 0; i < 40; i++) {
                try { LedgerFuzzTest.op(a, r, ps); } catch (RuntimeException e) { /* odmietnuté operácie rieši LedgerFuzzTest */ }
            }
            a.nextDay();
        }
        assertTrue(a.violations().isEmpty(), a.violations().toString());

        AuditWorld b = AuditWorld.reloaded(a, 5);
        assertEquals(balances(a), balances(b), "zostatky hneď po načítaní");
        assertTrue(b.violations().isEmpty(), b.violations().toString());

        a.random = new Random(5);
        for (int d = 0; d < 60; d++) {
            a.nextDay();
            b.nextDay();
            Map<String, Long> x = balances(a), y = balances(b);
            sameNewFirms(x, y);
            if (!x.equals(y)) {
                StringBuilder sb = new StringBuilder("deň po načítaní " + (d + 1) + ":");
                int n = 0;
                for (String k : x.keySet()) if (!x.get(k).equals(y.get(k)) && n++ < 15) sb.append("\n  ").append(k).append(" bez reštartu ").append(x.get(k)).append(" / po reštarte ").append(y.get(k));
                for (String k : y.keySet()) if (!x.containsKey(k) && n++ < 20) sb.append("\n  nový účet po reštarte ").append(k);
                throw new AssertionError(sb.toString());
            }
        }
        assertTrue(b.violations().isEmpty(), b.violations().toString());
    }

    /** Firma NPC založená po načítaní dostane v každom svete iné náhodné číslo; porovnáva sa preto podľa zostatku. */
    private static void sameNewFirms(Map<String, Long> x, Map<String, Long> y) {
        java.util.List<String> onlyX = new java.util.ArrayList<>(), onlyY = new java.util.ArrayList<>();
        for (String k : x.keySet()) if (k.startsWith("company:") && !y.containsKey(k)) onlyX.add(k);
        for (String k : y.keySet()) if (k.startsWith("company:") && !x.containsKey(k)) onlyY.add(k);
        rename(x, onlyX);
        rename(y, onlyY);
    }

    private static void rename(Map<String, Long> m, java.util.List<String> keys) {
        keys.sort(java.util.Comparator.comparing((String k) -> m.get(k)).thenComparing(k -> k));
        int n = 0;
        for (String k : keys) m.put("company:new" + n++, m.remove(k));
    }
}
