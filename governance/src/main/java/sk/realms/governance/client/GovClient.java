package sk.realms.governance.client;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import sk.realms.governance.client.review.ReviewCapture;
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
        ReviewCapture.initIfEnabled();
    }
}
