package sk.realms.economy.capital;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sk.realms.economy.capital.Capital.Refusal;
import sk.realms.economy.capital.FundBook.BigFund;
import sk.realms.economy.capital.FundBook.Kind;
import sk.realms.economy.commerce.CommerceRules;
import sk.realms.economy.commerce.CommerceState;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.MarketRules;
import sk.realms.economy.core.Tuning;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.finance.FinanceRules;
import sk.realms.economy.finance.FinanceState;
import sk.realms.economy.finance.TradeBook.City;
import sk.realms.economy.invest.Fund;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.invest.InvestRules;
import sk.realms.economy.npc.NpcEconomy;
import sk.realms.economy.npc.NpcRules;
import sk.realms.economy.power.PowerRules;
import sk.realms.economy.power.PowerState;

/** Veľké fondy, dlhopisy, nebankovka, exekútor, audítor a stopy na skutočnej NPC ekonomike v jednej účtovnej knihe. */
class CapitalTest {
    private static final String IRON = "minecraft:iron_ingot";
    private final CapitalRules rules = CapitalRules.DEFAULTS;
    private EconomyState state;
    private NpcEconomy npc;
    private InvestMarket market;
    private FinanceState finance;
    private CommerceState shops;
    private PowerState power;
    private CapitalState s;
    private final Random random = new Random(41);
    private final String aliceId = UUID.randomUUID().toString(), bobId = UUID.randomUUID().toString();
    private String alice, bob;
    private long day;

    @BeforeEach
    void setUp() {
        Tuning.clear();
        state = EconomyState.fresh(300);
        npc = NpcEconomy.create(NpcRules.defaults());
        npc.setRegistry(state.companies());
        market = new InvestMarket();
        state.companies().setListed(market.listings::containsKey);
        finance = new FinanceState();
        finance.wire(state.companies());
        shops = new CommerceState();
        power = new PowerState();
        s = new CapitalState();
        InvestMarket.ensureAccounts(state.ledger(), 0);
        alice = state.playerAccount(UUID.fromString(aliceId), "Alice", 0).id();
        bob = state.playerAccount(UUID.fromString(bobId), "Bob", 0).id();
        run(3);
        money(alice, 1_500_000);
        money(bob, 200_000);
    }

    @AfterEach
    void bookIsBalanced() {
        Tuning.clear();
        assertEquals(0, state.ledger().checksum());
        for (BigFund f : s.funds.funds) assertTrue(state.ledger().balance(f.account()) >= 0, f.id);
    }

    private MarketRules marketRules() { return Tuning.market(MarketRules.DEFAULTS); }

    private Finance.Ctx ctx() { return new Finance.Ctx(state, npc, NpcRules.defaults(), market, investCtx(), marketRules(), FinanceRules.DEFAULTS, random, day); }

    private InvestMarket.Ctx investCtx() {
        return new InvestMarket.Ctx(state.ledger(), state.events(), state.companies(), npc, InvestRules.DEFAULTS, state.centralBank().baseRateBps(), 0, day);
    }

    private void run(int days) {
        for (int i = 0; i < days; i++) {
            day++;
            power.wire(ctx(), shops, finance);
            shops.wire(this::ctx, CommerceRules.DEFAULTS, state, npc);
            s.wire(this::ctx, rules, finance, power);
            state.advanceTo(day, 7, sk.realms.economy.core.BankRules.DEFAULTS, marketRules(), sk.realms.economy.core.RateRules.DEFAULTS);
            npc.onNewDay(state.ledger(), state.events(), state.centralBank(), NpcRules.defaults(), day);
            market.onNewDay(investCtx());
            finance.onNewDay(ctx());
            shops.onNewDay(ctx(), CommerceRules.DEFAULTS);
            power.onNewDay(ctx(), PowerRules.DEFAULTS);
            s.onNewDay(ctx(), rules);
        }
    }

    private void money(String account, long amount) { state.ledger().transfer(TxType.TRANSFER, Ledger.ISSUANCE, account, amount, "test", null, day, 0); }
    private long balance(String account) { return state.ledger().balance(account); }

