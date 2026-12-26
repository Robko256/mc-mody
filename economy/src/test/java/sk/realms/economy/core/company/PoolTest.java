package sk.realms.economy.core.company;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;

/** Spoločná peňaženka hráča a jeho podnikov (docs/economy/60). */
class PoolTest {
    private final EconomyState state = EconomyState.fresh(300);
    private final CompanyRegistry reg = state.companies();
    private final Ledger ledger = state.ledger();
    private final String alice = state.playerAccount(new UUID(1, 1), "Alice", 0).id(), bob = state.playerAccount(new UUID(1, 2), "Bob", 0).id();
    private final Set<String> listed = new HashSet<>();

    PoolTest() {
        reg.setListed(listed::contains);
        ledger.transfer(TxType.BUYBACK, Ledger.ISSUANCE, alice, 1_000, "", "", 0, 0);
        ledger.transfer(TxType.BUYBACK, Ledger.ISSUANCE, bob, 1_000, "", "", 0, 0);
    }

    private Company open(String name, CompanyType type, String req) {
        return reg.open(name, type, new UUID(1, 1).toString(), alice, "city", req, 0, 0).company();
    }

    @Test
    void businessEarnsAndPaysFromTheOwner() {
        reg.setPooling(true);
        Company c = open("Pekáreň", CompanyType.BAKERY, "a");
        long start = ledger.balance(alice);
        assertEquals(1_000 - reg.rules().openingPrice(CompanyType.BAKERY), start);
        assertEquals(start, ledger.balance(c.accountId()));
        assertTrue(ledger.transfer(TxType.SHOP_SALE, bob, c.accountId(), 40, "", "", 1, 0).ok());
        assertTrue(ledger.transfer(TxType.SHOP_COST, c.accountId(), CompanyRegistry.cityAccountId("city"), 15, "", "", 1, 0).ok());
        assertEquals(start + 25, ledger.balance(alice));
        assertEquals(25, reg.currentPeriod(c.id(), 1).profit());
        // Vlastná výplata medzi podnikom a majiteľom nič nepresunie, prečerpať sa nedá ani cez podnik.
        assertTrue(ledger.transfer(TxType.COMPANY_WITHDRAWAL, c.accountId(), alice, 10, "", "", 1, 0).ok());
        assertEquals(start + 25, ledger.balance(alice));
        assertFalse(ledger.transfer(TxType.SHOP_COST, c.accountId(), bob, start + 26, "", "", 1, 0).ok());
        assertEquals(2, ledger.statement(alice, 10).stream().filter(t -> t.gameDay() == 1).count());
        assertEquals(0, ledger.checksum());
    }

    @Test
    void oldWorldMovesTheMoneyOnce() {
        Company c = open("Stará firma", CompanyType.WORKSHOP, "a");
        reg.deposit(c.id(), alice, 300, null, 0, 0);
        long had = ledger.balance(alice);
        reg.setPooling(true);
        assertEquals(had + 300, ledger.balance(alice));
        reg.repool(1, 0);
        assertEquals(had + 300, ledger.balance(alice));
        assertEquals(0, ledger.checksum());
    }

    @Test
    void listedAndSoldBusinessLeavesThePurse() {
        reg.setPooling(true);
        Company c = open("Dielňa", CompanyType.WORKSHOP, "a");
        long had = ledger.balance(alice);
        assertTrue(reg.separate(c.id(), 400, 0, 0));
        listed.add(c.id());
        assertEquals(400, ledger.balance(c.accountId()));
        assertEquals(had - 400, ledger.balance(alice));
        listed.clear();
        reg.repool(1, 0);
        assertEquals(had, ledger.balance(alice));
        reg.transfer(c.id(), OwnerKind.PLAYER, new UUID(1, 2).toString());
        assertEquals(bob, ledger.purse(c.accountId()));
        assertEquals(had, ledger.balance(alice));
        reg.close(c.id(), bob, 1, 0);
        assertFalse(reg.pooled(c.id()));
        assertEquals(0, ledger.checksum());
    }

    @Test
    void oneClickOpensAnythingAndNamesItself() {
        ledger.transfer(TxType.BUYBACK, Ledger.ISSUANCE, alice, 100_000, "", "", 0, 0);
        reg.setPooling(true);
        for (CompanyType t : CompanyType.values()) {
            if (!CompanyRules.OPENABLE.contains(t) || t == CompanyType.BANK || t == CompanyType.INVESTMENT_COMPANY) continue;
            assertEquals(t, open("Podnik", t, t.name()).type());
        }
        assertEquals("Podnik", reg.all().iterator().next().name());
        assertTrue(reg.all().stream().anyMatch(c -> c.name().equals("Podnik 2")));
        int n = reg.all().size();
        open("Podnik", CompanyType.BAKERY, "BAKERY");
        assertEquals(n, reg.all().size());
        assertEquals(0, ledger.checksum());
    }
}
