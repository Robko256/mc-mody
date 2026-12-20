package sk.realms.economy.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import sk.realms.economy.world.EconomyCodecs;

/** Mestská banka: karty, terminály, pobočka, bankomat, trezor a ohlásené výbery. */
class CommercialBankTest {
    private static final BankRules RULES = new BankRules(5, 25, 100, 300, 500, 2_000, 1);

    private EconomyState state;
    private CommercialBank bank;
    private Ledger ledger;
    private String alice;
    private String bob;
    private final String aliceId = UUID.randomUUID().toString();
    private final String bobId = UUID.randomUUID().toString();

    @BeforeEach
    void setUp() {
        state = EconomyState.fresh(300, RULES);
        bank = state.cityBank();
        ledger = state.ledger();
        alice = state.playerAccount(UUID.fromString(aliceId), "Alice", 0).id();
        bob = state.playerAccount(UUID.fromString(bobId), "Bob", 0).id();
        fund(alice, 1_000);
    }

    private void fund(String account, long amount) {
        BuybackRule rule = new BuybackRule("minecraft:diamond", amount, amount, 1, 0);
        assertTrue(state.centralBank().buyback(ledger, state.events(), rule, account + amount, account, 1, 0, 0, 7, null).ok());
    }

    private long card(String owner, String account) {
        CommercialBank.Result r = bank.issueCard(ledger, state.events(), RULES, owner, account, 0, 0, null);
        assertTrue(r.ok());
        return r.number();
    }

    @Test
    void freshWorldHasCityBankWithStockedVault() {
        assertEquals(2_000, bank.vaultCash());
        assertTrue(ledger.hasAccount(bank.accountId()));
        assertTrue(ledger.hasAccount(bank.ordersAccountId()));
        assertEquals(AccountKind.BANK, ledger.account(bank.accountId()).kind());
    }

    @Test
    void cardCostsFeeAndReissueInvalidatesOldCard() {
        long first = card(aliceId, alice);
        assertEquals(995, ledger.balance(alice));
        assertEquals(5, ledger.balance(bank.accountId()));
        assertTrue(bank.cardValid(aliceId, first));
        assertFalse(bank.cardValid(bobId, first), "karta nefunguje inému hráčovi");
        long second = card(aliceId, alice);
        assertFalse(bank.cardValid(aliceId, first), "stará kópia karty po vydaní novej neplatí");
        assertTrue(bank.cardValid(aliceId, second));
        assertEquals(0, ledger.checksum());
    }

    @Test
    void cardWithoutMoneyIsRefusedAndNothingChanges() {
        CommercialBank.Result r = bank.issueCard(ledger, state.events(), RULES, bobId, bob, 0, 0, null);
        assertEquals(TxResult.Reject.INSUFFICIENT_FUNDS, r.reason());
        assertEquals(0, bank.activeCard(bobId));
    }

    @Test
    void terminalPaymentMovesMoneyAndChargesMerchantFee() {
        assertEquals(TxResult.Reject.INSUFFICIENT_FUNDS, bank.issueTerminal(ledger, state.events(), RULES, bobId, bob, 0, 0, null).reason());
        fund(bob, 25);
        long t = bank.issueTerminal(ledger, state.events(), RULES, bobId, bob, 0, 0, null).number();
        assertTrue(t > 0);
        assertEquals(0, ledger.balance(bob));
        long c = card(aliceId, alice);
        CommercialBank.Result pay = bank.pay(ledger, state.events(), RULES, t, 300, 300, aliceId, alice, c, bob, 1, 0, "pay-1");
        assertTrue(pay.ok());
        assertEquals(995 - 300, ledger.balance(alice));
        assertEquals(297, ledger.balance(bob));
        assertEquals(25 + 5 + 3, ledger.balance(bank.accountId()));
        // Dvojklik / opakované odoslanie: zapíše sa len raz.
        assertEquals(TxResult.Status.DUPLICATE, bank.pay(ledger, state.events(), RULES, t, 300, 300, aliceId, alice, c, bob, 1, 0, "pay-1").tx().status());
        assertEquals(695, ledger.balance(alice));
        assertEquals(0, ledger.checksum());
    }

