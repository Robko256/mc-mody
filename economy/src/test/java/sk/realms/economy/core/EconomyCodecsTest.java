package sk.realms.economy.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import sk.realms.economy.world.EconomyCodecs;

/** Uloženie a načítanie stavu cez NBT (rovnaký codec ako svet) – nič sa nestratí ani nezdvojí. */
class EconomyCodecsTest {
    @Test
    void stateSurvivesSaveAndLoad() {
        EconomyState state = EconomyState.fresh(250);
        String alice = state.playerAccount(UUID.randomUUID(), "Alice", 0).id();
        String bank = state.ledger().openAccount("bank:x", AccountKind.BANK, "", "Banka", 0).id();
        BuybackRule rule = new BuybackRule("minecraft:emerald", 25, 6, 32, 300);
        state.centralBank().buyback(state.ledger(), state.events(), rule, "alice", alice, 7, 3, 72_000, 7, "req-a");
        state.centralBank().withdrawCash(state.ledger(), state.events(), alice, 33, 3, 72_001, null);
        state.centralBank().issueLoan(state.ledger(), state.events(), bank, 500, 3, 72_002, null);
        state.advanceTo(4, 7);

        Tag tag = EconomyCodecs.STATE.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
        EconomyState loaded = EconomyCodecs.STATE.parse(NbtOps.INSTANCE, tag).getOrThrow();

        assertEquals(state.ledger().balance(alice), loaded.ledger().balance(alice));
        assertEquals(state.ledger().moneySupply(), loaded.ledger().moneySupply());
        assertEquals(state.ledger().cashInCirculation(), loaded.ledger().cashInCirculation());
        assertEquals(0, loaded.ledger().checksum());
        assertEquals(state.ledger().journal(), loaded.ledger().journal());
        assertEquals(state.ledger().nextTxId(), loaded.ledger().nextTxId());
        assertEquals(state.events().all(), loaded.events().all());
        assertEquals(state.centralBank().soldInWindow(), loaded.centralBank().soldInWindow());
        assertEquals(state.centralBank().loans(), loaded.centralBank().loans());
        assertEquals(250, loaded.centralBank().baseRateBps());
        assertEquals(4, loaded.lastProcessedDay());
        // Ochrana pred dvojitým odoslaním platí aj po načítaní.
        assertEquals(TxResult.Status.DUPLICATE, loaded.ledger().transfer(TxType.TRANSFER, alice, bank, 1, "", "req-a", 5, 0).status());
        // Limit výkupu platí aj po načítaní.
        assertEquals(7, loaded.centralBank().soldBy("alice", "minecraft:emerald", 4, 7));
    }
}