    private String found(String owner, String account, String name, CompanyType type, LegalForm form, long capital) {
        var r = state.companies().found(new FoundingRequest(name, type, form, OwnerKind.PLAYER, owner, account, capital, "city", "city", null), day, 0);
        assertTrue(r.ok(), () -> name + " " + r.refusal().name());
        return r.company().id();
    }

    private BigFund fund(Kind kind) {
        String id = found(aliceId, alice, "Obnova" + kind, CompanyType.INVESTMENT_COMPANY, LegalForm.LLC, 60_000);
        assertTrue(s.funds.open(ctx(), rules, aliceId, id, kind, 200, 2_000).ok());
        return s.funds.of(id, kind);
    }

    private void invest(BigFund f, String account, long amount) {
        var r = s.funds.invest(ctx(), rules, s, account, f.id, amount);
        assertTrue(r.ok(), () -> r.refusal().name());
    }

    // ---------------------------------------------------------------- fondy

    @Test
    void rightDiagnosisPaysAndWrongOneDoesNot() {
        long good = 0, bad = 0;
        for (int round = 0; round < 6; round++) {
            BigFund f = s.funds.of(round == 0 ? fund(Kind.EQUITY).company : s.funds.funds.getFirst().company, Kind.EQUITY);
            if (f.closed) {
                assertTrue(s.funds.open(ctx(), rules, aliceId, f.company, Kind.EQUITY, 200, 2_000).ok());
                f = s.funds.of(f.company, Kind.EQUITY);
            }
            invest(f, alice, 450_000);
            var firms = s.equity.offers().stream().limit(2).map(x -> x.id).toList();
            for (long id : firms) assertTrue(s.equity.buy(ctx(), rules, f, id).ok());
            EquityBook.Firm a = s.equity.get(firms.get(0)), b = s.equity.get(firms.get(1));
            assertTrue(s.equity.decide(ctx(), f, a.id, a.problem.ordinal()).ok());
            int wrong = b.options.stream().filter(o -> o != b.problem.ordinal()).findFirst().orElseThrow();
            assertTrue(s.equity.decide(ctx(), f, b.id, wrong).ok());
            assertEquals(Refusal.WAIT_REPORT, s.equity.decide(ctx(), f, b.id, EquityBook.Step.SELL.ordinal()).refusal());
            assertEquals(Refusal.CLOSED, closedAfterRaising(f));
            run(50);
            assertTrue(f.closed);
            assertTrue(a.soldDay > 0 && b.soldDay > 0);
            assertEquals(2, EquityBook.verdict(a));
            assertEquals(0, EquityBook.verdict(b));
            good += (a.soldFor + a.earned - a.paid) * 100 / a.paid;
            bad += (b.soldFor + b.earned - b.paid) * 100 / b.paid;
        }
        System.out.println("PE " + good / 6 + " % / " + bad / 6 + " %");
        assertTrue(good / 6 > 25, "good " + good / 6);
        assertTrue(bad / 6 < 0, "bad " + bad / 6);
    }

    private Refusal closedAfterRaising(BigFund f) {
        run(15);
        return s.funds.invest(ctx(), rules, s, bob, f.id, 1_000).refusal();
    }

    @Test
    void cluesFitTheHiddenProblem() {
        for (int i = 0; i < 200; i++) {
            s.equity.firms.clear();
            EquityBook.Firm f = s.equity.create(random, day);
            assertEquals(4, f.options.size());
            assertTrue(f.options.contains(f.problem.ordinal()));
            assertEquals(f.stockDays >= 32, f.problem == EquityBook.Problem.LEADER);
            assertEquals(f.left >= 45, f.problem == EquityBook.Problem.PEOPLE);
            assertTrue(f.problem == EquityBook.Problem.THEFT ? f.trend() >= 0 : f.trend() <= 0);
        }
    }

