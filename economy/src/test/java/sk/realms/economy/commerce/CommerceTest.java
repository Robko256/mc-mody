package sk.realms.economy.commerce;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sk.realms.economy.commerce.Commerce.Refusal;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.MarketRules;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyRefusal;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.Employment;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.finance.FinanceRules;
import sk.realms.economy.finance.FinanceState;
import sk.realms.economy.invest.Fund;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.invest.InvestRules;
import sk.realms.economy.npc.Appeal;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.NpcEconomy;
import sk.realms.economy.npc.NpcRules;

/** Predajňa, trhovisko, udalosti, dodávka vopred, zmluvný stôl a výnos fondov na skutočnej NPC ekonomike v jednej knihe. */
class CommerceTest {
    private static final String BREAD = "minecraft:bread", WHEAT = "minecraft:wheat", IRON = "minecraft:iron_ingot";
    private static final String GATE = "minecraft:overworld|0|64|0", STALL = "minecraft:overworld|5|64|0";
    private final CommerceRules rules = CommerceRules.DEFAULTS;
    private EconomyState state;
    private NpcEconomy npc;
    private InvestMarket market;
    private FinanceState finance;
    private CommerceState s;
    private final Random random = new Random(11);
    private final String aliceId = UUID.randomUUID().toString(), bobId = UUID.randomUUID().toString();
    private String alice, bob;
    private long day;

    @BeforeEach
    void setUp() {
        state = EconomyState.fresh(300);
        npc = NpcEconomy.create(NpcRules.defaults());
        npc.setRegistry(state.companies());
        market = new InvestMarket();
        state.companies().setListed(market.listings::containsKey);
        finance = new FinanceState();
        finance.wire(state.companies());
        s = new CommerceState();
        wire();
        alice = state.playerAccount(UUID.fromString(aliceId), "Alice", 0).id();
        bob = state.playerAccount(UUID.fromString(bobId), "Bob", 0).id();
        InvestMarket.ensureAccounts(state.ledger(), 0);
        run(2);
        money(alice, 200_000);
        money(bob, 200_000);
    }

    private void wire() { s.wire(this::ctx, rules, state, npc); }

    @AfterEach
    void bookIsBalanced() {
        assertEquals(0, state.ledger().checksum());
        assertEquals(s.forwards.escrowOwed(), state.ledger().hasAccount(ForwardBook.ESCROW) ? state.ledger().balance(ForwardBook.ESCROW) : 0);
        assertEquals(state.market().escrowOwed(), state.ledger().balance(CityMarket.ESCROW));
        assertEquals(0, state.ledger().balance(npc.clearingAccountId()));
    }

    private Finance.Ctx ctx() {
        return new Finance.Ctx(state, npc, NpcRules.defaults(), market, investCtx(), MarketRules.DEFAULTS, FinanceRules.DEFAULTS, random, day);
    }

    private InvestMarket.Ctx investCtx() {
        return new InvestMarket.Ctx(state.ledger(), state.events(), state.companies(), npc, InvestRules.DEFAULTS, state.centralBank().baseRateBps(),
                s.fair.inflationBps(7), day);
    }

    private void run(int days) {
        for (int i = 0; i < days; i++) {
            day++;
            state.advanceTo(day, 7);
            s.fair.onNewDay(state.market(), MarketRules.DEFAULTS, rules.influenceBps(), day, (who, n) -> state.events().record(day, "fund_manipulation",
                    sk.realms.economy.core.EventVisibility.PUBLIC, who, n, java.util.Map.of()));
            npc.onNewDay(state.ledger(), state.events(), state.centralBank(), NpcRules.defaults(), day);
            market.onNewDay(investCtx());
            finance.onNewDay(ctx());
            s.onNewDay(ctx(), rules);
        }
    }

    private void money(String account, long amount) {
        state.ledger().transfer(TxType.TRANSFER, Ledger.ISSUANCE, account, amount, "test", null, day, 0);
    }

