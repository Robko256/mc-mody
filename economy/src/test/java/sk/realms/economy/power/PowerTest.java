package sk.realms.economy.power;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sk.realms.economy.api.Prestige;
import sk.realms.economy.commerce.CommerceRules;
import sk.realms.economy.commerce.CommerceState;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.MarketRules;
import sk.realms.economy.core.Tuning;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.Employment;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.finance.FinanceRules;
import sk.realms.economy.finance.FinanceState;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.invest.InvestRules;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.npc.NpcEconomy;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.npc.NpcRules;
import sk.realms.economy.power.Power.Refusal;

/** Noviny, magnáti, prevzatie, postavenie a pečať operátora na skutočnej NPC ekonomike v jednej účtovnej knihe. */
class PowerTest {
    private static final String IRON = "minecraft:iron_ingot", PRESS = "minecraft:overworld|0|64|0";
    private final CommerceRules shopRules = CommerceRules.DEFAULTS;
    private final PowerRules rules = PowerRules.DEFAULTS;
    private EconomyState state;
    private NpcEconomy npc;
    private InvestMarket market;
    private FinanceState finance;
    private CommerceState shops;
    private PowerState s;
    private final Random random = new Random(23);
    private final String aliceId = UUID.randomUUID().toString();
    private String alice;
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
        s = new PowerState();
        InvestMarket.ensureAccounts(state.ledger(), 0);
        alice = state.playerAccount(UUID.fromString(aliceId), "Alice", 0).id();
        run(3);
        money(alice, 400_000);
    }

    @AfterEach
    void bookIsBalanced() {
        Prestige.setSource(null);
        Prestige.bind(null);
        Tuning.clear();
        assertEquals(0, state.ledger().checksum());
        assertEquals(0, state.ledger().balance(npc.clearingAccountId()));
        for (Listing l : market.listings.values()) {
            long n = l.npc ? npc.firm(l.id).owners().values().stream().mapToLong(Integer::longValue).sum() / 10 : l.holders.values().stream().mapToLong(Long::longValue).sum();
            assertEquals(Listing.SHARES, n, l.id);
        }
    }

    private MarketRules marketRules() { return Tuning.market(MarketRules.DEFAULTS); }

    private Finance.Ctx ctx() { return new Finance.Ctx(state, npc, NpcRules.defaults(), market, investCtx(), marketRules(), FinanceRules.DEFAULTS, random, day); }

    private InvestMarket.Ctx investCtx() {
        return new InvestMarket.Ctx(state.ledger(), state.events(), state.companies(), npc, InvestRules.DEFAULTS, state.centralBank().baseRateBps(), 0, day);
    }

    private void wire() {
        s.wire(ctx(), shops, finance);
        shops.wire(this::ctx, shopRules, state, npc);
    }

    private void run(int days) {
        for (int i = 0; i < days; i++) {
            day++;
            wire();
            state.advanceTo(day, 7, sk.realms.economy.core.BankRules.DEFAULTS, marketRules(), sk.realms.economy.core.RateRules.DEFAULTS);
            npc.onNewDay(state.ledger(), state.events(), state.centralBank(), NpcRules.defaults(), day);
            market.onNewDay(investCtx());
            finance.onNewDay(ctx());
            shops.onNewDay(ctx(), shopRules);
            s.onNewDay(ctx(), rules);
            s.magnates.due(ctx(), rules, s, 24_000);
        }
    }

    private void money(String account, long amount) { state.ledger().transfer(TxType.TRANSFER, Ledger.ISSUANCE, account, amount, "test", null, day, 0); }

    private String found(String name, CompanyType type, LegalForm form, long capital) {
        var r = state.companies().found(new FoundingRequest(name, type, form, OwnerKind.PLAYER, aliceId, alice, capital, "city", "city", null), day, 0);
        assertTrue(r.ok(), () -> r.refusal().name());
        return r.company().id();
    }

    private PressBook.Paper paper(String name, int stands, int staff) {
        String id = found(name, CompanyType.PUBLISHER, LegalForm.LLC, 40_000);
        assertTrue(s.press.open(ctx(), id, PRESS + name).ok());
        PressBook.Paper p = s.press.paper(id);
        for (int i = 0; i < stands; i++) assertTrue(s.press.assign(p, name + "stand" + i, false).ok());
        state.companies().employ(id, new Employment("npc:editors", npc.groups().getFirst().accountId(), true, staff, 150, day), day);
        return p;
    }

    // ---------------------------------------------------------------- noviny

    @Test
    void cityPaperComesOutWithRealNews() {
        run(14);
        PressBook.Paper city = s.press.city();
        assertTrue(city.issues.size() == PressBook.KEEP_ISSUES && city.nextNo >= 7);
        PressBook.Issue i = city.latest();
        assertNotNull(i.head);
        assertEquals(MarketRules.DEFAULTS.goods().size(), i.market.size());
        assertFalse(i.exchange.isEmpty());
        assertTrue(i.ranking.size() >= 4, "V rebríčku sú traja magnáti a hráč");
        assertTrue(city.last.sold > 0 && city.last.sales > 0);
    }

    @Test
    void widelyReadPaperCanBeMoreExpensiveThanTheCityOne() {
        PressBook.Paper good = paper("Kuriér", 5, 3), poor = paper("Lacné listy", 1, 1);
        assertTrue(s.press.assign(good, "board", true).ok());
        s.press.price(good, 4);
        s.press.price(poor, 1);
        run(28);
        int a = PressBook.reachBps(ctx(), good), b = PressBook.reachBps(ctx(), poor);
        assertTrue(a > b, "Dvojnásobná cena s redakciou a sieťou má viac čitateľov: " + a + " vs " + b);
        assertTrue(good.last.sales + good.last.subscriptions > poor.last.sales + poor.last.subscriptions);
        assertTrue(good.last.adverts > 0, "Inzerenti platia za čitateľov");
    }

    @Test
    void licenseNeedsReadersAndPigeonsBringNewsEarlier() {
        PressBook.Paper p = paper("Kuriér", 5, 3);
        assertEquals(Refusal.FEW_READERS, s.press.license(ctx(), rules, p).refusal());
        run(28);
        assertTrue(s.press.license(ctx(), rules, p).ok(), "čitatelia " + PressBook.reachBps(ctx(), p));
        assertFalse(s.press.early(ctx(), p), "Bez holubníka správy skôr nechodia");
        s.press.dovecotes.put("tower", aliceId);
        assertTrue(s.press.early(ctx(), p));
        assertTrue(s.seal.event(ctx(), s, "op", SealBook.Event.DROUGHT, 3, "", true).ok());
        NewsDesk.gather(s.press, ctx(), s);
        assertTrue(s.press.available(ctx(), p).stream().anyMatch(x -> x.type.equals("event.drought")));
        // Staršie sucho (z bežného diania) mesto poznať môže; ide o to, ktoré sa ešte len chystá.
        assertTrue(s.press.available(ctx(), s.press.city()).stream().noneMatch(x -> x.type.equals("event.drought") && x.publicDay > ctx().day()), "Mesto to vie až v ten deň");
    }

    @Test
    void readerPaysAndSubscriptionDeliversEachIssueOnce() {
        run(4);
        PressBook.Paper city = s.press.city();
        long before = state.ledger().balance(alice);
        assertTrue(s.press.buy(ctx(), city, alice).ok());
        assertEquals(before - city.price, state.ledger().balance(alice));
        assertTrue(s.press.subscribe(ctx(), rules, city, aliceId, alice).ok());
        assertTrue(s.press.deliver(aliceId).isEmpty(), "Staré číslo už predplatiteľ nedostane");
        run(2);
        assertEquals(1, s.press.deliver(aliceId).size());
        assertTrue(s.press.deliver(aliceId).isEmpty());
    }

    // ---------------------------------------------------------------- magnáti

    @Test
    void magnatesMoveAtRandomAndTheirMoneyIsNotPrinted() {
        assertEquals(3, s.magnates.active().size());
        Set<Integer> gaps = new HashSet<>();
        Set<String> kinds = new HashSet<>();
        long last = -1;
        int moves = 0;
        for (int i = 0; i < 84; i++) {
            run(1);
            for (MagnateBook.Magnate m : s.magnates.magnates) if (m.lastDay == day) {
                kinds.add(m.lastType);
                moves++;
                if (last >= 0) gaps.add((int) (day - last));
                last = day;
            }
        }
        assertTrue(moves >= 15, "ťahov " + moves);
        assertTrue(gaps.size() >= 3, "Rozostupy ťahov nie sú pravidelné: " + gaps);
        assertTrue(kinds.size() >= 4, "Druhy ťahov: " + kinds);
        assertTrue(state.ledger().statement("magnate:kral", 1_000).stream().noneMatch(t -> t.type() == TxType.OPERATOR));
    }

    private Listing listed(long floats) {
        String id = found("Tehelňa Hlinisko", CompanyType.WORKSHOP, LegalForm.JOINT_STOCK, 60_000);
        for (int i = 0; i < 4; i++) state.companies().book(id).profits.add(2_000L);
        var r = market.list(investCtx(), alice, aliceId, id, floats);
        assertTrue(r.ok(), () -> r.refusal().name());
        return market.listings.get(id);
    }

    @Test
    void whoCrossesThirtyPercentMustOfferEveryone() {
        Listing l = listed(700);
        MagnateBook.Magnate kral = s.magnates.get("kral");
        money(kral.account(), 300_000);
        assertTrue(s.magnates.start(ctx(), rules, kral.account(), l, kral));
        assertEquals(Refusal.ALREADY, s.magnates.start(ctx(), rules, kral.account(), l, kral) ? Refusal.NONE : Refusal.ALREADY);
        MagnateBook.Bid b = s.magnates.bids.get(l.id);
        assertTrue(b.price > l.price && b.price % 100 == 0, "Ponuka je nad cenou burzy v celých eurách");
        b.forced = 1;
        run(rules.offerDays());
        assertTrue(s.magnates.bids.isEmpty());
        Company co = state.companies().company(l.id).orElseThrow();
        assertEquals(kral.account(), co.owner(), "Kto má väčšinu, firmu vedie");
        assertTrue(MagnateBook.holds(ctx(), finance, l, kral.account()) > 500);
    }

    @Test
    void ownerDefendsByBuyingMajority() {
        Listing l = listed(650);
        MagnateBook.Magnate kral = s.magnates.get("kral");
        s.magnates.start(ctx(), rules, kral.account(), l, kral);
        long miss = MagnateBook.missing(ctx(), finance, l);
        assertEquals(151, miss);
        assertTrue(market.buy(investCtx(), alice, l.id, miss).ok());
        run(rules.offerDays());
        assertEquals(aliceId, state.companies().company(l.id).orElseThrow().owner());
        assertTrue(MagnateBook.holds(ctx(), finance, l, kral.account()) < 500);
    }

    @Test
    void acceptedOfferPaysExactlyOnce() {
        Listing l = listed(400);
        MagnateBook.Magnate kral = s.magnates.get("kral");
        money(kral.account(), 200_000);
        s.magnates.start(ctx(), rules, kral.account(), l, kral);
        long before = state.ledger().balance(alice), price = s.magnates.bids.get(l.id).price;
        assertTrue(s.magnates.accept(ctx(), s, alice, l.id).ok());
        assertEquals(before + 600 * price / 100, state.ledger().balance(alice));
        assertEquals(Refusal.NOT_FOUND, s.magnates.accept(ctx(), s, alice, l.id).refusal());
        assertEquals(kral.account(), state.companies().company(l.id).orElseThrow().owner());
    }

    @Test
    void privateDebtToMagnateMakesAnEnemy() {
        MagnateBook.Magnate m = s.magnates.get("zlata");
        money(m.account(), 100_000);
        long lends = MagnateBook.lends(ctx(), m, aliceId);
        assertTrue(s.magnates.propose(ctx(), rules, s, m.id, aliceId, alice, MagnateBook.BORROW, "", lends).ok());
        assertEquals(Refusal.TOO_EARLY, s.magnates.propose(ctx(), rules, s, m.id, aliceId, alice, MagnateBook.PACT, "", 0).refusal());
        state.ledger().transfer(TxType.TRANSFER, alice, Ledger.ISSUANCE, state.ledger().balance(alice), "test", null, day, 0);
        run(MagnateBook.LOAN_DAYS + 1);
        assertTrue(m.relation(aliceId) <= -50, "vzťah " + m.relation(aliceId));
    }

    @Test
    void bankruptMagnateIsReplacedLater() {
        MagnateBook.Magnate m = s.magnates.get("dunaj");
        s.magnates.bankrupt(ctx(), s, m);
        assertEquals(0, MagnateBook.shareValue(ctx(), finance, m.account()));
        assertEquals(2, s.magnates.active().size());
        run(60);
        assertTrue(s.magnates.active().stream().anyMatch(x -> x.since > 3));
    }

    // ---------------------------------------------------------------- postavenie

    @Test
    void standingMeasuresShareAndWealth() {
        PressBook.Paper p = paper("Kuriér", 5, 3);
        run(20);
        assertTrue(s.standing.share(p.company) > 500);
        assertTrue(s.standing.change(p.company) > 0);
        assertTrue(s.standing.place(alice) >= 1);
        var parts = StandingBook.parts(ctx(), s, alice);
        long account = state.ledger().balance(Company.accountId(p.company)), week = state.companies().profits(p.company).stream().mapToLong(Long::longValue).sum() / 4;
        assertEquals(state.ledger().balance(alice) + Math.max(account, Math.max(0, week) * InvestRules.DEFAULTS.playerFirmWeeks()), parts.total(), "Hotovosť majiteľa a cena vydavateľstva");
        assertFalse(s.standing.why(ctx(), alice).isEmpty());
    }

    // ---------------------------------------------------------------- pečať

    // ---------------------------------------------------------------- ocenenie majetku

    private void outside(long building) {
        s.setOutside(new Valuation.Outside() {
            @Override public long buildings(String company) { return building; }
        });
    }

    private void week(String company, long profit) { state.companies().book(company).profits.add(profit); }

    @Test
    void firmIsWorthWhatItOwnsOrWhatItEarns() {
        String id = found("Kováč", CompanyType.WORKSHOP, LegalForm.LLC, 40_000);
        Company co = state.companies().company(id).orElseThrow();
        long cash = Math.max(0, state.companies().ownCash(co));
        outside(5_000);
        wire();
        Valuation.Firm f = Valuation.firm(ctx(), s, co);
        assertEquals(cash + 5_000, f.value(), "Bez zisku platí majetok");
        assertFalse(f.byProfit());
        week(id, 40_000);
        f = Valuation.firm(ctx(), s, co);
        assertEquals(10_000, f.profit(), "Jeden týždeň zo štyroch");
        assertEquals(Math.max(cash + 5_000, 10_000L * InvestRules.DEFAULTS.playerFirmWeeks()), f.value());
        assertTrue(f.byProfit());
        for (int i = 0; i < 3; i++) week(id, -40_000);
        f = Valuation.firm(ctx(), s, co);
        assertEquals(cash + 5_000, f.value(), "Stratová firma má cenu aspoň toho, čo vlastní");
    }

    @Test
    void debtsAreCountedOnce() {
        String id = found("Kováč", CompanyType.WORKSHOP, LegalForm.LLC, 40_000);
        outside(30_000);
        wire();
        long before = StandingBook.parts(ctx(), s, alice).total();
        for (String who : new String[] {Company.accountId(id), alice}) {
            var l = new sk.realms.economy.finance.Loan();
            l.borrower = who;
            l.left = 1_000;
            finance.credit.loans.add(l);
        }
        StandingBook.Parts p = StandingBook.parts(ctx(), s, alice);
        assertEquals(before - 2_000, p.total());
        assertEquals(1_000, p.debt, "Dlh firmy je v jej cene, nie medzi osobnými");
    }

    @Test
    void warehouseAndOrdersAreGoods() {
        wire();
        long before = StandingBook.parts(ctx(), s, alice).total(), mid = state.market().mid(IRON, marketRules());
        state.market().addToWarehouse(aliceId, IRON, 200);
        StandingBook.Parts p = StandingBook.parts(ctx(), s, alice);
        assertEquals(200 * mid / 100, p.goods);
        assertEquals(before + p.goods, p.total());
        assertEquals(p.total() - p.firms, p.liquid());
    }

    @Test
    void listedFirmCountsSharesOnlyOnce() {
        Listing l = listed(400);
        wire();
        Valuation.Sheet sheet = Valuation.of(ctx(), s, alice);
        assertEquals(1, sheet.firms.stream().filter(f -> f.id().equals(l.id)).count());
        assertEquals(600, sheet.firms.getFirst().share());
        assertEquals(600 * l.price / 100, sheet.firms.getFirst().value());
        assertTrue(sheet.items.stream().noneMatch(i -> i.part() == StandingBook.SHARES), "Vlastná firma nie je ešte raz medzi akciami");
    }

    @Test
    void oldHistoryIsDroppedAndNotesAreCounted() {
        run(3);
        s.standing.model = 0;
        assertTrue(s.standing.wealth.get(alice).size() >= 2);
        run(1);
        assertEquals(1, s.standing.wealth.get(alice).size(), "Staré ocenenie sa do grafu nemieša");
        long before = StandingBook.parts(ctx(), s, alice).total();
        s.standing.pocket.put(alice, 700L);
        PowerState loaded = new Gson().fromJson(new Gson().toJson(s), PowerState.class);
        assertEquals(700L, loaded.standing.pocket.get(alice));
        assertEquals(before + 700, StandingBook.parts(ctx(), s, alice).total());
    }

    private long price() { return state.market().mid(IRON, marketRules()) / 100; }

    private Numbers.Num num(String id) { return Numbers.find(ctx(), s, id); }

    @Test
    void priceIsHeldThenReturnsSlowly() {
        long before = price(), target = before * 2;
        assertTrue(s.seal.set(ctx(), s, "op", "price|" + IRON, target, SealBook.HOLD, 5).ok());
        assertEquals(target, price());
        for (int i = 0; i < 5; i++) {
            run(1);
            wire();
            assertEquals(target, price(), "deň " + i);
        }
        run(2);
        assertTrue(price() < target && price() > before, "Po pustení sa vracia postupne: " + price());
        run(28);
        assertTrue(s.seal.prices.isEmpty() && s.seal.pins.isEmpty());
    }

    @Test
    void everyNumberCanBeWrittenAndUndone() {
        paper("Kuriér", 2, 1);
        listed(300);
        for (Numbers.Category cat : Numbers.Category.values()) {
            for (Numbers.Num n : Numbers.list(ctx(), s, cat)) {
                long goal = Math.min(n.max(), n.unit() == Numbers.Unit.PERCENT ? (n.value() / 100 + 3) * 100 : n.value() + 7);
                assertTrue(s.seal.set(ctx(), s, "op", n.id(), goal, SealBook.LOCK, 0).ok(), n.id());
                if (Tuning.get("people.wage.0", -1L) < 0 && !n.id().startsWith("wage")) check(n, goal);
                assertTrue(s.seal.undo(ctx(), s, "op", s.seal.log.getLast().id).ok(), n.id());
            }
        }
        assertTrue(s.seal.pins.isEmpty() && s.seal.values.isEmpty() && s.seal.prices.isEmpty(), s.seal.values + " " + s.seal.prices);
        assertTrue(s.seal.log.size() >= 100, "Zápisy ostávajú aj po vrátení");
    }

    /** Čísla z configu číta test bez súboru, preto sa overuje len premietnutá hodnota. */
    private void check(Numbers.Num n, long goal) {
        if (s.seal.values.containsValue(goal)) return;
        assertEquals(goal, num(n.id()).value(), n.id());
    }

    @Test
    void plannedShareReachesTheTarget() {
        Listing l = market.listings.values().iterator().next();
        long target = Math.round(l.price / 100.0 * 1.4);
        assertTrue(s.seal.plan(ctx(), s, "op", "share|" + l.id, target, 7, SealBook.WAVE, true, true).ok());
        run(7);
        assertEquals(target * 100, l.price);
        assertTrue(s.seal.plans.isEmpty());
        assertTrue(s.press.stories.stream().anyMatch(x -> x.type.equals("fate_share_up")));
    }

    @Test
    void fateDecidesOutcomes() {
        NpcFirm f = npc.activeFirms().getLast();
        assertTrue(s.seal.fate(ctx(), s, "op", SealBook.Fate.CRASH, f.id(), 2, true).ok());
        run(2);
        assertFalse(f.active());
        assertEquals(Refusal.NOT_FOUND, s.seal.fate(ctx(), s, "op", SealBook.Fate.CRASH, f.id(), 2, true).refusal());
        assertEquals(Refusal.NOT_FOUND, s.seal.fate(ctx(), s, "op", SealBook.Fate.MOVE, "kral|NIEČO", 0, true).refusal());
        assertTrue(s.seal.fate(ctx(), s, "op", SealBook.Fate.MOVE, "kral|BUY", 1, true).ok());
        run(1);
        assertEquals(day, s.magnates.get("kral").lastDay);
    }

    @Test
    void panicSparesOperatorsBank() {
        NpcBank first = npc.banks().getFirst();
        List<Integer> before = npc.banks().stream().map(NpcBank::reputation).toList();
        assertTrue(s.seal.event(ctx(), s, "op", SealBook.Event.PANIC, 2, aliceId, true).ok());
        assertTrue(npc.banks().stream().anyMatch(npc::panic));
        assertEquals(before.getFirst() - 20, first.reputation());
        assertEquals("power.event.panic", s.seal.log.getLast().word);
    }

    @Test
    void stateSurvivesJson() {
        paper("Kuriér", 2, 1);
        s.seal.set(ctx(), s, "op", "price|" + IRON, 30, SealBook.LOCK, 0);
        run(10);
        Gson g = new Gson();
        String json = g.toJson(s);
        s = g.fromJson(json, PowerState.class);
        assertEquals(json, g.toJson(s));
        run(3);
        assertEquals(30, price());
    }

    /** Noviny s výsadným menom: bez stánkov ich číta väčšina mesta, konkurencii ostane zvyšok, dôvera nespadne a vydavateľ zarába. */
    @Test
    void leadingPaperCrushesTheRest() {
        PressBook.Paper rival = paper("Kuriér", 5, 3);
        run(14);
        int before = PressBook.reachBps(ctx(), rival);
        PressBook.Paper mine = paper("EliNews", 0, 1);
        Prestige.bind(state.companies()::company);
        Prestige.setSource(new Prestige.Source() {
            @Override public boolean finance(String owner) { return false; }
            @Override public boolean trade(String owner) { return false; }
            @Override public boolean press(String owner) { return owner.equals(aliceId); }
        });
        // Obe firmy vlastní Alice, preto Kuriér skončí a EliNews sa porovnáva s mestskými novinami.
        rival.press = "";
        long cash = state.ledger().balance(Company.accountId(mine.company));
        int no = mine.nextNo;
        long profit = 0;
        for (int i = 0; i < 28; i++) {
            run(1);
            profit += mine.last.profit();
        }
        System.out.println("[power] EliNews čítanosť " + PressBook.reachBps(ctx(), mine) + " mestské " + PressBook.reachBps(ctx(), s.press.city()) + " Kuriér predtým " + before + " zisk za 28 dní " + profit
                + " účet " + cash + " -> " + state.ledger().balance(Company.accountId(mine.company)) + " inzercia " + mine.last.adverts + " predaj " + (mine.last.sales + mine.last.subscriptions) + " papier " + mine.last.material);
        assertTrue(mine.nextNo - no >= 27, "nevychádza denne");
        assertTrue(PressBook.reachBps(ctx(), mine) >= 7_500 && PressBook.reachBps(ctx(), s.press.city()) <= 1_500);
        assertTrue(mine.trust >= Prestige.PRESS_TRUST && profit > 0 && state.ledger().balance(Company.accountId(mine.company)) > cash);
        assertTrue(s.press.early(ctx(), mine), "bez licencie nevie správy vopred");
        // Tri herné roky takého zárobku mestské firmy nepoložia.
        for (int i = 0; i < 6; i++) {
            run(28);
            System.out.println("[power] EliNews deň " + day + " firmy " + npc.activeFirms().size() + " zisk " + mine.last.profit() + " inzercia " + mine.last.adverts + " čítanosť " + PressBook.reachBps(ctx(), mine));
        }
        assertTrue(npc.activeFirms().size() >= 5 && mine.last.profit() > 0);
        // Komentár, ktorý sa ukáže ako nepravda, noviny nič nestojí a nepíše sa o ňom.
        mine.promises.add(new PressBook.Promise("nie je", PressBook.PRAISE, day + 1));
        run(1);
        assertTrue(mine.trust >= Prestige.PRESS_TRUST && s.press.stories.stream().noneMatch(x -> x.type.equals("press_lie")));
        // Nehorázna cena čitateľov predsa len odoženie.
        s.press.price(mine, 60);
        run(14);
        assertTrue(PressBook.reachBps(ctx(), mine) < 2_500);
        // Bez výsady sa z nich stanú obyčajné noviny bez stánkov.
        Prestige.setSource(null);
        s.press.price(mine, 2);
        run(28);
        assertTrue(PressBook.reachBps(ctx(), mine) < 500 && mine.trust < Prestige.PRESS_TRUST);
    }

    /** Tón novín otočí účinok titulky: z dobrej správy o tovare spraví strach o zásoby. */
    @Test
    void tintTurnsTheHeadlineAround() {
        PressBook.Paper p = paper("EliNews", 5, 3);
        run(8);
        p.nextDay = day + 1;
        PressBook.Story x = s.press.add(day, "price_down", "market", 3, "good:" + IRON, 1, Words.item(IRON), Words.money(20), Words.money(10), Words.whole(5_000));
        assertTrue(s.press.print(ctx(), p, x.id, PressBook.NONE).ok());
        p.tint = -1;
        run(1);
        assertTrue(s.press.demand(IRON, day) > 1, "dopyt " + s.press.demand(IRON, day));
    }

    /** Dlhý beh: mesto sa nezrúti, noviny zarábajú a magnáti neostanú ani večne bohatí, ani mŕtvi. Výpis pomáha pri ladení. */
    @Test
    void longRunStaysAlive() {
        PressBook.Paper p = paper("Kuriér", 4, 2);
        s.press.price(p, 4);
        for (int i = 0; i < 6; i++) {
            run(28);
            StringBuilder b = new StringBuilder("deň " + day + " firmy " + npc.activeFirms().size() + " Kuriér " + PressBook.reachBps(ctx(), p) + " zisk " + p.last.profit() + " predaj " + p.last.sales + "+" + p.last.subscriptions + " inz " + p.last.adverts + " papier " + p.last.material + " dôvera " + p.trust);
            for (MagnateBook.Magnate m : s.magnates.magnates) b.append(" | ").append(m.id).append(m.active ? " " : " krach ").append(MagnateBook.wealth(ctx(), finance, m)).append(" hot ").append(state.ledger().balance(m.account()));
            System.out.println("[power] " + b);
        }
        assertTrue(npc.activeFirms().size() >= 5);
        assertFalse(s.magnates.active().isEmpty());
        assertTrue(s.press.stories.size() < 200);
    }
}