    @Test
    void earlyExitCostsAndMoneyIsLocked() {
        BigFund f = fund(Kind.EQUITY);
        invest(f, bob, 10_000);
        invest(f, alice, 90_000);
        long before = balance(bob);
        var r = s.funds.redeem(ctx(), rules, s, bob, f.id);
        assertTrue(r.ok());
        assertEquals(8_000, r.amount(), 20);
        assertEquals(before + r.amount(), balance(bob));
        assertEquals(Refusal.AMOUNT, s.funds.invest(ctx(), rules, s, bob, f.id, 50).refusal());
    }

    @Test
    void hedgeBuysCheapSellsDearAndMovesThePrice() {
        BigFund f = fund(Kind.HEDGE);
        invest(f, alice, 100_000);
        assertEquals(Refusal.AMOUNT, s.funds.invest(ctx(), rules, s, bob, f.id, 500).refusal());
        run(8);
        var offers = s.hedge.offers(ctx(), finance.trade);
        assertFalse(offers.isEmpty());
        var o = offers.stream().max(java.util.Comparator.comparingDouble(x -> x.sell() / (double) x.buy())).orElseThrow();
        long price = finance.trade.price(ctx(), City.values()[o.from()], o.good());
        long units = s.hedge.units(ctx(), s, finance.trade, f, o, 50);
        var r = s.hedge.send(ctx(), s, finance.trade, f, o.good(), 50);
        assertTrue(r.ok(), r.refusal().name());
        assertEquals(units, s.hedge.of(f.id).getFirst().units);
        assertTrue(finance.trade.price(ctx(), City.values()[o.from()], o.good()) >= price);
        run(3);
        var t = s.hedge.of(f.id).getFirst();
        assertTrue(t.got >= 0);
        System.out.println("hedge " + o + " " + t.units + " ks " + t.paid + " → " + t.got);
    }

    @Test
    void bridgeIsPaidBackByTollsAndShortensTheRoad() {
        BigFund f = fund(Kind.INFRA);
        assertEquals(Refusal.LATER, s.funds.invest(ctx(), rules, s, alice, f.id, 5_000).refusal());
        assertTrue(s.infra.start(ctx(), f, 0).ok());
        assertEquals(Refusal.LATER, s.infra.start(ctx(), f, InfraBook.Project.PIER.ordinal()).refusal());
        invest(f, alice, 120_000);
        InfraBook.Site bridge = s.infra.site(InfraBook.Project.BRIDGE);
        assertEquals(0, s.infra.missing(ctx(), f)); // viac, než stojí, fond nepustí
        int before = finance.trade.days(City.PORT);
        run(1);
        assertEquals(InfraBook.BUILDING, bridge.state);
        run(8);
        assertEquals(InfraBook.OPEN, bridge.state);
        assertEquals(before - 1, finance.trade.days(City.PORT));
        s.infra.toll(f, 0, 120);
        int days = 0;
        while (bridge.state == InfraBook.OPEN && days++ < 400) run(1);
        System.out.println("most splatený za " + days + " dní, vrátené " + bridge.returned);
        assertEquals(InfraBook.PAID_OFF, bridge.state);
        assertTrue(f.holders.get(alice).back > 48_000);
        assertEquals(Refusal.NOT_OWNER, s.infra.toll(f, 0, 180).refusal());
        assertTrue(InfraBook.share(60) * 60 < InfraBook.share(120) * 120);
        assertTrue(InfraBook.share(180) < InfraBook.share(120));
    }

    // ---------------------------------------------------------------- dlhy

