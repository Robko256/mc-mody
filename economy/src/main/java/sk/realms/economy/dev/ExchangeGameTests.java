package sk.realms.economy.dev;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.content.ExchangeBlock;
import sk.realms.economy.content.ExchangeContent;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyRefusal;
import sk.realms.economy.core.company.CompanyRegistry;
import sk.realms.economy.core.company.CompanyResult;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.menu.ExchangeMenu;
import sk.realms.economy.net.ExchangeRequest;
import sk.realms.economy.npc.FirmStyle;
import sk.realms.economy.npc.Sector;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.InvestSavedData;
import sk.realms.economy.world.InvestService;

/**
 * GameTesty burzy (Fáza 2, míľnik 1): blok a menu, obchod s akciami, fond, zmena právnej formy, vstup firmy na burzu,
 * dividenda a uloženie. Účtovná kniha musí vždy sedieť (súčet = 0).
 */
public final class ExchangeGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, RealmsEconomy.MODID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TRADE =
            TESTS.register("exchange_trade", () -> ExchangeGameTests::trade);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LISTING =
            TESTS.register("exchange_listing", () -> ExchangeGameTests::listing);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SAVE =
            TESTS.register("exchange_save_reload", () -> ExchangeGameTests::saveReload);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BROKER_BOOK =
            TESTS.register("exchange_broker_book", () -> ExchangeGameTests::brokerBook);

    private ExchangeGameTests() {
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper helper, long money) {
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        p.setPos(origin.getX() + 0.5, origin.getY() + 1, origin.getZ() + 0.5);
        Account acc = EconomyService.account(p);
        state(helper).ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, acc.id(), money)), "test", null,
                EconomyService.day(helper.getLevel().getServer()), 0);
        return p;
    }

    private static EconomyState state(GameTestHelper helper) { return EconomyService.state(helper.getLevel().getServer()); }

    private static ExchangeMenu open(GameTestHelper helper, ServerPlayer p) {
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        ExchangeBlock.placeAt(helper.getLevel(), ExchangeContent.EXCHANGE.get(), pos, Direction.NORTH);
        ExchangeMenu menu = new ExchangeMenu(1, p.getInventory(), ContainerLevelAccess.create(helper.getLevel(), pos));
        helper.assertTrue(menu.stillValid(p), "Burza nie je platné menu");
        return menu;
    }

    private static void ok(GameTestHelper helper, ExchangeMenu menu, ServerPlayer p, int action, String id, long amount) {
        menu.handle(p, new ExchangeRequest(1, action, id, "", 0, amount));
        helper.assertTrue(menu.lastOutcome() != null && menu.lastOutcome().ok(), "Akcia " + action + ": "
                + (menu.lastOutcome() == null ? "žiadny výsledok" : menu.lastOutcome().messageKey()));
    }

    /** Akcia, ktorá nezávisí od toho, či už NPC mesto beží: firma vložená priamo do burzy. */
    private static void testListing(InvestMarket market, String id) {
        Listing l = new Listing();
        l.id = id;
        l.name = id;
        l.sector = Sector.CRAFTS;
        l.style = FirmStyle.STABLE;
        l.price = l.value = 2_000;
        l.history.add(l.price);
        l.holders.put(InvestMarket.MARKET_ACCOUNT, Listing.SHARES);
        market.listings.put(id, l);
        market.marketOutlay.put(id, -1_000_000L);
    }

    /** Tabuľa má 15 častí a údaje v strede; z knihy vznikne len pokyn, ktorý sa nedá podať bez knihy v inventári. */
    static void brokerBook(GameTestHelper helper) {
        ServerPlayer p = player(helper, 10_000);
        InvestMarket market = InvestService.market(helper.getLevel().getServer());
        testListing(market, "gt_book");
        // Vysoko nad ostatnými testami: tabuľa široká 5 blokov by sa inak dotkla tabule alebo stavby susedného testu a rozpadla sa.
        BlockPos pos = helper.absolutePos(new BlockPos(3, 150, 1));
        ExchangeBlock.placeAt(helper.getLevel(), ExchangeContent.EXCHANGE.get(), pos, Direction.NORTH);
        for (int part = 0; part < 15; part++) {
            var state = helper.getLevel().getBlockState(ExchangeBlock.partPos(pos, Direction.NORTH, part));
            helper.assertTrue(state.is(ExchangeContent.EXCHANGE.get()) && state.getValue(ExchangeBlock.PART) == part, "Tabuli chýba časť " + part);
        }
        BlockPos center = ExchangeBlock.partPos(pos, Direction.NORTH, ExchangeBlock.CENTER);
        helper.assertTrue(helper.getLevel().getBlockEntity(center) instanceof sk.realms.economy.content.ExchangeBlockEntity, "Tabuľa nemá údaje o kurzoch");
        if (helper.getLevel().getBlockEntity(center) instanceof sk.realms.economy.content.ExchangeBlockEntity board) {
            board.refresh(helper.getLevel());
            helper.assertTrue(board.data().rows.stream().anyMatch(r -> r.name().equals("gt_book") && r.price() == 2_000), "Kurz nie je na tabuli");
        }
        helper.getLevel().destroyBlock(ExchangeBlock.partPos(pos, Direction.NORTH, 14), false);
        helper.assertTrue(helper.getLevel().getBlockState(pos).isAir(), "Po rozbití časti ostala tabuľa stáť");

        ExchangeMenu book = ExchangeMenu.remote(1, p.getInventory());
        helper.assertTrue(!book.stillValid(p), "Okno knihy funguje bez knihy");
        p.getInventory().add(new net.minecraft.world.item.ItemStack(ExchangeContent.BROKER_BOOK.get()));
        long before = EconomyService.account(p).balance();
        ok(helper, book, p, ExchangeRequest.BUY, "gt_book", 10);
        helper.assertTrue(EconomyService.account(p).balance() == before, "Pokyn nemá hneď brať peniaze");
        var mine = market.orders.stream().filter(o -> o.listing.equals("gt_book")).toList();
        helper.assertTrue(mine.size() == 1 && mine.getFirst().pending(), "Pokyn nečaká na nový deň");
        ok(helper, book, p, ExchangeRequest.CANCEL_ORDER, "", mine.getFirst().id);
        book.handle(p, new ExchangeRequest(1, ExchangeRequest.LIST, "gt_book", "", 0, 100));
        helper.assertTrue(!book.lastOutcome().ok(), "Vstup na burzu má ísť len pri tabuli");
        market.listings.remove("gt_book");
        market.marketOutlay.remove("gt_book");
        helper.succeed();
    }

    static void trade(GameTestHelper helper) {
        ServerPlayer p = player(helper, 10_000);
        InvestMarket market = InvestService.market(helper.getLevel().getServer());
        testListing(market, "gt_trade");
        market.funds.computeIfAbsent("city_money", id -> new sk.realms.economy.invest.Fund(id, "", sk.realms.economy.invest.FundType.MONEY));
        ExchangeMenu menu = open(helper, p);
        long before = EconomyService.account(p).balance();
        ok(helper, menu, p, ExchangeRequest.BUY, "gt_trade", 10);
        helper.assertTrue(EconomyService.account(p).balance() == before - 202, "Nákup 10 akcií po 20 € + 1 % má stáť 202 €");
        ok(helper, menu, p, ExchangeRequest.SELL, "gt_trade", 10);
        helper.assertTrue(EconomyService.account(p).balance() == before - 4, "Predaj má vrátiť 198 €");
        menu.handle(p, new ExchangeRequest(1, ExchangeRequest.SELL, "gt_trade", "", 0, 1));
        helper.assertTrue(!menu.lastOutcome().ok(), "Predali sa akcie, ktoré hráč nemá");
        ok(helper, menu, p, ExchangeRequest.INVEST, "city_money", 1_000);
        ok(helper, menu, p, ExchangeRequest.REDEEM, "city_money", 0);
        helper.assertTrue(EconomyService.account(p).balance() == before - 14, "Fond mal vziať len vstupný poplatok 10 €");
        market.listings.remove("gt_trade");
        market.marketOutlay.remove("gt_trade");
        helper.assertTrue(state(helper).ledger().checksum() == 0, "Účtovná kniha nesedí");
        helper.succeed();
    }

    static void listing(GameTestHelper helper) {
        ServerPlayer p = player(helper, 600_000);
        EconomyState state = state(helper);
        CompanyRegistry reg = state.companies();
        reg.setRules(EconomyConfig.companyRules());
        InvestMarket market = InvestService.market(helper.getLevel().getServer());
        String account = EconomyService.account(p).id();
        long day = EconomyService.day(helper.getLevel().getServer());
        CompanyResult r = reg.found(new FoundingRequest("Tehelňa GT", CompanyType.CONSTRUCTION, LegalForm.SOLE_TRADER, OwnerKind.PLAYER,
                p.getUUID().toString(), account, 1_000, "city", "city", "gt-listing"), day, 0);
        helper.assertTrue(r.ok(), "Založenie: " + r.refusal());
        String id = r.company().id();
        helper.assertTrue(InvestService.changeForm(p, id, LegalForm.LLC).ok(), "Živnosť → s.r.o. zlyhalo");
        helper.assertTrue(InvestService.changeForm(p, id, LegalForm.JOINT_STOCK).ok(), "s.r.o. → a.s. zlyhalo");
        helper.assertTrue(!InvestService.changeForm(p, id, LegalForm.SOLE_TRADER).ok(), "Späť na živnosť sa nesmie dať");
        helper.assertTrue(InvestService.raiseCapital(p, id, 75_000).ok(), "Zvýšenie imania zlyhalo");
        Company c = reg.company(id).orElseThrow();
        helper.assertTrue(c.form() == LegalForm.JOINT_STOCK && c.capital() == 150_000, "Forma alebo imanie: " + c.form() + " " + c.capital());

        ExchangeMenu menu = open(helper, p);
        menu.handle(p, new ExchangeRequest(1, ExchangeRequest.LIST, id, "", 0, 100));
        helper.assertTrue(!menu.lastOutcome().ok(), "Firma bez výkazov vstúpila na burzu");
        reg.book(id).profits.addAll(List.of(3_000L, -500L, 3_000L, 3_000L));
        ok(helper, menu, p, ExchangeRequest.LIST, id, 100);
        helper.assertTrue(reg.withdraw(id, account, 10, null, day, 0).refusal() == CompanyRefusal.LISTED, "Z firmy na burze sa dá vyberať");
        helper.assertTrue(market.listings.get(id).holders.get(account) == 900, "Zakladateľovi má ostať 900 akcií");
        long before = EconomyService.account(p).balance();
        ok(helper, menu, p, ExchangeRequest.DIVIDEND, id, 1_000);
        helper.assertTrue(EconomyService.account(p).balance() == before + 900, "Z dividendy 1 000 € patrí zakladateľovi 900 €");
        ok(helper, menu, p, ExchangeRequest.BUY, id, 100);
        ok(helper, menu, p, ExchangeRequest.DELIST, id, 0);
        helper.assertTrue(reg.close(id, account, day, 0).ok(), "Firma sa po stiahnutí nedá zatvoriť");
        helper.assertTrue(state.ledger().checksum() == 0, "Účtovná kniha nesedí");
        helper.succeed();
    }

    static void saveReload(GameTestHelper helper) {
        InvestMarket market = new InvestMarket();
        testListing(market, "gt_save");
        market.listings.get("gt_save").holders.put("player:x", 12L);
        market.lastDay = 42;
        var json = InvestSavedData.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, new InvestSavedData(market)).getOrThrow();
        InvestMarket back = InvestSavedData.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow().state();
        helper.assertTrue(back.lastDay == 42 && back.listings.get("gt_save").holders.get("player:x") == 12L, "Burza sa neuložila celá");
        InvestSavedData.get(helper.getLevel().getServer()).setDirty();
        helper.getLevel().getServer().getDataStorage().saveAndJoin();
        helper.succeed();
    }
}
