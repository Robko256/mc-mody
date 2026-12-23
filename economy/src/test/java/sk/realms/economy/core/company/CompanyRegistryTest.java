package sk.realms.economy.core.company;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.world.EconomyCodecs;

class CompanyRegistryTest {
    private EconomyState state;
    private CompanyRegistry reg;
    private String alice;
    private String bob;
    private final UUID aliceId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        state = EconomyState.fresh(300);
        reg = state.companies();
        // Logika registra sa testuje na malých číslach, nezávisle od cenníka v configu.
        reg.setRules(new CompanyRules(0, 200, 500, 2_000, 500, 10_000, 20, 50, 500, 3_000, 100, 3, 7, 7, false));
        alice = state.playerAccount(aliceId, "Alice", 0).id();
        bob = state.playerAccount(UUID.randomUUID(), "Bob", 0).id();
        give(alice, 5_000);
        // Zákazník je cudzí človek: platby vlastníka vlastnej firme nie sú tržby (audit, Z2).
        customer = state.playerAccount(UUID.randomUUID(), "Zákazník", 0).id();
        give(customer, 1_000);
    }

    private String customer;

    @Test
    void ownerPaymentsAreNotRevenue() {
        Company c = found("Dielňa Alice", CompanyType.WORKSHOP, LegalForm.SINGLE_MEMBER_LLC, 300, "").company();
        Company second = found("Druhá Alice", CompanyType.WORKSHOP, LegalForm.SINGLE_MEMBER_LLC, 300, "").company();
        state.ledger().transfer(TxType.CARD_PAYMENT, alice, c.accountId(), 100, "", "", 2, 0);
        state.ledger().transfer(TxType.ADVERT, second.accountId(), c.accountId(), 50, "", "", 2, 0);
        state.ledger().transfer(TxType.CARD_PAYMENT, customer, c.accountId(), 7, "", "", 2, 0);
        CompanyReport now = reg.currentPeriod(c.id(), 2);
        assertEquals(7, now.revenue());
        assertEquals(300 + 150, now.ownerNet());
        // Platiaca sesterská firma má náklad ďalej (tunelovanie v holdingu sa nemení).
        assertEquals(50, reg.currentPeriod(second.id(), 2).costs());
    }

    private void give(String account, long amount) {
        state.ledger().transfer(TxType.BUYBACK, Ledger.ISSUANCE, account, amount, "", "", 0, 0);
    }

    private CompanyResult found(String name, CompanyType type, LegalForm form, long capital, String req) {
        return reg.found(new FoundingRequest(name, type, form, OwnerKind.PLAYER, aliceId.toString(), alice, capital,
                "", "", req), 1, 100);
    }

    @Test
    void foundingMovesCapitalAndFees() {
        CompanyResult r = found("Pekáreň U Alice", CompanyType.BAKERY, LegalForm.LLC, 600, "f1");
        assertTrue(r.ok());
        Company c = r.company();
        assertEquals(600, state.ledger().balance(c.accountId()));
        assertEquals(20, state.ledger().balance(CompanyRegistry.cityAccountId("city")));
        assertEquals(5_000 - 620, state.ledger().balance(alice));
        assertEquals(0, state.ledger().checksum());
        // Dvojklik: rovnaká požiadavka nezaloží druhú firmu ani nestrhne peniaze.
        CompanyResult again = found("Pekáreň U Alice", CompanyType.BAKERY, LegalForm.LLC, 600, "f1");
        assertTrue(again.ok());
        assertEquals(c.id(), again.company().id());
        assertEquals(1, reg.all().size());
        assertEquals(5_000 - 620, state.ledger().balance(alice));
        assertEquals(1, reg.ownedBy(OwnerKind.PLAYER, aliceId.toString()).size());
    }

    @Test
    void refusals() {
        assertEquals(CompanyRefusal.NAME_INVALID, found("X", CompanyType.SHOP, LegalForm.SOLE_TRADER, 0, "").refusal());
        assertEquals(CompanyRefusal.FORM_NOT_ALLOWED, found("Banka Alice", CompanyType.MONEYLENDER, LegalForm.SOLE_TRADER, 1_000, "").refusal());
        assertEquals(CompanyRefusal.CAPITAL_TOO_LOW, found("Obchod Alice", CompanyType.SHOP, LegalForm.JOINT_STOCK, 1_999, "").refusal());
        assertEquals(CompanyRefusal.TYPE_NOT_AVAILABLE, found("Banka Alice", CompanyType.BANK, LegalForm.JOINT_STOCK, 10_000, "").refusal());
        assertEquals(CompanyRefusal.TYPE_NOT_AVAILABLE, found("Register Alice", CompanyType.CREDIT_REGISTRY, LegalForm.JOINT_STOCK, 3_000, "").refusal());
        assertEquals(CompanyRefusal.INSUFFICIENT_FUNDS, found("Obchod Alice", CompanyType.SHOP, LegalForm.LLC, 4_990, "").refusal());
        assertTrue(found("Obchod Alice", CompanyType.SHOP, LegalForm.SOLE_TRADER, 0, "").ok());
        assertEquals(CompanyRefusal.NAME_TAKEN, found("  obchod   ALICE ", CompanyType.FARM, LegalForm.SOLE_TRADER, 0, "").refusal());
        // Odmietnutia nič nestrhli: len poplatok za jednu živnosť.
        assertEquals(5_000 - 20, state.ledger().balance(alice));
    }

    @Test
    void lightLicenseAndBankRules() {
        Company sbs = found("Stráž Alice", CompanyType.SECURITY, LegalForm.SOLE_TRADER, 500, "").company();
        assertEquals(LicenseKind.LIGHT, sbs.license());
        assertTrue(reg.hasLicense(sbs.id(), LicenseKind.LIGHT));
        assertFalse(reg.hasLicense(sbs.id(), LicenseKind.FULL));
        assertEquals(5_000 - 500 - 70, state.ledger().balance(alice));

        reg.setRules(new CompanyRules(0, 200, 500, 2_000, 500, 1_000, 20, 50, 500, 3_000, 100, 3, 7, 7, true));
        Company bank = found("Banka Alice", CompanyType.BANK, LegalForm.JOINT_STOCK, 2_000, "").company();
        assertNotNull(bank);
        assertTrue(bank.licensed());
        assertTrue(reg.hasLicense(bank.id(), LicenseKind.FULL));
    }

    @Test
    void investmentCompanyIsCheaperThanBank() {
        CompanyRules d = CompanyRules.DEFAULTS;
        assertEquals(50_000, d.minCapital(CompanyType.INVESTMENT_COMPANY, LegalForm.LLC));
        assertEquals(50_000, d.minCapital(CompanyType.INVESTMENT_COMPANY, LegalForm.JOINT_STOCK));
        assertEquals(5_150, d.foundingFees(CompanyType.INVESTMENT_COMPANY));
        assertEquals(500_000, d.minCapital(CompanyType.BANK, LegalForm.JOINT_STOCK));
        assertEquals(50_150, d.foundingFees(CompanyType.BANK));
    }

    @Test
    void wagesWeeklyAndReport() {
        Company c = found("Dielňa Alice", CompanyType.WORKSHOP, LegalForm.SINGLE_MEMBER_LLC, 300, "").company();
        reg.employ(c.id(), new Employment(bob, bob, false, 1, 10, 1), 1);
        // Tržba: zákazník zaplatí firme.
        state.ledger().transfer(TxType.CARD_PAYMENT, customer, c.accountId(), 100, "", "", 2, 0);
        state.ledger().transfer(TxType.FEE, c.accountId(), "bank:city", 1, "", "", 2, 0);
        state.advanceTo(1, 7);
        for (long d = 2; d <= 8; d++) state.advanceTo(d, 7);
        // Sadzba za deň, výplata raz za obdobie: dni 1..7 = 7 × 10, vyplatené pri prechode na deň 8.
        assertEquals(70, state.ledger().balance(bob));
        CompanyReport report = reg.lastReport(c.id()).orElseThrow();
        assertEquals(1, report.fromDay());
        assertEquals(7, report.toDay());
        assertEquals(100, report.revenue());
        assertEquals(70, report.wages());
        assertEquals(1, report.costs());
        assertEquals(29, report.profit());
        assertEquals(300, report.ownerNet());
        assertEquals(7, report.dailyProfit().size());
        assertEquals(CompanyReport.Verdict.PROFIT, report.verdict());
        // Deň 8 už patrí do nového obdobia: rozpracované obdobie ukazuje zarobenú, ešte nevyplatenú mzdu.
        assertEquals(10, reg.currentPeriod(c.id(), 8).wages());
        assertEquals(70, state.ledger().balance(bob));
        assertEquals(0, state.ledger().checksum());
    }

    @Test
    void unpaidNpcWorkersQuit() {
        Company c = found("Farma Alice", CompanyType.FARM, LegalForm.SOLE_TRADER, 0, "").company();
        state.ledger().openAccount("household:city:poor_cautious", sk.realms.economy.core.AccountKind.HOUSEHOLD, "", "", 0);
        reg.setRules(new CompanyRules(0, 200, 500, 2_000, 500, 10_000, 20, 50, 500, 3_000, 100, 1, 7, 7, false));
        reg.employ(c.id(), new Employment("household:city:poor_cautious", "household:city:poor_cautious", true, 3, 10, 1), 1);
        for (long d = 1; d <= 7; d++) state.advanceTo(d, 7);
        // Pred výplatou NPC ostávajú, aj keď firma nemá peniaze.
        assertEquals(1, reg.employees(c.id()).size());
        state.advanceTo(8, 7);
        // Výplata (deň 8) sa nepodarila → NPC odišli, výsledok obdobia hlási nezaplatené mzdy.
        assertTrue(reg.employees(c.id()).isEmpty());
        assertEquals(CompanyReport.Verdict.UNPAID_WAGES, reg.lastReport(c.id()).orElseThrow().verdict());
    }

    @Test
    void closeReturnsBalanceAndReservesName() {
        Company c = found("Krčma Alice", CompanyType.TAVERN, LegalForm.LLC, 500, "").company();
        long before = state.ledger().balance(alice);
        CompanyResult closed = reg.close(c.id(), alice, 2, 0);
        assertTrue(closed.ok());
        assertEquals(before + 500, state.ledger().balance(alice));
        assertEquals(CompanyStatus.CLOSED, reg.company(c.id()).orElseThrow().status());
        assertFalse(reg.hasLicense(c.id(), LicenseKind.NONE));
        assertEquals(CompanyRefusal.NAME_TAKEN, reg.found(new FoundingRequest("Krčma Alice", CompanyType.TAVERN,
                LegalForm.SOLE_TRADER, OwnerKind.PLAYER, "x", alice, 0, "", "", ""), 5, 0).refusal());
        assertTrue(reg.found(new FoundingRequest("Krčma Alice", CompanyType.TAVERN, LegalForm.SOLE_TRADER,
                OwnerKind.PLAYER, "x", alice, 0, "", "", ""), 9, 0).ok());
    }

    @Test
    void npcCompanyAndSaveLoad() {
        CompanyResult npc = reg.registerNpc("Mestský mlyn", CompanyType.BAKERY, LegalForm.LLC, "city", "city", 0);
        assertTrue(npc.ok());
        assertEquals(OwnerKind.NPC, npc.company().ownerKind());
        Company c = found("Pekáreň Alice", CompanyType.BAKERY, LegalForm.LLC, 500, "req-1").company();
        reg.employ(c.id(), new Employment(bob, bob, false, 1, 10, 1), 1);
        state.ledger().transfer(TxType.CARD_PAYMENT, customer, c.accountId(), 40, "", "", 1, 0);
        state.advanceTo(1, 7);
        state.advanceTo(2, 7);

        Tag tag = EconomyCodecs.STATE.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
        EconomyState loaded = EconomyCodecs.STATE.parse(NbtOps.INSTANCE, tag).getOrThrow();
        CompanyRegistry r2 = loaded.companies();
        assertEquals(2, r2.all().size());
        assertEquals(reg.company(c.id()), r2.company(c.id()));
        assertEquals(reg.employees(c.id()), r2.employees(c.id()));
        assertEquals(reg.currentPeriod(c.id(), 2), r2.currentPeriod(c.id(), 2));
        // Ochrana proti dvojkliku aj po načítaní.
        CompanyResult dup = r2.found(new FoundingRequest("Pekáreň Alice", CompanyType.BAKERY, LegalForm.LLC,
                OwnerKind.PLAYER, aliceId.toString(), alice, 500, "", "", "req-1"), 3, 0);
        assertEquals(c.id(), dup.company().id());
        // Po načítaní register ďalej počúva knihu.
        loaded.ledger().transfer(TxType.CARD_PAYMENT, customer, c.accountId(), 5, "", "", 2, 0);
        assertEquals(45, r2.currentPeriod(c.id(), 2).revenue());
        assertSame(r2, loaded.companies());
    }
}
