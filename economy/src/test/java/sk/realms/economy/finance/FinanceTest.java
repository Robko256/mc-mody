package sk.realms.economy.finance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.MarketRules;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyRefusal;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance.Refusal;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.invest.InvestRules;
import sk.realms.economy.npc.NpcEconomy;
import sk.realms.economy.npc.NpcRules;

/** Úvery, register, poisťovňa, holding a obchod na skutočnej NPC ekonomike v jednej knihe. */
class FinanceTest {
    private static final String WHEAT = "minecraft:wheat";
    private EconomyState state;
    private NpcEconomy npc;
    private InvestMarket market;
    private FinanceState f;
    private final UUID id = UUID.randomUUID();
    private final String owner = id.toString();
    private String alice;
    private String bank;
    private long day;
    private Random random = new Random(7);

    @BeforeEach
    void setUp() {
        state = EconomyState.fresh(300);
        npc = NpcEconomy.create(NpcRules.defaults());
        npc.setRegistry(state.companies());
        market = new InvestMarket();
        state.companies().setListed(market.listings::containsKey);
        f = new FinanceState();
        f.wire(state.companies());
        alice = state.playerAccount(id, "Alice", 0).id();
        InvestMarket.ensureAccounts(state.ledger(), 0);
        run(2);
        bank = npc.banks().getFirst().id();
    }

    @AfterEach
    void bookIsBalanced() {
        assertEquals(0, state.ledger().checksum());
    }

    private Finance.Ctx ctx() {
        return new Finance.Ctx(state, npc, NpcRules.defaults(), market, new InvestMarket.Ctx(state.ledger(), state.events(), state.companies(), npc,
                InvestRules.DEFAULTS, state.centralBank().baseRateBps(), 0, day), MarketRules.DEFAULTS, FinanceRules.DEFAULTS, random, day);
    }

    private void run(int days) {
        for (int i = 0; i < days; i++) {
            day++;
            state.advanceTo(day, 7);
            npc.onNewDay(state.ledger(), state.events(), state.centralBank(), NpcRules.defaults(), day);
            market.onNewDay(ctx().investCtx());
            f.onNewDay(ctx());
        }
    }

    private void give(String account, long amount) {
        state.ledger().transfer(TxType.BUYBACK, Ledger.ISSUANCE, account, amount, "", "", day, 0);
    }

    private long balance(String account) { return state.ledger().balance(account); }

    private void empty(String account) {
        if (balance(account) > 0) state.ledger().transfer(TxType.BUYBACK, account, Ledger.ISSUANCE, balance(account), "", "", day, 0);
    }

    private Company found(String name, CompanyType type, LegalForm form, long capital) {
        give(alice, capital + 60_000);
        var r = state.companies().found(new FoundingRequest(name, type, form, OwnerKind.PLAYER, owner, alice, capital, "city", "city", null), day, 0);
        assertTrue(r.ok(), () -> "" + r.refusal());
        return r.company();
    }

    // ---------------------------------------------------------------- úvery a register

    @Test
    void loanWithoutCollateralFollowsGrade() {
        var c = ctx();
        assertEquals(Refusal.LIMIT, f.credit.take(c, alice, owner, bank, 10_001, 4, Loan.NONE, "", 0).refusal());
        assertTrue(f.credit.take(c, alice, owner, bank, 10_000, 4, Loan.NONE, "", 0).ok());
        assertEquals(10_000, balance(alice));
        assertEquals(0, f.credit.freeLimit(c, alice));
        give(alice, 1_000);
        run(29);
        assertEquals(0, f.credit.debt(alice));
        assertEquals(1, f.credit.grade(alice), "28 dní bez meškania zlepší známku");
    }

