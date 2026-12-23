package sk.realms.economy.audit;
import org.junit.jupiter.api.Test;
/** Meranie: NPC ekonomika 4 herné roky bez hráčov (kam tečú peniaze, krachy, ceny). Čísla v docs/dev/test-fable.md. */
class NpcLongRunTest {
    @Test void fourYearsWithoutPlayers() {
        for (long seed : new long[]{1, 2}) {
            AuditWorld w = new AuditWorld(seed);
            for (int d = 1; d <= 1456; d++) {
                w.nextDay();
                if (d % 182 == 0) {
                    long house = w.npc.groups().stream().mapToLong(g -> w.balance(g.accountId())).sum();
                    long firms = w.npc.firms().stream().filter(f -> f.active()).count();
                    long firmCash = w.npc.firms().stream().mapToLong(f -> w.balance(f.accountId())).sum();
                    long mag = w.ledger().accounts().stream().filter(a -> a.id().startsWith("magnate:")).mapToLong(a -> a.balance()).sum();
                    long banks = w.npc.banks().stream().filter(b -> b.active()).count();
                    long idx = 0; for (var g : w.marketRules().goods()) idx += w.state.market().mid(g.id(), w.marketRules()) * 100 / g.basePrice();
                    System.out.println("[long] seed " + seed + " deň " + d + " domácnosti " + house + " firmy " + firms + "/" + w.npc.firms().size() + " hotovosť firiem " + firmCash + " magnáti " + mag + " banky " + banks + " mesto " + w.balance("city:city") + " košík " + idx / w.marketRules().goods().size() + " % peniaze " + w.moneySupply() + " CB sadzba " + w.state.centralBank().baseRateBps());
                }
            }
            org.junit.jupiter.api.Assertions.assertTrue(w.violations().isEmpty(), w.violations().toString());
            org.junit.jupiter.api.Assertions.assertTrue(w.npc.firms().stream().filter(f -> f.active()).count() >= 6, "hospodárstvo mesta skolabovalo");
        }
    }
}
