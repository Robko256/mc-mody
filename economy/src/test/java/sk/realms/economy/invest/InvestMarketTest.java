package sk.realms.economy.invest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyRefusal;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.npc.NpcEconomy;
import sk.realms.economy.npc.NpcRules;
import sk.realms.economy.world.InvestSavedData;

/** Burza, fondy a vstup hráčskych firiem na skutočnej NPC ekonomike v jednej knihe. */
class InvestMarketTest {
    private static final InvestRules CALM = new InvestRules(100, 0, 0, 3_000, 10_000, 50_000, 4, 3, 500, 28, 100, 0, 800);
    private EconomyState state;
    private NpcEconomy npc;
    private InvestMarket market;
    private InvestRules rules = CALM;
    private final UUID id = UUID.randomUUID();
    private String alice;
    private long day;

    @BeforeEach
    void setUp() {
        state = EconomyState.fresh(300);
        npc = NpcEconomy.create(NpcRules.defaults());
        npc.setRegistry(state.companies());
        market = new InvestMarket();
        npc.setDemandShock(s -> market.demandBps(s, day));
        state.companies().setListed(c -> market.listings.containsKey(c));
        alice = state.playerAccount(id, "Alice", 0).id();
        give(alice, 1_000_000);
    }

    private void give(String account, long amount) {
        state.ledger().transfer(TxType.BUYBACK, Ledger.ISSUANCE, account, amount, "", "", day, 0);
    }

    private InvestMarket.Ctx ctx() {
        return new InvestMarket.Ctx(state.ledger(), state.events(), state.companies(), npc, rules,
                state.centralBank().baseRateBps(), state.market().inflationBps(7), day);
    }

    private void run(int days) {
        for (int i = 0; i < days; i++) {
            day++;
            state.advanceTo(day, 7);
            npc.onNewDay(state.ledger(), state.events(), state.centralBank(), NpcRules.defaults(), day);
            market.onNewDay(ctx());
        }
    }

    private Listing first() { return market.listings.values().iterator().next(); }

    private int owners() {
        return market.firm(npc, first().id).owners().values().stream().mapToInt(Integer::intValue).sum();
    }

    @Test
    void eightFirmsOpenAfterFirstReport() {
        run(1);
        assertEquals(8, market.listings.size());
        assertTrue(first().halted);
        assertEquals(InvestMarket.Refusal.NOT_TRADING, market.buy(ctx(), alice, first().id, 1).refusal());
        assertEquals(10_000, owners());
        run(7);
        assertTrue(market.listings.values().stream().noneMatch(l -> l.halted));
        for (Listing l : market.listings.values()) System.out.println(l.id + " " + l.style + " price " + l.price + " profits " + l.profits + " debt " + l.debt);
    }

    @Test
    void buyAndSellMovesSharesAndMoney() {
        run(8);
        Listing l = first();
        long before = state.ledger().balance(alice);
        InvestMarket.Result r = market.buy(ctx(), alice, l.id, 100);
        assertTrue(r.ok());
        assertEquals(before - r.amount(), state.ledger().balance(alice));
        assertEquals(100, market.shares(ctx(), l, alice));
        assertEquals(10_000, owners());
        assertEquals(InvestMarket.Refusal.NO_SHARES, market.buy(ctx(), alice, l.id, 900).refusal());
        assertEquals(InvestMarket.Refusal.NOT_ENOUGH_SHARES, market.sell(ctx(), alice, l.id, 101).refusal());
        assertTrue(market.sell(ctx(), alice, l.id, 100).ok());
        assertTrue(state.ledger().balance(alice) < before, "okamžitý predaj stojí rozpätie");
        assertEquals(0, market.shares(ctx(), l, alice));
        assertEquals(10_000, owners());
        assertEquals(0, state.ledger().checksum());
    }

