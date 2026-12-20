package sk.realms.economy.content;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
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
import sk.realms.economy.menu.CounterMenu;

/** Registrácia herného obsahu Economy (mince, pokladňa CB, menu). */
public final class EconomyContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsEconomy.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsEconomy.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsEconomy.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RealmsEconomy.MODID);

    public static final DeferredItem<CoinItem> COPPER_COIN = ITEMS.registerItem("copper_coin",
            p -> new CoinItem(Denomination.COPPER, p), p -> p.stacksTo(64));
    public static final DeferredItem<CoinItem> SILVER_COIN = ITEMS.registerItem("silver_coin",
            p -> new CoinItem(Denomination.SILVER, p), p -> p.stacksTo(64));
    public static final DeferredItem<CoinItem> GOLD_COIN = ITEMS.registerItem("gold_coin",
            p -> new CoinItem(Denomination.GOLD, p), p -> p.stacksTo(64).rarity(Rarity.UNCOMMON));

    public static final DeferredBlock<CentralBankCounterBlock> CENTRAL_BANK_COUNTER = BLOCKS.registerBlock("central_bank_counter",
            CentralBankCounterBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(3.0F, 6.0F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> CENTRAL_BANK_COUNTER_ITEM = ITEMS.registerSimpleBlockItem(CENTRAL_BANK_COUNTER);

    public static final DeferredHolder<MenuType<?>, MenuType<CounterMenu>> COUNTER_MENU = MENUS.register("central_bank_counter",
            () -> new MenuType<>(CounterMenu::new, FeatureFlags.VANILLA_SET));

    /**
     * Záložka v kreatíve obsahuje len pokladňu. Mince v nej zámerne nie sú – hotovosť vzniká len výberom z účtu.
     */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("economy", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.realms_economy.economy"))
                    .icon(() -> GOLD_COIN.get().getDefaultInstance())
                    .displayItems((params, output) -> output.accept(CENTRAL_BANK_COUNTER_ITEM.get()))
                    .build());

    private EconomyContent() {
    }

    public static Item coin(Denomination denomination) {
        return switch (denomination) {
            case COPPER -> COPPER_COIN.get();
            case SILVER -> SILVER_COIN.get();
            case GOLD -> GOLD_COIN.get();
        };
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
        TABS.register(modBus);
    }
}
