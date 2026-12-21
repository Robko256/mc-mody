package sk.realms.economy.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Mestský trh a trhovisko (míľnik 3): ceny podľa zásoby, okamžité a limitné objednávky, zábezpeky, sklad, história, sadzba CB. */
class CityMarketTest {
    private static final String WHEAT = "minecraft:wheat";
    private static final String IRON = "minecraft:iron_ingot";
    private static final MarketRules R = MarketRules.DEFAULTS;

    private EconomyState state;
    private CityMarket market;
    private String alice;
    private String bob;
    private final String aliceId = UUID.randomUUID().toString();
    private final String bobId = UUID.randomUUID().toString();

    @BeforeEach
    void setUp() {
        state = EconomyState.fresh(300);
        market = state.market();
        alice = state.playerAccount(UUID.fromString(aliceId), "Alica", 0).id();
        bob = state.playerAccount(UUID.fromString(bobId), "Bob", 0).id();
        give(alice, 1_000);
        give(bob, 1_000);
    }

    private void give(String account, long amount) {
        state.ledger().transfer(TxType.BUYBACK, Ledger.ISSUANCE, account, amount, "", null, 0, 0);
    }

    private CityMarket.Ctx ctx() {
        return state.marketCtx(R, 1, 0);
    }

    private void assertConsistent() {
        assertEquals(0, state.ledger().checksum(), "Kniha nesedí");
        assertEquals(market.escrowOwed(), state.ledger().balance(CityMarket.ESCROW), "Zábezpeky nesedia");
    }

    @Test
    void priceFollowsStock() {
        MarketGood g = R.good(IRON);  // drahší tovar: pri lacnom je rozpätie v celých eurách 0
        long low = CityMarket.midAt(g, g.targetStock() / 4, R);
        long target = CityMarket.midAt(g, g.targetStock(), R);
        long high = CityMarket.midAt(g, g.targetStock() * 2, R);
        assertEquals(g.basePrice(), target);
        assertTrue(low > target && target > high, "Cena neklesá so zásobou");
        assertTrue(CityMarket.askAt(g, g.targetStock(), R) > CityMarket.bidAt(g, g.targetStock(), R), "Mesto predáva drahšie, ako kupuje");
        assertEquals(0, CityMarket.askAt(g, 0, R), "Mesto bez zásoby nepredáva");
        assertEquals(0, CityMarket.bidAt(g, g.targetStock() * R.maxStockPct() / 100, R), "Mesto s plným skladom nekupuje");
        assertEquals(g.basePrice() * R.maxFactorPct() / 100, CityMarket.midAt(g, 1, R), "Strop ceny");
    }

    @Test
    void buyFromCityGoesToWarehouseAndRaisesPrice() {
        long stock = market.stockOf(IRON);
        long ask = market.ask(IRON, R);
        CityMarket.Quote q = market.quoteBuy(IRON, 32, R);
        CityMarket.Result r = market.buyNow(ctx(), aliceId, alice, IRON, 32, Long.MAX_VALUE);
        assertTrue(r.ok());
        assertEquals(32, r.units());
        assertEquals(q.amount(), r.amount());
        assertEquals(1_000 - r.amount(), state.ledger().balance(alice));
        assertEquals(r.amount(), state.ledger().balance(CityMarket.TREASURY));
        assertEquals(32, market.warehouseOf(aliceId, IRON));
        assertEquals(stock - 32, market.stockOf(IRON));
        assertTrue(market.ask(IRON, R) > ask, "Nákup nezvýšil cenu");
        assertConsistent();
    }

    @Test
    void buyStopsWhenMoneyRunsOut() {
        String poor = state.playerAccount(UUID.randomUUID(), "Chudák", 0).id();
        give(poor, 40);
        CityMarket.Result r = market.buyNow(ctx(), "poor", poor, IRON, 64, Long.MAX_VALUE);
        assertTrue(r.ok());
        assertTrue(r.units() > 0 && r.units() < 64);
        assertTrue(state.ledger().balance(poor) >= 0);
        String broke = state.playerAccount(UUID.randomUUID(), "Bez peňazí", 0).id();
        assertEquals(TxResult.Reject.INSUFFICIENT_FUNDS, market.buyNow(ctx(), "broke", broke, IRON, 1, Long.MAX_VALUE).reason());
        assertConsistent();
    }

    @Test
    void sellToCityBorrowsFromCbWhenTreasuryIsEmpty() {
        market.addToWarehouse(aliceId, IRON, 64);
        long supply = state.ledger().moneySupply();
        CityMarket.Quote q = market.quoteSell(IRON, 64, R);
        CityMarket.Result r = market.sellNow(ctx(), aliceId, alice, IRON, 64, 0);
        assertTrue(r.ok());
        assertEquals(64, r.units());
        assertEquals(q.amount(), r.amount());
        assertEquals(1_000 + r.amount(), state.ledger().balance(alice));
        assertTrue(market.cityDebt(state.centralBank()) > 0, "Mesto si nepožičalo od CB");
        assertTrue(state.ledger().moneySupply() > supply, "Výkup mesta na dlh = nové peniaze cez CB");
        assertEquals(0, market.warehouseOf(aliceId, IRON));
        assertEquals(TxResult.Reject.NO_GOODS, market.sellNow(ctx(), aliceId, alice, IRON, 1, 0).reason());
        assertConsistent();
    }