    private String found(String name, CompanyType type, LegalForm form, String ownerId, String account, long capital) {
        var r = state.companies().found(new FoundingRequest(name, type, form, OwnerKind.PLAYER, ownerId, account, capital, "city", "city", null), day, 0);
        assertTrue(r.ok(), () -> r.refusal().name());
        return r.company().id();
    }

    private ShopBook.Shop bakery(String name, String ownerId, String account, String place) {
        String id = found(name, CompanyType.BAKERY, LegalForm.LLC, ownerId, account, 30_000);
        assertTrue(s.shops.open(ctx(), id, place).ok());
        ShopBook.Shop shop = s.shops.shops.get(id);
        assertTrue(s.shops.put(ctx(), rules, shop, BREAD, 2_000).ok());
        return shop;
    }

    private void staff(ShopBook.Shop shop, int n, long wage) {
        state.companies().employ(shop.company, new Employment("npc:workers", npc.groups().getFirst().accountId(), true, n, wage, day), day);
    }

    private int[] soldIn(ShopBook.Shop shop, int days) {
        int[] sum = new int[4];
        for (int i = 0; i < days; i++) {
            shop.line(BREAD).stock = 2_000;
            run(1);
            for (int k = 0; k < 3; k++) sum[k] += shop.bought[k];
            sum[3] += shop.soldItems;
        }
        return sum;
    }

    // ---------------------------------------------------------------- predajňa

    @Test
    void accountantKeepsABakeryAlive() {
        ShopBook.Shop shop = bakery("Pekáreň", aliceId, alice, STALL);
        shop.lines.clear();
        s.shops.stockUp(ctx(), rules, shop, s.live);
        state.companies().employ(shop.company, new Employment("npc:accountant", npc.groups().getFirst().accountId(), true, 1, 60, day), day);
        long start = state.ledger().balance(Company.accountId(shop.company));
        run(28);
        assertTrue(state.ledger().balance(Company.accountId(shop.company)) > start + 28 * 100, "Malá pekáreň s účtovníkom nezarába");
        // Čo nestihol predavač, nesmie účtovník objednať navyše.
        for (ShopBook.Line l : shop.lines) assertTrue(l.refill <= l.sold * 22 / 10 + 4, l.item + " " + l.refill + "/" + l.sold);
    }

    @Test
    void customersPayWholeEurosAndStockDrops() {
        ShopBook.Shop shop = bakery("Zlatá kôrka", aliceId, alice, "a");
        String account = Company.accountId(shop.company);
        long before = state.ledger().balance(account);
        run(1);
        ShopBook.Line l = shop.line(BREAD);
        assertTrue(shop.soldItems > 0 && shop.soldItems <= rules.serveOwner() * 4, () -> "predané " + shop.soldItems);
        assertEquals(2_000 - shop.soldItems, l.stock);
        assertEquals(shop.soldItems * l.price, shop.revenue);
        assertEquals(before + shop.revenue - shop.materialsCost - shop.running, state.ledger().balance(account));
    }

    /** Predaj naživo: peniaze prídu hneď, dávka tých istých ľudí už neobslúži a za deň sa predá približne to, čo v dávke. */
    @Test
    void liveCustomersPayAtOnceAndAreNotServedTwice() {
        ShopBook.Shop shop = bakery("Zlatá kôrka", aliceId, alice, "a");
        staff(shop, 3, 100);
        soldIn(shop, 6);
        int batch = soldIn(shop, 7)[3], live = 0;
        for (int d = 0; d < 7; d++) {
            shop.line(BREAD).stock = 2_000;
            String account = Company.accountId(shop.company);
            long cash = state.ledger().balance(account), people = 0;
            for (int t = 100; t <= 24_000; t += 100) people += s.live.run(ctx(), rules, s.shops, day, t, random).size();
            assertEquals(1, s.live.covered());
            assertEquals(cash + shop.now.revenue, state.ledger().balance(account));
            assertEquals(people, shop.now.visitors[0] + shop.now.visitors[1] + shop.now.visitors[2]);
            int items = shop.now.items;
            assertEquals(2_000 - items, shop.line(BREAD).stock);
            run(1);
            assertEquals(items, shop.soldItems, "dávka predala tým istým ľuďom znova");
            live += items;
        }
        int all = live;
        assertTrue(live > batch * 0.75 && live < batch * 1.25, () -> "naživo " + all + ", v dávke " + batch);
        // Pol dňa naživo a noc prespaná: zvyšok dopočíta dávka.
        s.live.run(ctx(), rules, s.shops, day, ShopLive.OPEN_TICKS / 2, random);
        int half = shop.now.items;
        run(1);
        assertTrue(shop.soldItems > half, () -> "po spánku " + shop.soldItems + ", dopoludnia " + half);
    }

