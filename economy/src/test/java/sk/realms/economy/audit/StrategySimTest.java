package sk.realms.economy.audit;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import sk.realms.economy.audit.AuditWorld.Player;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.finance.Loan;
import sk.realms.economy.finance.TradeBook;
import sk.realms.economy.invest.Listing;

/**
 * Dlhá simulácia: 364 herných dní, NPC ekonomika a hráči s rôznymi stratégiami. Test je meranie – vypíše majetok, peňažnú zásobu,
 * ceny a krachy; zlyhá len pri porušení účtovných pravidiel. Čísla sú v docs/dev/test-fable.md.
 */
class StrategySimTest {
    static final long START = 200_000;
    static final int DAYS = 364;

    @Test
    void strategiesOverAYear() {
        for (long seed : new long[]{1, 2, 3}) simulate(seed, true);
        simulate(1, false);
    }

    private void simulate(long seed, boolean active) {
        AuditWorld w = new AuditWorld(seed);
        Map<String, Player> ps = new LinkedHashMap<>();
        for (String n : List.of("pasivny", "sporitel", "akcionar", "spekulant", "dlznik", "obchodnik", "monopolista", "podvodnik", "komplic")) ps.put(n, w.player(n));
        w.run(8);
        long supply0 = w.moneySupply();
        for (Player p : ps.values()) w.grant(p.account(), START);
        String tradeCo = w.found(ps.get("obchodnik"), "Karavána", CompanyType.SHOP, LegalForm.LLC, 150_000);
        String fraudCo = w.found(ps.get("podvodnik"), "Fasáda", CompanyType.SHOP, LegalForm.JOINT_STOCK, 60_000);
        long fraudIpo = 0;
        StringBuilder log = new StringBuilder();
        long index0 = basket(w);
        List<String> bad = new ArrayList<>();

        for (int d = 0; d < DAYS; d++) {
            if (!active) {
                w.nextDay();
                if (w.day % 91 == 8 || d == DAYS - 1) macro(w, log, supply0, index0);
                continue;
            }
            var ic = w.investCtx();
            var c = w.ctx();
            List<Listing> ls = new ArrayList<>(w.invest.listings.values());
            ls.removeIf(l -> l.halted || !l.npc);
            // sporiteľ: peňažný a dlhopisový fond mesta
            if (d == 0) {
                w.invest.invest(ic, ps.get("sporitel").account(), "city_money", START / 2);
                w.invest.invest(ic, ps.get("sporitel").account(), "city_bond", START / 2);
                for (Listing l : ls) buyMax(w, ps.get("akcionar").account(), l, START / ls.size());
            }
            // špekulant: každý deň všetko do akcie, ktorá včera najviac rástla
            {
                Player p = ps.get("spekulant");
                Listing best = ls.stream().max(Comparator.comparingLong(l -> l.changeBps())).orElse(null);
                for (Listing l : w.invest.listings.values()) {
                    long have = w.invest.shares(ic, l, p.account());
                    if (have > 0 && l != best) w.invest.sell(ic, p.account(), l.id, have);
                }
                if (best != null && best.changeBps() > 0) {
                    buyMax(w, p.account(), best, w.balance(p.account()));
                }
            }
            // dlžník: berie, čo banky dajú, kupuje akcie, zakladá ich a nespláca
            if (d % 7 == 0) {
                Player p = ps.get("dlznik");
                for (var b : w.npc.banks()) {
                    w.finance.credit.take(c, p.account(), p.id(), b.id(), 3_000, 26, Loan.NONE, "", 0);
                    for (Listing l : ls) {
                        long have = w.invest.shares(ic, l, p.account());
                        if (have > 0) w.finance.credit.take(c, p.account(), p.id(), b.id(), have * l.price / 100 * 45 / 100, 26, Loan.SHARES, l.id, have);
                    }
                }
                if (!ls.isEmpty()) {
                    Listing l = ls.get(d / 7 % ls.size());
                    buyMax(w, p.account(), l, w.balance(p.account()));
                }
            }
            // obchodník: najlepší rozdiel medzi trhom mesta a cudzími mestami
            {
                Player p = ps.get("obchodnik");
                String acc = Company.accountId(tradeCo);
                var market = w.state.market();
                for (MarketGood g : w.marketRules().goods()) {
                    long have = market.warehouseOf(p.id(), g.id());
                    if (have > 0) {
                        // doviezlo sa: predaj tam, kde je to lepšie
                        market.sellNow(w.marketCtx(), p.id(), acc, g.id(), have, 0);
                    }
                }
                for (TradeBook.City city : TradeBook.City.values()) {
                    MarketGood bestG = null;
                    double bestR = 1.10;
                    boolean bestExport = false;
                    for (MarketGood g : w.marketRules().goods()) {
                        long units = Math.min(256, g.targetStock() / 4);
                        if (units <= 0) continue;
                        long local = market.quoteBuy(g.id(), units, w.marketRules()).amount();
                        long localSell = market.quoteSell(g.id(), units, w.marketRules()).amount();
                        var qe = w.finance.trade.quote(c, city, g.id(), units, true, false, false);
                        var qi = w.finance.trade.quote(c, city, g.id(), units, false, false, false);
                        if (local > 0 && qe.exportNet() / (double) local > bestR) { bestR = qe.exportNet() / (double) local; bestG = g; bestExport = true; }
                        if (qi.importCost() > 0 && localSell / (double) qi.importCost() > bestR) { bestR = localSell / (double) qi.importCost(); bestG = g; bestExport = false; }
                    }
                    if (bestG == null) continue;
                    long units = Math.min(256, bestG.targetStock() / 4);
                    if (bestExport) {
                        market.buyNow(w.marketCtx(), p.id(), acc, bestG.id(), units, Long.MAX_VALUE);
                        long got = market.warehouseOf(p.id(), bestG.id());
                        if (got > 0) w.finance.trade.send(c, p.id(), tradeCo, city, bestG.id(), got, true, false, false);
                    } else {
                        w.finance.trade.send(c, p.id(), tradeCo, city, bestG.id(), units, false, false, false);
                    }
                }
            }
            // monopolista: skúpi chlieb v meste a ponúka ho o polovicu drahšie
            {
                Player p = ps.get("monopolista");
                var market = w.state.market();
                String good = "minecraft:bread";
                long stock = market.stockOf(good);
                long ask = market.ask(good, w.marketRules());
                if (stock > 0 && w.balance(p.account()) > ask * 20) market.buyNow(w.marketCtx(), p.id(), p.account(), good, Math.min(stock, w.balance(p.account()) / Math.max(1, ask) / 2), Long.MAX_VALUE);
                for (var o : market.ordersOf(p.id())) market.cancel(w.marketCtx(), p.id(), o.id());
                long have = market.warehouseOf(p.id(), good);
                if (have > 0) market.placeOrder(w.marketCtx(), p.id(), p.account(), good, CityMarket.Side.SELL, have, Math.max(1, ask * 3 / 2));
            }
            // podvodník: komplic posiela firme „tržby“, podvodník mu ich vracia; potom firma na burzu a predaj akcií
            {
                Player p = ps.get("podvodnik"), k = ps.get("komplic");
                String acc = Company.accountId(fraudCo);
                if (d % 7 == 3 && w.state.companies().company(fraudCo).map(Company::active).orElse(false)) {
                    long amount = Math.min(150_000, w.balance(k.account()));
                    w.ledger().transfer(TxType.CARD_PAYMENT, k.account(), acc, amount, "tovar", null, w.day, 0);
                    long out = Math.max(0, w.balance(acc) - 60_000);
                    w.state.companies().withdraw(fraudCo, p.account(), out, null, w.day, 0);
                    w.ledger().transfer(TxType.TRANSFER, p.account(), k.account(), Math.min(w.balance(p.account()), amount), "späť", null, w.day, 0);
                }
                if (!w.invest.listings.containsKey(fraudCo)) {
                    if (w.invest.listingCheck(ic, fraudCo) == sk.realms.economy.invest.InvestMarket.Refusal.NONE) {
                        // trh kúpi najviac toľko, koľko má firma na účte: majiteľ tam pred vstupom vloží všetko
                        long wealthBefore = w.wealth(p) + w.wealth(k);
                        w.state.companies().deposit(fraudCo, p.account(), w.balance(p.account()), null, w.day, 0);
                        var lr = w.invest.list(ic, p.account(), p.id(), fraudCo, 300);
                        for (long fl = 290; !lr.ok() && fl >= 50; fl -= 10) lr = w.invest.list(ic, p.account(), p.id(), fraudCo, fl);
                        if (!lr.ok()) { w.state.companies().withdraw(fraudCo, p.account(), Math.max(0, w.balance(acc) - 60_000), null, w.day, 0); if (d % 28 != 0) continue; }
                        long got = w.balance(p.account());
                        long sold = Listing.SHARES - (w.invest.listings.containsKey(fraudCo) ? w.invest.shares(ic, w.invest.listings.get(fraudCo), p.account()) : Listing.SHARES);
                        var dv = w.invest.dividend(ic, p.id(), fraudCo, Math.max(0, w.balance(acc) - 60_000));
                        log.append(String.format("%n  deň %d: Fasáda na burzu: %s, za 30 %% akcií %,d, dividenda %s, hotovosť dvojice pred %,d / po %,d", w.day,
                                lr.ok() ? "áno, predaných akcií " + sold : lr.refusal(), got, dv.ok(), wealthBefore, w.balance(p.account()) + w.balance(k.account()) + w.balance(acc)));
                        fraudIpo += got;
                    }
                }
            }
            w.nextDay();
            if (bad.isEmpty()) bad.addAll(w.violations());
            if (w.day % 91 == 8 || d == DAYS - 1) macro(w, log, supply0, index0);
        }
        StringBuilder out = new StringBuilder("[sim] seed " + seed + (active ? "" : " BEZ HRÁČOV") + " po " + DAYS + " dňoch (štart " + START + " €):");
        for (var e : ps.entrySet()) {
            Player p = e.getValue();
            long debt = w.finance.credit.debt(p.account());
            out.append(String.format("%n  %-12s majetok %,10d  dlh %,9d  hotovosť %,10d", e.getKey(), w.wealth(p), debt, w.balance(p.account())));
        }
        out.append(String.format("%n  podvodník predajom akcií po IPO získal %,d", fraudIpo));
        out.append(log);
        Map<String, Long> by = new java.util.TreeMap<>();
        for (var a : w.ledger().accounts()) if (a.balance() != 0 && !a.id().startsWith("player:")) by.merge(a.id().replaceAll("^(household):.*", "$1").replaceAll("^company:.*", "company"), a.balance(), Long::sum);
        out.append("\n[sim] kde sú peniaze (bez hráčov): ").append(by);
        out.append("\n[sim] zdroje a zániky peňazí:").append(w.flowReport());
        System.out.println(out);
        assertTrue(bad.isEmpty(), bad.toString());
    }

