package sk.realms.economy.audit;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import sk.realms.economy.audit.AuditWorld.Player;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.Employment;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.finance.Loan;

/** Výkon dennej a 7-dňovej dávky pri veľkom svete. Meranie; hranica je voľná, aby test nepadal na pomalom stroji. */
class PerformanceTest {
    @Test
    void dailyBatchScales() {
        for (int n : new int[]{0, 200, 1000, 3000}) measure(n);
    }

    private void measure(int n) {
        AuditWorld w = new AuditWorld(99);
        Random r = new Random(99);
        w.run(8);
        List<Player> ps = new ArrayList<>();
        List<MarketGood> goods = w.marketRules().goods();
        long t0 = System.nanoTime();
        for (int i = 0; i < n; i++) {
            Player p = w.player("H" + i);
            ps.add(p);
            w.grant(p.account(), 400_000);
            var fr = w.state.companies().found(new sk.realms.economy.core.company.FoundingRequest("Firma " + i, CompanyType.SHOP, LegalForm.LLC,
                    sk.realms.economy.core.company.OwnerKind.PLAYER, p.id(), p.account(), 20_000, "city", "city", null), w.day, 0);
            if (!fr.ok()) throw new IllegalStateException("firma " + i + ": " + fr.refusal());
            String co = fr.company().id();
            w.state.companies().employ(co, new Employment("npc_workers", "household:city:none_cautious", true, 3, 80, w.day), w.day);
            for (int o = 0; o < 4; o++) {
                MarketGood g = goods.get(r.nextInt(goods.size()));
                w.state.market().addToWarehouse(p.id(), g.id(), 64);
                w.state.market().placeOrder(w.marketCtx(), p.id(), p.account(), g.id(), o % 2 == 0 ? CityMarket.Side.SELL : CityMarket.Side.BUY, 16,
                        Math.max(1, g.basePrice() * (o % 2 == 0 ? 3 : 1) / 2));
            }
            w.finance.credit.take(w.ctx(), p.account(), p.id(), w.npc.banks().get(i % 2).id(), 1_000, 26, Loan.NONE, "", 0);
            w.invest.invest(w.investCtx(), p.account(), "city_money", 1_000);
            w.commerce.shops.open(w.ctx(), co, "shop@" + i);
            w.commerce.forwards.post(w.ctx(), w.commerceRules, p.id(), p.name(), p.account(), goods.get(i % goods.size()).id(), 10, 100, 20);
        }
        w.wire();
        long setup = (System.nanoTime() - t0) / 1_000_000;
        java.util.Arrays.fill(w.phase, 0);
        long worstDay = 0, worstWeek = 0, sumDay = 0;
        int days = 0;
        for (int d = 0; d < 28; d++) {
            long t = System.nanoTime();
            w.nextDay();
            long ms = (System.nanoTime() - t) / 1_000;
            if (d < 7) continue; // zahriatie JVM
            if (w.day % 7 == 0) worstWeek = Math.max(worstWeek, ms); else { worstDay = Math.max(worstDay, ms); sumDay += ms; days++; }
        }
        long json = System.nanoTime();
        AuditWorld.reloaded(w, 1);
        long save = (System.nanoTime() - json) / 1_000_000;
        System.out.printf("[perf] hráčov/firiem %d: účtov %d, firiem %d, objednávok %d, úverov %d, predajní %d, transakcií v knihe %d | deň priemer %.1f ms, najhorší %.1f ms, 7. deň najhorší %.1f ms | uloženie+načítanie %d ms | príprava %d ms%n",
                n, w.ledger().accounts().size(), w.state.companies().all().size(), w.state.market().orders().size(), w.finance.credit.loans.size(),
                w.commerce.shops.shops.size(), w.ledger().journal().size(), sumDay / 1000.0 / Math.max(1, days), worstDay / 1000.0, worstWeek / 1000.0, save, setup);
        StringBuilder ph = new StringBuilder("[perf]   podľa častí za 28 dní:");
        for (int i = 0; i < w.phase.length; i++) ph.append(String.format(" %s %d ms,", AuditWorld.PHASES[i], w.phase[i] / 1_000_000));
        System.out.println(ph);
        assertTrue(w.violations().isEmpty(), w.violations().toString());
        assertTrue(worstWeek < 5_000_000, "denná dávka trvá vyše 5 s");
        // V1: pri 1 000 firmách nesmie denná dávka rásť s druhou mocninou počtu firiem (pred opravou 223 ms, z toho rebríček 215 ms).
        if (n == 1000) assertTrue(sumDay / 1000.0 / Math.max(1, days) < 100, "denná dávka pri 1 000 firmách: " + sumDay / 1000.0 / Math.max(1, days) + " ms");
    }
}