    /** Odhad v okne podniku sa zhoduje s tým, čo sa naozaj predá, a nezmyselnú cenu ukáže ako nulu. */
    @Test
    void forecastMatchesSales() {
        ShopBook.Shop shop = bakery("Zlatá kôrka", aliceId, alice, "a");
        staff(shop, 3, 100);
        soldIn(shop, 10);
        shop.line(BREAD).stock = 2_000;
        Forecast f = s.live.forecast(ctx(), rules, shop, shop.line(BREAD));
        double expected = f.sold(shop.line(BREAD).price), sold = soldIn(shop, 7)[3] / 7.0;
        assertTrue(sold > expected * 0.7 && sold < expected * 1.4, () -> "odhad " + expected + ", predané " + sold);
        assertEquals(0, f.sold(f.usual * 20));
        assertTrue(f.people(f.usual * 20)[1] > 0);
        assertTrue(f.profit(f.best()) >= f.profit(f.usual));
    }

    @Test
    void betterShopKeepsCustomersAtHigherPrice() {
        ShopBook.Shop good = bakery("Zlatá kôrka", aliceId, alice, "a");
        ShopBook.Shop cheap = bakery("Lacný chlieb", bobId, bob, "b");
        staff(good, 3, 400);
        staff(cheap, 3, 80);
        good.materials = 2;
        good.equipment = 3;
        good.advert = 2;
        good.name = 0.8;
        good.stocked = 0.95;
        cheap.name = 0.35;
        good.line(BREAD).price = 11;
        cheap.line(BREAD).price = 11;
        int[] a = soldIn(good, 6);
        cheap.line(BREAD).stock = 2_000;
        int[] b = new int[4];
        for (int i = 0; i < 6; i++) {
            run(1);
            for (int k = 0; k < 3; k++) b[k] += cheap.bought[k];
        }
        assertTrue(a[2] > 2 * b[2] && a[1] > 2 * b[1], () -> "bohatí " + a[2] + " / " + b[2] + ", stredná " + a[1] + " / " + b[1]);
        // Drahší než mesto a napriek tomu má odbyt.
        assertTrue(good.line(BREAD).usual < 11 && a[3] > 100, () -> "bežne " + good.line(BREAD).usual + ", predané " + a[3]);
    }

    /** Poctivo postavená firma s chlebom o 50 % drahším zarobí viac než lacná slabá firma vedľa a príde do nej viac ľudí. */
    @Test
    void dearerButBetterShopEarnsMoreThanCheapOne() {
        long[][] r = rivals(12, 8);
        assertTrue(r[0][0] > r[1][0], () -> "zostane po surovinách, reklame a nájme " + r[0][0] + " / " + r[1][0]);
        assertTrue(r[0][2] > r[1][2], () -> "kusy " + r[0][1] + " / " + r[1][1] + ", prišlo " + r[0][2] + " / " + r[1][2]);
    }

    /** Rovnaká vyššia cena: slabá firma si ju neobháji. */
    @Test
    void ordinaryShopCannotDefendTheSamePrice() {
        long[][] r = rivals(11, 11);
        assertTrue(r[0][1] > 3 * r[1][1], () -> "kusy " + r[0][1] + " / " + r[1][1]);
    }