    @Test
    void bondInterestAndRepayment() {
        String id = found(aliceId, alice, "Remeslo", CompanyType.WORKSHOP, LegalForm.LLC, 60_000), account = Company.accountId(id);
        var x = s.bonds.survey(ctx(), rules, s, account, -1, 20_000, 800, 56);
        var r = s.bonds.issue(ctx(), rules, s, aliceId, id, 20_000, 800, 56);
        assertTrue(r.ok(), r.refusal().name());
        assertEquals(x.total(), r.amount());
        BondBook.Bond b = s.bonds.bonds.getLast();
        long free = b.free(day);
        if (free >= 1_000) assertTrue(s.bonds.buy(ctx(), s, bob, b.id, 1_000).ok());
        assertTrue(s.bonds.survey(ctx(), rules, s, account, -1, 20_000, 400, 56).total() < x.total());
        assertTrue(s.bonds.debt(account) >= r.amount());
        assertTrue(state.companies().found(new FoundingRequest("x", CompanyType.WORKSHOP, LegalForm.LLC, OwnerKind.PLAYER, aliceId, alice, 1, "city", "city", null), day, 0).company() == null);
        long bobs = balance(bob);
        run(29);
        if (free >= 1_000) assertEquals(bobs + 80, balance(bob), 4);
        run(30);
        assertEquals(BondBook.PAID, b.status);
        assertEquals(0, s.bonds.debt(account));
    }

    /** Fond s peniazmi klienta, z ktorých môže požičiavať. */
    private Fund bondFund(long money) {
        market.onNewDay(investCtx());
        Fund f = market.funds.get("city_bond");
        assertTrue(market.invest(investCtx(), bob, f.id, money).ok());
        return f;
    }

    private void fundsMatch() {
        for (Fund f : market.funds.values()) {
            long lent = s.bonds.bonds.stream().filter(b -> b.status == BondBook.RUNNING).mapToLong(b -> b.holders.getOrDefault(f.accountId(), 0L)).sum();
            assertEquals(lent, f.lent, f.id);
        }
    }

    @Test
    void emissionMovesFundMoneyToTheFirmAndPaysTheArranger() {
        money(bob, 1_000_000);
        Fund f = bondFund(1_000_000);
        String id = found(aliceId, alice, "Dlhopisy", CompanyType.INVESTMENT_COMPANY, LegalForm.LLC, 60_000), account = Company.accountId(id);
        assertTrue(s.desk.set(ctx(), aliceId, id, false, 600).ok(), "provízia nad bežnú hranicu sa dá (docs/economy/51)");
        assertEquals(Refusal.AMOUNT, s.desk.set(ctx(), aliceId, id, false, 2_000_000).refusal());
        assertTrue(s.desk.set(ctx(), aliceId, id, false, -200).ok(), "záporná provízia: spoločnosť firme priplatí");
        assertTrue(s.desk.share(ctx(), id, -200) > s.desk.share(ctx(), id, 200), "lacnejšia spoločnosť získa viac emisií");
        assertEquals(Refusal.NOT_OWNER, s.desk.set(ctx(), bobId, id, false, 200).refusal());
        assertTrue(s.desk.set(ctx(), aliceId, id, false, 200).ok());
        s.desk.service(id).name = 100;
        var firm = npc.activeFirms().getFirst();
        long assets = f.assets(), cash = balance(f.accountId()), mine = balance(account);
        BondBook.Bond b = null;
        // Vyberá sa podľa provízie a mena; s najlepším menom a nižšou províziou nás firma skôr či neskôr vyberie.
        for (int i = 0; i < 20 && (b == null || !b.arranger.equals(id)); i++) {
            long before = balance(firm.accountId()), fundBefore = balance(f.accountId());
            long raised = s.desk.emit(ctx(), rules, s, firm.accountId(), "x", 0, 20_000, 300, null);
            assertTrue(raised > 0 && raised <= 18_000);
            b = s.bonds.bonds.getLast();
            assertEquals(before + raised - raised * b.feeBps / 10_000, balance(firm.accountId()), 5);
            assertEquals(b.holders.get(f.accountId()), fundBefore - balance(f.accountId()));
            assertTrue(b.free(day) >= 2_000);
        }
        assertEquals(id, b.arranger);
        assertEquals(mine + b.raised * 200 / 10_000, balance(account), 5);
        assertEquals(s.desk.service(id).earned, balance(account) - mine);
        assertEquals(assets, f.assets());
        assertEquals(cash, balance(f.accountId()) + f.lent);
        fundsMatch();
        long interest = b.interest();
        assertEquals(b.raised * 300 / 10_000 / 4, interest);
        long nav = f.nav;
        s.bonds.payInterest(ctx(), b, interest);
        assertTrue(f.nav > nav);
        assertEquals(f.assets(), balance(f.accountId()) + f.lent, 5);
    }

