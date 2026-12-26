package sk.realms.economy.client;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import sk.realms.economy.content.EconomyContent;

/** Klientska registrácia (len na klientovi). */
public final class EconomyClient {
    private EconomyClient() {
    }

    public static void init(IEventBus modBus) {
        sk.realms.economy.client.motion.Motions.init();
        modBus.addListener(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers.class,
                event -> {
                    event.registerBlockEntityRenderer(EconomyContent.MARKET_STALL_BE.get(), MarketStallRenderer::new);
                    event.registerBlockEntityRenderer(sk.realms.economy.content.ExchangeContent.EXCHANGE_BE.get(), ExchangeBoardRenderer::new);
                    event.registerBlockEntityRenderer(sk.realms.economy.content.FinanceContent.FINANCE_BE.get(), FinanceSignRenderer::new);
                    event.registerBlockEntityRenderer(sk.realms.economy.content.CommerceContent.COMMERCE_BE.get(), ShopRenderer::new);
                    event.registerBlockEntityRenderer(sk.realms.economy.content.PowerContent.POWER_BE.get(), PressRenderer::new);
                    event.registerBlockEntityRenderer(sk.realms.economy.content.CapitalContent.CAPITAL_BE.get(), CapitalRenderer::new);
                    event.registerBlockEntityRenderer(sk.realms.economy.content.CentralBankContent.BLOCK_ENTITY.get(), CentralBankRenderer::new);
                    event.registerBlockEntityRenderer(sk.realms.economy.content.BuildingContent.VAULT_BE.get(), VaultRenderer::new);
                    event.registerBlockEntityRenderer(sk.realms.economy.content.BuildingContent.SLIDING_BE.get(), SlidingDoorRenderer::new);
                    event.registerBlockEntityRenderer(sk.realms.economy.content.CasinoContent.MOVING.get(), CasinoRenderer::new);
                    event.registerEntityRenderer(sk.realms.economy.content.CasinoContent.DARE.get(), DareRenderer::new);
                    event.registerEntityRenderer(sk.realms.economy.content.CentralBankContent.SEAT.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
                    event.registerEntityRenderer(sk.realms.economy.content.BuildingContent.VISITOR.get(), sk.realms.economy.client.people.PersonRenderer::new);
                    event.registerEntityRenderer(sk.realms.economy.content.BuildingContent.STAFF.get(), sk.realms.economy.client.people.PersonRenderer::new);
                });
        modBus.addListener(RegisterMenuScreensEvent.class, event -> {
            event.register(EconomyContent.COUNTER_MENU.get(), CounterScreen::new);
            event.register(sk.realms.economy.content.CentralBankContent.BOOK_MENU.get(), CentralScreen::new);
            event.register(sk.realms.economy.content.CentralBankContent.NOTES_MENU.get(), NotesScreen::new);
            event.register(sk.realms.economy.content.CentralBankContent.BOX_MENU.get(), DepositBoxScreen::new);
            event.register(sk.realms.economy.content.GuideContent.MENU.get(), GuideScreen::new);
            event.register(EconomyContent.BANK_MENU.get(), BankScreen::new);
            event.register(EconomyContent.ATM_MENU.get(), BankScreen::new);
            event.register(EconomyContent.PLAYER_BANK_MENU.get(), PlayerBankScreen::new);
            event.register(EconomyContent.TERMINAL_MENU.get(), TerminalScreen::new);
            event.register(EconomyContent.MARKET_MENU.get(), MarketScreen::new);
            event.register(EconomyContent.BOARD_MENU.get(), BoardScreen::new);
            event.register(sk.realms.economy.content.CompanyContent.COMPANY_MENU.get(), CompanyScreen::new);
            event.register(sk.realms.economy.content.ExchangeContent.EXCHANGE_MENU.get(), ExchangeScreen::new);
            event.register(sk.realms.economy.content.ExchangeContent.FUND_DESK_MENU.get(), FundDeskScreen::new);
            event.register(sk.realms.economy.content.ExchangeContent.BROKER_MENU.get(), ExchangeScreen::new);
            event.register(sk.realms.economy.content.HubContent.MENU.get(), HubScreen::new);
            event.register(sk.realms.economy.content.PersonContent.MENU.get(), PersonScreen::new);
            event.register(sk.realms.economy.content.BuildingContent.PIN_MENU.get(), PinScreen::new);
            event.register(sk.realms.economy.content.BuildingContent.STORAGE_MENU.get(), StorageScreen::new);
            event.register(sk.realms.economy.content.BuildingContent.BUILDING_MENU.get(), BuildingScreen::new);
            sk.realms.economy.content.FinanceContent.MENU.values().forEach(m -> event.register(m.get(), FinanceScreen::create));
            sk.realms.economy.content.CommerceContent.MENU.values().forEach(m -> event.register(m.get(), CommerceScreen::create));
            sk.realms.economy.content.CasinoContent.MENU.values().forEach(m -> event.register(m.get(), CasinoScreen::create));
            sk.realms.economy.content.PowerContent.MENU.values().forEach(m -> event.register(m.get(), PowerScreen::create));
            sk.realms.economy.content.CapitalContent.MENU.values().forEach(m -> event.register(m.get(), CapitalScreen::create));
        });
        modBus.addListener(net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent.class, event -> {
            event.register(HubScreen.KEY);
            event.register(HubScreen.KEY_DONE);
            event.register(HubScreen.KEY_HIDE);
        });
        HubScreen.setup();
        CasinoOwnerScreen.menu();
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre.class, GuideHudLayer::makeRoom);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Post.class, GuideHudLayer::giveBack);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ClientTickEvent.Post.class, event -> {
            HubScreen.tick(net.minecraft.client.Minecraft.getInstance());
            ShopCrowd.tick(net.minecraft.client.Minecraft.getInstance());
        });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent.class, ObjectOutline::extract);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent.class, VenueOutline::extract);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent.class, GuideHudLayer::extract);
        modBus.addListener(net.neoforged.neoforge.client.event.RegisterGuiLayersEvent.class,
                event -> event.registerAboveAll(net.minecraft.resources.Identifier.fromNamespaceAndPath(sk.realms.economy.RealmsEconomy.MODID, "guide_step"), GuideHudLayer::render));
        sk.realms.economy.client.review.ReviewCapture.initIfEnabled();
    }
}