    @Test
    void creditCardDrawsWithinLimitAndIsCollectedWeekly() {
        Finance.Ctx c = ctx();
        assertEquals(Refusal.NOT_ALLOWED, f.credit.cardDraw(c, alice, owner, bank, 100).refusal());
        assertEquals(Refusal.CARD_GRADE, f.credit.cardAllowed(alice, CreditBook.PLATINUM));
        assertEquals(Refusal.NONE, f.credit.cardAllowed(alice, CreditBook.GOLD));
        f.credit.setCardTier(alice, CreditBook.GOLD);
        long limit = CreditBook.cardLimit(c, CreditBook.GOLD);
        assertEquals(2_000, limit);
        long before = state.ledger().balance(alice);
        assertTrue(f.credit.cardDraw(c, alice, owner, bank, 500).ok());
        assertTrue(f.credit.cardDraw(c, alice, owner, bank, 500).ok());
        assertEquals(Refusal.LIMIT, f.credit.cardDraw(c, alice, owner, bank, limit - 999).refusal());
        assertEquals(before + 1_000, state.ledger().balance(alice));
        assertEquals(1, f.credit.of(alice).size(), "karta má jediný dlh");
        Loan l = f.credit.cardLoan(alice);
        assertEquals(1_000, l.left);
        run(7);
        assertTrue(l.left <= 900, "banka si strhla desatinu dlhu: " + l.left);
        assertEquals(0, l.owed());
        assertTrue(state.ledger().balance(alice) < before + 900, "a úrok k tomu");
        // Čo sa splatí, dá sa čerpať znova; po úplnom splatení dlh zanikne.
        long left = l.left;
        assertTrue(f.credit.cardRepay(ctx(), alice, 300).ok());
        assertEquals(left - 300, f.credit.cardUsed(alice));
        assertEquals(limit - left + 300, f.credit.cardRoom(ctx(), alice));
        give(alice, 500);
        assertTrue(f.credit.cardRepay(ctx(), alice, 0).ok());
        assertEquals(0, f.credit.cardUsed(alice));
        assertFalse(l.open());
        assertEquals(limit, f.credit.cardRoom(ctx(), alice));
        // Stav prežije uloženie.
        FinanceState copy = new Gson().fromJson(new Gson().toJson(f), FinanceState.class);
        assertEquals(CreditBook.GOLD, copy.credit.cardTier(alice));
    }

    @Test
    void lateDebtorGetsThreeRemindersThenLosesPledge() {
        state.market().addToWarehouse(owner, WHEAT, 500);
        var c = ctx();
        long limit = f.credit.collateralValue(c, Loan.GOODS, WHEAT, 500);
        assertTrue(limit > 0 && limit < 1_000);
        assertTrue(f.credit.take(c, alice, owner, bank, limit, 2, Loan.GOODS, WHEAT, 500).ok());
        assertEquals(0, state.market().warehouseOf(owner, WHEAT));
        empty(alice);
        run(8);
        assertEquals(1, f.credit.letters.size());
        run(2);
        assertEquals(2, f.credit.letters.size());
        run(4);
        assertEquals(3, f.credit.letters.size());
        assertEquals(3, f.credit.grade(alice));
        run(7);
        Loan l = f.credit.loans.getFirst();
        assertEquals(4, f.credit.grade(alice));
        assertEquals(1, f.credit.entry(alice).defaults);
        assertTrue(l.left < limit, "predaj zástavy znížil dlh");
        assertEquals(Refusal.GRADE, f.credit.take(ctx(), alice, owner, bank, 100, 2, Loan.NONE, "", 0).refusal());
    }

    @Test
    void repaidLoanReturnsPledgeAndRecordIsForgotten() {
        state.market().addToWarehouse(owner, WHEAT, 200);
        assertTrue(f.credit.take(ctx(), alice, owner, bank, 100, 2, Loan.GOODS, WHEAT, 200).ok());
        assertTrue(f.credit.repay(ctx(), 1, alice, 0).ok());
        assertEquals(200, state.market().warehouseOf(owner, WHEAT));
        assertNotNull(f.credit.entry(alice));
        run(57);
        assertEquals(null, f.credit.entry(alice));
        assertTrue(f.credit.loans.isEmpty());
    }

    @Test
    void companyWithLoanCannotBeClosed() {
        Company farm = found("Farma", CompanyType.FARM, LegalForm.LLC, 5_000);
        state.market().addToWarehouse(owner, WHEAT, 300);
        assertTrue(f.credit.take(ctx(), farm.accountId(), owner, bank, 200, 4, Loan.GOODS, WHEAT, 300).ok());
        assertEquals(CompanyRefusal.HAS_LOAN, state.companies().close(farm.id(), alice, day, 0).refusal());
        assertTrue(f.credit.repay(ctx(), 1, farm.accountId(), 0).ok());
        assertTrue(state.companies().close(farm.id(), alice, day, 0).ok());
    }

