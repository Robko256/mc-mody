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
        assertEquals(BankProducts.FIELDS, p.toList().size());
        assertEquals(p, BankProducts.fromList(p.toList()));
    }

    @Test
    void servicesAreClampedToLimits() {
        List<Long> wild = new java.util.ArrayList<>(BankProducts.DEFAULTS.toList());
        wild.set(9, 10_000_000L);
        wild.set(10, 9_999L);
        BankProducts p = BankProducts.fromList(wild);
        assertEquals(BankProducts.MAX_TERMINAL, p.service().terminalFee());
        assertEquals(BankProducts.MAX_PAYMENT_BPS, p.service().paymentFeeBps());
    }
}