    @Test
    void terminalRefusals() {
        fund(bob, 25);
        long t = bank.issueTerminal(ledger, state.events(), RULES, bobId, bob, 0, 0, null).number();
        long c = card(aliceId, alice);
        long before = ledger.balance(alice);
        assertEquals(TxResult.Reject.PRICE_CHANGED, bank.pay(ledger, state.events(), RULES, t, 50, 40, aliceId, alice, c, bob, 1, 0, null).reason());
        assertEquals(TxResult.Reject.CARD_INVALID, bank.pay(ledger, state.events(), RULES, t, 50, 50, aliceId, alice, c + 99, bob, 1, 0, null).reason());
        assertEquals(TxResult.Reject.TERMINAL_INVALID, bank.pay(ledger, state.events(), RULES, 999, 50, 50, aliceId, alice, c, bob, 1, 0, null).reason());
        assertEquals(TxResult.Reject.TERMINAL_INVALID, bank.pay(ledger, state.events(), RULES, t, 0, 0, aliceId, alice, c, bob, 1, 0, null).reason());
        assertEquals(TxResult.Reject.INSUFFICIENT_FUNDS, bank.pay(ledger, state.events(), RULES, t, 5_000, 5_000, aliceId, alice, c, bob, 1, 0, null).reason());
        assertEquals(before, ledger.balance(alice));
        assertEquals(0, ledger.checksum());
    }

    @Test
    void ownerCannotPayOwnTerminal() {
        long t = bank.issueTerminal(ledger, state.events(), RULES, aliceId, alice, 0, 0, null).number();
        long c = card(aliceId, alice);
        assertEquals(TxResult.Reject.SAME_ACCOUNT, bank.pay(ledger, state.events(), RULES, t, 10, 10, aliceId, alice, c, alice, 1, 0, null).reason());
    }

    @Test
    void branchWithdrawalUsesVaultAndLargeAmountsMustBeOrdered() {
        CommercialBank.Result ok = bank.withdrawAtBranch(ledger, state.events(), RULES, alice, 400, 1, 0, null);
        assertTrue(ok.ok());
        assertEquals(1_600, bank.vaultCash());
        assertEquals(400, ledger.cashInCirculation());
        assertEquals(TxResult.Reject.ORDER_REQUIRED, bank.withdrawAtBranch(ledger, state.events(), RULES, alice, 501, 1, 0, null).reason());
        // Vklad vráti mince do trezoru.
        assertTrue(bank.deposit(ledger, state.events(), alice, 400, "branch", 1, 0, null).ok());
        assertEquals(2_000, bank.vaultCash());
        assertEquals(0, ledger.cashInCirculation());
    }

    @Test
    void emptyVaultRefusesAndRefillsNextDay() {
        fund(alice, 5_000);
        for (int i = 0; i < 4; i++) assertTrue(bank.withdrawAtBranch(ledger, state.events(), RULES, alice, 500, 1, 0, null).ok());
        assertEquals(0, bank.vaultCash());
        assertEquals(TxResult.Reject.VAULT_SHORT, bank.withdrawAtBranch(ledger, state.events(), RULES, alice, 1, 1, 0, null).reason());
        state.advanceTo(1, 7, RULES); // deň 1: objednávka od CB
        assertEquals(2_000, bank.incomingCash());
        assertEquals(0, bank.vaultCash());
        state.advanceTo(2, 7, RULES); // deň 2: doručené
        assertEquals(2_000, bank.vaultCash());
        assertEquals(0, ledger.checksum());
    }

    @Test
    void atmNeedsValidCardAndRespectsDailyLimit() {
        long c = card(aliceId, alice);
        assertEquals(TxResult.Reject.CARD_INVALID, bank.withdrawAtAtm(ledger, state.events(), RULES, bobId, bob, c, 10, 1, 0, null).reason());
        assertTrue(bank.withdrawAtAtm(ledger, state.events(), RULES, aliceId, alice, c, 200, 1, 0, null).ok());
        assertEquals(100, bank.atmRemaining(RULES, c));
        assertEquals(TxResult.Reject.ATM_LIMIT, bank.withdrawAtAtm(ledger, state.events(), RULES, aliceId, alice, c, 101, 1, 0, null).reason());
        assertTrue(bank.withdrawAtAtm(ledger, state.events(), RULES, aliceId, alice, c, 100, 1, 0, null).ok());
        state.advanceTo(1, 7, RULES);
        assertEquals(300, bank.atmRemaining(RULES, c), "limit sa obnoví na druhý deň");
    }

