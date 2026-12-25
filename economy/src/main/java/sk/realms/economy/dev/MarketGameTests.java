package sk.realms.economy.dev;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.SavedDataStorage;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.content.NoticeBoardBlock;
import sk.realms.economy.content.TallBlock;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.MarketRules;
import sk.realms.economy.menu.BoardMenu;
import sk.realms.economy.menu.MarketMenu;
import sk.realms.economy.net.BoardSnapshot;
import sk.realms.economy.net.MarketRequest;
import sk.realms.economy.net.MarketSnapshot;
import sk.realms.economy.world.EconomySavedData;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.MarketService;

/**
 * GameTesty mestského trhu (míľnik 3): predaj z inventára, nákup do skladu, vyzdvihnutie, objednávky medzi hráčmi,
 * trhový stánok a nástenka ako dvojbloky, denná dávka so sadzbou CB a uloženie. Každý test končí kontrolou knihy a zábezpek.
 */
public final class MarketGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, RealmsEconomy.MODID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CITY =
            TESTS.register("market_city_trade", () -> MarketGameTests::cityTrade);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOOK =
            TESTS.register("market_order_book", () -> MarketGameTests::orderBook);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STALL =
            TESTS.register("market_stall_menu", () -> MarketGameTests::stallMenu);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DAILY =
            TESTS.register("market_daily_and_rate", () -> MarketGameTests::dailyAndRate);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SAVE =
            TESTS.register("market_save_reload", () -> MarketGameTests::saveReload);

    private MarketGameTests() {
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        player.setPos(origin.getX() + 0.5, origin.getY() + 1, origin.getZ() + 0.5);
        return player;
    }

    private static EconomyState state(GameTestHelper helper) {
        return EconomyService.state(helper.getLevel().getServer());
    }

    private static void assertConsistent(GameTestHelper helper) {
        EconomyState s = state(helper);
        helper.assertTrue(s.ledger().checksum() == 0, "Účtovná kniha nesedí (súčet ≠ 0)");
        helper.assertTrue(s.market().escrowOwed() == s.ledger().balance(CityMarket.ESCROW), "Zábezpeky trhoviska nesedia");
    }

    private static int index(String id) {
        return MarketService.rules().indexOf(id);
    }

    private static long count(ServerPlayer p, Item item) {
        return MarketService.countInInventory(p, item);
    }

    /** Skoršie testy posúvajú dni a náhodné udalosti (sucho, nová žila) menia zásoby; tu ide o obchod pri bežnej zásobe. */
    private static void usualStock(CityMarket market, String... goods) {
        for (String good : goods) market.moveCityStock(good, MarketService.rules().good(good).targetStock() - market.stockOf(good));
    }

    /** Predaj mestu z inventára, nákup od mesta do skladu, vyzdvihnutie; tovar s vlastným menom sa nepredá. */
    static void cityTrade(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        String owner = player.getUUID().toString();
        CityMarket market = state(helper).market();
        usualStock(market, "minecraft:iron_ingot", "minecraft:wheat");
        long before = EconomyService.account(player).balance();
        player.getInventory().add(new ItemStack(Items.IRON_INGOT, 20));
        EconomyService.Outcome sold = MarketService.sell(player, index("minecraft:iron_ingot"), 20, 0);
        helper.assertTrue(sold.ok() && sold.units() == 20, "Predaj mestu zlyhal: " + sold.messageKey());
        helper.assertTrue(count(player, Items.IRON_INGOT) == 0, "Železo ostalo v inventári");
        helper.assertTrue(EconomyService.account(player).balance() == before + sold.amount() && sold.amount() > 0, "Peniaze za predaj nesedia");
        helper.assertTrue(!MarketService.sell(player, index("minecraft:iron_ingot"), 1, 0).ok(), "Predal sa tovar, ktorý hráč nemá");

        // Tovar s vlastným menom (napr. z ručne pomenovaného stacku) nie je bežný tovar trhu.
        ItemStack named = new ItemStack(Items.COAL, 5);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Čarovné uhlie"));
        player.getInventory().add(named);
        helper.assertTrue(!MarketService.sell(player, index("minecraft:coal"), 5, 0).ok(), "Predalo sa pomenované uhlie");

        EconomyService.Outcome bought = MarketService.buy(player, index("minecraft:wheat"), 32, 0);
        helper.assertTrue(bought.ok() && bought.units() == 32, "Nákup od mesta zlyhal: " + bought.messageKey());
        helper.assertTrue(market.warehouseOf(owner, "minecraft:wheat") == 32, "Kúpený tovar nie je v sklade");
        helper.assertTrue(count(player, Items.WHEAT) == 0, "Kúpený tovar nemá ísť rovno do inventára");
        EconomyService.Outcome collected = MarketService.collect(player, index("minecraft:wheat"));
        helper.assertTrue(collected.ok() && count(player, Items.WHEAT) == 32 && market.warehouseOf(owner, "minecraft:wheat") == 0,
                "Vyzdvihnutie zo skladu nesedí");
        assertConsistent(helper);
        helper.succeed();
    }

    /** Dvaja hráči: ponuka tovaru za cenu, nákup od hráča (lacnejší než mesto), poplatok mestu, zrušenie zvyšku. */
    static void orderBook(GameTestHelper helper) {
        ServerPlayer seller = player(helper);
        ServerPlayer buyer = player(helper);
        CityMarket market = state(helper).market();
        MarketRules rules = MarketService.rules();
        String iron = "minecraft:iron_ingot";
        usualStock(market, iron);
        long price = (market.bid(iron, rules) + market.ask(iron, rules)) / 2;
        seller.getInventory().add(new ItemStack(Items.IRON_INGOT, 10));
        EconomyService.Outcome placed = MarketService.order(seller, index(iron), CityMarket.Side.SELL, 10, price);
        helper.assertTrue(placed.ok() && market.ordersOf(seller.getUUID().toString()).size() == 1, "Ponuka tovaru sa nezapísala");
        helper.assertTrue(count(seller, Items.IRON_INGOT) == 0, "Ponúknutý tovar ostal v inventári");

        helper.assertTrue(!MarketService.sell(buyer, index(iron), 0, 0).ok(), "Predaj 0 kusov prešiel");
        buyer.getInventory().add(new ItemStack(Items.DIAMOND, 16));
        EconomyService.sell(buyer, new ItemStack(Items.DIAMOND, 16));
        long sellerBefore = EconomyService.account(seller).balance();
        long treasuryBefore = state(helper).ledger().balance(CityMarket.TREASURY);
        long stock = market.stockOf(iron);
        EconomyService.Outcome bought = MarketService.buy(buyer, index(iron), 6, 0);
        helper.assertTrue(bought.ok() && bought.units() == 6, "Nákup od hráča zlyhal: " + bought.messageKey());
        helper.assertTrue(market.stockOf(iron) == stock, "Kúpilo sa od mesta namiesto lacnejšej ponuky hráča");
        long fee = rules.fee(bought.amount());
        helper.assertTrue(EconomyService.account(seller).balance() == sellerBefore + bought.amount() - fee, "Predávajúci nedostal cenu bez poplatku");
        helper.assertTrue(state(helper).ledger().balance(CityMarket.TREASURY) == treasuryBefore + fee, "Poplatok nešiel mestu");

        long orderId = market.ordersOf(seller.getUUID().toString()).getFirst().id();
        helper.assertTrue(MarketService.cancel(seller, orderId).ok(), "Zrušenie zlyhalo");
        helper.assertTrue(market.warehouseOf(seller.getUUID().toString(), iron) == 4, "Zvyšok ponuky sa nevrátil do skladu");
        helper.assertTrue(!MarketService.cancel(buyer, orderId).ok(), "Cudzí hráč zrušil objednávku");
        assertConsistent(helper);
        helper.succeed();
    }

    /** Trhový stánok a nástenka sú dvojbloky; menu stánku vyberá tovar, obchoduje cez požiadavku a vyzdvihne tovar. */
    static void stallMenu(GameTestHelper helper) {
        BlockPos stall = BlockPos.ZERO;
        BlockPos board = new BlockPos(2, 0, 0);
        TallBlock.placeAt(helper.getLevel(), EconomyContent.MARKET_STALL.get(), helper.absolutePos(stall), Direction.SOUTH);
        NoticeBoardBlock.placeAt(helper.getLevel(), EconomyContent.NOTICE_BOARD.get(), helper.absolutePos(board), Direction.SOUTH);
        helper.assertTrue(helper.getBlockState(stall.above()).getValue(TallBlock.HALF) == DoubleBlockHalf.UPPER, "Vrch stánku chýba");
        for (int part = 0; part < 9; part++) {
            BlockPos p = NoticeBoardBlock.partPos(helper.absolutePos(board), Direction.SOUTH, part);
            helper.assertTrue(helper.getLevel().getBlockState(p).is(EconomyContent.NOTICE_BOARD.get())
                    && helper.getLevel().getBlockState(p).getValue(NoticeBoardBlock.PART) == part, "Nástenke chýba časť " + part);
        }
        BoardMenu topMenu = new BoardMenu(2, player(helper).getInventory(), ContainerLevelAccess.create(helper.getLevel(),
                NoticeBoardBlock.originOf(NoticeBoardBlock.partPos(helper.absolutePos(board), Direction.SOUTH, 8),
                        helper.getLevel().getBlockState(NoticeBoardBlock.partPos(helper.absolutePos(board), Direction.SOUTH, 8)))));
        helper.assertTrue(topMenu.stillValid(player(helper)), "Nástenka z hornej časti neotvorí menu");
        ServerPlayer player = player(helper);
        MarketMenu menu = new MarketMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(stall.above())));
        helper.assertTrue(menu.stillValid(player), "Menu stánku z hornej polovice nie je platné");
        // Skoršie testy posúvajú dni a udalosti na trhu vedia chlieb vypredať; tu ide o menu pri bežnej zásobe.
        CityMarket market = state(helper).market();
        market.moveCityStock("minecraft:bread", MarketService.rules().good("minecraft:bread").targetStock() - market.stockOf("minecraft:bread"));
        int bread = index("minecraft:bread");
        helper.assertTrue(menu.clickMenuButton(player, MarketMenu.BUTTON_SELECT + bread) && menu.selected() == bread, "Výber tovaru zlyhal");
        EconomyService.sell(player, new ItemStack(Items.DIAMOND, 8));
        helper.assertTrue(menu.request(player, new MarketRequest(1, MarketRequest.BUY, 5, 0)) && menu.lastOutcome().ok(), "Nákup cez menu zlyhal");
        MarketSnapshot snap = menu.buildSnapshot(player);
        helper.assertTrue(snap.goods().get(bread).stored() == 5 && snap.selected() == bread, "Snímka trhoviska nesedí");
        menu.clickMenuButton(player, MarketMenu.BUTTON_COLLECT);
        helper.assertTrue(count(player, Items.BREAD) == 5, "Vyzdvihnutie cez menu zlyhalo");
        // Neplatná požiadavka (záporná cena) sa odmietne bez zmeny.
        helper.assertTrue(!menu.request(player, new MarketRequest(1, MarketRequest.BUY, 5, -1)), "Neplatná požiadavka prešla");

        BoardMenu boardMenu = new BoardMenu(2, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(board)));
        helper.assertTrue(boardMenu.stillValid(player), "Menu nástenky nie je platné");
        BoardSnapshot bs = boardMenu.buildSnapshot(player);
        helper.assertTrue(bs.goods().size() == MarketService.rules().goods().size() && bs.history().size() == bs.goods().size(), "Cenník nástenky nesedí");

        helper.destroyBlock(stall.above());
        helper.assertBlockNotPresent(EconomyContent.MARKET_STALL.get(), stall);
        int dropped = 0;
        for (ItemEntity item : helper.getEntities(EntityType.ITEM)) if (item.getItem().is(EconomyContent.MARKET_STALL_ITEM.get())) dropped += item.getItem().getCount();
        helper.assertTrue(dropped <= 1, "Stánok padol viackrát: " + dropped);
        assertConsistent(helper);
        helper.succeed();
    }

    /** Denná dávka: história cien, spotreba, vypršanie objednávok; raz za obdobie rozhodnutie CB o sadzbe na nástenke. */
    static void dailyAndRate(GameTestHelper helper) {
        EconomyState state = state(helper);
        long start = state.lastProcessedDay();
        int period = EconomyConfig.periodDays();
        int decisions = state.centralBank().rateHistory().size();
        for (long d = start + 1; d <= start + period; d++) {
            state.advanceTo(d, period, EconomyConfig.bankRules(), EconomyConfig.marketRules(), EconomyConfig.rateRules());
        }
        helper.assertTrue(state.market().history("minecraft:wheat").size() >= period, "História cien sa nezapísala");
        helper.assertTrue(state.centralBank().rateHistory().size() == decisions + 1, "CB nerozhodla o sadzbe za obdobie");
        helper.assertTrue(!state.events().recent(20, e -> e.type().equals("market_daily")).isEmpty(), "Chýba denný cenník");
        assertConsistent(helper);
        helper.succeed();
    }

    /** Uloženie a nové načítanie: zásoby, objednávky, sklad a história ostanú. */
    static void saveReload(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        EconomyService.sell(player, new ItemStack(Items.DIAMOND, 16));
        MarketService.buy(player, index("minecraft:coal"), 10, 0);
        MarketRules rules = MarketService.rules();
        String wheat = "minecraft:wheat";
        MarketService.order(player, index(wheat), CityMarket.Side.BUY, 12, state(helper).market().bid(wheat, rules) + 1);
        CityMarket live = state(helper).market();
        String owner = player.getUUID().toString();
        MinecraftServer server = helper.getLevel().getServer();
        EconomySavedData.get(server).setDirty();
        server.getDataStorage().saveAndJoin();
        try (SavedDataStorage fresh = new SavedDataStorage(server.getWorldPath(LevelResource.DATA), server.getFixerUpper(), server.registryAccess())) {
            EconomySavedData loaded = fresh.get(EconomySavedData.TYPE);
            helper.assertTrue(loaded != null, "Dáta sa neuložili");
            CityMarket m = loaded.state().market();
            helper.assertTrue(m.stock().equals(live.stock()), "Zásoby po načítaní nesedia");
            helper.assertTrue(m.warehouseOf(owner).equals(live.warehouseOf(owner)), "Sklad po načítaní nesedí");
            helper.assertTrue(m.ordersOf(owner).size() == live.ordersOf(owner).size() && m.escrowOwed() == live.escrowOwed(), "Objednávky po načítaní nesedia");
            helper.assertTrue(m.history(wheat).equals(live.history(wheat)), "História po načítaní nesedí");
            helper.assertTrue(m.nextOrderId() == live.nextOrderId(), "Číslovanie objednávok nesedí");
            helper.assertTrue(loaded.state().ledger().checksum() == 0, "Načítaná kniha nesedí");
        } catch (Exception e) {
            helper.fail("Načítanie zlyhalo: " + e);
            return;
        }
        assertConsistent(helper);
        helper.succeed();
    }
}