    @Test
    void lookupIsPaidToCityOnce() {
        give(alice, 100);
        String firm = npc.firms().getFirst().id();
        long before = balance("city:city");
        assertTrue(f.credit.lookup(ctx(), alice, "Alice", firm).ok());
        assertEquals(before + 5, balance("city:city"));
        assertEquals(Refusal.ALREADY, f.credit.lookup(ctx(), alice, "Alice", firm).refusal());
        assertEquals(Refusal.NOT_FOUND, f.credit.lookup(ctx(), alice, "Alice", "nikto").refusal());
    }

    // ---------------------------------------------------------------- poisťovňa

    private Zone house(int x) {
        Zone z = Zone.of("w", x, 60, 0, 10, 5, 10);
        for (int i = 0; i < z.size(); i++) if (i % 2 == 0) z.put(i, i % 4 == 0 ? "minecraft:oak_planks" : "minecraft:stone_bricks", 400);
        z.seal();
        return z;
    }

    @Test
    void zoneSurvivesSaving() {
        Zone z = house(0);
        assertEquals(1_000, z.value);
        z.exclude(0);
        Zone b = new Gson().fromJson(new Gson().toJson(z), Zone.class);
        assertEquals(996, b.value);
        assertFalse(b.insured(0));
        assertEquals("minecraft:stone_bricks", b.stateOf(2));
        assertEquals(z.cells, b.cells);
        assertEquals(17, b.index(b.cellX(17), b.cellY(17), b.cellZ(17)));
    }

    @Test
    void repairPaysBuildersAndMoneyIsRefusedWhenContractSaysRepair() {
        give(alice, 1_000);
        Zone wood = house(0);
        wood.wood = true;
        assertTrue(f.insurance.sign(ctx(), alice, owner, "Alice", InsuranceBook.CITY, List.of(wood)).ok());
        InsuranceBook.Policy p = f.insurance.policies.getFirst();
        assertEquals(2, f.insurance.premium(p));
        assertFalse(p.covers(day));
        assertTrue(p.covers(day + 1));
        assertEquals(Refusal.OVERLAP, f.insurance.sign(ctx(), alice, owner, "Alice", InsuranceBook.CITY, List.of(house(5))).refusal());
        InsuranceBook.Claim k = f.insurance.damage(ctx(), p, 0, InsuranceBook.CREEPER, "", List.of(0, 1, 2, 2, 4));
        f.insurance.damage(ctx(), p, 0, InsuranceBook.CREEPER, "", List.of(4, 6));
        assertEquals(1, f.insurance.claims.size());
        assertEquals(4, k.cells.size());
        assertEquals(16, InsuranceBook.euros(k));
        long before = balance(alice);
        assertEquals(Refusal.NOT_ALLOWED, f.insurance.settle(ctx(), alice, owner, k.id, true).refusal());
        assertEquals(14, f.insurance.settle(ctx(), alice, owner, k.id, false).amount());
        assertEquals(before - 2, balance(alice));
        assertEquals(InsuranceBook.REPAIRING, k.status);
    }

    @Test
    void playerInsurerNeedsLicenceEarnsAndKeepsLimits() {
        Company co = found("Istota", CompanyType.INSURANCE, LegalForm.JOINT_STOCK, 150_000);
        assertTrue(f.insurance.available(ctx()).contains(co.id()));
        assertTrue(f.insurance.setTerm(ctx(), owner, co.id(), 8, 1).ok());
        run(140);
        var i = f.insurance.insurer(co.id());
        assertTrue(i.clients > 5, () -> "klientov " + i.clients);
        long sum = i.profits.stream().mapToLong(Long::longValue).sum();
        assertTrue(sum > 0, () -> "zisk " + i.profits);
        assertTrue(f.insurance.room(ctx(), co.id()) > 0);
        f.insurance.setTerm(ctx(), owner, co.id(), 0, 1_000);
        run(140);
        assertEquals(0, i.clients, "desaťnásobná cena klientov odplaší");
    }