    @Test
    void cityStopsBuyingAtDebtLimit() {
        MarketRules tight = new MarketRules(R.goods(), R.spreadBps(), R.elasticityPct(), R.minFactorPct(), R.maxFactorPct(),
                R.maxStockPct(), R.feeBps(), R.orderDays(), R.maxOrders(), R.npcSupplyPct(), R.reversionPct(), 0, 30, R.historyDays());
        market.addToWarehouse(aliceId, IRON, 200);
        CityMarket.Ctx c = state.marketCtx(tight, 1, 0);
        CityMarket.Result r = market.sellNow(c, aliceId, alice, IRON, 200, 0);
        assertTrue(r.ok() && r.units() < 200 && r.amount() <= 30, "Mesto vykúpilo nad limit dlhu");
        assertEquals(TxResult.Reject.CITY_NO_FUNDS, market.sellNow(c, aliceId, alice, IRON, 50, 0).reason());
        assertConsistent();
    }

    @Test
    void limitOrdersMatchBetweenPlayersWithFee() {
        long cityBid = market.bid(IRON, R);
        long cityAsk = market.ask(IRON, R);
        long price = (cityBid + cityAsk) / 2;  // medzi cenami mesta: hráči si navzájom ponúknu lepšiu cenu
        market.addToWarehouse(bobId, IRON, 20);
        CityMarket.Result sell = market.placeOrder(ctx(), bobId, bob, IRON, CityMarket.Side.SELL, 20, price);
        assertTrue(sell.ok());
        assertEquals(20, sell.rested(), "Predajná objednávka sa nemala vykonať u mesta");
        assertEquals(0, market.warehouseOf(bobId, IRON), "Tovar objednávky musí byť mimo skladu");

        long bobBefore = state.ledger().balance(bob);
        long treasuryBefore = state.ledger().balance(CityMarket.TREASURY);
        long stockBefore = market.stockOf(IRON);
        CityMarket.Result buy = market.buyNow(ctx(), aliceId, alice, IRON, 15, Long.MAX_VALUE);
        assertTrue(buy.ok());
        assertEquals(15, buy.units());
        assertEquals(stockBefore, market.stockOf(IRON), "Kúpilo sa od mesta namiesto lacnejšej ponuky hráča");
        long fee = R.fee(buy.amount());
        assertEquals(bobBefore + buy.amount() - fee, state.ledger().balance(bob));
        assertEquals(treasuryBefore + fee, state.ledger().balance(CityMarket.TREASURY), "Poplatok trhoviska nešiel mestu");
        assertEquals(15, market.warehouseOf(aliceId, IRON));
        assertEquals(5, market.ordersOf(bobId).getFirst().remaining());

        CityMarket.Result cancel = market.cancel(ctx(), bobId, sell.orderId());
        assertTrue(cancel.ok());
        assertEquals(5, market.warehouseOf(bobId, IRON), "Zrušená predajná objednávka nevrátila tovar");
        assertConsistent();
    }

    @Test
    void buyOrderEscrowIsExactAfterPartialFills() {
        long price = market.bid(IRON, R) + CityMarket.EURO;  // nad výkupom mesta, pod predajom mesta
        CityMarket.Result order = market.placeOrder(ctx(), aliceId, alice, IRON, CityMarket.Side.BUY, 33, price);
        assertTrue(order.ok());
        assertEquals(33, order.rested());
        assertEquals(CityMarket.ceilDiv(33 * price, 100), state.ledger().balance(CityMarket.ESCROW));
        assertConsistent();
        // Bob predáva po častiach: dostane cenu objednávky Alice, nie nižší výkup mesta.
        market.addToWarehouse(bobId, IRON, 40);
        for (int i = 0; i < 3; i++) {
            CityMarket.Result s = market.sellNow(ctx(), bobId, bob, IRON, 7, 0);
            assertTrue(s.ok());
            assertConsistent();
        }
        assertEquals(21, market.warehouseOf(aliceId, IRON));
        long aliceBefore = state.ledger().balance(alice);
        CityMarket.Result cancel = market.cancel(ctx(), aliceId, order.orderId());
        assertTrue(cancel.ok());
        assertEquals(0, state.ledger().balance(CityMarket.ESCROW), "Po zrušení ostala zábezpeka");
        assertEquals(aliceBefore + cancel.amount(), state.ledger().balance(alice));
        // Alica zaplatila presne zaokrúhlenú cenu za 21 kusov.
        assertEquals(1_000 - CityMarket.ceilDiv(21 * price, 100), state.ledger().balance(alice));
        assertConsistent();
    }