    @Test
    void npcDividendGoesToPlayer() {
        run(8);
        for (Listing l : market.listings.values()) assertTrue(market.buy(ctx(), alice, l.id, 200).ok());
        long before = state.ledger().balance(alice);
        run(28);
        long paid = state.ledger().journal().stream().filter(t -> t.type() == TxType.DIVIDEND)
                .flatMap(t -> t.legs().stream()).filter(leg -> leg.to().equals(alice)).mapToLong(leg -> leg.amount()).sum();
        assertTrue(paid > 0);
        assertEquals(before + paid, state.ledger().balance(alice));
    }

    @Test
    void pricesMoveAtMostTenPercentADay() {
        rules = new InvestRules(100, 3_000, 1_000, 3_000, 10_000, 50_000, 4, 3, 500, 28, 100, 0, 800);
        run(120);
        for (Listing l : market.listings.values()) {
            for (int i = 1; i < l.history.size(); i++) {
                double change = l.history.get(i) / (double) l.history.get(i - 1);
                assertTrue(change <= 1.1001 && change >= 0.8999, l.id + " " + change);
            }
        }
        assertFalse(state.events().recent(10_000, e -> e.type().equals("exchange_hint")).isEmpty());
        assertEquals(0, state.ledger().checksum());
    }

    @Test
    void sectorEventHasHintOneDayAhead() {
        rules = new InvestRules(100, 10_000, 0, 3_000, 10_000, 50_000, 4, 3, 500, 28, 100, 0, 800);
        run(1);
        for (Shock s : market.shocks) {
            assertEquals(day, s.hintDay());
            assertEquals(day + 1, s.start());
            assertFalse(s.active(day));
        }
        assertEquals(4, market.shocks.size());
    }

    @Test
    void fundsFollowMarketAndMoneyFundNeverFalls() {
        run(8);
        for (Fund f : market.funds.values()) assertTrue(market.invest(ctx(), alice, f.id, 10_000).ok());
        Fund money = market.fund("city_money");
        money.manageBps = 0;
        long last = money.nav;
        for (int i = 0; i < 60; i++) {
            run(1);
            assertTrue(money.nav >= last);
            last = money.nav;
            for (Fund f : market.funds.values()) assertEquals(f.assets(), state.ledger().balance(f.accountId()), f.id);
        }
        for (Fund f : market.funds.values()) System.out.println(f.id + " nav " + f.nav + " risk " + market.risk(f));
        for (Fund f : java.util.List.copyOf(market.funds.values())) assertTrue(market.redeem(ctx(), alice, f.id, 0).ok());
        for (Fund f : market.funds.values()) assertTrue(f.holders.isEmpty());
        assertEquals(0, state.ledger().checksum());
    }

    private Company company(CompanyType type, LegalForm form, long capital) {
        var r = state.companies().found(new FoundingRequest("Firma Alice", type, form, OwnerKind.PLAYER, id.toString(), alice, capital,
                "", "", "f"), day, 0);
        assertTrue(r.ok(), String.valueOf(r.refusal()));
        return r.company();
    }

