package sk.realms.economy.content;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.menu.CompanyMenu;
import sk.realms.economy.net.CompanyRequest;
import sk.realms.economy.net.CompanySnapshot;

/** Obsah míľnika Firmy: blok Register firiem, jeho menu a pakety (oddelene od zvyšku, nech sa vlákna nebijú). */
public final class CompanyContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RealmsEconomy.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RealmsEconomy.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, RealmsEconomy.MODID);

    public static final DeferredBlock<CompanyRegistryBlock> COMPANY_REGISTRY = BLOCKS.registerBlock("company_registry",
            CompanyRegistryBlock::new,
            p -> p.mapColor(MapColor.WOOD).strength(3.0F, 6.0F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> COMPANY_REGISTRY_ITEM = ITEMS.registerSimpleBlockItem(COMPANY_REGISTRY);
    public static final DeferredHolder<MenuType<?>, MenuType<CompanyMenu>> COMPANY_MENU = MENUS.register("company_registry",
            () -> new MenuType<>(CompanyMenu::new, FeatureFlags.VANILLA_SET));

    private CompanyContent() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, event -> {
            if (event.getTabKey() == EconomyContent.TAB.getKey()) event.accept(COMPANY_REGISTRY_ITEM.get());
        });
        modBus.addListener(RegisterPayloadHandlersEvent.class, CompanyContent::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(CompanySnapshot.TYPE, CompanySnapshot.STREAM_CODEC, (payload, context) -> {
            if (context.player().containerMenu instanceof CompanyMenu menu && menu.containerId == payload.containerId()) {
                menu.applySnapshot(payload);
            }
        });
        registrar.playToServer(CompanyRequest.TYPE, CompanyRequest.STREAM_CODEC, (payload, context) -> {
            if (!payload.valid() || !(context.player() instanceof net.minecraft.server.level.ServerPlayer sp)) return;
            if (sp.containerMenu instanceof CompanyMenu menu && menu.containerId == payload.containerId()) menu.handle(sp, payload);
        });
    }
}