    @Test
    void bankruptFirmCostsTheFundButOwnersComeLast() {
        money(bob, 1_000_000);
        Fund f = bondFund(1_000_000);
        var firm = npc.activeFirms().getFirst();
        s.wire(this::ctx, rules, finance, power);
        assertTrue(s.desk.emit(ctx(), rules, s, firm.accountId(), "x", 2, 500_000, 550, null) > 0);
        BondBook.Bond b = s.bonds.bonds.getLast();
        long lent = f.lent, before = f.assets(), account = balance(f.accountId());
        assertTrue(lent > 0);
        // Peniaze firmy zmizli skôr, než skrachovala: investori dostanú len časť.
        long left = 40_000 + firm.loan();
        state.ledger().transfer(TxType.TRANSFER, firm.accountId(), alice, balance(firm.accountId()) - left, "test", null, day, 0);
        npc.crash(state.ledger(), state.events(), state.centralBank(), NpcRules.defaults(), firm, day);
        assertEquals(BondBook.DEFAULT, b.status);
        assertEquals(0, f.lent);
        long got = balance(f.accountId()) - account;
        assertTrue(got > 0 && got < lent);
        assertEquals(before - (lent - got), f.assets(), 200);
        assertEquals(0, balance(firm.accountId()));
        fundsMatch();
    }

    @Test
    void renewedBondKeepsTheFundMoneyLent() {
        money(bob, 1_000_000);
        Fund f = bondFund(1_000_000);
        String city = ctx().cityTreasury();
        money(city, 200_000);
        assertTrue(s.desk.emit(ctx(), rules, s, city, "x", 0, 90_000, 250, null) > 0);
        BondBook.Bond old = s.bonds.bonds.getLast();
        run(EmissionDesk.DAYS);
        assertEquals(BondBook.PAID, old.status);
        assertTrue(s.bonds.bonds.stream().anyMatch(b -> b != old && b.issuer.equals(city) && b.status == BondBook.RUNNING && b.issued == day));
        assertTrue(f.lent > 0);
        fundsMatch();
        assertEquals(f.assets(), balance(f.accountId()) + f.lent, 50);
    }

    @Test
    void cheaperArrangerWithABetterNameIsChosenMoreOften() {
        assertTrue(EmissionDesk.weight(200, 60) > EmissionDesk.weight(300, 60));
        assertTrue(EmissionDesk.weight(300, 80) > EmissionDesk.weight(300, 60));
        // Znížiť províziu pod 2 % sa už neoplatí, keď je meno rovnaké ako mestské.
        double city = EmissionDesk.weight(EmissionDesk.FEE_CITY, EmissionDesk.NAME_CITY);
        java.util.function.IntToDoubleFunction income = fee -> fee * EmissionDesk.weight(fee, 60) / (EmissionDesk.weight(fee, 60) + city);
        assertTrue(income.applyAsDouble(200) > income.applyAsDouble(100));
        assertTrue(income.applyAsDouble(200) > income.applyAsDouble(500));
    }

    @Test
    void unpaidBondTakesTheMoneyAndTheGrade() {
        String id = found(aliceId, alice, "Remeslo", CompanyType.WORKSHOP, LegalForm.LLC, 60_000), account = Company.accountId(id);
        assertTrue(s.bonds.issue(ctx(), rules, s, aliceId, id, 20_000, 800, 28).ok());
        BondBook.Bond b = s.bonds.bonds.getLast();
        state.ledger().transfer(TxType.TRANSFER, account, alice, balance(account) - 500, "test", null, day, 0);
        run(33);
        assertEquals(BondBook.DEFAULT, b.status);
        assertEquals(4, s.audits.grade(account, day));
        assertEquals(0, balance(account), 60);
        assertEquals(Refusal.LOCKED, s.bonds.issue(ctx(), rules, s, aliceId, id, 5_000, 800, 28).refusal());
    }

