package sk.realms.civilization.client;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import sk.realms.civilization.content.CivContent;
import sk.realms.economy.client.HubPages;
import sk.realms.economy.client.ui.Skin;

/** Klientska registrácia (len na klientovi). */
public final class CivClient {
    private CivClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterMenuScreensEvent.class, e -> {
            e.register(CivContent.TOWN_HALL_MENU.get(), CivScreen::new);
            e.register(CivContent.FOLK_MENU.get(), FolkScreen::new);
        });
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(CivContent.CITIZEN.get(), CitizenRenderer::new);
            e.registerEntityRenderer(CivContent.BIRD.get(), BirdRenderer::new);
            e.registerBlockEntityRenderer(CivContent.SHELF_BE.get(), ShelfRenderer::new);
            e.registerBlockEntityRenderer(CivContent.WANTED_POSTER_BE.get(), WantedPosterRenderer::new);
            e.registerBlockEntityRenderer(CivContent.SITE_BOARD_BE.get(), SiteBoardRenderer::new);
        });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent.class, PlanOutline::extract);
        menu();
        sk.realms.civilization.client.review.ReviewCapture.initIfEnabled();
    }

    /** Osada v hlavnom menu: každá stránka kroniky je dlaždica. */
    private static void menu() {
        var house = HubPages.icon("house");
        HubPages.section("settlement", "realms_civilization.hub.part", house, Skin.CITY, 10);
        HubPages.window(sk.realms.civilization.world.FolkService.KEY, "settlement", HubPages.icon("people")).tab("realms_civilization.folk.tab.known", HubPages.icon("people"))
                .tab("realms_civilization.folk.tab.talk", HubPages.icon("news")).tab("realms_civilization.folk.tab.lives", HubPages.icon("star"));
        HubPages.Window w = HubPages.window("realms_civilization.hub", "settlement", house);
        Object[][] pages = {{CivScreen.Tab.OVERVIEW, "stats"}, {CivScreen.Tab.CITIZENS, "people"}, {CivScreen.Tab.WORK, "hammer"}, {CivScreen.Tab.SITES, "house"}, {CivScreen.Tab.CATALOG, "scroll"}, {CivScreen.Tab.ROADS, "road"},
                {CivScreen.Tab.STORE, "crate"}, {CivScreen.Tab.MONEY, "coins"}, {CivScreen.Tab.WAGES, "tax"}, {CivScreen.Tab.TRADE, "tent"}, {CivScreen.Tab.TOWN, "map"}, {CivScreen.Tab.STEWARDS, "office"},
                {CivScreen.Tab.LAW, "scales"}, {CivScreen.Tab.REALM, "globe"}, {CivScreen.Tab.HAULS, "cart"}, {CivScreen.Tab.EVENTS, "news"}};
        for (Object[] p : pages) {
            CivScreen.Tab t = (CivScreen.Tab) p[0];
            w.page("realms_civilization.tab." + t.name().toLowerCase(java.util.Locale.ROOT), HubPages.icon((String) p[1]), s -> { if (s instanceof CivScreen c) c.open(t); });
        }
    }
}
