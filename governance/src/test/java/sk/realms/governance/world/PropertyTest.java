package sk.realms.governance.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sk.realms.economy.capital.CapitalRules;
import sk.realms.economy.capital.CapitalState;
import sk.realms.economy.commerce.CommerceRules;
import sk.realms.economy.commerce.CommerceState;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.BankRules;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.MarketRules;
import sk.realms.economy.core.RateRules;
import sk.realms.economy.core.Tuning;
import sk.realms.economy.core.TxType;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.finance.FinanceRules;
import sk.realms.economy.finance.FinanceState;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.invest.InvestRules;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.npc.NpcEconomy;
import sk.realms.economy.npc.NpcRules;
import sk.realms.economy.power.PowerRules;
import sk.realms.economy.power.PowerState;
import sk.realms.governance.core.Constitution;
import sk.realms.governance.core.Flag;
import sk.realms.governance.core.Form;
import sk.realms.governance.core.Realm;
import sk.realms.governance.core.State;

/** Majetok štátu na skutočnej burze Economy: akcie, znárodnenie, dividendy, fond a dlhopisy; peniaze vždy sedia. */
class PropertyTest {
    private static final UUID ME = new UUID(1, 1), OTHER = new UUID(2, 2);
    private final EconomyState eco = EconomyState.fresh(300);
    private final NpcEconomy npc = NpcEconomy.create(NpcRules.defaults());
    private final InvestMarket market = new InvestMarket();
    private final FinanceState finance = new FinanceState();
    private final CommerceState shops = new CommerceState();
    private final PowerState power = new PowerState();
    private final CapitalState capital = new CapitalState();
    private final Random random = new Random(41);
    private final Realm realm = new Realm();
    private State s;
    private long day;

    @BeforeEach
    void setUp() {
        Tuning.clear();
        npc.setRegistry(eco.companies());
        eco.companies().setListed(market.listings::containsKey);
        finance.wire(eco.companies());
        InvestMarket.ensureAccounts(eco.ledger(), 0);
        run(10);
        s = realm.found(ME, "Dev", "Mesto", Constitution.of(Form.DICTATORSHIP), new Flag(), 0, 64, 0, 128, 600, day);
        eco.ledger().openAccount(s.account(), AccountKind.CITY, "", "Mesto", day);
        eco.ledger().transfer(TxType.TRANSFER, Ledger.ISSUANCE, s.account(), 3_000_000, "test", null, day, 0);
    }

    private MarketRules marketRules() { return Tuning.market(MarketRules.DEFAULTS); }

    private Finance.Ctx ctx() {
        var invest = new InvestMarket.Ctx(eco.ledger(), eco.events(), eco.companies(), npc, InvestRules.DEFAULTS, eco.centralBank().baseRateBps(), 0, day);
        return new Finance.Ctx(eco, npc, NpcRules.defaults(), market, invest, marketRules(), FinanceRules.DEFAULTS, random, day);
    }

    private void run(int days) {
        for (int i = 0; i < days; i++) {
            day++;
            power.wire(ctx(), shops, finance);
            shops.wire(this::ctx, CommerceRules.DEFAULTS, eco, npc);
            capital.wire(this::ctx, CapitalRules.DEFAULTS, finance, power);
            eco.advanceTo(day, 7, BankRules.DEFAULTS, marketRules(), RateRules.DEFAULTS);
            npc.onNewDay(eco.ledger(), eco.events(), eco.centralBank(), NpcRules.defaults(), day);
            market.onNewDay(ctx().investCtx());
            finance.onNewDay(ctx());
            shops.onNewDay(ctx(), CommerceRules.DEFAULTS);
            power.onNewDay(ctx(), PowerRules.DEFAULTS);
            capital.onNewDay(ctx(), CapitalRules.DEFAULTS);
            assertEquals(0, eco.ledger().checksum());
        }
    }

    private long own(Listing l) { return market.shares(ctx().investCtx(), l, s.account()); }

    private long treasury() { return eco.ledger().balance(s.account()); }

    private Listing firm() { return market.listings.values().stream().filter(l -> l.npc && !l.halted && market.shares(ctx().investCtx(), l, InvestMarket.MARKET_ACCOUNT) >= 20).findFirst().orElseThrow(); }

    @Test
    void sharesAreBoughtSoldAndNationalised() {
        Listing l = firm();
        assertEquals(Realm.Refusal.NOT_HEAD, StateProperty.shares(ctx(), s, OTHER, l.id, 5));
        long had = treasury();
        assertEquals(Realm.Refusal.NONE, StateProperty.shares(ctx(), s, ME, l.id, 20));
        assertEquals(20, own(l));
        assertTrue(treasury() < had);
        assertEquals(Realm.Refusal.NONE, StateProperty.shares(ctx(), s, ME, l.id, -5));
        assertEquals(15, own(l));
        long rest = (Listing.SHARES - 15) * l.price / 100;
        had = treasury();
        assertEquals(Realm.Refusal.NONE, StateProperty.seize(ctx(), realm, s, ME, l.id, 50));
        assertEquals(Listing.SHARES, own(l));
        assertTrue(Math.abs(had - treasury() - rest / 2) <= 20, had - treasury() + " z " + rest);
        assertEquals(0, eco.ledger().checksum());
        assertTrue(s.distrust > 0);
        Listing next = market.listings.values().stream().filter(x -> x != l && x.npc && !x.halted).findFirst().orElseThrow();
        assertEquals(Realm.Refusal.NOT_YET, StateProperty.seize(ctx(), realm, s, ME, next.id, 100));
        // Celý zisk firmy teraz chodí štátu.
        run(28);
        long dividends = eco.ledger().journal().stream().filter(t -> t.type() == TxType.DIVIDEND).flatMap(t -> t.legs().stream()).filter(x -> x.to().equals(s.account())).mapToLong(x -> x.amount()).sum();
        System.out.println("SVET dividendy štátu za 28 dní " + dividends + ", cena firmy " + rest);
        assertTrue(dividends > 0);
    }

    @Test
    void fundAndBondsUseTheCityMoney() {
        String fund = market.funds.values().stream().filter(f -> f.companyId.isEmpty()).findFirst().orElseThrow().id;
        long had = treasury();
        assertEquals(Realm.Refusal.NONE, StateProperty.trust(ctx(), s, ME, fund, 100_000));
        assertEquals(had - 100_000, treasury());
        assertTrue(market.funds.get(fund).value(s.account()) > 95_000);
        assertEquals(Realm.Refusal.NONE, StateProperty.trust(ctx(), s, ME, fund, -50_000));
        had = treasury();
        assertEquals(Realm.Refusal.AMOUNT, StateProperty.bond(ctx(), CapitalRules.DEFAULTS, capital, s, ME, 10_000, 555, 28));
        assertEquals(Realm.Refusal.NONE, StateProperty.bond(ctx(), CapitalRules.DEFAULTS, capital, s, ME, 10_000, 800, 28));
        long raised = treasury() - had;
        assertTrue(raised > 0 && raised <= 10_000, "" + raised);
        run(30);
        assertTrue(capital.bonds.bonds.stream().filter(b -> b.issuer.equals(s.account())).allMatch(b -> b.left() == 0), "Štátny dlhopis sa nesplatil");
        assertTrue(treasury() < had);
    }
}
