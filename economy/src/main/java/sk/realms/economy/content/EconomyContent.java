package sk.realms.economy.content;

import java.util.Set;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.core.Denomination;
import sk.realms.economy.menu.BankMenu;
import sk.realms.economy.menu.BoardMenu;
import sk.realms.economy.menu.MarketMenu;
import sk.realms.economy.menu.CounterMenu;
import sk.realms.economy.menu.TerminalMenu;

/** Registrácia herného obsahu Economy (mince, pokladňa CB, menu). */
public final class EconomyContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsEconomy.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsEconomy.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsEconomy.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, RealmsEconomy.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RealmsEconomy.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RealmsEconomy.MODID);

    public static final DeferredItem<BanknoteItem> BANKNOTE_1 = ITEMS.registerItem("banknote_1",
            p -> new BanknoteItem(Denomination.ONE, p), p -> p.stacksTo(64));
    public static final DeferredItem<BanknoteItem> BANKNOTE_10 = ITEMS.registerItem("banknote_10",
            p -> new BanknoteItem(Denomination.TEN, p), p -> p.stacksTo(64));
    public static final DeferredItem<BanknoteItem> BANKNOTE_100 = ITEMS.registerItem("banknote_100",
            p -> new BanknoteItem(Denomination.HUNDRED, p), p -> p.stacksTo(64));

    public static final DeferredBlock<CentralBankCounterBlock> CENTRAL_BANK_COUNTER = BLOCKS.registerBlock("central_bank_counter",
            CentralBankCounterBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(3.0F, 6.0F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> CENTRAL_BANK_COUNTER_ITEM = ITEMS.registerSimpleBlockItem(CENTRAL_BANK_COUNTER);

    // --- Míľnik 2: Mestská banka ---
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CardData>> CARD_DATA = COMPONENTS.registerComponentType("card",
            b -> b.persistent(CardData.CODEC).networkSynchronized(CardData.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<TerminalData>> TERMINAL_DATA = COMPONENTS.registerComponentType("terminal",
            b -> b.persistent(TerminalData.CODEC).networkSynchronized(TerminalData.STREAM_CODEC));

    public static final DeferredBlock<BankMachineBlock> BANK_COUNTER = BLOCKS.registerBlock("bank_counter",
            p -> new BankMachineBlock(BankMenu.Mode.BRANCH, p),
            p -> p.mapColor(MapColor.WOOD).strength(3.0F, 6.0F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> BANK_COUNTER_ITEM = ITEMS.registerSimpleBlockItem(BANK_COUNTER);
    public static final DeferredBlock<AtmBlock> ATM = BLOCKS.registerBlock("atm",
            AtmBlock::new,
            p -> p.mapColor(MapColor.STONE).strength(3.5F, 9.0F).sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion());
    public static final DeferredItem<BlockItem> ATM_ITEM = ITEMS.registerSimpleBlockItem(ATM);
    public static final DeferredBlock<PaymentTerminalBlock> PAYMENT_TERMINAL = BLOCKS.registerBlock("payment_terminal",
            PaymentTerminalBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(1.0F, 3.0F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<PaymentTerminalItem> PAYMENT_TERMINAL_ITEM = ITEMS.registerItem("payment_terminal",
            p -> new PaymentTerminalItem(PAYMENT_TERMINAL.get(), p), p -> p.stacksTo(1).useBlockDescriptionPrefix());
    public static final DeferredItem<PaymentCardItem> PAYMENT_CARD = ITEMS.registerItem("payment_card",
            PaymentCardItem::new, p -> p.stacksTo(1));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PaymentTerminalBlockEntity>> PAYMENT_TERMINAL_BE =
            BLOCK_ENTITIES.register("payment_terminal", () -> new BlockEntityType<>(PaymentTerminalBlockEntity::new, Set.of(PAYMENT_TERMINAL.get())));

    public static final DeferredHolder<MenuType<?>, MenuType<BankMenu>> BANK_MENU = MENUS.register("bank_counter",
            () -> new MenuType<>((id, inv) -> new BankMenu(BankMenu.Mode.BRANCH, id, inv), FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<MenuType<?>, MenuType<BankMenu>> ATM_MENU = MENUS.register("atm",
            () -> new MenuType<>((id, inv) -> new BankMenu(BankMenu.Mode.ATM, id, inv), FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<MenuType<?>, MenuType<TerminalMenu>> TERMINAL_MENU = MENUS.register("payment_terminal",
            () -> new MenuType<>(TerminalMenu::new, FeatureFlags.VANILLA_SET));

    // --- Míľnik 4: banka hráča (pobočka a bankomat v sieti banky hráča) ---
    public static final DeferredBlock<PlayerBankBranchBlock> PLAYER_BANK_BRANCH = BLOCKS.registerBlock("player_bank_branch",
            PlayerBankBranchBlock::new,
            p -> p.mapColor(MapColor.COLOR_GREEN).strength(3.0F, 6.0F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> PLAYER_BANK_BRANCH_ITEM = ITEMS.registerSimpleBlockItem(PLAYER_BANK_BRANCH);
    public static final DeferredBlock<PlayerBankAtmBlock> PLAYER_BANK_ATM = BLOCKS.registerBlock("player_bank_atm",
            PlayerBankAtmBlock::new,
            p -> p.mapColor(MapColor.COLOR_GREEN).strength(3.5F, 9.0F).sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion());
    public static final DeferredItem<BlockItem> PLAYER_BANK_ATM_ITEM = ITEMS.registerSimpleBlockItem(PLAYER_BANK_ATM);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BankLinkBlockEntity>> BANK_LINK_BE =
            BLOCK_ENTITIES.register("player_bank_link", () -> new BlockEntityType<>(BankLinkBlockEntity::new,
                    Set.of(PLAYER_BANK_BRANCH.get(), PLAYER_BANK_ATM.get())));
    public static final DeferredHolder<MenuType<?>, MenuType<sk.realms.economy.menu.PlayerBankMenu>> PLAYER_BANK_MENU = MENUS.register("player_bank",
            () -> new MenuType<>(sk.realms.economy.menu.PlayerBankMenu::new, FeatureFlags.VANILLA_SET));

    // --- Míľnik 3: mestský trh, trhovisko, nástenka ---
    public static final DeferredBlock<MarketStallBlock> MARKET_STALL = BLOCKS.registerBlock("market_stall",
            MarketStallBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(2.0F, 3.0F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> MARKET_STALL_ITEM = ITEMS.registerSimpleBlockItem(MARKET_STALL);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MarketStallBlockEntity>> MARKET_STALL_BE =
            BLOCK_ENTITIES.register("market_stall", () -> new BlockEntityType<>(MarketStallBlockEntity::new, Set.of(MARKET_STALL.get())));
    public static final DeferredBlock<NoticeBoardBlock> NOTICE_BOARD = BLOCKS.registerBlock("notice_board",
            NoticeBoardBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(2.0F, 3.0F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> NOTICE_BOARD_ITEM = ITEMS.registerSimpleBlockItem(NOTICE_BOARD);
    public static final DeferredHolder<MenuType<?>, MenuType<MarketMenu>> MARKET_MENU = MENUS.register("market_stall",
            () -> new MenuType<>(MarketMenu::new, FeatureFlags.VANILLA_SET));
    public static final DeferredHolder<MenuType<?>, MenuType<BoardMenu>> BOARD_MENU = MENUS.register("notice_board",
            () -> new MenuType<>(BoardMenu::new, FeatureFlags.VANILLA_SET));

    public static final DeferredHolder<MenuType<?>, MenuType<CounterMenu>> COUNTER_MENU = MENUS.register("central_bank_counter",
            () -> new MenuType<>(CounterMenu::new, FeatureFlags.VANILLA_SET));

    /**
     * Záložka v kreatíve obsahuje len vyrobiteľné bloky. Mince, karty a terminály v nej zámerne nie sú – vznikajú
     * len cez banku (výber z účtu, vydanie v pobočke).
     */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("economy", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.realms_economy.economy"))
                    .icon(() -> BANKNOTE_100.get().getDefaultInstance())
                    .displayItems((params, output) -> {
                        output.accept(CENTRAL_BANK_COUNTER_ITEM.get());
                        output.accept(BANK_COUNTER_ITEM.get());
                        output.accept(ATM_ITEM.get());
                        output.accept(PLAYER_BANK_BRANCH_ITEM.get());
                        output.accept(PLAYER_BANK_ATM_ITEM.get());
                        output.accept(MARKET_STALL_ITEM.get());
                        output.accept(NOTICE_BOARD_ITEM.get());
                        output.accept(VenueContent.LIFT_ITEM.get());
                    })
                    .build());

    private EconomyContent() {
    }

    public static Item coin(Denomination denomination) {
        return switch (denomination) {
            case ONE -> BANKNOTE_1.get();
            case TEN -> BANKNOTE_10.get();
            case HUNDRED -> BANKNOTE_100.get();
        };
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        // Mince (míľnik 1–2) zanikli: v starých svetoch sa zmenia na bankovky rovnakej hodnoty.
        for (String[] alias : new String[][] {{"copper_coin", "banknote_1"}, {"silver_coin", "banknote_10"}, {"gold_coin", "banknote_100"}}) {
            ITEMS.addAlias(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, alias[0]), Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, alias[1]));
        }
        ITEMS.register(modBus);
        MENUS.register(modBus);
        COMPONENTS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        // Mestské bloky majú vlastnú záložku, vývojársky trezor tiež.
        TabFill.register(modBus, RealmsEconomy.MODID, TAB.getKey(), i -> CityContent.ITEM_SET.values().stream().anyMatch(x -> x.get() == i) || i == sk.realms.economy.dev.DevContent.DEV_STRONGBOX_ITEM.get()
                // PIN zámok nahradili trezorové dvere (docs/economy/54); v starých svetoch funguje ďalej.
                || i == BuildingContent.PIN_LOCK_ITEM.get()
                // Stoly nahradilo hlavné menu a poisťovňa zanikla (docs/economy/60).
                || i == PowerContent.CHESS_TABLE.asItem() || i == CommerceContent.CONTRACT_TABLE.asItem() || i == FinanceContent.INSURANCE_TABLE.asItem());
    }
}