    /** Dobrá a slabá pekáreň vedľa seba, posledných 20 zo 40 dní: {zostane po nákladoch predajne, predané kusy, prišlo ľudí}. */
    private long[][] rivals(long goodPrice, long weakPrice) {
        ShopBook.Shop good = bakery("Zlatá kôrka", aliceId, alice, "a");
        ShopBook.Shop weak = bakery("Lacný chlieb", bobId, bob, "b");
        staff(good, 3, 150);
        staff(weak, 3, 80);
        good.materials = 2;
        good.equipment = 3;
        good.advert = 2;
        good.line(BREAD).price = goodPrice;
        weak.line(BREAD).price = weakPrice;
        List<ShopBook.Shop> both = List.of(good, weak);
        long[][] sum = new long[2][3];
        for (int d = 0; d < 40; d++) {
            for (ShopBook.Shop x : both) x.line(BREAD).stock = 2_000;
            run(1);
            for (int i = 0; i < 2 && d >= 20; i++) {
                ShopBook.Shop x = both.get(i);
                sum[i][0] += x.revenue - x.materialsCost - x.running;
                sum[i][1] += x.soldItems;
                sum[i][2] += x.visitors[0] + x.visitors[1] + x.visitors[2];
            }
        }
        return sum;
    }

    private Advisor.Report advice(ShopBook.Shop shop) {
        return Advisor.of(ctx(), rules, s.port(this::ctx, rules), state.companies().company(shop.company).orElseThrow(), shop);
    }

    private static Advisor.Tip tip(Advisor.Report r, String key) { return r.tips().stream().filter(t -> t.key().equals(key)).findFirst().orElse(null); }

    /** Radca: prázdny pult hlási ako prvý, vypredaný tovar radí doplniť a doplnenie naozaj zdvihne zisk. */
    @Test
    void adviceOnStockRaisesProfit() {
        ShopBook.Shop shop = bakery("Zlatá kôrka", aliceId, alice, "a");
        shop.line(BREAD).stock = 0;
        assertEquals("empty", advice(shop).tips().getFirst().key());
        staff(shop, 2, 60);
        assertTrue(s.shops.refill(ctx(), shop, BREAD, 5).ok());
        run(4);
        Advisor.Tip t = tip(advice(shop), "stock");
        assertTrue(t != null && t.gain() > 0, () -> "rady " + advice(shop).tips());
        long before = shop.profit();
        assertTrue(s.shops.refill(ctx(), shop, BREAD, Long.parseLong(t.args().get(1))).ok());
        run(4);
        assertTrue(shop.revenue - shop.materialsCost - shop.running > 0 && shop.profit() > before, () -> before + " → " + shop.profit());
    }

    /** Radca nikdy neradí zľavu: dobrej predajni radí zdvihnúť cenu, slabej a drahej kvalitu. */
    @Test
    void adviceDefendsThePriceWithQuality() {
        ShopBook.Shop good = bakery("Zlatá kôrka", aliceId, alice, "a");
        staff(good, 3, 150);
        good.materials = 2;
        good.equipment = 3;
        good.name = 0.8;
        good.line(BREAD).price = good.line(BREAD).usual;
        soldIn(good, 3);
        Advisor.Tip raise = tip(advice(good), "raise");
        assertTrue(raise != null && Long.parseLong(raise.args().get(2).substring(2)) > good.line(BREAD).price, () -> "rady " + advice(good).tips());
        ShopBook.Shop weak = bakery("Drahý chlieb", bobId, bob, "b");
        weak.line(BREAD).price = Math.round(weak.line(BREAD).usual * 1.25) + 1;
        soldIn(weak, 2);
        Advisor.Report r = advice(weak);
        assertTrue(tip(r, "raise") == null && tip(r, "defend") != null && tip(r, "materials") != null, () -> "rady " + r.tips());
        assertEquals(weak.profit(), r.profit());
    }

