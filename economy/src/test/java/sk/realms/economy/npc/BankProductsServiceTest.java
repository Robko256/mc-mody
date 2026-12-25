package sk.realms.economy.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Ceny služieb banky hráča (karta, terminál, poplatok z platby, limit bankomatu) a staré uloženia bez nich. */
class BankProductsServiceTest {
    @Test
    void oldSaveWithEightNumbersKeepsCityServices() {
        List<Long> old = BankProducts.DEFAULTS.toList().subList(0, 8);
        BankProducts p = BankProducts.fromList(old);
        assertEquals(BankProducts.Service.DEFAULT, p.service());
        assertEquals(BankProducts.DEFAULTS.currentFee(), p.currentFee());
    }

    @Test
    void servicesSurviveSaveAndLoad() {
        BankProducts p = BankProducts.DEFAULTS.withService(new BankProducts.Service(45, 300, 150, 5_000));
        assertEquals(BankProducts.FIELDS + 1, p.toList().size());
        assertEquals(p, BankProducts.fromList(p.toList()));
    }

    @Test
    void servicesAreClampedToLimits() {
        List<Long> wild = new java.util.ArrayList<>(BankProducts.DEFAULTS.toList());
        wild.set(9, Long.MAX_VALUE);
        wild.set(10, 99_999_999L);
        BankProducts p = BankProducts.fromList(wild);
        assertEquals(BankProducts.HARD_MONEY, p.service().terminalFee());
        assertEquals(BankProducts.HARD_BPS, p.service().paymentFeeBps());
        // Nad bežnú hranicu sa dá ísť: hra len varuje.
        assertEquals(9_999, BankProducts.DEFAULTS.with(10, 9_999).service().paymentFeeBps());
    }

    /** Svety do 25. 12. ukladali „ako v Mestskej“ ako −1; v novom uložení je −1 skutočná záporná cena. */
    @Test
    void minusOneMeansCityOnlyInOldSaves() {
        List<Long> old = new java.util.ArrayList<>(BankProducts.DEFAULTS.toList().subList(0, 12));
        for (int i = 8; i < 12; i++) old.set(i, -1L);
        assertEquals(BankProducts.Service.DEFAULT, BankProducts.fromList(old).service());
        BankProducts paid = BankProducts.DEFAULTS.with(8, -1);
        assertEquals(-1, BankProducts.fromList(paid.toList()).service().cardFee());
        assertEquals(BankProducts.Service.CITY, BankProducts.fromList(paid.toList()).service().terminalFee());
    }

    @Test
    void feesAndRatesMayBeNegativeButTermsMayNot() {
        for (int f : new int[]{0, 1, 3, 4, 8, 9, 10}) assertEquals(-250, BankProducts.DEFAULTS.with(f, -250).field(f), "pole " + f);
        assertEquals(0, BankProducts.DEFAULTS.with(2, -5).savingsMin());
        assertEquals(1, BankProducts.DEFAULTS.with(5, -5).loanTermWeeks());
        assertEquals(0, BankProducts.DEFAULTS.with(11, -5).service().atmLimit());
    }
}
