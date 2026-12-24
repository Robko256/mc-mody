package sk.realms.economy.dev;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import sk.realms.economy.net.AmountRequest;
import sk.realms.economy.content.AtmBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.entity.EntityType;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.SavedDataStorage;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.content.CardColor;
import sk.realms.economy.content.CardData;
import sk.realms.economy.content.BanknoteItem;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.content.PaymentTerminalBlockEntity;
import sk.realms.economy.content.TerminalData;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.CommercialBank;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.menu.BankMenu;
import sk.realms.economy.menu.TerminalMenu;
import sk.realms.economy.world.EconomySavedData;
import sk.realms.economy.world.EconomyService;

/**
 * GameTesty Mestskej banky (míľnik 2): prepážka, bankomat, karta, terminál a uloženie. Survival logika cez reálne
 * bloky, menu a predmety; každý test končí kontrolou „súčet účtovnej knihy = 0“.
 */
public final class BankGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, RealmsEconomy.MODID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BRANCH =
            TESTS.register("bank_branch_counter", () -> BankGameTests::branchCounter);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ATM =
            TESTS.register("bank_atm_card", () -> BankGameTests::atmCard);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TERMINAL =
            TESTS.register("bank_terminal_payment", () -> BankGameTests::terminalPayment);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CREDIT =
            TESTS.register("bank_credit_card", () -> BankGameTests::creditCard);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TYPED =
            TESTS.register("bank_typed_amounts", () -> BankGameTests::typedAmounts);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ATM_BLOCK =
            TESTS.register("bank_atm_two_blocks", () -> BankGameTests::atmTwoBlocks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SAVE =
            TESTS.register("bank_save_reload", () -> BankGameTests::saveReload);

    private BankGameTests() {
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

    private static long coins(ServerPlayer player) {
        long sum = 0;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) sum += EconomyService.cashValue(stack);
        return sum;
    }

    private static void clearCoins(ServerPlayer player) {
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) if (stack.getItem() instanceof BanknoteItem) stack.setCount(0);
    }

    private static ItemStack cardStack(ServerPlayer player) {
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) if (stack.is(EconomyContent.PAYMENT_CARD.get())) return stack;
        return ItemStack.EMPTY;
    }

    /** Peniaze na účet výkupom (jediná cesta vzniku peňazí v survivale). */
    private static void earn(ServerPlayer player, int diamonds) {
        EconomyService.sell(player, new ItemStack(Items.DIAMOND, diamonds));
    }

    private static BankMenu menu(GameTestHelper helper, ServerPlayer player, BankMenu.Mode mode, BlockPos rel) {
        if (mode == BankMenu.Mode.ATM) AtmBlock.placeAt(helper.getLevel(), helper.absolutePos(rel), Direction.NORTH);
        else helper.setBlock(rel, EconomyContent.BANK_COUNTER.get());
        return new BankMenu(mode, 1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(rel)));
    }

    /** Prepážka: bez hotovosti, karta s výberom farby, terminál za poplatok, veľký výber len s ohlásením. */
    static void branchCounter(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BankMenu menu = menu(helper, player, BankMenu.Mode.BRANCH, BlockPos.ZERO);
        helper.assertTrue(menu.stillValid(player), "Menu prepážky nie je platné");
        earn(player, 10);
        Account account = EconomyService.account(player);
        long start = account.balance();
        CommercialBank bank = state(helper).cityBank();
        long vault = bank.vaultCash();

        // Hotovosť je len v bankomate: prepážka nevydá ani neprijme mince (tlačidlo, napísaná suma ani slot).
        helper.assertTrue(!menu.clickMenuButton(player, 3) && !menu.typedAction(player, AmountRequest.WITHDRAW, 50)
                && !menu.typedAction(player, AmountRequest.DEPOSIT, 1) && coins(player) == 0 && account.balance() == start && bank.vaultCash() == vault,
                "Prepážka pracovala s hotovosťou");
        helper.assertTrue(!menu.getSlot(0).mayPlace(new ItemStack(EconomyContent.BANKNOTE_100.get())), "Slot prepážky prijal mince");

        // Karta a terminál: poplatky idú banke, predmety sú kópie záznamov.
        // Farba karty: hráč si ju vyberie pred vydaním a neskôr ju zadarmo zmení.
        menu.clickMenuButton(player, BankMenu.BUTTON_COLOR + CardColor.BLUE.ordinal());
        helper.assertTrue(menu.clickMenuButton(player, BankMenu.BUTTON_CARD), "Vydanie karty zlyhalo");
        helper.assertTrue(count(player, EconomyContent.PAYMENT_CARD.get()) == 1, "Karta nebola vydaná");
        helper.assertTrue("blue".equals(cardStack(player).get(EconomyContent.CARD_DATA.get()).color()), "Karta nemá vybranú farbu");
        long afterCard = account.balance();
        menu.clickMenuButton(player, BankMenu.BUTTON_COLOR + CardColor.BURGUNDY.ordinal());
        ItemStack card = cardStack(player);
        helper.assertTrue("burgundy".equals(card.get(EconomyContent.CARD_DATA.get()).color())
                && "burgundy".equals(card.get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA).getString(0))
                && account.balance() == afterCard, "Prefarbenie karty nesedí");
        helper.assertTrue(menu.clickMenuButton(player, BankMenu.BUTTON_TERMINAL), "Vydanie terminálu zlyhalo");
        helper.assertTrue(count(player, EconomyContent.PAYMENT_TERMINAL_ITEM.get()) == 1, "Terminál nebol vydaný");
        long fees = EconomyConfigView.cardFee() + EconomyConfigView.terminalFee();
        helper.assertTrue(account.balance() == start - fees, "Poplatky za kartu a terminál nesedia");
        helper.assertTrue(menu.buildSnapshot(player).cardState() == sk.realms.economy.net.BankSnapshot.CARD_OK, "Prepážka nevidí platnú kartu");

        // Ohlásený výber: suma sa zablokuje, dnes nie je pripravená, zrušenie ju vráti.
        long before = account.balance();
        if (before >= BankMenu.ORDER_AMOUNT) {
            helper.assertTrue(menu.clickMenuButton(player, BankMenu.BUTTON_ORDER), "Ohlásenie výberu zlyhalo");
            helper.assertTrue(account.balance() == before - BankMenu.ORDER_AMOUNT, "Ohlásená suma nebola zablokovaná");
            menu.clickMenuButton(player, BankMenu.BUTTON_COLLECT);
            helper.assertTrue(coins(player) == 0, "Ohlásené mince boli vydané hneď");
            menu.clickMenuButton(player, BankMenu.BUTTON_CANCEL);
            helper.assertTrue(account.balance() == before, "Zrušenie nevrátilo peniaze");
        }
        // Bez peňazí: výber odmietnutý, nič nevznikne.
        ServerPlayer poor = player(helper);
        BankMenu poorMenu = new BankMenu(BankMenu.Mode.BRANCH, 2, poor.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(BlockPos.ZERO)));
        poorMenu.clickMenuButton(poor, 1);
        poorMenu.clickMenuButton(poor, BankMenu.BUTTON_CARD);
        helper.assertTrue(coins(poor) == 0 && count(poor, EconomyContent.PAYMENT_CARD.get()) == 0, "Hráč bez peňazí dostal mince alebo kartu");
        assertBalanced(helper);
        helper.succeed();
    }

    /** Bankomat: bez karty nič, s kartou výber do denného limitu, cudzia/stará karta neplatí. */
    static void atmCard(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BankMenu atm = menu(helper, player, BankMenu.Mode.ATM, BlockPos.ZERO);
        earn(player, 20);
        Account account = EconomyService.account(player);
        long start = account.balance();
        helper.assertTrue(atm.clickMenuButton(player, 4) && coins(player) == 0, "Bankomat vydal mince bez karty");

        helper.setBlock(new BlockPos(1, 0, 0), EconomyContent.BANK_COUNTER.get());
        BankMenu branch = new BankMenu(BankMenu.Mode.BRANCH, 2, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(1, 0, 0))));
        branch.clickMenuButton(player, BankMenu.BUTTON_CARD);
        ItemStack oldCard = ItemStack.EMPTY;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) if (stack.is(EconomyContent.PAYMENT_CARD.get())) oldCard = stack.copy();
        helper.assertTrue(!oldCard.isEmpty(), "Karta chýba");

        long limit = EconomyConfigView.atmLimit();
        int withdrawals = 0;
        while (atm.clickMenuButton(player, 4) && coins(player) > withdrawals * 100L) withdrawals++;
        helper.assertTrue(coins(player) == Math.min(limit, start - EconomyConfigView.cardFee()) / 100 * 100, "Denný limit bankomatu nesedí: " + coins(player));
        long afterAtm = account.balance();
        atm.clickMenuButton(player, 1);
        helper.assertTrue(account.balance() == afterAtm && coins(player) <= limit, "Bankomat prekročil denný limit");

        // Vklad do bankomatu s kartou.
        long cash = coins(player);
        clearCoins(player);
        atm.getSlot(0).set(new ItemStack(EconomyContent.BANKNOTE_100.get(), (int) (cash / 100)));
        helper.assertTrue(atm.clickMenuButton(player, BankMenu.BUTTON_DEPOSIT) && account.balance() == afterAtm + cash, "Vklad do bankomatu nesedí");

        // Nová karta zneplatní starú; cudzí hráč s kópiou karty nič nevyberie.
        branch.clickMenuButton(player, BankMenu.BUTTON_CARD);
        CardData old = oldCard.get(EconomyContent.CARD_DATA.get());
        helper.assertTrue(!state(helper).cityBank().cardValid(player.getUUID().toString(), old.number()), "Stará karta stále platí");
        ServerPlayer thief = player(helper);
        thief.getInventory().add(oldCard);
        BankMenu thiefAtm = new BankMenu(BankMenu.Mode.ATM, 3, thief.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(BlockPos.ZERO)));
        thiefAtm.clickMenuButton(thief, 1);
        helper.assertTrue(coins(thief) == 0, "Cudzia karta vybrala peniaze");
        assertBalanced(helper);
        helper.succeed();
    }

    /** Kreditná karta: zlatú vydá banka za vyšší poplatok, dá sa z nej čerpať a terminál si chýbajúce doplní z rámca; platinová chce známku. */
    static void creditCard(GameTestHelper helper) {
        ServerPlayer merchant = player(helper);
        ServerPlayer customer = player(helper);
        helper.setBlock(new BlockPos(1, 0, 0), EconomyContent.BANK_COUNTER.get());
        ContainerLevelAccess branchAccess = ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(1, 0, 0)));
        earn(merchant, 12);
        earn(customer, 10);
        new BankMenu(BankMenu.Mode.BRANCH, 1, merchant.getInventory(), branchAccess).clickMenuButton(merchant, BankMenu.BUTTON_TERMINAL);
        BankMenu menu = new BankMenu(BankMenu.Mode.BRANCH, 2, customer.getInventory(), branchAccess);
        Account cust = EconomyService.account(customer);
        long start = cust.balance();
        menu.clickMenuButton(customer, BankMenu.BUTTON_CARD);
        helper.assertTrue("green".equals(cardStack(customer).get(EconomyContent.CARD_DATA.get()).color()), "Prvá karta nie je bežná");
        // Výber zlatej farby kartu nezmení: kreditnú vydá banka až tlačidlom a za päťnásobok.
        menu.clickMenuButton(customer, BankMenu.BUTTON_COLOR + CardColor.GOLD.ordinal());
        helper.assertTrue("green".equals(cardStack(customer).get(EconomyContent.CARD_DATA.get()).color()), "Kreditná karta zadarmo");
        sk.realms.economy.net.BankSnapshot offer = menu.buildSnapshot(customer);
        helper.assertTrue(offer.creditLimit() > 0 && offer.creditOk() && offer.cardFee() == EconomyConfigView.cardFee() * 5, "Ponuka zlatej karty nesedí");
        menu.clickMenuButton(customer, BankMenu.BUTTON_CARD);
        helper.assertTrue(count(customer, EconomyContent.PAYMENT_CARD.get()) == 1
                && "gold".equals(cardStack(customer).get(EconomyContent.CARD_DATA.get()).color()), "Zlatá karta nebola vydaná");
        helper.assertTrue(cust.balance() == start - EconomyConfigView.cardFee() * 6, "Poplatok za zlatú kartu nesedí: " + (start - cust.balance()));
        long limit = offer.creditLimit();
        // Hráči ostatných testov majú v tej istej banke veľké vklady; bez rezerv by nemala z čoho požičať.
        state(helper).ledger().post(sk.realms.economy.core.TxType.NPC_SEED, java.util.List.of(new sk.realms.economy.core.Leg(sk.realms.economy.core.Ledger.ISSUANCE,
                state(helper).cityBank().accountId(), 1_000_000)), "test", null, 0, 0);
        helper.assertTrue(menu.typedAction(customer, AmountRequest.CREDIT_DRAW, limit + 1) && cust.balance() == start - EconomyConfigView.cardFee() * 6, "Čerpanie nad rámec prešlo");
        menu.typedAction(customer, AmountRequest.CREDIT_DRAW, 400);
        helper.assertTrue(cust.balance() == start - EconomyConfigView.cardFee() * 6 + 400, "Čerpanie neprišlo na účet: " + menu.buildSnapshot(customer).messageKey());
        helper.assertTrue(menu.buildSnapshot(customer).creditUsed() == 400, "Dlh na karte nesedí");
        // Platinovú banka novému klientovi nedá.
        menu.clickMenuButton(customer, BankMenu.BUTTON_COLOR + CardColor.SILVER.ordinal());
        helper.assertTrue(!menu.buildSnapshot(customer).creditOk(), "Platinová karta bez známky");
        menu.clickMenuButton(customer, BankMenu.BUTTON_CARD);
        helper.assertTrue("gold".equals(cardStack(customer).get(EconomyContent.CARD_DATA.get()).color()), "Platinová karta vydaná novému klientovi");

        // Terminál: cena nad zostatok, chýbajúce doplní karta.
        TerminalData data = null;
        for (ItemStack stack : merchant.getInventory().getNonEquipmentItems()) {
            if (stack.has(EconomyContent.TERMINAL_DATA.get())) data = stack.get(EconomyContent.TERMINAL_DATA.get());
        }
        helper.setBlock(BlockPos.ZERO, EconomyContent.PAYMENT_TERMINAL.get());
        PaymentTerminalBlockEntity be = helper.getBlockEntity(BlockPos.ZERO, PaymentTerminalBlockEntity.class);
        be.setData(data);
        ContainerLevelAccess access = ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(BlockPos.ZERO));
        long price = cust.balance() + 300;
        new TerminalMenu(3, merchant.getInventory(), access).typedPrice(merchant, price);
        TerminalMenu pay = new TerminalMenu(4, customer.getInventory(), access);
        pay.buildSnapshot(customer);
        helper.assertTrue(pay.clickMenuButton(customer, TerminalMenu.BUTTON_PAY), "Platba zlyhala");
        helper.assertTrue(cust.balance() == 0 && be.price() == price, "Karta nedoplnila platbu: " + cust.balance());
        helper.assertTrue(menu.buildSnapshot(customer).creditUsed() == 700, "Dlh po platbe nesedí: " + menu.buildSnapshot(customer).creditUsed());
        // Splátka: všetko, čo je na účte.
        earn(customer, 4);
        long before = cust.balance();
        menu.typedAction(customer, AmountRequest.CREDIT_REPAY, 100);
        helper.assertTrue(cust.balance() == before - 100 && menu.buildSnapshot(customer).creditUsed() == 600, "Splátka nesedí");
        assertBalanced(helper);
        helper.succeed();
    }

    /** Terminál: majiteľ nastaví cenu, zákazník zaplatí kartou raz, poplatok platí obchodník, zmena ceny sa odmietne. */
    static void terminalPayment(GameTestHelper helper) {
        ServerPlayer merchant = player(helper);
        ServerPlayer customer = player(helper);
        helper.setBlock(new BlockPos(1, 0, 0), EconomyContent.BANK_COUNTER.get());
        ContainerLevelAccess branchAccess = ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(1, 0, 0)));
        earn(merchant, 12); // terminál stojí 300 €
        earn(customer, 10);
        new BankMenu(BankMenu.Mode.BRANCH, 1, merchant.getInventory(), branchAccess).clickMenuButton(merchant, BankMenu.BUTTON_TERMINAL);
        new BankMenu(BankMenu.Mode.BRANCH, 2, customer.getInventory(), branchAccess).clickMenuButton(customer, BankMenu.BUTTON_CARD);
        TerminalData data = null;
        for (ItemStack stack : merchant.getInventory().getNonEquipmentItems()) {
            if (stack.has(EconomyContent.TERMINAL_DATA.get())) data = stack.get(EconomyContent.TERMINAL_DATA.get());
        }
        helper.assertTrue(data != null, "Terminál chýba");

        BlockPos rel = BlockPos.ZERO;
        helper.setBlock(rel, EconomyContent.PAYMENT_TERMINAL.get());
        PaymentTerminalBlockEntity be = helper.getBlockEntity(rel, PaymentTerminalBlockEntity.class);
        be.setData(data);
        ContainerLevelAccess access = ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(rel));
        TerminalMenu owner = new TerminalMenu(3, merchant.getInventory(), access);
        helper.assertTrue(owner.typedPrice(merchant, 120), "Majiteľ nenapísal cenu");
        helper.assertTrue(be.price() == 120, "Cena terminálu nesedí: " + be.price());
        helper.assertTrue(!owner.clickMenuButton(merchant, TerminalMenu.BUTTON_PAY), "Majiteľ zaplatil sám sebe");

        Account cust = EconomyService.account(customer);
        Account merch = EconomyService.account(merchant);
        long c0 = cust.balance();
        long m0 = merch.balance();
        long bank0 = state(helper).ledger().balance(state(helper).cityBank().accountId());
        TerminalMenu pay = new TerminalMenu(4, customer.getInventory(), access);
        helper.assertTrue(!pay.typedPrice(customer, 5) && be.price() == 120, "Zákazník zmenil cenu");
        pay.buildSnapshot(customer); // zákazník vidí 120
        helper.assertTrue(pay.clickMenuButton(customer, TerminalMenu.BUTTON_PAY), "Platba zlyhala");
        pay.clickMenuButton(customer, TerminalMenu.BUTTON_PAY); // dvojklik
        long fee = EconomyConfigView.paymentFee(120);
        helper.assertTrue(cust.balance() == c0 - 120, "Zákazník zaplatil inú sumu: " + (c0 - cust.balance()));
        helper.assertTrue(merch.balance() == m0 + 120 - fee, "Obchodník dostal inú sumu");
        helper.assertTrue(state(helper).ledger().balance(state(helper).cityBank().accountId()) == bank0 + fee, "Poplatok banky nesedí");

        // Cena sa zmení po tom, čo ju zákazník videl → platba odmietnutá.
        TerminalMenu second = new TerminalMenu(5, customer.getInventory(), access);
        second.buildSnapshot(customer);
        owner.typedPrice(merchant, 121);
        second.clickMenuButton(customer, TerminalMenu.BUTTON_PAY);
        helper.assertTrue(cust.balance() == c0 - 120, "Zaplatila sa zmenená cena");
        helper.assertTrue(state(helper).events().recent(10, e -> e.type().equals("card_payment")).size() >= 1, "Platba nebola zaevidovaná");

        // Rozbitie: terminál vypadne s údajmi o majiteľovi (kópia), banka ho stále pozná.
        helper.getLevel().destroyBlock(helper.absolutePos(rel), true);
        boolean dropped = false;
        for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(rel)).inflate(2))) {
            TerminalData d = item.getItem().get(EconomyContent.TERMINAL_DATA.get());
            if (d != null && d.id() == data.id()) dropped = true;
        }
        helper.assertTrue(dropped, "Rozbitý terminál nevypadol s údajmi");
        assertBalanced(helper);
        helper.succeed();
    }

    /** Uloženie a načítanie: karty, terminály, trezor, objednávky a denné limity banky. */
    static void saveReload(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        earn(player, 32);
        EconomyService.sell(player, new ItemStack(Items.EMERALD, 32));
        helper.setBlock(BlockPos.ZERO, EconomyContent.BANK_COUNTER.get());
        BankMenu branch = new BankMenu(BankMenu.Mode.BRANCH, 1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(BlockPos.ZERO)));
        branch.clickMenuButton(player, BankMenu.BUTTON_CARD);
        branch.clickMenuButton(player, BankMenu.BUTTON_TERMINAL);
        branch.clickMenuButton(player, BankMenu.BUTTON_ORDER);
        branch.clickMenuButton(player, 2);
        MinecraftServer server = helper.getLevel().getServer();
        CommercialBank live = state(helper).cityBank();
        String owner = player.getUUID().toString();

        EconomySavedData.get(server).setDirty();
        server.getDataStorage().saveAndJoin();
        try (SavedDataStorage fresh = new SavedDataStorage(server.getWorldPath(LevelResource.DATA), server.getFixerUpper(), server.registryAccess())) {
            EconomySavedData loaded = fresh.get(EconomySavedData.TYPE);
            helper.assertTrue(loaded != null, "Dáta sa neuložili");
            CommercialBank b = loaded.state().cityBank();
            helper.assertTrue(b.activeCard(owner) == live.activeCard(owner) && b.activeCard(owner) > 0, "Karta po načítaní nesedí");
            helper.assertTrue(b.terminals().equals(live.terminals()), "Terminály po načítaní nesedia");
            helper.assertTrue(b.vaultCash() == live.vaultCash() && b.incomingCash() == live.incomingCash(), "Trezor po načítaní nesedí");
            helper.assertTrue(b.ordersOf(owner).equals(live.ordersOf(owner)), "Ohlásené výbery po načítaní nesedia");
            helper.assertTrue(b.nextCardNumber() == live.nextCardNumber() && b.nextTerminalId() == live.nextTerminalId(), "Číslovanie po načítaní nesedí");
            helper.assertTrue(loaded.state().ledger().checksum() == 0, "Načítaná kniha nesedí");
        } catch (Exception e) {
            helper.fail("Načítanie zlyhalo: " + e);
            return;
        }
        assertBalanced(helper);
        helper.succeed();
    }

    /**
     * Napísané sumy: výber ľubovoľnej sumy, vklad z inventára s vydaním drobných, nedostatok mincí, limit bankomatu,
     * ohlásenie napísanej sumy a cena terminálu (len majiteľ). Kniha musí po každom kroku sedieť.
     */
    static void typedAmounts(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BankMenu branch = menu(helper, player, BankMenu.Mode.BRANCH, BlockPos.ZERO);
        earn(player, 10);
        Account account = EconomyService.account(player);
        long start = account.balance();
        CommercialBank bank = state(helper).cityBank();
        long vault = bank.vaultCash();

        // Hotovosť len v bankomate s kartou.
        branch.clickMenuButton(player, BankMenu.BUTTON_CARD);
        BankMenu atm = menu(helper, player, BankMenu.Mode.ATM, new BlockPos(2, 0, 0));
        start = account.balance();
        // Výber 37 € napísaním: presne 37 v bankovkách (10+10+10+1×7).
        helper.assertTrue(atm.typedAction(player, AmountRequest.WITHDRAW, 37), "Napísaný výber zlyhal");
        helper.assertTrue(coins(player) == 37 && account.balance() == start - 37 && bank.vaultCash() == vault - 37, "Napísaný výber nesedí");

        // Vklad 35 € napísaním, keď má hráč len jednu bankovku 100 €: banka vezme 100 a vydá 65 drobných.
        clearCoins(player);
        player.getInventory().add(new ItemStack(EconomyContent.BANKNOTE_100.get(), 1));
        long before = account.balance();
        long cashBefore = state(helper).ledger().balance(sk.realms.economy.core.Ledger.CASH);
        helper.assertTrue(atm.typedAction(player, AmountRequest.DEPOSIT, 35), "Napísaný vklad zlyhal");
        helper.assertTrue(account.balance() == before + 35, "Vklad nepripísal 35 €: " + (account.balance() - before));
        helper.assertTrue(coins(player) == 65, "Drobné nesedia: " + coins(player));
        helper.assertTrue(count(player, EconomyContent.BANKNOTE_100.get()) == 0, "Stovka ostala v inventári");
        helper.assertTrue(state(helper).ledger().balance(sk.realms.economy.core.Ledger.CASH) == cashBefore - 35, "Hotovosť v obehu nesedí");
        assertBalanced(helper);

        // Vklad viac, ako má hráč mincí: odmietnuté, nič sa nezmení.
        long b2 = account.balance();
        atm.typedAction(player, AmountRequest.DEPOSIT, 1_000);
        helper.assertTrue(account.balance() == b2 && coins(player) == 65, "Vklad bez mincí niečo zmenil");
        helper.assertTrue("realms_economy.reject.not_enough_coins".equals(atm.buildSnapshot(player).messageKey()), "Chýba hláška o minciach");

        // Výber nad okamžitý limit pobočky: treba ohlásiť; ohlásenie napísanej sumy zablokuje peniaze.
        long big = EconomyConfigView.instantLimit() + 1;
        while (account.balance() < big + 10) earn(player, 10);
        long b3 = account.balance();
        atm.typedAction(player, AmountRequest.WITHDRAW, big);
        helper.assertTrue(account.balance() == b3, "Veľký výber prešiel bez ohlásenia");
        helper.assertTrue(branch.typedAction(player, AmountRequest.ORDER, big) && account.balance() == b3 - big, "Ohlásenie napísanej sumy nesedí");
        helper.assertTrue(bank.ordersOf(player.getUUID().toString()).size() == 1, "Ohlásený výber chýba");

        // Bankomat: napísaný výber do denného limitu; bez karty nič.
        long b5 = account.balance();
        atm.typedAction(player, AmountRequest.WITHDRAW, EconomyConfigView.atmLimit());
        helper.assertTrue(account.balance() == b5, "Bankomat prekročil denný limit");
        ServerPlayer noCard = player(helper);
        BankMenu atm2 = new BankMenu(BankMenu.Mode.ATM, 7, noCard.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(2, 0, 0))));
        atm2.typedAction(noCard, AmountRequest.WITHDRAW, 1);
        helper.assertTrue(coins(noCard) == 0, "Bankomat vydal peniaze bez karty");
        helper.assertTrue(!atm.typedAction(player, AmountRequest.ORDER, 100), "Bankomat prijal ohlásenie");
        helper.assertTrue(!atm.typedAction(player, AmountRequest.WITHDRAW, 0), "Nulová suma prešla");

        // Terminál: cenu napíše len majiteľ.
        ServerPlayer stranger = player(helper);
        BlockPos rel = new BlockPos(4, 0, 0);
        helper.setBlock(rel, EconomyContent.PAYMENT_TERMINAL.get());
        PaymentTerminalBlockEntity be = helper.getBlockEntity(rel, PaymentTerminalBlockEntity.class);
        be.setData(new TerminalData(CommercialBank.CITY_BANK, 99, player.getUUID().toString(), "owner"));
        ContainerLevelAccess access = ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(rel));
        helper.assertTrue(new TerminalMenu(5, player.getInventory(), access).typedPrice(player, 249) && be.price() == 249, "Napísaná cena nesedí");
        helper.assertTrue(!new TerminalMenu(6, stranger.getInventory(), access).typedPrice(stranger, 1) && be.price() == 249, "Cudzí hráč zmenil cenu");
        assertBalanced(helper);
        helper.succeed();
    }

    /** Bankomat je dvojblok: obe polovice otvoria to isté menu a rozbitie jednej odstráni aj druhú (padne 1 kus). */
    static void atmTwoBlocks(GameTestHelper helper) {
        BlockPos lower = BlockPos.ZERO;
        BlockPos upper = lower.above();
        AtmBlock.placeAt(helper.getLevel(), helper.absolutePos(lower), Direction.SOUTH);
        helper.assertBlockPresent(EconomyContent.ATM.get(), upper);
        helper.assertTrue(helper.getBlockState(upper).getValue(AtmBlock.HALF) == DoubleBlockHalf.UPPER, "Horná polovica chýba");
        ServerPlayer player = player(helper);
        BankMenu fromTop = new BankMenu(BankMenu.Mode.ATM, 1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(upper)));
        helper.assertTrue(fromTop.stillValid(player), "Menu z hornej polovice nie je platné");
        helper.destroyBlock(upper);
        helper.assertBlockNotPresent(EconomyContent.ATM.get(), lower);
        int dropped = 0;
        for (ItemEntity item : helper.getEntities(EntityType.ITEM)) if (item.getItem().is(EconomyContent.ATM_ITEM.get())) dropped += item.getItem().getCount();
        helper.assertTrue(dropped <= 1, "Bankomat padol viackrát: " + dropped);
        helper.succeed();
    }

    /** Pravidlá banky z configu (rovnaké ako v hre). */
    private static final class EconomyConfigView {
        static long cardFee() { return sk.realms.economy.config.EconomyConfig.bankRules().cardFee(); }
        static long terminalFee() { return sk.realms.economy.config.EconomyConfig.bankRules().terminalFee(); }
        static long instantLimit() { return sk.realms.economy.config.EconomyConfig.bankRules().instantLimit(); }
        static long atmLimit() { return sk.realms.economy.config.EconomyConfig.bankRules().atmDailyLimit(); }
        static long paymentFee(long amount) { return sk.realms.economy.config.EconomyConfig.bankRules().paymentFee(amount); }
    }
}