    /** Stupne idú po poradí a bez dní v zisku sa expanzia neradí. */
    @Test
    void adviceStagesFollowProfit() {
        ShopBook.Shop shop = bakery("Zlatá kôrka", aliceId, alice, "a");
        assertEquals(Advisor.Stage.PROFIT, advice(shop).stage());
        shop.profits = new java.util.ArrayList<>(java.util.Collections.nCopies(4, 10L));
        assertEquals(Advisor.Stage.STEADY, advice(shop).stage());
        assertTrue(tip(advice(shop), "place") == null && tip(advice(shop), "second") == null);
        shop.profits = new java.util.ArrayList<>(java.util.Collections.nCopies(8, 10L));
        assertEquals(Advisor.Stage.RIVALS, advice(shop).stage());
        shop.name = 0.95;
        shop.materials = 2;
        shop.equipment = 3;
        staff(shop, 1, 400);
        assertEquals(Advisor.Stage.GROW, advice(shop).stage(), () -> advice(shop).goals().toString());
        assertTrue(tip(advice(shop), "second") != null, () -> advice(shop).tips().toString());
    }

    @Test
    void classesWeighPriceDifferently() {
        Appeal.Traits usual = new Appeal.Traits(0.5, 0.5, 0.5, 0.5, 0.5), top = new Appeal.Traits(0.95, 0.9, 0.95, 0.6, 0.6);
        for (HouseholdClass c : HouseholdClass.values()) {
            assertTrue(Appeal.weight(c, usual, 4, 1.2) < Appeal.weight(c, usual, 4, 1));
            assertTrue(Appeal.weight(c, top, 4, 1.2) > Appeal.weight(c, usual, 4, 1.2));
            assertEquals(0, Appeal.weight(c, top, 4, 5));
        }
        // Bohatý dá prednosť lepšej drahšej firme, chudobný bežnej lacnejšej.
        assertTrue(Appeal.weight(HouseholdClass.RICH, top, 4, 1.35) > Appeal.weight(HouseholdClass.RICH, usual, 4, 1));
        assertTrue(Appeal.weight(HouseholdClass.POOR, top, 4, 1.35) < Appeal.weight(HouseholdClass.POOR, usual, 4, 1));
    }

    @Test
    void nameGrowsSlowlyAndFallsFast() {
        double up = 0.5, down = 0.5;
        for (int i = 0; i < 7; i++) {
            up = ShopBook.moveName(up, 0.9, 0, 0);
            down = ShopBook.moveName(down, 0.2, 0.5, 0.5);
        }
        assertTrue(up > 0.5 && down < 0.5);
        assertTrue(0.5 - down > up - 0.5);
    }

    @Test
    void refillBuysOnTheMarketAndEmptyShopLosesPeople() {
        ShopBook.Shop shop = bakery("Zlatá kôrka", aliceId, alice, "a");
        ShopBook.Line l = shop.line(BREAD);
        l.stock = 0;
        run(1);
        assertEquals(0, shop.soldItems);
        assertTrue(shop.leftStock > 0);
        assertTrue(shop.stocked < 0.6);
        assertTrue(s.shops.refill(ctx(), shop, BREAD, 60).ok());
        run(1);
        assertEquals(60, l.stock);
        // Náklad je cena predaného tovaru, nie nákupu: objaví sa, až keď sa prikúpené kusy predajú.
        run(1);
        assertTrue(shop.soldItems > 0 && shop.refillCost > 0);
        assertEquals(CompanyRefusal.HAS_STOCK, state.companies().close(shop.company, alice, day, 0).refusal());
    }

    @Test
    void wrongCompaniesAndGoodsAreRefused() {
        ShopBook.Shop shop = bakery("Zlatá kôrka", aliceId, alice, "a");
        assertEquals(Refusal.NOT_SOLD_HERE, s.shops.put(ctx(), rules, shop, "minecraft:clock", 1).refusal());
        assertEquals(Refusal.NOT_SOLD_HERE, s.shops.put(ctx(), rules, shop, "minecraft:dirt", 1).refusal());
        assertEquals(Refusal.AMOUNT, s.shops.price(shop, BREAD, 0).refusal());
        String gate = found("Pod lipou", CompanyType.MARKETPLACE, LegalForm.LLC, aliceId, alice, 5_000);
        assertEquals(Refusal.WRONG_COMPANY, s.shops.open(ctx(), gate, "x").refusal());
        assertTrue(s.shops.buy(ctx(), shop, bob, BREAD, 5).ok());
        assertEquals(1_995, shop.line(BREAD).stock);
        assertEquals(Refusal.NO_GOODS, s.shops.buy(ctx(), shop, bob, BREAD, 1_996).refusal());
    }