    @Test
    void lenderEarnsOnCarefulLoansAndLosesOnCarelessOnes() {
        String id = found(aliceId, alice, "Rychla", CompanyType.MONEYLENDER, LegalForm.LLC, 80_000);
        assertNotNull(id);
        double careful = 0, careless = 0;
        for (int i = 0; i < 400; i++) {
            LenderBook book = new LenderBook();
            LenderBook.Applicant a = book.create(random, day);
            double chance = LenderBook.chance(a, 2_000), cover = a.pledgeValue * 0.8 * 0.85;
            double gain = chance * a.amount * 0.2 - (1 - chance) * Math.max(0, a.amount - cover);
            if (a.pledgeValue >= a.amount && a.owes < a.earns * 8) careful += gain; else careless += gain;
        }
        System.out.println("nebankovka " + Math.round(careful) + " / " + Math.round(careless));
        assertTrue(careful > 0);
        assertTrue(careless < careful);
        run(3);
        long offered = s.lender.offers(id).size();
        assertTrue(offered >= 2);
        var a = s.lender.offers(id).getFirst();
        long before = balance(Company.accountId(id));
        assertTrue(s.lender.lend(ctx(), s, aliceId, id, a.id).ok());
        assertEquals(before - a.amount, balance(Company.accountId(id)));
        run(45);
        assertTrue(s.lender.loans.stream().filter(l -> l.who == a).allMatch(l -> l.status != LenderBook.ACTIVE));
    }

    @Test
    void playerPledgeIsSoldOnlyAfterThreeDaysAndRestReturns() {
        String id = found(aliceId, alice, "Rychla", CompanyType.MONEYLENDER, LegalForm.LLC, 80_000);
        String bailiff = found(aliceId, alice, "Pecat", CompanyType.BAILIFF, LegalForm.LLC, 20_000);
        state.market().addToWarehouse(bobId, IRON, 200);
        assertEquals(Refusal.NO_GOODS, s.lender.apply(ctx(), bobId, "Bob", id, 1_000, IRON, 500).refusal());
        assertTrue(s.lender.apply(ctx(), bobId, "Bob", id, 1_000, IRON, 150).ok());
        var a = s.lender.offers(id).getLast();
        assertTrue(s.lender.lend(ctx(), s, aliceId, id, a.id).ok());
        assertEquals(50, state.market().warehouseOf(bobId, IRON));
        LenderBook.Quick l = s.lender.loans.getLast();
        state.ledger().transfer(TxType.TRANSFER, bob, alice, balance(bob), "test", null, day, 0);
        run(15);
        assertEquals(LenderBook.LATE, l.status);
        assertTrue(s.lender.handle(ctx(), rules, s, aliceId, l.id, true).ok());
        BailiffBook.Case x = s.bailiffs.of(bailiff).stream().filter(y -> y.source.equals("loan:" + l.id)).findFirst().orElseThrow();
        assertTrue(s.bailiffs.accept(ctx(), rules, aliceId, x.id).ok());
        assertEquals(Refusal.TOO_EARLY, s.bailiffs.sell(ctx(), rules, s, aliceId, x.id, false).refusal());
        run(3);
        assertTrue(s.bailiffs.sell(ctx(), rules, s, aliceId, x.id, false).ok());
        assertEquals(x.got * 15 / 100, x.fee);
        assertEquals(Math.max(0, x.got - x.fee - x.debt), balance(bob));
        assertEquals(x.got - x.fee >= x.debt ? LenderBook.PAID : LenderBook.LOST, l.status);
    }

    // ---------------------------------------------------------------- audit a podvody

