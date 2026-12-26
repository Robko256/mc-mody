package sk.realms.governance.client;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import sk.realms.governance.client.review.ReviewCapture;
import sk.realms.economy.client.HubPages;
import sk.realms.economy.client.ui.Skin;
import sk.realms.governance.content.GovContent;

/** Klientska registrácia (len na klientovi). */
public final class GovClient {
    private GovClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterMenuScreensEvent.class, e -> {
            e.register(GovContent.MENU.get(), GovScreen::new);
            e.register(GovContent.POLITICS.get(), PoliticsScreen::new);
            e.register(GovContent.FINANCE.get(), FinanceScreen::new);
            e.register(GovContent.SHADOW.get(), ShadowScreen::new);
            e.register(GovContent.WORLD.get(), WorldScreen::new);
            e.register(GovContent.UNREST.get(), UnrestScreen::new);
            e.register(GovContent.MAP.get(), AtlasScreen::new);
        });
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> e.registerBlockEntityRenderer(GovContent.FLAG_BE.get(), FlagRenderer::new));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> e.registerEntityRenderer(GovContent.SOLDIER.get(), SoldierRenderer::new));
        modBus.addListener(EntityRenderersEvent.RegisterLayerDefinitions.class, e -> e.registerLayerDefinition(SoldierRenderer.LAYER, SoldierModel::layer));
        menu();
        ReviewCapture.initIfEnabled();
    }

    /** Štát v hlavnom menu: každé okno je karta a jeho stránky sú v nej pod sebou. */
    private static void menu() {
        HubPages.section("state", "realms_governance.hub.part", HubPages.item("realms_governance", "state_seal"), Skin.STATE, 20);
        window("", "flag", "state", "constitution", "offices", "council", "flag");
        window(".politics", "ballot", "parties", "elections", "canvass", "government", "laws", "citizens");
        window(".finance", "tax", "treasury", "taxes", "budget", "court", "imperator");
        window(".unrest", "bell", "crisis", "agency", "mob", "houses");
        window(".shadow", "mask", "lobby", "bribes", "contracts", "cases");
        window(".world", "globe", "lands", "treaties", "league", "property");
        window(".map", "map", "map", "provinces", "army", "war");
    }

    private static void window(String entry, String icon, String... tabs) {
        HubPages.Window w = HubPages.window("realms_governance.hub" + entry, "state", HubPages.icon(icon)).card();
        for (String t : tabs) w.tab("realms_governance.tab." + t, HubPages.icon(icon));
    }
}