    @Test
    void cityStaysAliveWithPlayerShops() {
        ShopBook.Shop shop = bakery("Zlatá kôrka", aliceId, alice, "a");
        staff(shop, 6, 150);
        soldIn(shop, 42);
        assertTrue(npc.activeFirms().size() >= 7, () -> "firiem " + npc.activeFirms().size());
        assertTrue(npc.history().getLast().fulfilledBps() > 6_000, () -> "potreby " + npc.history().getLast().fulfilledBps());
    }

    // ---------------------------------------------------------------- trhovisko

    @Test
    void privateMarketSharesOrderBookAndTakesTheFee() {
        String id = found("Pod lipou", CompanyType.MARKETPLACE, LegalForm.LLC, aliceId, alice, 5_000);
        assertTrue(s.places.open(ctx(), id, GATE).ok());
        PlaceBook.Place p = s.places.at(GATE);
        s.places.fee(p, 300);
        assertEquals(p, s.places.touch(STALL, bobId, "Bob", rules.placeRadius(), day));
        CityMarket m = state.market();
        m.addToWarehouse(bobId, IRON, 50);
        CityMarket.Ctx here = state.marketCtx(MarketRules.DEFAULTS, day, 0).at(s.places.venue(p));
        assertTrue(m.placeOrder(here, bobId, bob, IRON, CityMarket.Side.SELL, 50, 1_300).ok());
        long firm = state.ledger().balance(Company.accountId(id)), seller = state.ledger().balance(bob);
        // Kupujúci stojí pri mestskom stánku, poplatok patrí trhovisku, kde bola ponuka zadaná.
        assertTrue(m.buyNow(state.marketCtx(MarketRules.DEFAULTS, day, 0), aliceId, alice, IRON, 50, 1_300).ok());
        long fee = state.ledger().balance(Company.accountId(id)) - firm, sale = fee + state.ledger().balance(bob) - seller;
        assertTrue(sale >= 13 * 20, () -> "predaj " + sale);
        assertEquals(sale * 300 / 10_000, fee);
        p.open = false;
        assertFalse(s.places.maySell(ctx(), p, bobId, "Bob"));
        s.places.invite(p, "Bob");
        assertTrue(s.places.maySell(ctx(), p, bobId, "Bob"));
    }

    @Test
    void cityFirmsRentOnlyWhatPaysOff() {
        String id = found("Pod lipou", CompanyType.MARKETPLACE, LegalForm.LLC, aliceId, alice, 5_000);
        s.places.open(ctx(), id, GATE);
        PlaceBook.Place p = s.places.at(GATE);
        for (int i = 0; i < 3; i++) s.places.touch("minecraft:overworld|" + (4 + i) + "|64|0", aliceId, "Alice", 24, day);
        run(21);
        assertTrue(p.stalls.values().stream().anyMatch(x -> !x.tenant.isEmpty()));
        assertTrue(p.lastWeek[2] > 0 && p.lastWeek[1] > 0 && p.lastWeek[4] > 0);
        p.rent = 5_000;
        run(14);
        assertTrue(p.stalls.values().stream().allMatch(x -> x.tenant.isEmpty()));
    }

    // ---------------------------------------------------------------- udalosti a dodávka vopred

    @Test
    void droughtIsHintedAndRaisesPrice() {
        run(3);
        s.events.events.clear();
        long before = state.market().mid(IRON, MarketRules.DEFAULTS);
        s.events.plan(state.events(), MarketEvents.Kind.MINE_COLLAPSE, day, 6, 100);
        assertEquals(before, state.market().mid(IRON, MarketRules.DEFAULTS));
        assertTrue(state.events().recent(20, e -> e.type().equals("market_hint")).stream().anyMatch(e -> e.data().get("kind").equals("mine_collapse")));
        run(4);
        assertTrue(state.market().mid(IRON, MarketRules.DEFAULTS) > before * 12 / 10);
    }

