package sk.realms.economy.dev;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;

/**
 * Vývojový obsah na overenie asset pipeline (Blockbench → Java JSON model → PNG textúra → hra).
 * Nie je to herná mechanika; pred vydaním sa odstráni alebo nahradí skutočným trezorom.
 */
public final class DevContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsEconomy.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsEconomy.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RealmsEconomy.MODID);

    public static final DeferredBlock<DevStrongboxBlock> DEV_STRONGBOX = BLOCKS.registerBlock(
            "dev_strongbox",
            DevStrongboxBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD).noOcclusion());

    public static final DeferredItem<BlockItem> DEV_STRONGBOX_ITEM = ITEMS.registerSimpleBlockItem(DEV_STRONGBOX);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> DEV_TAB = TABS.register("dev", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.realms_economy.dev"))
                    .icon(() -> DEV_STRONGBOX_ITEM.get().getDefaultInstance())
                    .displayItems((params, output) -> output.accept(DEV_STRONGBOX_ITEM.get()))
                    .build());

    private DevContent() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        // Testovacia debnička nemá v hre čo robiť: záložka je len vo vývojovom prostredí.
        if (!net.neoforged.fml.loading.FMLEnvironment.isProduction()) TABS.register(modBus);
    }
}
