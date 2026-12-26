package sk.realms.economy.power;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.util.List;
import java.util.Random;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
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
import sk.realms.economy.core.company.CompanyType;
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
import sk.realms.economy.npc.NpcRules;

/** 64 mocí operátora na skutočnej NPC ekonomike: účinok, trvanie, vrátenie a sedí účtovná kniha. */
class MightTest {
    private static final String IRON = "minecraft:iron_ingot";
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

    /** Moci, ktoré menia svet, robí {@code world/MightService}; INSPECT a FRAUD potrebujú audit. */
    private static final Set<Might> WORLD = EnumSet.of(Might.HIRE, Might.SACK, Might.OBEY, Might.LEAVE, Might.BUILD, Might.TAKE, Might.INSPECT, Might.FRAUD);

    private String shop() {
        String id = found("Zlatá kôrka", CompanyType.BAKERY, LegalForm.SOLE_TRADER, 20_000);
        wire();
        shops.shops.open(ctx(), id, "minecraft:overworld|1|64|1");
        shops.shops.stockUp(ctx(), shopRules, shops.shops.shops.get(id), shops.live);
        return id;
    }

    private String target(Might m, String shop) {
        return switch (m.aim) {
            case SHOP, COMPANY -> "c|" + shop;
            case TRADER, BUSINESS -> "f|" + npc.activeFirms().getFirst().id();
            case PURSE -> alice;
            case GOOD -> IRON;
            case BANK -> npc.banks().stream().filter(b -> b.active() && !b.id().equals("city")).map(NpcBank::id).findFirst().orElse("city");
            case SHARE -> market.listings.values().stream().filter(l -> !l.halted).findFirst().orElseThrow().id;
            case CITY -> "PORT";
            case MAGNATE -> s.magnates.active().getFirst().id;
            case TEXT -> "Mesto je moje";
            default -> "";
        };
    }

    private Power.Result use(Might m, String target, long amount, int time) { return s.mights.run(ctx(), s, "Operátor", m, target, "t:X", amount, time, true); }

    @Test
    void everyMightWorksAndTheBookStaysBalanced() {
        run(25);
        String shop = shop();
        for (Might m : Might.values()) {
            if (WORLD.contains(m) || m.aim == Might.Aim.LOAN || m.aim == Might.Aim.BID) continue;
            for (int time : new int[]{0, 1}) {
                wire();
                if (m.aim == Might.Aim.MAGNATE && s.magnates.active().isEmpty()) continue;
                String t = target(m, shop);
                long now = m == Might.PRICE ? state.market().mid(IRON, marketRules()) / 100 : 80;
                Power.Result r = use(m, t, m.step(1, now), time);
                assertTrue(r.ok(), () -> m + ": " + r.refusal());
                assertEquals(0, state.ledger().checksum(), m.name());
                long id = s.mights.log.getLast().id;
                if (time == 0) {
                    assertEquals(!m.is(Might.Flag.FINAL), s.mights.undo(ctx(), s, "Operátor", id).ok(), m.name());
                    assertEquals(0, state.ledger().checksum(), m.name());
                }
            }
            run(1);
        }
        run(8);
        assertTrue(s.mights.log.stream().allMatch(a -> a.over || a.undone), "Po ôsmich dňoch už nič neplatí");
        Tuning.clear();
        s.mights.refresh(ctx(), s);
        assertEquals(0, Tuning.get("loan.stop", 0));
    }

    @Test
    void moneyComesEveryDayAndUndoTakesItBack() {
        wire();
        long had = state.ledger().balance(alice);
        assertTrue(use(Might.RICH, alice, 1_000, 1).ok());
        run(2);
        assertEquals(had + 3_000, state.ledger().balance(alice));
        run(4);
        assertEquals(had + 3_000, state.ledger().balance(alice), "Tri dni, viac nie");
        assertTrue(s.mights.undo(ctx(), s, "Operátor", s.mights.log.getLast().id).ok());
        assertEquals(had, state.ledger().balance(alice));
    }

    @Test
    void aNewerMightKeepsItsNumber() {
        wire();
        assertTrue(use(Might.RATE, "", 800, 3).ok());
        long first = s.mights.log.getLast().id;
        assertTrue(use(Might.RATE, "", 1_200, 3).ok());
        assertTrue(s.mights.undo(ctx(), s, "Operátor", first).ok());
        assertEquals(1_200, Numbers.find(ctx(), s, "cbrate|").value());
        assertFalse(s.mights.undo(ctx(), s, "Operátor", first).ok());
    }

    @Test
    void aClosedShopSellsNothingAndOpensAgain() {
        String shop = shop();
        assertTrue(use(Might.SHUT, "c|" + shop, 0, 1).ok());
        assertEquals(1, Tuning.get("closed|" + shop, 0));
        run(4);
        assertEquals(0, Tuning.get("closed|" + shop, 0));
    }

    @Test
    void savedMightsSurviveJson() {
        wire();
        use(Might.NO_LOANS, "", 0, 3);
        PowerState back = new Gson().fromJson(new Gson().toJson(s), PowerState.class);
        assertEquals(Might.NO_LOANS, back.mights.log.getLast().might);
        assertTrue(back.mights.runs(Might.NO_LOANS, day + 100));
    }

    @Test
    void everyMightHasItsWords() throws Exception {
        for (String lang : List.of("sk_sk", "en_us")) {
            JsonObject j = JsonParser.parseString(Files.readString(Path.of(System.getProperty("realms.projectDir", "."), "src/main/resources/assets/realms_economy/lang/" + lang + ".json"))).getAsJsonObject();
            for (Might m : Might.values()) {
                assertTrue(j.has(m.text("name")) && j.has(m.text("what")), lang + " " + m);
                assertTrue(j.has(m.text("after")), lang + " " + m);
                if (!m.is(Might.Flag.QUIET)) for (String p : List.of("title", "sub", "body", "why")) assertTrue(j.has("realms_economy.news.might_" + m.key() + "." + p), lang + " " + m + " " + p);
            }
        }
    }
}