    @Test
    void cashOrderBlocksMoneyThenCollectsOnceOrCancels() {
        CommercialBank.Result order = bank.orderCash(ledger, state.events(), RULES, aliceId, alice, 800, 3, 0, null);
        assertTrue(order.ok());
        assertEquals(200, ledger.balance(alice));
        assertEquals(800, ledger.balance(bank.ordersAccountId()));
        assertEquals(TxResult.Reject.NOT_READY, bank.collectOrder(ledger, state.events(), aliceId, order.number(), 3, 0).reason());
        assertEquals(TxResult.Reject.NO_ORDER, bank.collectOrder(ledger, state.events(), bobId, order.number(), 4, 0).reason());
        CommercialBank.Result got = bank.collectOrder(ledger, state.events(), aliceId, order.number(), 4, 0);
        assertTrue(got.ok());
        assertEquals(800, got.number());
        assertEquals(800, ledger.cashInCirculation());
        assertEquals(TxResult.Reject.NO_ORDER, bank.collectOrder(ledger, state.events(), aliceId, order.number(), 4, 0).reason(), "vyzdvihnúť sa dá len raz");

        CommercialBank.Result second = bank.orderCash(ledger, state.events(), RULES, aliceId, alice, 150, 4, 0, null);
        assertTrue(bank.cancelOrder(ledger, state.events(), aliceId, second.number(), 4, 0).ok());
        assertEquals(200, ledger.balance(alice));
        assertEquals(0, ledger.balance(bank.ordersAccountId()));
        assertEquals(TxResult.Reject.INSUFFICIENT_FUNDS, bank.orderCash(ledger, state.events(), RULES, aliceId, alice, 201, 4, 0, null).reason());
        assertEquals(0, ledger.checksum());
    }

    @Test
    void bankStateSurvivesSaveAndLoad() {
        long c = card(aliceId, alice);
        fund(bob, 25);
        long t = bank.issueTerminal(ledger, state.events(), RULES, bobId, bob, 0, 0, null).number();
        bank.withdrawAtAtm(ledger, state.events(), RULES, aliceId, alice, c, 120, 0, 0, null);
        long order = bank.orderCash(ledger, state.events(), RULES, aliceId, alice, 600, 0, 0, null).number();

        Tag tag = EconomyCodecs.STATE.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
        EconomyState loaded = EconomyCodecs.STATE.parse(NbtOps.INSTANCE, tag).getOrThrow();
        CommercialBank b = loaded.cityBank();
        assertTrue(b.cardValid(aliceId, c));
        assertEquals(bobId, b.terminalOwner(t));
        assertEquals(180, b.atmRemaining(RULES, c));
        assertEquals(bank.vaultCash(), b.vaultCash());
        assertEquals(1, b.ordersOf(aliceId).size());
        assertEquals(0, loaded.ledger().checksum());
        // Nové čísla nepokračujú od začiatku (žiadna duplicitná karta ani terminál).
        assertTrue(b.nextCardNumber() > c);
        assertTrue(b.nextTerminalId() > t);
        assertTrue(b.collectOrder(loaded.ledger(), loaded.events(), aliceId, order, 1, 0).ok());
    }

    @Test
    void milestoneOneWorldWithoutBankGetsCityBank() {
        Tag tag = EconomyCodecs.STATE.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
        ((net.minecraft.nbt.CompoundTag) tag).remove("city_bank");
        ((net.minecraft.nbt.CompoundTag) tag).putInt("schema", 1);
        EconomyState loaded = EconomyCodecs.STATE.parse(NbtOps.INSTANCE, tag).getOrThrow();
        assertEquals(2_000, loaded.cityBank().vaultCash());
        assertEquals(ledger.balance(alice), loaded.ledger().balance(alice));
        assertEquals(0, loaded.ledger().checksum());
    }

    @Test
    void feeRounding() {
        assertEquals(0, RULES.paymentFee(99));
        assertEquals(1, RULES.paymentFee(100));
        assertEquals(3, RULES.paymentFee(399));
        assertEquals(10_000, RULES.paymentFee(1_000_000));
    }
}
