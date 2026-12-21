package sk.realms.economy.dev;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.SavedDataStorage;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxResult;
import sk.realms.economy.menu.CounterMenu;
import sk.realms.economy.world.EconomySavedData;
import sk.realms.economy.world.EconomyService;

/**
 * GameTesty peňazí v serverovom svete (survival logika cez reálne predmety a menu).
 * Každý test končí kontrolou invariantu „súčet účtovnej knihy = 0“.
 */
public final class EconomyGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, RealmsEconomy.MODID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUYBACK_WITHDRAW_DEPOSIT =
            TESTS.register("economy_buyback_withdraw_deposit", () -> EconomyGameTests::buybackWithdrawDeposit);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FAILED_TRANSACTIONS =
            TESTS.register("economy_failed_transactions", () -> EconomyGameTests::failedTransactions);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COUNTERFEIT_REJECTED =
            TESTS.register("economy_counterfeit_rejected", () -> EconomyGameTests::counterfeitRejected);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COUNTER_MENU =
            TESTS.register("economy_counter_menu", () -> EconomyGameTests::counterMenu);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SAVE_RELOAD =
            TESTS.register("economy_save_reload", () -> EconomyGameTests::saveReload);

    private EconomyGameTests() {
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

    private static void assertBalanced(GameTestHelper helper) {
        helper.assertTrue(state(helper).ledger().checksum() == 0, "Účtovná kniha nesedí (súčet ≠ 0)");
    }

    private static int count(ServerPlayer player, net.minecraft.world.item.Item item) {
        int n = 0;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) if (stack.is(item)) n += stack.getCount();
        return n;
    }

    /** Výkup 10 diamantov → zostatok; výber 57 € → bankovky 5×10 + 7×1; vklad bankoviek → pôvodný zostatok. */
    static void buybackWithdrawDeposit(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        long supplyBefore = state(helper).ledger().moneySupply();
        ItemStack diamonds = new ItemStack(Items.DIAMOND, 10);
        EconomyService.Outcome sold = EconomyService.sell(player, diamonds);
        helper.assertTrue(sold.ok() && sold.units() == 10, "Výkup diamantov zlyhal: " + sold.messageKey());
        helper.assertTrue(diamonds.isEmpty(), "Vykúpené diamanty ostali hráčovi");
        Account account = EconomyService.account(player);
        helper.assertTrue(account.balance() == sold.amount() && sold.amount() > 0, "Zostatok po výkupe nesedí");
        helper.assertTrue(state(helper).ledger().moneySupply() == supplyBefore + sold.amount(), "Výkup nevytvoril presne vyplatené peniaze");

        EconomyService.Outcome withdrawn = EconomyService.withdraw(player, 57);
        helper.assertTrue(withdrawn.ok(), "Výber zlyhal");
        helper.assertTrue(count(player, EconomyContent.BANKNOTE_10.get()) == 5 && count(player, EconomyContent.BANKNOTE_1.get()) == 7,
                "Nesprávne bankovky pri výbere 57 €");
        helper.assertTrue(account.balance() == sold.amount() - 57, "Zostatok po výbere nesedí");

        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (stack.getItem() instanceof sk.realms.economy.content.BanknoteItem) {
                helper.assertTrue(EconomyService.depositCoins(player, stack).ok(), "Vklad mincí zlyhal");
            }
        }
        helper.assertTrue(account.balance() == sold.amount(), "Zostatok po vklade nesedí");
        helper.assertTrue(count(player, EconomyContent.BANKNOTE_10.get()) == 0, "Mince po vklade nezanikli");
        helper.assertTrue(state(helper).ledger().moneySupply() == supplyBefore + sold.amount(), "Výber/vklad zmenil množstvo peňazí");
        assertBalanced(helper);
        helper.succeed();
    }

    /** Neúspešné operácie nič nezmenia: výber nad zostatok, nevykupovaná surovina, vyčerpaný limit. */
    static void failedTransactions(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Account account = EconomyService.account(player);
        long journal = state(helper).ledger().nextTxId();

        EconomyService.Outcome tooMuch = EconomyService.withdraw(player, 1);
        helper.assertTrue(!tooMuch.ok() && tooMuch.messageKey().equals(TxResult.Reject.INSUFFICIENT_FUNDS.translationKey()),
                "Výber z prázdneho účtu nebol odmietnutý");
        helper.assertTrue(count(player, EconomyContent.BANKNOTE_1.get()) == 0, "Pri odmietnutom výbere vznikli mince");

        ItemStack iron = new ItemStack(Items.IRON_INGOT, 5);
        helper.assertTrue(!EconomyService.sell(player, iron).ok() && iron.getCount() == 5, "CB vykúpila železo");
        ItemStack lapis = new ItemStack(Items.LAPIS_LAZULI, 5);
        helper.assertTrue(!EconomyService.sell(player, lapis).ok() && lapis.getCount() == 5, "CB vykúpila lapis");
        helper.assertTrue(!CounterMenu.accepts(lapis), "Slot pokladne prijíma lapis");
        ItemStack gold = new ItemStack(Items.GOLD_INGOT, 5);
        helper.assertTrue(!EconomyService.sell(player, gold).ok() && gold.getCount() == 5, "CB vykúpila zlato");
        helper.assertTrue(state(helper).ledger().nextTxId() == journal, "Odmietnuté operácie zapísali transakciu");

        // Limit za 7 dní: predvolene 32 diamantov; z 40 sa vykúpi 32, zvyšok ostane hráčovi.
        ItemStack diamonds = new ItemStack(Items.DIAMOND, 40);
        EconomyService.Outcome first = EconomyService.sell(player, diamonds);
        helper.assertTrue(first.ok() && first.units() == 32 && diamonds.getCount() == 8, "Limit výkupu neplatí: " + first.units());
        long balance = account.balance();
        EconomyService.Outcome second = EconomyService.sell(player, diamonds);
        helper.assertTrue(!second.ok() && diamonds.getCount() == 8 && account.balance() == balance, "Výkup nad limit prešiel");
        helper.assertTrue(first.amount() < 32L * EconomyService.ruleFor(diamonds).basePrice(), "Cena s ďalšími kusmi neklesá");
        assertBalanced(helper);
        helper.succeed();
    }

    /** Mince, ktoré CB nevydala (duplikát, /give), sa nedajú vložiť nad hotovosť v obehu. */
    static void counterfeitRejected(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Account account = EconomyService.account(player);
        long cash = state(helper).ledger().cashInCirculation();
        long extraGold = cash / 100 + 5;
        ItemStack fake = new ItemStack(EconomyContent.BANKNOTE_100.get(), (int) Math.min(64, extraGold));
        if (fake.getCount() * 100L <= cash) {
            helper.fail("Test potrebuje viac falošných mincí, než je hotovosti v obehu");
            return;
        }
        EconomyService.Outcome result = EconomyService.depositCoins(player, fake);
        helper.assertTrue(!result.ok() && result.messageKey().equals(TxResult.Reject.CASH_NOT_ISSUED.translationKey()), "Falošné mince prijaté");
        helper.assertTrue(!fake.isEmpty() && account.balance() == 0, "Pri odmietnutí sa zmenil stav");
        helper.assertTrue(state(helper).events().recent(5, e -> e.type().equals("cash_rejected")).size() > 0, "Pokus nebol zaevidovaný");
        assertBalanced(helper);
        helper.succeed();
    }

    /** Pokladňa CB ako blok: menu, tlačidlá na serveri, vrátenie predmetov pri zatvorení, ochrana pred dvojklikom. */
    static void counterMenu(GameTestHelper helper) {
        BlockPos rel = BlockPos.ZERO;
        helper.setBlock(rel, EconomyContent.CENTRAL_BANK_COUNTER.get());
        ServerPlayer player = player(helper);
        CounterMenu menu = new CounterMenu(1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(rel)));
        helper.assertTrue(menu.stillValid(player), "Menu nie je platné pri pokladni");
        // Mince zo starých svetov sa načítajú ako bankovky rovnakej hodnoty (alias v registri).
        for (String[] alias : new String[][] {{"copper_coin", "banknote_1"}, {"silver_coin", "banknote_10"}, {"gold_coin", "banknote_100"}}) {
            var oldItem = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(sk.realms.economy.RealmsEconomy.MODID, alias[0]));
            helper.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(oldItem).getPath().equals(alias[1]), "Minca " + alias[0] + " sa nezmenila na bankovku");
        }

        menu.getSlot(0).set(new ItemStack(Items.EMERALD, 4));
        helper.assertTrue(menu.buildSnapshot(player).inputKind() == sk.realms.economy.net.CounterSnapshot.INPUT_SELL, "Ponuka na smaragdy chýba");
        helper.assertTrue(menu.clickMenuButton(player, CounterMenu.BUTTON_INPUT), "Tlačidlo výkupu nefungovalo");
        Account account = EconomyService.account(player);
        long afterSell = account.balance();
        helper.assertTrue(afterSell > 0 && menu.getSlot(0).getItem().isEmpty(), "Výkup cez menu zlyhal");
        // Dvojklik: druhé stlačenie s prázdnym slotom nič nepripíše.
        menu.clickMenuButton(player, CounterMenu.BUTTON_INPUT);
        helper.assertTrue(account.balance() == afterSell, "Dvojklik pripísal peniaze dvakrát");

        // Od míľnika 2 pokladňa CB hotovosť nevydáva ani neprijíma (je v Mestskej banke).
        helper.assertTrue(!menu.clickMenuButton(player, 2) && account.balance() == afterSell, "Pokladňa CB vydala hotovosť");
        helper.assertTrue(!CounterMenu.accepts(new ItemStack(EconomyContent.BANKNOTE_10.get())), "Pokladňa CB prijíma mince");

        // Predmet ponechaný v slote sa pri zatvorení vráti hráčovi.
        menu.getSlot(0).set(new ItemStack(Items.EMERALD, 3));
        menu.removed(player);
        helper.assertTrue(count(player, Items.EMERALD) == 3, "Predmet zo slotu sa nevrátil");

        // Mimo dosahu bloku menu neplatí a akcie sa nevykonajú.
        player.setPos(player.getX() + 50, player.getY(), player.getZ());
        long before = account.balance();
        helper.assertTrue(!menu.stillValid(player) && !menu.clickMenuButton(player, 1) && account.balance() == before, "Akcia mimo dosahu prešla");
        assertBalanced(helper);
        helper.succeed();
    }

    /** Uloženie na disk a nové načítanie: rovnaké zostatky, história, udalosti a počítadlá CB. */
    static void saveReload(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        EconomyService.sell(player, new ItemStack(Items.DIAMOND, 3));
        EconomyService.withdraw(player, 25);
        MinecraftServer server = helper.getLevel().getServer();
        EconomyState live = state(helper);
        Account account = EconomyService.account(player);

        EconomySavedData.get(server).setDirty();
        server.getDataStorage().saveAndJoin();
        try (SavedDataStorage fresh = new SavedDataStorage(server.getWorldPath(LevelResource.DATA), server.getFixerUpper(), server.registryAccess())) {
            EconomySavedData loaded = fresh.get(EconomySavedData.TYPE);
            helper.assertTrue(loaded != null, "Ekonomické dáta sa neuložili na disk");
            EconomyState reloaded = loaded.state();
            Ledger a = live.ledger();
            Ledger b = reloaded.ledger();
            helper.assertTrue(b.balance(account.id()) == account.balance(), "Zostatok hráča po načítaní nesedí");
            helper.assertTrue(b.moneySupply() == a.moneySupply() && b.cashInCirculation() == a.cashInCirculation(), "Množstvo peňazí po načítaní nesedí");
            helper.assertTrue(b.accounts().size() == a.accounts().size(), "Počet účtov po načítaní nesedí");
            helper.assertTrue(b.journal().size() == a.journal().size() && b.nextTxId() == a.nextTxId(), "História transakcií po načítaní nesedí");
            helper.assertTrue(b.statement(account.id(), 10).equals(a.statement(account.id(), 10)), "Výpis po načítaní nesedí");
            helper.assertTrue(reloaded.events().all().equals(live.events().all()), "Denník udalostí po načítaní nesedí");
            helper.assertTrue(reloaded.centralBank().soldInWindow().equals(live.centralBank().soldInWindow()), "Limity výkupu po načítaní nesedia");
            helper.assertTrue(b.checksum() == 0, "Načítaná kniha nesedí");
        } catch (Exception e) {
            helper.fail("Načítanie zlyhalo: " + e);
            return;
        }
        assertBalanced(helper);
        helper.succeed();
    }
}
