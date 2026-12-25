package sk.realms.religion.client;

import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import sk.realms.religion.RealmsReligion;
import sk.realms.religion.content.CultContent;

/** Klientska registrácia (len na klientovi). */
public final class CultClient {
    private CultClient() {
    }

    static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsReligion.MODID, path); }

    public static void init(IEventBus modBus) {
        modBus.addListener(RegisterMenuScreensEvent.class, e -> e.register(CultContent.MENU.get(), CultScreen::new));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(CultContent.CULTIST.get(), CultistRenderer::new);
            e.registerBlockEntityRenderer(CultContent.FURNITURE.get(), context -> new FurnitureRenderer());
        });
        sk.realms.religion.client.review.ReviewCapture.initIfEnabled();
    }
}