    /** Prvý deň sveta, kým mesto ešte nemá otvorené účty domácností a firiem: oprava domu nesmie skončiť „nemáš peniaze“. */
    @Test
    void repairWorksBeforeTheCityHasAccounts() {
        state = EconomyState.fresh(300);
        npc = NpcEconomy.create(NpcRules.defaults());
        npc.setRegistry(state.companies());
        market = new InvestMarket();
        f = new FinanceState();
        f.wire(state.companies());
        alice = state.playerAccount(id, "Alice", 0).id();
        day = 0;
        give(alice, 1_000);
        assertTrue(f.insurance.sign(ctx(), alice, owner, "Alice", InsuranceBook.CITY, List.of(house(0))).ok());
        InsuranceBook.Claim k = f.insurance.damage(ctx(), f.insurance.policies.getFirst(), 0, InsuranceBook.CREEPER, "", List.of(0, 1, 2, 4));
        assertEquals(Refusal.NONE, f.insurance.settle(ctx(), alice, owner, k.id, false).refusal());
    }

    @Test
    void moneyPayoutExcludesBlocksAndCulpritPaysBack() {
        Company co = found("Istota", CompanyType.INSURANCE, LegalForm.JOINT_STOCK, 150_000);
        f.insurance.setTerm(ctx(), owner, co.id(), 7, InsuranceBook.MONEY);
        String bob = state.playerAccount(UUID.randomUUID(), "Bob", day).id();
        give(bob, 100);
        assertTrue(f.insurance.sign(ctx(), alice, owner, "Alice", co.id(), List.of(house(0))).ok());
        InsuranceBook.Policy p = f.insurance.policies.getFirst();
        InsuranceBook.Claim k = f.insurance.damage(ctx(), p, 0, InsuranceBook.PLAYER, bob, List.of(0, 2, 4, 6, 8));
        long insurer = balance(co.accountId());
        assertEquals(18, f.insurance.settle(ctx(), alice, owner, k.id, true).amount());
        assertEquals(82, balance(bob));
        assertEquals(insurer, balance(co.accountId()));
        assertEquals(980, p.value());
        assertEquals(null, f.insurance.damage(ctx(), p, 0, InsuranceBook.FIRE, "", List.of(0)));
    }

    @Test
    void unpaidPolicyStopsCoverAndThenEnds() {
        give(alice, 10);
        assertTrue(f.insurance.sign(ctx(), alice, owner, "Alice", InsuranceBook.CITY, List.of(house(0))).ok());
        empty(alice);
        run(7);
        InsuranceBook.Policy p = f.insurance.policies.getFirst();
        assertFalse(p.covers(day));
        give(alice, 50);
        assertTrue(f.insurance.payOverdue(ctx(), alice, owner, p.id).ok());
        assertTrue(p.covers(day));
        empty(alice);
        run(15);
        assertTrue(f.insurance.policies.isEmpty());
    }

    // ---------------------------------------------------------------- holding

    @Test
    void managerRunsFarmAndPaysHolding() {
        Company h = found("Skupina", CompanyType.HOLDING, LegalForm.JOINT_STOCK, 25_000);
        for (int level = 1; level <= 5; level += 2) {
            Company farm = found("Farma" + level, level == 1 ? CompanyType.FARM : level == 3 ? CompanyType.MINING : CompanyType.WORKSHOP, LegalForm.LLC, 20_000);
            assertTrue(f.holding.attach(ctx(), h.id(), owner, farm.id()).ok());
            assertTrue(f.holding.manage(ctx(), h.id(), owner, farm.id(), level, HoldingBook.PROFIT, 0).ok());
        }
        long before = balance(h.accountId());
        run(98);
        assertTrue(balance(h.accountId()) > before + 5_000, "dividendy prišli do holdingu");
        assertTrue(f.holding.group(h.id()).daughters.values().stream().allMatch(d -> d.lastProfit > 0));
    }