    @Test
    void ownOrdersDoNotMatchAndLimitApplies() {
        market.addToWarehouse(aliceId, IRON, 5);
        long high = market.ask(IRON, R) * 3;
        assertTrue(market.placeOrder(ctx(), aliceId, alice, IRON, CityMarket.Side.SELL, 5, high).ok());
        // Alica nekúpi sama od seba – kúpi od mesta.
        long stock = market.stockOf(IRON);
        assertTrue(market.buyNow(ctx(), aliceId, alice, IRON, 1, Long.MAX_VALUE).ok());
        assertEquals(stock - 1, market.stockOf(IRON));
        for (int i = 1; i < R.maxOrders(); i++) {
            assertTrue(market.placeOrder(ctx(), aliceId, alice, WHEAT, CityMarket.Side.BUY, 1, CityMarket.EURO).ok());
        }
        assertEquals(TxResult.Reject.ORDER_LIMIT, market.placeOrder(ctx(), aliceId, alice, WHEAT, CityMarket.Side.BUY, 1, CityMarket.EURO).reason());
        assertEquals(TxResult.Reject.NO_OFFER, market.buyNow(ctx(), aliceId, alice, IRON, 1, 1).reason(), "Limit ceny nebol dodržaný");
        assertConsistent();
    }

    @Test
    void dailyBatchRecordsHistoryConsumesAndExpiresOrders() {
        long price = market.bid(IRON, R) + CityMarket.EURO;
        assertTrue(market.placeOrder(ctx(), aliceId, alice, IRON, CityMarket.Side.BUY, 10, price).ok());
        long stock = market.stockOf(WHEAT);
        assertTrue(market.buyNow(ctx(), bobId, bob, WHEAT, 100, Long.MAX_VALUE).ok());
        state.advanceTo(1, 7);
        assertEquals(1, market.history(WHEAT).size());
        assertEquals(100, market.history(WHEAT).getFirst().volume());
        assertEquals(100, market.history(WHEAT).getFirst().topTrader());
        assertTrue(market.stockOf(WHEAT) > stock - 100, "Dodávka NPC nedoplnila zásobu");
        for (int d = 2; d <= 1 + R.orderDays(); d++) state.advanceTo(d, 7);
        assertTrue(market.ordersOf(aliceId).isEmpty(), "Objednávka nevypršala");
        assertEquals(1_000, state.ledger().balance(alice), "Zábezpeka sa nevrátila");
        assertTrue(market.history(WHEAT).size() >= 7);
        assertTrue(market.referencePrice(WHEAT, 7, R) > 0);
        assertConsistent();
    }

    @Test
    void stockReturnsToEquilibriumWithoutPlayers() {
        MarketGood g = R.good(WHEAT);
        long eq = CityMarket.equilibrium(g, R);
        for (int d = 1; d <= 60; d++) state.advanceTo(d, 7);
        assertTrue(Math.abs(market.stockOf(WHEAT) - eq) <= g.dailyConsumption(), "Zásoba sa neustálila: " + market.stockOf(WHEAT) + " vs " + eq);
        assertTrue(market.mid(WHEAT, R) > g.basePrice(), "Bez hráčov má byť tovar mierne nedostatkový (motivácia dodávať)");
    }

    @Test
    void cbRateReactsToBasketInflation() {
        int rate = state.centralBank().baseRateBps();
        state.advanceTo(1, 7);
        // Nedostatok tovaru: hráči skúpia zásoby → ceny rastú → CB zvýši sadzbu pri týždennom rozhodnutí.
        for (int d = 2; d <= 7; d++) {
            give(alice, 5_000);
            for (MarketGood g : R.goods()) market.buyNow(state.marketCtx(R, d, 0), aliceId, alice, g.id(), market.stockOf(g.id()) / 3, Long.MAX_VALUE);
            state.advanceTo(d, 7);
        }
        assertTrue(market.inflationBps(6) > 0, "Ceny nerástli");
        assertTrue(state.centralBank().baseRateBps() > rate, "CB nezvýšila sadzbu pri inflácii");
        assertEquals(1, state.centralBank().rateHistory().size());
        assertFalse(state.events().recent(10, e -> e.type().equals("cb_rate")).isEmpty());
        assertConsistent();
    }

    @Test
    void rateRuleIsBounded() {
        RateRules r = RateRules.DEFAULTS;
        assertEquals(300 + r.stepBps(), r.next(300, 10_000));
        assertEquals(300 - r.stepBps(), r.next(300, -10_000));
        assertEquals(r.minBps(), r.next(r.minBps(), -10_000));
        assertEquals(300, r.next(300, r.targetBps()));
    }
}