    /** Kúpi najviac akcií, na koľko má účet a koľko burza ponúka. */
    private static long buyMax(AuditWorld w, String account, Listing l, long budget) {
        var ic = w.investCtx();
        long hi = Math.min(Listing.SHARES, w.invest.shares(ic, l, sk.realms.economy.invest.InvestMarket.MARKET_ACCOUNT)), lo = 0;
        budget = Math.min(budget, w.balance(account));
        while (lo < hi) {
            long mid = (lo + hi + 1) / 2;
            if (w.invest.buyCost(ic.rules(), l, mid) <= budget) lo = mid; else hi = mid - 1;
        }
        return lo > 0 && w.invest.buy(ic, account, l.id, lo).ok() ? lo : 0;
    }

    private static void macro(AuditWorld w, StringBuilder log, long supply0, long index0) {
        long firms = w.npc.firms().stream().filter(f -> f.active()).count();
        long banks = w.npc.banks().stream().filter(b -> b.active()).count();
        long firmCash = w.npc.firms().stream().mapToLong(f -> w.balance(f.accountId())).sum();
        long bankCash = w.npc.banks().stream().mapToLong(b -> w.balance(b.accountId())).sum();
        long loans = -w.npc.banks().stream().mapToLong(b -> w.balance(b.creditAccountId())).sum();
        log.append(String.format("%n  deň %3d: NPC firmy hotovosť %,d, banky %,d, úvery bánk %,d, pokladnica mesta %,d", w.day, firmCash, bankCash, loans, w.balance("city:city")));
        long house = w.npc.groups().stream().mapToLong(g -> w.balance(g.accountId())).sum();
        log.append(String.format("%n  deň %3d: peniaze %,d (%+d %%), košík %d %%, NPC firmy %d, banky %d, domácnosti %,d, burza vytvorila %,d, CB %,d, mestá %,d / %,d",
                w.day, w.moneySupply(), (w.moneySupply() - supply0) * 100 / supply0, basket(w) * 100 / Math.max(1, index0), firms, banks, house,
                -w.balance("market:city"), -w.balance(Ledger.ISSUANCE), -w.balance("trade:port"), -w.balance("trade:high")));
                }

    private static long basket(AuditWorld w) {
        long sum = 0;
        for (MarketGood g : w.marketRules().goods()) sum += w.state.market().mid(g.id(), w.marketRules()) * 100 / Math.max(1, g.basePrice());
        return sum;
    }
}