    @Test
    void cookedBooksAreFoundInTheEnd() {
        int found = 0;
        long first = 0;
        for (int i = 0; i < 12; i++) {
            s.traces.add(ctx(), "x" + i, aliceId, TraceBook.Kind.BOOKS, 20, 1_000);
        }
        for (int d = 0; d < 140; d++) {
            day++;
            int before = s.found.size();
            s.traces.onNewDay(ctx(), rules, s);
            if (s.found.size() > before && first == 0) first = d;
            if (d == 27) found = s.found.size();
        }
        System.out.println("odhalené do 28 dní " + found + "/12, do 140 dní " + s.found.size());
        assertTrue(found < 9);
        assertEquals(12, s.found.size());
        assertTrue(s.found.getLast().fine() > s.found.getFirst().fine()); // čím dlhšie, tým horší trest
    }

    @Test
    void auditGradeLowersTheRateAndConfessionIsCheaper() {
        String id = found(aliceId, alice, "Remeslo", CompanyType.WORKSHOP, LegalForm.LLC, 60_000), account = Company.accountId(id);
        var r = s.audits.order(ctx(), rules, s, aliceId, id, false);
        assertTrue(r.ok());
        assertEquals(Refusal.TOO_EARLY, s.audits.order(ctx(), rules, s, aliceId, id, true).refusal());
        assertTrue(s.bonds.survey(ctx(), rules, s, account, 0, 20_000, 400, 28).total() > s.bonds.survey(ctx(), rules, s, account, 3, 20_000, 400, 28).total());
        s.audits.opinions.clear();
        var cooked = s.audits.order(ctx(), rules, s, aliceId, id, true);
        assertEquals(r.amount() - 1, cooked.amount());
        long gain = s.traces.gain(id), fine = gain * 250 / 100;
        assertTrue(s.traces.confessCost(id) < fine);
        assertTrue(s.traces.hide(ctx(), aliceId, id).ok());
        assertEquals(Refusal.ALREADY, s.traces.hide(ctx(), aliceId, id).refusal());
        assertTrue(s.traces.gain(id) > gain); // zakrytie pridá ďalšiu stopu
        assertTrue(s.traces.confess(ctx(), s, aliceId, id).ok());
        assertTrue(s.traces.of(id).isEmpty());
    }

    @Test
    void auditorsNameFollowsTheTruth() {
        String id = found(aliceId, alice, "Ucty", CompanyType.AUDITOR, LegalForm.LLC, 20_000);
        var firm = npc.activeFirms().getFirst();
        AuditBook.Order o = s.audits.create(ctx(), id, firm);
        o.truth = 4;
        o.bribe = 500;
        assertTrue(s.audits.give(ctx(), s, aliceId, o.id, 4, true).ok());
        assertTrue(o.given <= 1);
        assertEquals(1, s.traces.of(id).size());
        s.traces.traces.clear();
        run(15);
        assertEquals(2, o.outcome);
        assertTrue(s.audits.name(id) < 5_000);
    }

    @Test
    void longRunKeepsTheBookBalancedAndSurvivesSaving() {
        BigFund f = fund(Kind.EQUITY);
        f.creditPct = 50;
        invest(f, alice, 60_000);
        found(aliceId, alice, "Rychla", CompanyType.MONEYLENDER, LegalForm.LLC, 80_000);
        found(aliceId, alice, "Pecat", CompanyType.BAILIFF, LegalForm.LLC, 20_000);
        found(aliceId, alice, "Ucty", CompanyType.AUDITOR, LegalForm.LLC, 20_000);
        run(20);
        assertTrue(s.lender.loans.stream().anyMatch(l -> l.lender.equals(f.account())));
        Gson g = new Gson();
        String json = g.toJson(s);
        s = g.fromJson(json, CapitalState.class);
        assertEquals(json, g.toJson(s));
        run(60);
        assertTrue(s.funds.get(f.id).closed);
        assertEquals(0, balance(f.account()));
        assertFalse(s.bailiffs.cases.isEmpty());
        assertTrue(s.audits.nextId > 1);
        assertTrue(s.bonds.bonds.size() > 0);
    }
}