    @Test
    void forwardSettlesOnDueDay() {
        var r = s.forwards.post(ctx(), rules, aliceId, "Alice", alice, IRON, 100, 10, 5);
        assertTrue(r.ok());
        assertEquals(100, r.amount());
        long id = s.forwards.contracts.getLast().id;
        assertEquals(Refusal.OWN_OFFER, s.forwards.sign(ctx(), id, aliceId, "Alice", alice).refusal());
        assertTrue(s.forwards.sign(ctx(), id, bobId, "Bob", bob).ok());
        state.market().addToWarehouse(bobId, IRON, 100);
        long a = state.ledger().balance(alice), b = state.ledger().balance(bob);
        run(5);
        assertEquals(ForwardBook.Status.DONE, s.forwards.get(id).status);
        assertEquals(100, state.market().warehouseOf(aliceId, IRON));
        assertEquals(-900, state.ledger().balance(alice) - a);
        assertEquals(1_100, state.ledger().balance(bob) - b);
    }

    @Test
    void brokenForwardLosesDeposit() {
        s.forwards.post(ctx(), rules, aliceId, "Alice", alice, IRON, 100, 10, 3);
        long id = s.forwards.contracts.getLast().id;
        long a = state.ledger().balance(alice);
        s.forwards.sign(ctx(), id, bobId, "Bob", bob);
        assertEquals(Refusal.NO_GOODS, s.forwards.deliver(ctx(), id, bobId).refusal());
        run(3);
        assertEquals(ForwardBook.Status.SELLER_FAILED, s.forwards.get(id).status);
        assertEquals(200, state.ledger().balance(alice) - a);
    }

    @Test
    void cityOffersForwards() {
        run(30);
        assertTrue(s.forwards.contracts.stream().anyMatch(k -> k.buyerKind != ForwardBook.Side.PLAYER));
    }

    // ---------------------------------------------------------------- zmluvný stôl

    @Test
    void contractSwapsAtOnceAndChangeBreaksSeals() {
        String id = found("Zlatá kôrka", CompanyType.BAKERY, LegalForm.LLC, aliceId, alice, 5_000);
        String solo = found("Stánok", CompanyType.SHOP, LegalForm.SOLE_TRADER, aliceId, alice, 0);
        DealBook d = s.deals;
        assertEquals(0, d.sit("t", aliceId, "Alice", alice, day));
        assertEquals(1, d.sit("t", bobId, "Bob", bob, day));
        assertEquals(-1, d.sit("t", "tretí", "X", "x", day));
        assertEquals(Refusal.SOLE_TRADER, d.firm(ctx(), finance, "t", aliceId, solo, true).refusal());
        assertEquals(Refusal.NOT_OWNER, d.firm(ctx(), finance, "t", bobId, id, true).refusal());
        assertTrue(d.firm(ctx(), finance, "t", aliceId, id, true).ok());
        assertTrue(d.money(ctx(), "t", bobId, 12_000).ok());
        state.market().addToWarehouse(bobId, WHEAT, 64);
        assertTrue(d.good(ctx(), "t", bobId, WHEAT, 64).ok());
        assertTrue(d.seal(ctx(), finance, "t", aliceId).ok());
        d.money(ctx(), "t", bobId, 11_000);
        assertFalse(d.table("t").seats[0].sealed);
        d.seal(ctx(), finance, "t", aliceId);
        long a = state.ledger().balance(alice);
        var r = d.seal(ctx(), finance, "t", bobId);
        assertTrue(r.ok() && r.amount() == 1);
        assertEquals(11_000, state.ledger().balance(alice) - a);
        assertEquals(64, state.market().warehouseOf(aliceId, WHEAT));
        assertEquals(bobId, state.companies().company(id).orElseThrow().owner());
        assertTrue(d.table("t").seats[0].empty());
    }