    @Test
    void soleTraderBecomesJointStockAndLists() {
        run(1);
        Company c = company(CompanyType.BAKERY, LegalForm.SOLE_TRADER, 0);
        var reg = state.companies();
        assertTrue(reg.changeForm(c.id(), LegalForm.LLC, alice, day, 0).ok());
        assertEquals(5_000, reg.company(c.id()).orElseThrow().capital());
        assertEquals(CompanyRefusal.FORM_NOT_ALLOWED, reg.changeForm(c.id(), LegalForm.SOLE_TRADER, alice, day, 0).refusal());
        assertEquals(InvestMarket.Refusal.NOT_JOINT_STOCK, market.listingCheck(ctx(), c.id()));
        assertTrue(reg.changeForm(c.id(), LegalForm.JOINT_STOCK, alice, day, 0).ok());
        assertEquals(25_000, reg.company(c.id()).orElseThrow().capital());
        assertEquals(InvestMarket.Refusal.CAPITAL, market.listingCheck(ctx(), c.id()));
        assertTrue(reg.raiseCapital(c.id(), alice, 25_000, "", day, 0).ok());
        assertEquals(InvestMarket.Refusal.REPORTS, market.listingCheck(ctx(), c.id()));
        for (int i = 0; i < 4; i++) {
            state.ledger().transfer(TxType.CARD_PAYMENT, Ledger.ISSUANCE, c.accountId(), 5_000, "", "", day, 0);
            run(7);
        }
        assertEquals(InvestMarket.Refusal.NONE, market.listingCheck(ctx(), c.id()));
        assertEquals(InvestMarket.Refusal.FLOAT, market.list(ctx(), alice, id.toString(), c.id(), 49).refusal());
        assertTrue(market.list(ctx(), alice, id.toString(), c.id(), 50).ok());
        assertEquals(CompanyRefusal.LISTED, reg.withdraw(c.id(), alice, 10, "", day, 0).refusal());
        assertEquals(CompanyRefusal.LISTED, reg.close(c.id(), alice, day, 0).refusal());
        long before = state.ledger().balance(alice);
        assertTrue(market.dividend(ctx(), id.toString(), c.id(), 1_000).ok());
        assertEquals(before + 950, state.ledger().balance(alice));
        assertEquals(InvestMarket.Refusal.NOT_ALL_SHARES, market.delist(ctx(), alice, id.toString(), c.id()).refusal());
        assertTrue(market.buy(ctx(), alice, c.id(), 50).ok());
        assertTrue(market.delist(ctx(), alice, id.toString(), c.id()).ok());
        assertTrue(reg.changeForm(c.id(), LegalForm.LLC, alice, day, 0).ok());
        assertEquals(0, state.ledger().checksum());
    }

    @Test
    void inflatedProfitsCannotPrintMoney() {
        run(1);
        Company c = company(CompanyType.BAKERY, LegalForm.JOINT_STOCK, 50_000);
        // Nafúknuté tržby od spriazneného hráča (platby samotného vlastníka sa za tržby nepočítajú, audit Z2).
        String friend = state.playerAccount(UUID.randomUUID(), "Kamoš", day).id();
        give(friend, 400_000);
        for (int i = 0; i < 4; i++) {
            state.ledger().transfer(TxType.TRANSFER, friend, c.accountId(), 100_000, "", "", day, 0);
            run(7);
        }
        long wealth = state.ledger().balance(alice) + state.ledger().balance(c.accountId());
        long own = state.ledger().balance(alice);
        long cash = state.ledger().balance(c.accountId());
        assertTrue(market.list(ctx(), alice, id.toString(), c.id(), 50).ok());
        long paid = market.marketOutlay.get(c.id());
        assertEquals(own, state.ledger().balance(alice), "peniaze zo vstupu patria firme, nie majiteľovi");
        assertEquals(cash + paid - 10_000, state.ledger().balance(c.accountId()));
        assertTrue(paid <= cash * 50 / 950, "trh nezaplatí viac, než je jeho podiel na peniazoch firmy");
        while (market.sell(ctx(), alice, c.id(), 10).ok()) { }
        long received = market.marketOutlay.get(c.id());
        assertTrue(received <= state.ledger().balance(c.accountId()));
        assertTrue(wealth > 0);
    }

    @Test
    void playerInvestmentCompanyEarnsFees() {
        give(alice, 1_000_000);
        run(1);
        Company c = company(CompanyType.INVESTMENT_COMPANY, LegalForm.JOINT_STOCK, 50_000);
        assertTrue(market.createFund(ctx(), id.toString(), c.id(), FundType.EQUITY).ok());
        assertEquals(InvestMarket.Refusal.ALREADY, market.createFund(ctx(), id.toString(), c.id(), FundType.EQUITY).refusal());
        Fund f = market.fund(c.id() + "_equity");
        f.entryBps = 300;
        String bob = state.playerAccount(UUID.randomUUID(), "Bob", day).id();
        give(bob, 20_000);
        long before = state.ledger().balance(c.accountId());
        assertTrue(market.invest(ctx(), bob, f.id, 10_000).ok());
        assertEquals(before + 300, state.ledger().balance(c.accountId()));
        run(14);
        assertTrue(state.ledger().balance(c.accountId()) > before + 300, "poplatok za správu");
    }

