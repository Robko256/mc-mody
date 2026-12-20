package sk.realms.economy.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LedgerTest {
    private Ledger ledger;
    private EventJournal events;
    private CentralBank cb;
    private String alice;
    private String bob;

    @BeforeEach
    void setUp() {
        ledger = new Ledger();
        events = new EventJournal();
        cb = new CentralBank(300);
        alice = ledger.openAccount(Ledger.playerAccountId(UUID.randomUUID()), AccountKind.PLAYER, "a", "Alice", 0).id();
        bob = ledger.openAccount(Ledger.playerAccountId(UUID.randomUUID()), AccountKind.PLAYER, "b", "Bob", 0).id();
    }

    private void fund(String account, long amount) {
        BuybackRule rule = new BuybackRule("minecraft:diamond", amount, amount, 1, 0);
        assertTrue(cb.buyback(ledger, events, rule, account, account, 1, 0, 0, 7, null).ok());
    }

    @Test
    void newLedgerHasOnlySystemAccountsAndZeroMoney() {
        Ledger fresh = new Ledger();
        assertEquals(3, fresh.accounts().size());
        assertEquals(0, fresh.moneySupply());
        assertEquals(0, fresh.checksum());
    }

    @Test
    void openingSameAccountTwiceReturnsSameAccount() {
        Account again = ledger.openAccount(alice, AccountKind.PLAYER, "a", "Alice", 5);
        assertSame(ledger.account(alice), again);
        assertEquals(5, ledger.accounts().size());
    }

    @Test
    void successfulTransferMovesMoneyAndKeepsChecksum() {
        fund(alice, 100);
        TxResult r = ledger.transfer(TxType.TRANSFER, alice, bob, 30, "test", null, 1, 10);
        assertTrue(r.ok());
        assertEquals(70, ledger.balance(alice));
        assertEquals(30, ledger.balance(bob));
        assertEquals(100, ledger.moneySupply());
        assertEquals(0, ledger.checksum());
        assertEquals(-30, r.tx().netFor(alice));
    }

    @Test
    void rejectedTransfersChangeNothing() {
        fund(alice, 50);
        long nextId = ledger.nextTxId();
        assertEquals(TxResult.Reject.INSUFFICIENT_FUNDS, ledger.transfer(TxType.TRANSFER, alice, bob, 51, "", null, 1, 0).reason());
        assertEquals(TxResult.Reject.NON_POSITIVE_AMOUNT, ledger.transfer(TxType.TRANSFER, alice, bob, 0, "", null, 1, 0).reason());
        assertEquals(TxResult.Reject.NON_POSITIVE_AMOUNT, ledger.transfer(TxType.TRANSFER, alice, bob, -5, "", null, 1, 0).reason());
        assertEquals(TxResult.Reject.SAME_ACCOUNT, ledger.transfer(TxType.TRANSFER, alice, alice, 5, "", null, 1, 0).reason());
        assertEquals(TxResult.Reject.UNKNOWN_ACCOUNT, ledger.transfer(TxType.TRANSFER, alice, "player:nobody", 5, "", null, 1, 0).reason());
        assertEquals(50, ledger.balance(alice));
        assertEquals(0, ledger.balance(bob));
        assertEquals(nextId, ledger.nextTxId());
        assertEquals(0, ledger.checksum());
    }

    @Test
    void multiLegTransactionIsAtomic() {
        fund(alice, 100);
        // Druhá noha by poslala Alice do mínusu → celé odmietnuté, ani prvá noha sa nezapíše.
        TxResult r = ledger.post(TxType.FEE, List.of(new Leg(alice, bob, 60), new Leg(alice, Ledger.TREASURY, 50)), "", null, 1, 0);
        assertFalse(r.ok());
        assertEquals(100, ledger.balance(alice));
        assertEquals(0, ledger.balance(bob));
        assertTrue(ledger.post(TxType.FEE, List.of(new Leg(alice, bob, 60), new Leg(alice, Ledger.TREASURY, 40)), "", null, 1, 0).ok());
        assertEquals(0, ledger.balance(alice));
        assertEquals(0, ledger.checksum());
    }

    @Test
    void sameRequestIdIsBookedOnlyOnce() {
        fund(alice, 100);
        TxResult first = ledger.transfer(TxType.TRANSFER, alice, bob, 10, "", "req-1", 1, 0);
        TxResult second = ledger.transfer(TxType.TRANSFER, alice, bob, 10, "", "req-1", 1, 0);
        assertTrue(first.ok());
        assertEquals(TxResult.Status.DUPLICATE, second.status());
        assertEquals(first.tx(), second.tx());
        assertEquals(90, ledger.balance(alice));
        assertEquals(10, ledger.balance(bob));
    }

    @Test
    void onlyIssuanceAccountCanGoNegative() {
        assertEquals(TxResult.Reject.INSUFFICIENT_FUNDS, ledger.transfer(TxType.TRANSFER, Ledger.TREASURY, alice, 1, "", null, 0, 0).reason());
        assertEquals(TxResult.Reject.CASH_NOT_ISSUED, ledger.transfer(TxType.CASH_DEPOSIT, Ledger.CASH, alice, 1, "", null, 0, 0).reason());
    }

    @Test
    void overflowIsRejected() {
        fund(alice, Long.MAX_VALUE);
        fund(bob, 1);
        assertEquals(TxResult.Reject.OVERFLOW, ledger.transfer(TxType.TRANSFER, bob, alice, 1, "", null, 0, 0).reason());
        assertEquals(0, ledger.checksum());
    }

    @Test
    void statementIsNewestFirstAndLimited() {
        fund(alice, 100);
        for (int i = 1; i <= 5; i++) ledger.transfer(TxType.TRANSFER, alice, bob, i, "", null, i, 0);
        List<Transaction> st = ledger.statement(alice, 3);
        assertEquals(3, st.size());
        assertEquals(-5, st.get(0).netFor(alice));
        assertEquals(-3, st.get(2).netFor(alice));
    }

    @Test
    void journalIsTrimmedButBalancesStay() {
        fund(alice, 1_000);
        ledger.setJournalLimit(100);
        for (int i = 0; i < 300; i++) ledger.transfer(TxType.TRANSFER, alice, bob, 1, "", null, 0, 0);
        assertEquals(100, ledger.journal().size());
        assertEquals(700, ledger.balance(alice));
        assertEquals(300, ledger.balance(bob));
    }
}
