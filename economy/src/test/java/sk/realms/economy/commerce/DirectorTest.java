package sk.realms.economy.commerce;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sk.realms.economy.commerce.DirectorBook.Goal;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.MarketRules;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.finance.FinanceRules;
import sk.realms.economy.finance.FinanceState;
import sk.realms.economy.invest.Fund;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.invest.InvestRules;
import sk.realms.economy.npc.NpcEconomy;
import sk.realms.economy.npc.NpcRules;

/** Riaditeľ podniku na skutočnej ekonomike mesta: robí to isté, čo by robil hráč, a oplatí sa. */
class DirectorTest {
    private final CommerceRules rules = CommerceRules.DEFAULTS;
    private EconomyState state;
    private NpcEconomy npc;
    private InvestMarket market;
    private FinanceState finance;
    private CommerceState s;
    private Random random;
    private final String owner = UUID.randomUUID().toString();
    private String account;
    private long day;

    @BeforeEach
    void setUp() {
        random = new Random(5);
        day = 0;
        state = EconomyState.fresh(300);
        npc = NpcEconomy.create(NpcRules.defaults());
        npc.setRegistry(state.companies());
        market = new InvestMarket();
        state.companies().setListed(market.listings::containsKey);
        finance = new FinanceState();
        finance.wire(state.companies());
        s = new CommerceState();
        s.wire(this::ctx, rules, state, npc);
        account = state.playerAccount(UUID.fromString(owner), "Hráč", 0).id();
        InvestMarket.ensureAccounts(state.ledger(), 0);
        run(3);
        state.ledger().transfer(TxType.TRANSFER, Ledger.ISSUANCE, account, 300_000, "test", null, day, 0);
    }

    private Finance.Ctx ctx() {
        return new Finance.Ctx(state, npc, NpcRules.defaults(), market, new InvestMarket.Ctx(state.ledger(), state.events(), state.companies(), npc, InvestRules.DEFAULTS,
                state.centralBank().baseRateBps(), 0, day), MarketRules.DEFAULTS, FinanceRules.DEFAULTS, random, day);
    }

    private void run(int days) {
        for (int i = 0; i < days; i++) {
            day++;
            state.advanceTo(day, 7);
            npc.onNewDay(state.ledger(), state.events(), state.centralBank(), NpcRules.defaults(), day);
            market.onNewDay(ctx().investCtx());
            finance.onNewDay(ctx());
            s.onNewDay(ctx(), rules);
        }
        assertEquals(0, state.ledger().checksum());
    }

    private String open(CompanyType type, String name) {
        var r = state.companies().open(name, type, owner, account, "city", name, day, 0);
        assertTrue(r.ok(), () -> String.valueOf(r.refusal()));
        String id = r.company().id();
        if (!ShopBook.sectors(type).isEmpty()) {
            assertTrue(s.shops.open(ctx(), id, "minecraft:overworld|0|64|0").ok());
            s.shops.stockUp(ctx(), rules, s.shops.shops.get(id), s.live);
        }
        return id;
    }

    /** Zisk za posledné dva týždne zo štyroch. */
    private long month(CompanyType type, Goal goal) {
        setUp();
        String id = open(type, "Skúška");
        if (goal != null) s.directors.hire(id, "Belo", goal, day);
        run(28);
        long sum = s.shops.shops.get(id).profits.stream().skip(14).mapToLong(Long::longValue).sum();
        return sum;
    }

    @Test
    void directorEarnsMoreThanAnUntouchedShop() {
        for (CompanyType t : new CompanyType[]{CompanyType.BAKERY, CompanyType.RESTAURANT, CompanyType.HOTEL}) {
            long alone = month(t, null), led = month(t, Goal.EARN);
            assertTrue(led > alone, t + ": sám " + alone + ", s riaditeľom " + led);
        }
    }

    @Test
    void everyGoalKeepsTheShopAlive() {
        for (Goal g : Goal.values()) month(CompanyType.BAKERY, g);
        ShopBook.Shop shop = s.shops.shops.values().iterator().next();
        assertTrue(shop.lines.stream().allMatch(l -> l.price <= l.usual + 1), "Kto chce zničiť súpera, je lacnejší než mesto");
        assertFalse(state.companies().company(shop.company).isEmpty());
    }

    @Test
    void askedMoneyIsSpentOnlyWithPermission() {
        String id = open(CompanyType.INVESTMENT_COMPANY, "Horizont");
        s.directors.hire(id, "Belo", Goal.GROW, day);
        run(7);
        assertEquals(DirectorBook.Wish.FUND, s.directors.of(id).wish);
        assertEquals(0, funds(id));
        assertTrue(s.directors.grant(ctx(), rules, s, id, owner).ok());
        assertEquals(1, funds(id));
        assertFalse(s.directors.grant(ctx(), rules, s, id, owner).ok(), "Druhé kliknutie už nič nekúpi");
    }

    @Test
    void directorsSurviveSavingAndEndWithTheCompany() {
        String id = open(CompanyType.BAKERY, "Kôrka");
        s.directors.hire(id, "Belo", Goal.CRUSH, day);
        CommerceState copy = new Gson().fromJson(new Gson().toJson(s), CommerceState.class);
        assertEquals(Goal.CRUSH, copy.directors.of(id).goal);
        s.shops.shops.get(id).lines.clear();
        assertTrue(state.companies().close(id, account, day, 0).ok());
        run(1);
        assertNull(s.directors.of(id));
    }

    private long funds(String id) { return market.funds.values().stream().map((Fund f) -> f.companyId).filter(id::equals).count(); }
}