    @Test
    void siphoningOwnCompanyIsSafeButWithCreditorsItIsNot() {
        Company h = found("Skupina", CompanyType.HOLDING, LegalForm.JOINT_STOCK, 25_000);
        Company farm = found("Farma", CompanyType.FARM, LegalForm.LLC, 20_000);
        assertTrue(f.holding.attach(ctx(), h.id(), owner, farm.id()).ok());
        assertEquals(Refusal.LIMIT, f.holding.siphon(ctx(), f, h.id(), owner, farm.id(), 0, 5_001).refusal());
        assertTrue(f.holding.siphon(ctx(), f, h.id(), owner, farm.id(), 0, 5_000).ok());
        var d = f.holding.group(h.id()).daughters.get(farm.id());
        assertEquals(0, d.suspicion);
        state.market().addToWarehouse(owner, WHEAT, 300);
        assertTrue(f.credit.take(ctx(), farm.accountId(), owner, bank, 200, 26, Loan.GOODS, WHEAT, 300).ok());
        assertTrue(f.holding.siphon(ctx(), f, h.id(), owner, farm.id(), 0, 3_000).ok());
        assertTrue(d.suspicion > 0);
        d.suspicion = 100;
        random = new Random() {
            @Override
            public int nextInt(int bound) { return 0; }
        };
        long holding = balance(h.accountId());
        while (day % 7 != 6) run(1);
        run(1);
        assertEquals(holding - 4_500, balance(h.accountId()), "vráti 3 000 a zaplatí pokutu 1 500");
        assertEquals(0, d.suspicion);
        assertEquals(1, state.events().recent(5, e -> e.type().equals("holding_caught")).size());
    }

    // ---------------------------------------------------------------- obchod

    @Test
    void exportPaysAfterDeliveryAndPushesPriceDown() {
        Company shop = found("Obchod", CompanyType.SHOP, LegalForm.LLC, 10_000);
        String bread = "minecraft:bread";
        state.market().addToWarehouse(owner, bread, 200);
        long price = f.trade.price(ctx(), TradeBook.City.PORT, bread);
        assertTrue(price >= 7, () -> "" + price);
        TradeBook.Quote q = f.trade.quote(ctx(), TradeBook.City.PORT, bread, 200, true, true, false);
        long before = balance(shop.accountId());
        assertTrue(f.trade.send(ctx(), owner, shop.id(), TradeBook.City.PORT, bread, 200, true, true, false).ok());
        assertEquals(0, state.market().warehouseOf(owner, bread));
        assertTrue(f.trade.price(ctx(), TradeBook.City.PORT, bread) < price);
        assertEquals(before - q.freight() - q.insurance(), balance(shop.accountId()));
        run(6);
        assertEquals(before + q.exportNet(), balance(shop.accountId()), 1);
        assertTrue(f.trade.travelling(owner).isEmpty());
    }

    @Test
    void importArrivesToWarehouse() {
        Company shop = found("Obchod", CompanyType.SHOP, LegalForm.LLC, 10_000);
        assertEquals(Refusal.COMPANY_FUNDS, f.trade.send(ctx(), owner, shop.id(), TradeBook.City.HIGH, "minecraft:emerald", 500, false, true, false).refusal());
        assertTrue(f.trade.send(ctx(), owner, shop.id(), TradeBook.City.HIGH, "minecraft:coal", 100, false, true, false).ok());
        f.trade.shipments.getFirst().doomed = false;
        run(6);
        assertEquals(100, state.market().warehouseOf(owner, "minecraft:coal"));
    }

    @Test
    void householdsDoNotRunOutOfMoney() {
        run(60);
        long early = npc.householdMoney(state.ledger());
        run(200);
        long late = npc.householdMoney(state.ledger());
        assertTrue(late > early * 85 / 100, () -> "domácnosti majú " + late + " z " + early);
    }

    @Test
    void wholeStateSurvivesSaving() {
        give(alice, 5_000);
        f.credit.take(ctx(), alice, owner, bank, 1_000, 4, Loan.NONE, "", 0);
        f.insurance.sign(ctx(), alice, owner, "Alice", InsuranceBook.CITY, List.of(house(0)));
        run(8);
        Gson g = new Gson();
        String json = g.toJson(f);
        assertEquals(json, g.toJson(g.fromJson(json, FinanceState.class)));
    }
}
