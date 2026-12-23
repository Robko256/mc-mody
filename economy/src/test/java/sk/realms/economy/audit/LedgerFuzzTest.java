package sk.realms.economy.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import sk.realms.economy.audit.AuditWorld.Player;
import sk.realms.economy.capital.FundBook;
import sk.realms.economy.core.BankRules;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.CommercialBank;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.Tuning;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.Employment;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Loan;
import sk.realms.economy.finance.TradeBook;
import sk.realms.economy.invest.FundType;
import sk.realms.economy.invest.Listing;

/**
 * Tisíce náhodných operácií s pevným seedom nad celou Economy. Po každej operácii musí sedieť účtovná kniha
 * (súčet = 0, žiadny bežný účet v mínuse, zábezpeky = objednávky, akcie každej firmy = 1000) a nič nesmie spadnúť.
 */
class LedgerFuzzTest {
    private static final long[] AMOUNTS = {-1_000_000_000_000L, -1, 0, 1, 2, 7, 99, 100, 101, 999, 1_000, 5_000, 20_000, 99_999, 500_000,
            999_999_999L, 1_000_000_000_000L, Long.MAX_VALUE / 4, Long.MAX_VALUE, Long.MIN_VALUE};

    @AfterEach
    void clear() { Tuning.clear(); }

    @Test
    void randomOperationsKeepTheBookBalanced() {
        for (long seed : new long[]{20261222L, 7L, 424242L}) fuzz(seed, 150, 40);
    }

    private void fuzz(long seed, int days, int opsPerDay) {
        AuditWorld w = new AuditWorld(seed);
        Random r = new Random(seed);
        List<Player> ps = new ArrayList<>();
        for (int i = 0; i < 4; i++) ps.add(w.player("P" + i));
        w.run(8);
        for (Player p : ps) w.grant(p.account(), 3_000_000);
        // Tovar v sklade trhoviska (ako po vložení predmetov z inventára).
        for (Player p : ps) for (MarketGood g : w.marketRules().goods()) w.state.market().addToWarehouse(p.id(), g.id(), 500);
        List<String> errors = new ArrayList<>();
        int done = 0;
        for (int d = 0; d < days; d++) {
            for (int i = 0; i < opsPerDay; i++) {
                String what = "?";
                try {
                    what = op(w, r, ps);
                    done++;
                } catch (RuntimeException e) {
                    errors.add("seed " + seed + " deň " + w.day + " " + what + ": " + e);
                }
                List<String> bad = w.violations();
                if (!bad.isEmpty()) {
                    errors.add("seed " + seed + " deň " + w.day + " po " + what + ": " + bad);
                    break;
                }
            }
            try {
                w.nextDay();
            } catch (RuntimeException e) {
                StackTraceElement at = e.getStackTrace().length > 0 ? e.getStackTrace()[0] : null;
                errors.add("seed " + seed + " denná dávka " + w.day + ": " + e + " @ " + at);
            }
            List<String> bad = w.violations();
            if (!bad.isEmpty()) errors.add("seed " + seed + " po dni " + w.day + ": " + bad);
            if (errors.size() > 12) break;
        }
        assertTrue(errors.isEmpty(), () -> String.join("\n", errors));
        assertEquals(0, w.ledger().checksum());
        java.util.Map<String, Integer> types = new java.util.TreeMap<>();
        for (var tx : w.ledger().journal()) types.merge(tx.type().name(), 1, Integer::sum);
        System.out.println("[fuzz] seed " + seed + " dní " + w.day + " transakcií " + (w.ledger().nextTxId() - 1) + " firiem " + w.state.companies().all().size()
                + " kótovaných " + w.invest.listings.size() + " úverov " + w.finance.credit.loans.size() + " typy " + types
                + "\n[fuzz] zdroje a zániky peňazí:" + w.flowReport());
        assertTrue(done > days * opsPerDay / 2);
    }

