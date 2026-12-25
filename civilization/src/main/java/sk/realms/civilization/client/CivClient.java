package sk.realms.civilization.client;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import sk.realms.civilization.content.CivContent;

/** Klientska registrácia (len na klientovi). */
public final class CivClient {
    private CivClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterMenuScreensEvent.class, e -> e.register(CivContent.TOWN_HALL_MENU.get(), CivScreen::new));
        modBus.addListener(EntityRenderersEvent.RegisterLayerDefinitions.class, CitizenRenderer::registerLayers);
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(CivContent.CITIZEN.get(), CitizenRenderer::new);
            e.registerEntityRenderer(CivContent.BIRD.get(), BirdRenderer::new);
            e.registerBlockEntityRenderer(CivContent.SHELF_BE.get(), ShelfRenderer::new);
            e.registerBlockEntityRenderer(CivContent.SITE_BOARD_BE.get(), SiteBoardRenderer::new);
        });
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent.class, PlanOutline::extract);
        sk.realms.civilization.client.review.ReviewCapture.initIfEnabled();
    }
}
