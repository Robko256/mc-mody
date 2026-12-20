package sk.realms.economy.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CentralBankTest {
    private static final BuybackRule DIAMOND = new BuybackRule("minecraft:diamond", 40, 10, 32, 300);
    private EconomyState state;
    private String alice;

    @BeforeEach
    void setUp() {
        state = EconomyState.fresh(300);
        alice = state.playerAccount(java.util.UUID.randomUUID(), "Alice", 0).id();
    }

    private Ledger ledger() { return state.ledger(); }
    private CentralBank cb() { return state.centralBank(); }

    @Test
    void buybackPriceDecreasesAndStopsAtFloor() {
        assertEquals(40, DIAMOND.priceOfUnit(0));
        assertTrue(DIAMOND.priceOfUnit(1) < DIAMOND.priceOfUnit(0));
        assertTrue(DIAMOND.priceOfUnit(10) < DIAMOND.priceOfUnit(5));
        assertEquals(10, DIAMOND.priceOfUnit(1_000));
    }

    @Test
    void buybackCreatesExactlyThePaidMoney() {
        CentralBank.BuybackResult r = cb().buyback(ledger(), state.events(), DIAMOND, "alice", alice, 5, 0, 0, 7, null);
        assertTrue(r.ok());
        assertEquals(5, r.accepted());
        assertEquals(DIAMOND.priceOf(0, 5), r.paid());
        assertEquals(r.paid(), ledger().balance(alice));
        assertEquals(r.paid(), ledger().moneySupply());
        assertEquals(0, ledger().checksum());
    }

    @Test
    void buybackRespectsPeriodLimitPerSellerAndResetsAfterSevenDays() {
        CentralBank.BuybackResult r = cb().buyback(ledger(), state.events(), DIAMOND, "alice", alice, 40, 0, 0, 7, null);
        assertEquals(32, r.accepted());
        CentralBank.BuybackResult again = cb().buyback(ledger(), state.events(), DIAMOND, "alice", alice, 1, 6, 0, 7, null);
        assertFalse(again.ok());
        assertEquals(TxResult.Reject.LIMIT_REACHED, again.result().reason());
        // Iný predajca má vlastný limit.
        String bob = state.playerAccount(java.util.UUID.randomUUID(), "Bob", 0).id();
        assertTrue(cb().buyback(ledger(), state.events(), DIAMOND, "bob", bob, 1, 6, 0, 7, null).ok());
        // Nové 7-dňové obdobie: limit aj cena sa obnovia.
        CentralBank.BuybackResult next = cb().buyback(ledger(), state.events(), DIAMOND, "alice", alice, 1, 7, 0, 7, null);
        assertTrue(next.ok());
        assertEquals(40, next.paid());
    }

    @Test
    void cashWithdrawalAndDepositKeepMoneySupply() {
        cb().buyback(ledger(), state.events(), DIAMOND, "alice", alice, 3, 0, 0, 7, null);
        long supply = ledger().moneySupply();
        long balance = ledger().balance(alice);
        assertTrue(cb().withdrawCash(ledger(), state.events(), alice, 50, 0, 0, null).ok());
        assertEquals(50, ledger().cashInCirculation());
        assertEquals(balance - 50, ledger().balance(alice));
        assertEquals(supply, ledger().moneySupply());
        assertTrue(cb().depositCash(ledger(), state.events(), alice, 50, 0, 0, null).ok());
        assertEquals(0, ledger().cashInCirculation());
        assertEquals(balance, ledger().balance(alice));
        assertEquals(supply, ledger().moneySupply());
    }

    @Test
    void depositOfUnissuedCoinsIsRejectedAndRecorded() {
        cb().buyback(ledger(), state.events(), DIAMOND, "alice", alice, 3, 0, 0, 7, null);
        cb().withdrawCash(ledger(), state.events(), alice, 20, 0, 0, null);
        TxResult r = cb().depositCash(ledger(), state.events(), alice, 21, 0, 0, null);
        assertFalse(r.ok());
        assertEquals(TxResult.Reject.CASH_NOT_ISSUED, r.reason());
        assertEquals(20, ledger().cashInCirculation());
        assertEquals(1, state.events().recent(10, e -> e.type().equals("cash_rejected")).size());
    }

    @Test
    void loansCreateAndRepaymentsDestroyMoney() {
        String bank = ledger().openAccount("bank:test", AccountKind.BANK, "", "Test", 0).id();
        assertFalse(cb().issueLoan(ledger(), state.events(), alice, 100, 0, 0, null).ok());
        assertTrue(cb().issueLoan(ledger(), state.events(), bank, 1_000, 0, 0, null).ok());
        assertEquals(1_000, ledger().moneySupply());
        assertEquals(TxResult.Reject.LOAN_EXCEEDS_OUTSTANDING,
                cb().repayLoan(ledger(), state.events(), bank, 1_001, 0, 0, 0, null).reason());
        assertTrue(cb().repayLoan(ledger(), state.events(), bank, 600, 30, 1, 0, null).ok());
        assertEquals(400, cb().loans().get(bank));
        assertEquals(30, ledger().balance(Ledger.TREASURY));
        assertEquals(400, ledger().moneySupply());
        assertEquals(0, ledger().checksum());
    }

    @Test
    void dailyBatchRunsOncePerDayAndPublishesWeeklyRate() {
        assertEquals(1, state.advanceTo(1, 7));
        assertEquals(0, state.advanceTo(1, 7));
        for (long d = 2; d <= 7; d++) state.advanceTo(d, 7);
        assertEquals(7, state.events().recent(100, e -> e.type().equals("daily_summary")).size());
        assertEquals(1, state.events().recent(100, e -> e.type().equals("cb_rate") && e.visibility() == EventVisibility.PUBLIC).size());
    }

    @Test
    void longGapIsNotCaughtUp() {
        assertEquals(1, state.advanceTo(500, 7));
        assertEquals(500, state.lastProcessedDay());
    }

    @Test
    void denominationBreakdownIsMinimal() {
        assertEquals(Map.of(Denomination.GOLD, 12L, Denomination.SILVER, 3L, Denomination.COPPER, 4L), Denomination.breakdown(1234));
        assertEquals(Map.of(), Denomination.breakdown(0));
    }
}