    private static long amount(Random r) {
        return r.nextInt(4) == 0 ? AMOUNTS[r.nextInt(AMOUNTS.length)] : (long) Math.pow(10, r.nextInt(7)) * (1 + r.nextInt(9));
    }

    private static <T> T pick(Random r, List<T> all) { return all.isEmpty() ? null : all.get(r.nextInt(all.size())); }

    private static String companyOf(AuditWorld w, Random r, Player p) {
        List<Company> mine = w.state.companies().ownedBy(OwnerKind.PLAYER, p.id());
        return mine.isEmpty() ? "nothing" : mine.get(r.nextInt(mine.size())).id();
    }

    /** Jedna náhodná operácia; vráti jej názov. */
    static String op(AuditWorld w, Random r, List<Player> ps) {
        Player p = ps.get(r.nextInt(ps.size())), q = ps.get(r.nextInt(ps.size()));
        long a = amount(r);
        List<MarketGood> goods = w.marketRules().goods();
        String good = goods.get(r.nextInt(goods.size())).id();
        var market = w.state.market();
        var ledger = w.ledger();
        var events = w.state.events();
        CommercialBank bank = w.state.cityBank();
        long day = w.day, time = day * 24_000L + r.nextInt(24_000);
        String company = companyOf(w, r, p);
        List<Listing> listings = new ArrayList<>(w.invest.listings.values());
        String listing = listings.isEmpty() ? "none" : listings.get(r.nextInt(listings.size())).id;
        var c = w.ctx();
        int k = r.nextInt(56);
        switch (k) {
            case 0 -> market.buyNow(w.marketCtx(), p.id(), p.account(), good, a, r.nextBoolean() ? Long.MAX_VALUE : a);
            case 1 -> market.sellNow(w.marketCtx(), p.id(), p.account(), good, a, r.nextBoolean() ? 0 : amount(r));
            case 2 -> market.placeOrder(w.marketCtx(), p.id(), p.account(), good, CityMarket.Side.BUY, a, amount(r));
            case 3 -> market.placeOrder(w.marketCtx(), p.id(), p.account(), good, CityMarket.Side.SELL, a, amount(r));
            case 4 -> { var o = pick(r, market.ordersOf(p.id())); market.cancel(w.marketCtx(), p.id(), o == null ? a : o.id()); }
            case 5 -> bank.withdrawAtBranch(ledger, events, BankRules.DEFAULTS, p.account(), a, day, time, null);
            case 6 -> bank.deposit(ledger, events, p.account(), a, "branch", day, time, null);
            case 7 -> bank.orderCash(ledger, events, BankRules.DEFAULTS, p.id(), p.account(), a, day, time, null);
            case 8 -> { var o = pick(r, bank.ordersOf(p.id())); bank.collectOrder(ledger, events, p.id(), o == null ? a : o.id(), day, time); }
            case 9 -> { var o = pick(r, bank.ordersOf(p.id())); bank.cancelOrder(ledger, events, p.id(), o == null ? a : o.id(), day, time); }
            case 10 -> bank.issueCard(ledger, events, BankRules.DEFAULTS, p.id(), p.account(), day, time, null);
            case 11 -> {
                var t = bank.issueTerminal(ledger, events, BankRules.DEFAULTS, p.id(), p.account(), day, time, null);
                if (t.ok()) bank.pay(ledger, events, BankRules.DEFAULTS, t.number(), a, a, q.id(), q.account(), bank.activeCard(q.id()), p.account(), day, time, null);
            }
            case 12 -> bank.withdrawAtAtm(ledger, events, BankRules.DEFAULTS, p.id(), p.account(), bank.activeCard(p.id()), a, day, time, null);
            case 13 -> {
                CompanyType type = CompanyType.values()[r.nextInt(CompanyType.values().length)];
                LegalForm form = LegalForm.values()[r.nextInt(LegalForm.values().length)];
                w.state.companies().found(new FoundingRequest("Firma " + r.nextInt(100_000), type, form, OwnerKind.PLAYER, p.id(), p.account(),
                        r.nextBoolean() ? a : w.state.companies().rules().minCapital(type, form), "city", "city", null), day, time);
                w.wire();
            }
            case 14 -> w.state.companies().deposit(company, p.account(), a, null, day, time);
            case 15 -> w.state.companies().withdraw(company, p.account(), a, null, day, time);
            case 16 -> { if (a > 0 && a < 1_000_000) w.state.companies().employ(company, new Employment(q.id(), q.account(), false, 1, a, day), day); }
            case 17 -> w.state.companies().dismiss(company, q.id(), day);
            case 18 -> { if (r.nextInt(6) == 0) w.state.companies().close(company, p.account(), day, time); }
            case 19 -> w.state.companies().raiseCapital(company, p.account(), a, null, day, time);
            case 20 -> w.state.companies().changeForm(company, LegalForm.values()[r.nextInt(4)], p.account(), day, time);
            case 21 -> w.invest.buy(w.investCtx(), p.account(), listing, a);
            case 22 -> w.invest.sell(w.investCtx(), p.account(), listing, a);
            case 23 -> w.invest.order(w.investCtx(), p.account(), listing, r.nextBoolean(), a);
            case 24 -> w.invest.invest(w.investCtx(), p.account(), "city_" + FundType.values()[r.nextInt(5)].key(), a);
            case 25 -> w.invest.redeem(w.investCtx(), p.account(), "city_" + FundType.values()[r.nextInt(5)].key(), a);
            case 26 -> w.invest.list(w.investCtx(), p.account(), p.id(), company, a);
            case 27 -> w.invest.dividend(w.investCtx(), p.id(), company, a);
            case 28 -> w.invest.delist(w.investCtx(), p.account(), p.id(), company);
            case 29 -> {
                w.invest.createFund(w.investCtx(), p.id(), company, FundType.values()[r.nextInt(5)]);
                int city = r.nextInt(3) - r.nextInt(2);
                if (r.nextInt(3) > 0) w.invest.branches.open(w.investCtx(), p.id(), company, city);
                else w.invest.branches.close(w.invest, w.investCtx(), p.id(), company, city);
                w.invest.branches.keep(w.invest, w.investCtx(), p.id(), company, r.nextInt(7) - 1);
            }
            case 30 -> { var f = pick(r, new ArrayList<>(w.invest.funds.values())); if (f != null) w.invest.invest(w.investCtx(), p.account(), f.id, a); }
            case 31 -> { var f = pick(r, new ArrayList<>(w.invest.funds.values())); if (f != null) w.invest.redeem(w.investCtx(), p.account(), f.id, a); }
            case 32 -> {
                var b = pick(r, w.npc.banks());
                int kind = r.nextInt(3);
                String acc = r.nextBoolean() ? p.account() : Company.accountId(company);
                w.finance.credit.take(c, acc, p.id(), b.id(), a, 1 + r.nextInt(30), kind, kind == Loan.GOODS ? good : listing, amount(r));
            }
            case 33 -> { var l = pick(r, w.finance.credit.of(p.account())); if (l != null) w.finance.credit.repay(c, l.id, p.account(), a); }
            case 34 -> w.finance.trade.send(c, p.id(), company, TradeBook.City.values()[r.nextInt(2)], good, a, r.nextBoolean(), r.nextBoolean(), r.nextBoolean());
            case 35 -> w.finance.holding.attach(c, company, p.id(), companyOf(w, r, p));
            case 36 -> w.finance.holding.move(c, company, p.id(), companyOf(w, r, p), a, r.nextBoolean());
            case 37 -> w.finance.holding.siphon(c, w.finance, company, p.id(), companyOf(w, r, p), r.nextInt(3), a);
            case 38 -> w.finance.holding.detach(c, company, p.id(), companyOf(w, r, p));
            case 39 -> w.commerce.shops.open(c, company, "shop@" + r.nextInt(6));
            case 40 -> {
                var s = w.commerce.shops.at("shop@" + r.nextInt(6));
                var prod = w.commerceRules.products().get(r.nextInt(w.commerceRules.products().size()));
                if (s != null) {
                    w.commerce.shops.put(c, w.commerceRules, s, prod.item(), (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, a)));
                    w.commerce.shops.price(s, prod.item(), amount(r));
                    w.commerce.shops.refill(c, s, prod.item(), amount(r));
                    w.commerce.shops.buy(c, s, q.account(), prod.item(), 1 + r.nextInt(5));
                }
            }
            case 41 -> w.commerce.forwards.post(c, w.commerceRules, p.id(), p.name(), p.account(), good, a, amount(r), r.nextInt(40));
            case 42 -> { var f = pick(r, w.commerce.forwards.contracts); if (f != null) w.commerce.forwards.sign(c, f.id, p.id(), p.name(), p.account()); }
            case 43 -> { var f = pick(r, w.commerce.forwards.contracts); if (f != null) w.commerce.forwards.deliver(c, f.id, p.id()); }
            case 44 -> { var f = pick(r, w.commerce.forwards.contracts); if (f != null) w.commerce.forwards.withdraw(c, f.id, p.id()); }
            case 45 -> {
                String pos = "table@" + r.nextInt(2);
                w.commerce.deals.sit(pos, p.id(), p.name(), p.account(), day);
                w.commerce.deals.sit(pos, q.id(), q.name(), q.account(), day);
                w.commerce.deals.money(c, pos, p.id(), a);
                w.commerce.deals.good(c, pos, q.id(), good, amount(r));
                w.commerce.deals.shares(c, pos, p.id(), listing, amount(r));
                if (r.nextBoolean()) w.commerce.deals.firm(c, w.finance, pos, p.id(), company, true);
                w.commerce.deals.seal(c, w.finance, pos, p.id());
                w.commerce.deals.seal(c, w.finance, pos, q.id());
                if (r.nextBoolean()) w.commerce.deals.leave(pos, p.id());
            }
            case 46 -> w.capital.funds.open(c, w.capitalRules, p.id(), company, FundBook.Kind.values()[r.nextInt(3)], r.nextInt(600), r.nextInt(4_000));
            case 47 -> { var f = pick(r, w.capital.funds.funds); if (f != null) w.capital.funds.invest(c, w.capitalRules, w.capital, p.account(), f.id, a); }
            case 48 -> { var f = pick(r, w.capital.funds.funds); if (f != null) w.capital.funds.redeem(c, w.capitalRules, w.capital, p.account(), f.id); }
            case 49 -> w.capital.bonds.issue(c, w.capitalRules, w.capital, p.id(), company, a, r.nextInt(3_000), r.nextInt(200));
            case 50 -> { var b = pick(r, w.capital.bonds.bonds); if (b != null) w.capital.bonds.buy(c, w.capital, p.account(), b.id, a); }
            case 51 -> w.capital.lender.apply(c, p.id(), p.name(), r.nextBoolean() ? "" : company, a, good, amount(r));
            case 52 -> { var x = pick(r, w.capital.lender.applicants); if (x != null) w.capital.lender.lend(c, w.capital, p.id(), company, x.id); }
            case 53 -> { var x = pick(r, w.capital.lender.loans); if (x != null) w.capital.lender.pay(c, p.id(), x.id); }
            case 54 -> {
                var f = pick(r, w.capital.funds.funds);
                var offers = w.capital.equity.offers();
                if (f != null && !offers.isEmpty()) w.capital.equity.buy(c, w.capitalRules, f, offers.get(r.nextInt(offers.size())).id);
            }
            default -> w.invest.cancelOrder(p.account(), a);
        }
        return "op" + k + " a=" + a + " " + good;
    }
}