    @Test
    void brokerExecutesNextDayForFee() {
        give(alice, 1_000_000);
        run(8);
        Company c = company(CompanyType.INVESTMENT_COMPANY, LegalForm.JOINT_STOCK, 50_000);
        assertTrue(market.setBrokerFee(ctx(), id.toString(), c.id(), 200).ok());
        assertEquals(InvestMarket.Refusal.NOT_OWNER, market.setBrokerFee(ctx(), "bob", c.id(), 0).refusal());
        String bob = state.playerAccount(UUID.randomUUID(), "Bob", day).id();
        give(bob, 50_000);
        assertEquals(InvestMarket.Refusal.NOT_FOUND, market.chooseBroker(ctx(), bob, "nikto").refusal());
        assertTrue(market.chooseBroker(ctx(), bob, c.id()).ok());
        Listing l = first();
        assertTrue(market.order(ctx(), bob, l.id, true, 50).ok());
        assertEquals(50_000, state.ledger().balance(bob));
        long firm = state.ledger().balance(c.accountId());
        run(1);
        BrokerOrder done = market.orders.getFirst();
        assertFalse(done.pending());
        assertEquals(InvestMarket.Refusal.NONE, done.refusal);
        assertEquals(50, market.shares(ctx(), l, bob));
        long cost = market.buyCost(rules, l, 50);
        assertEquals((cost * 200 + 9_999) / 10_000, done.fee);
        assertEquals(cost + done.fee, done.amount);
        assertEquals(50_000 - done.amount, state.ledger().balance(bob));
        assertEquals(firm + done.fee, state.ledger().balance(c.accountId()));
        // Predaj viac, než hráč má, sa nedá podať ani rozdelený na dva pokyny.
        assertTrue(market.order(ctx(), bob, l.id, false, 30).ok());
        assertEquals(InvestMarket.Refusal.NOT_ENOUGH_SHARES, market.order(ctx(), bob, l.id, false, 30).refusal());
        run(1);
        assertEquals(20, market.shares(ctx(), l, bob));
        assertEquals(0, state.ledger().checksum());
    }

    @Test
    void brokerRefusesOrderWithoutMoney() {
        run(8);
        String bob = state.playerAccount(UUID.randomUUID(), "Bob", day).id();
        give(bob, 5);
        assertTrue(market.order(ctx(), bob, first().id, true, 100).ok());
        run(1);
        assertEquals(InvestMarket.Refusal.FUNDS, market.orders.getFirst().refusal);
        assertEquals(5, state.ledger().balance(bob));
        for (int i = 0; i < InvestMarket.MAX_ORDERS; i++) assertTrue(market.order(ctx(), bob, first().id, true, 1).ok());
        assertEquals(InvestMarket.Refusal.TOO_MANY_ORDERS, market.order(ctx(), bob, first().id, true, 1).refusal());
        assertFalse(market.cancelOrder(alice, market.orders.getLast().id).ok());
        assertTrue(market.cancelOrder(bob, market.orders.getLast().id).ok());
        run(15);
        assertTrue(market.orders.stream().noneMatch(BrokerOrder::pending));
    }