    @Test
    void contractFailsWhenOtherSideNoLongerHasIt() {
        DealBook d = s.deals;
        d.sit("t", aliceId, "Alice", alice, day);
        d.sit("t", bobId, "Bob", bob, day);
        d.money(ctx(), "t", aliceId, 150_000);
        state.market().addToWarehouse(bobId, WHEAT, 10);
        d.good(ctx(), "t", bobId, WHEAT, 10);
        d.seal(ctx(), finance, "t", aliceId);
        state.ledger().transfer(TxType.TRANSFER, alice, Ledger.ISSUANCE, 100_000, "test", null, day, 0);
        assertEquals(Refusal.OTHER_FUNDS, d.seal(ctx(), finance, "t", bobId).refusal());
        assertEquals(10, state.market().warehouseOf(bobId, WHEAT));
        assertFalse(d.table("t").seats[0].sealed);
    }

    // ---------------------------------------------------------------- fondy

    @Test
    void fundGainArrivesWithinThreeHours() {
        assertTrue(market.invest(investCtx(), alice, "city_money", 100_000).ok());
        Fund f = market.fund("city_money");
        long cost = f.holders.get(alice).cost;
        // Výnos sa predvolene pripisuje k vkladu; výplatu na účet si hráč zapne.
        assertFalse(f.holders.get(alice).payout);
        assertTrue(market.payout(alice, "city_money", true).ok());
        for (int i = 0; i < 20 && market.payouts.isEmpty(); i++) run(1);
        InvestMarket.Payout p = market.payouts.getFirst();
        assertTrue(p.at() > day * 24_000 && p.at() <= day * 24_000 + InvestMarket.PAYOUT_TICKS);
        assertTrue(market.payDue(investCtx(), p.at() - 1).isEmpty());
        long before = state.ledger().balance(alice);
        var paid = market.payDue(investCtx(), p.at());
        assertEquals(1, paid.size());
        assertTrue(paid.getFirst().amount() > 0);
        assertEquals(paid.getFirst().amount(), state.ledger().balance(alice) - before);
        assertEquals(cost, f.holders.get(alice).cost);
        assertTrue(Math.abs(f.value(alice) - cost) <= 1);
        market.payout(alice, "city_money", false);
        run(5);
        assertTrue(market.payouts.isEmpty());
        assertTrue(f.value(alice) > cost);
    }

    @Test
    void oneTraderCannotMoveFunds() {
        run(8);
        double fair = s.fair.price.get(IRON);
        for (int i = 0; i < 4; i++) {
            state.market().buyNow(state.marketCtx(MarketRules.DEFAULTS, day, 0), aliceId, alice, IRON, 120, Long.MAX_VALUE);
            run(1);
        }
        long real = state.market().history(IRON).getLast().mid();
        double after = s.fair.price.get(IRON);
        assertTrue(real > fair * 1.3, () -> "trh " + real + " pred " + fair);
        assertTrue(after - fair < (real - fair) / 2, () -> "očistená " + after + ", trh " + real);
        assertTrue(s.fair.share.isEmpty() || s.fair.share.get(aliceId) > 2_000);
        assertEquals(1, state.events().recent(100, e -> e.type().equals("fund_manipulation")).size());
    }

    // ---------------------------------------------------------------- ukladanie

    @Test
    void stateSurvivesSave() {
        ShopBook.Shop shop = bakery("Zlatá kôrka", aliceId, alice, "a");
        String id = found("Pod lipou", CompanyType.MARKETPLACE, LegalForm.LLC, aliceId, alice, 5_000);
        s.places.open(ctx(), id, GATE);
        s.places.touch(STALL, aliceId, "Alice", 24, day);
        s.forwards.post(ctx(), rules, aliceId, "Alice", alice, IRON, 10, 10, 9);
        s.deals.sit("t", aliceId, "Alice", alice, day);
        s.events.plan(state.events(), MarketEvents.Kind.DROUGHT, day, 5, 100);
        run(1);
        Gson gson = new Gson();
        String json = gson.toJson(s);
        s = gson.fromJson(json, CommerceState.class);
        assertEquals(json, gson.toJson(s));
        wire();
        run(3);
        assertTrue(s.shops.shops.get(shop.company).line(BREAD).stock < 2_000);
        assertEquals(List.of(STALL), List.copyOf(s.places.at(GATE).stalls.keySet()));
    }
}
