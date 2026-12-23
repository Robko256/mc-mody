package sk.realms.economy.core.company;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import sk.realms.economy.core.TxType;

class CompanyModelTest {
    @Test
    void catalogRespectsFormRules() {
        for (CompanyType type : CompanyType.values()) {
            // Výnimka z tabuľky 09: exekútor smie byť aj živnosť.
            if (type.financial() && type != CompanyType.BAILIFF) assertFalse(type.allows(LegalForm.SOLE_TRADER), type + " nesmie byť živnosť");
        }
        assertEquals(java.util.Set.of(LegalForm.JOINT_STOCK), CompanyType.BANK.allowedForms());
        assertEquals(java.util.Set.of(LegalForm.JOINT_STOCK), CompanyType.INSURANCE.allowedForms());
        assertEquals(java.util.Set.of(LegalForm.JOINT_STOCK), CompanyType.HOLDING.allowedForms());
        assertEquals(LicenseKind.FULL, CompanyType.BANK.requiredLicense());
        assertEquals(LicenseKind.LIGHT, CompanyType.MONEYLENDER.requiredLicense());
        assertTrue(CompanyType.BAKERY.allows(LegalForm.SOLE_TRADER));
        assertFalse(CompanyType.MARKETPLACE.allows(LegalForm.SOLE_TRADER));
    }

    @Test
    void bankNeedsFullLicense() {
        Company bank = new Company("b1", "Banka", CompanyType.BANK, LegalForm.JOINT_STOCK, OwnerKind.PLAYER, "p",
                "", "", 10_000, LicenseKind.NONE, 1, CompanyStatus.ACTIVE);
        assertFalse(bank.licensed());
        assertTrue(bank.withLicense(LicenseKind.FULL).licensed());
        assertFalse(bank.withLicense(LicenseKind.FULL).withStatus(CompanyStatus.CLOSED).licensed());
        assertEquals("company:b1", bank.accountId());
        assertEquals("city", bank.cityId());
    }

    @Test
    void flowsClassifyProfit() {
        assertEquals(CompanyFlow.OWNER, CompanyFlow.classify(TxType.COMPANY_CAPITAL, true));
        assertEquals(CompanyFlow.WAGES, CompanyFlow.classify(TxType.WAGE, false));
        assertEquals(CompanyFlow.REVENUE, CompanyFlow.classify(TxType.CARD_PAYMENT, true));
        assertEquals(CompanyFlow.COSTS, CompanyFlow.classify(TxType.FEE, false));
        assertEquals(CompanyFlow.FINANCING, CompanyFlow.classify(TxType.CB_LOAN, true));
        assertFalse(CompanyFlow.OWNER.affectsProfit());
    }

    @Test
    void reportProfitAndMargin() {
        CompanyReport r = new CompanyReport("c", 1, 7, 1_000, 300, 200, 0, 900, List.of(), 3, 0,
                CompanyReport.Verdict.PROFIT);
        assertEquals(500, r.profit());
        assertEquals(5_000, r.marginBps());
    }

    @org.junit.jupiter.api.Test
    void financialCapitalFollowsTheSizeOfTheCity() {
        CompanyRules small = CompanyRules.DEFAULTS.forCity(200_000, 2_500, 800, 400, 1_000);
        CompanyRules rich = CompanyRules.DEFAULTS.forCity(2_000_000, 2_500, 800, 400, 1_000);
        org.junit.jupiter.api.Assertions.assertEquals(50_000, small.minCapital(CompanyType.BANK, LegalForm.JOINT_STOCK));
        org.junit.jupiter.api.Assertions.assertEquals(500_000, rich.minCapital(CompanyType.BANK, LegalForm.JOINT_STOCK));
        org.junit.jupiter.api.Assertions.assertEquals(5_000 + small.registryFee(), small.foundingFees(CompanyType.BANK));
        // Poisťovňa ani investičná spoločnosť nikdy nestoja menej než obyčajná a.s.
        org.junit.jupiter.api.Assertions.assertEquals(25_000, small.minCapital(CompanyType.INSURANCE, LegalForm.JOINT_STOCK));
        org.junit.jupiter.api.Assertions.assertEquals(80_000, rich.minCapital(CompanyType.INVESTMENT_COMPANY, LegalForm.JOINT_STOCK));
        // Nula vypne prepočet: platia pevné sumy.
        org.junit.jupiter.api.Assertions.assertEquals(CompanyRules.DEFAULTS, CompanyRules.DEFAULTS.forCity(1, 0, 0, 0, 1_000));
    }
}