    /** Domácnosti si vyberajú fond aj makléra podľa poplatkov a výsledkov; spoločnosť z nich má príjem. */
    @Test
    void householdsBecomeClientsOfCheaperCompany() {
        rules = new InvestRules(100, 0, 0, 3_000, 10_000, 50_000, 4, 3, 500, 28, 100, 10_000, 800);
        give(alice, 1_000_000);
        run(1);
        Company c = company(CompanyType.INVESTMENT_COMPANY, LegalForm.JOINT_STOCK, 50_000);
        for (FundType t : FundType.values()) assertTrue(market.createFund(ctx(), id.toString(), c.id(), t).ok());
        market.funds.values().stream().filter(f -> f.companyId.equals(c.id())).forEach(f -> f.manageBps = f.entryBps = 50);
        long before = state.ledger().balance(c.accountId());
        run(84);
        long own = 0, city = 0;
        for (Fund f : market.funds.values()) {
            if (f.companyId.isEmpty()) city += f.assets(); else own += f.assets();
        }
        assertTrue(own > 0 && city > 0, "obe spoločnosti majú klientov");
        assertTrue(market.earnedWeek(c.id()) > 0);
        assertTrue(state.ledger().balance(c.accountId()) > before);
        assertEquals(10_000, owners());
        for (Fund f : market.funds.values()) assertTrue(Math.abs(f.assets() - state.ledger().balance(f.accountId())) <= 12, f.id);

        // Zdraženie na maximum klientov odplaší.
        long cheap = own;
        market.funds.values().stream().filter(f -> f.companyId.equals(c.id())).forEach(f -> {
            f.manageBps = 300;
            f.entryBps = 500;
            f.perfBps = 2_000;
        });
        market.setBrokerFee(ctx(), id.toString(), c.id(), 300);
        run(84);
        long expensive = market.funds.values().stream().filter(f -> f.companyId.equals(c.id())).mapToLong(Fund::assets).sum();
        assertTrue(expensive < cheap / 2, cheap + " -> " + expensive);
        assertEquals(0, state.ledger().checksum());
    }

    /** Sporenie zo mzdy: domácnosti pridávajú do fondov každý týždeň a peniaze v knihe ostanú vyrovnané. */
    @Test
    void householdsSavePartOfTheirWages() {
        long[] paidIn = new long[2];
        for (int i = 0; i < 2; i++) {
            setUp();
            day = 0;
            var d = InvestRules.DEFAULTS;
            rules = new InvestRules(100, 0, 0, 3_000, 10_000, 50_000, 4, 3, 500, 56, 100, 10_000, 800, d.yearsStable(), d.yearsGrowth(), d.yearsSpeculative(), d.profitWeeks(),
                    d.swingPct(), d.yearMinPct(), d.yearMaxPct(), d.worldDriftBps(), d.playerFirmWeeks(), d.startPct(), d.growthBps(), d.rentBps(), d.realSectorPct(), true, i * 200);
            run(60);
            for (Fund f : market.funds.values()) for (Fund.Holding h : f.holders.values()) paidIn[i] += h.cost;
            assertEquals(0, state.ledger().checksum());
        }
        assertTrue(paidIn[1] > paidIn[0], paidIn[0] + " -> " + paidIn[1]);
    }

    /** Domácnosti nekupujú hráčske firmy a na burze nechajú akcie aj pre hráčov. */
    @Test
    void householdsLeaveSharesForPlayers() {
        rules = InvestRules.DEFAULTS;
        run(200);
        for (Listing l : market.listings.values()) {
            assertTrue(l.halted || market.shares(ctx(), l, InvestMarket.MARKET_ACCOUNT) >= 200, l.id);
        }
        assertEquals(10_000, owners());
        assertEquals(0, state.ledger().checksum());
    }

    @Test
    void saveAndLoad() {
        rules = InvestRules.DEFAULTS;
        run(20);
        market.invest(ctx(), alice, "city_equity", 5_000);
        var tag = InvestSavedData.STATE.encodeStart(NbtOps.INSTANCE, market).getOrThrow();
        InvestMarket back = InvestSavedData.STATE.parse(NbtOps.INSTANCE, tag).getOrThrow();
        assertEquals(tag, InvestSavedData.STATE.encodeStart(NbtOps.INSTANCE, back).getOrThrow());
        assertEquals(market.fund("city_equity").value(alice), back.fund("city_equity").value(alice));
        assertEquals(market.shocks, back.shocks);
    }
}
