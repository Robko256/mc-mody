package sk.realms.elite.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.net.EliteNetwork;

/** Klientska registrácia (len na klientovi). */
public final class EliteClient {
    /** Premena zakladateľa. U hráča, ktorý zakladateľom nie je, server želanie zahodí. */
    public static final KeyMapping KEY_CHANGE = new KeyMapping("key.realms_elite.change", GLFW.GLFW_KEY_V, KeyMapping.Category.GAMEPLAY);

    private EliteClient() {
    }

    public static void init(IEventBus modBus) {
        EliteNetwork.onSwarm = Swarm::play;
        EliteNetwork.onLook = Looks::set;
        modBus.addListener(RegisterMenuScreensEvent.class, e -> e.register(EliteContent.MENU.get(), EliteScreen::new));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(EliteContent.MOTH.get(), InsectRenderer::new);
            e.registerEntityRenderer(EliteContent.BUTTERFLY.get(), InsectRenderer::new);
        });
        modBus.addListener(EntityRenderersEvent.RegisterLayerDefinitions.class, e -> {
            e.registerLayerDefinition(InsectRenderer.LAYER, InsectModel::layer);
            e.registerLayerDefinition(RegaliaLayer.LAYERS[0], RegaliaModel::mask);
            e.registerLayerDefinition(RegaliaLayer.LAYERS[1], RegaliaModel::coat);
        });
        modBus.addListener(EntityRenderersEvent.AddLayers.class, e -> {
            for (var type : e.getSkins()) {
                var renderer = e.getPlayerRenderer(type);
                if (renderer != null) renderer.addLayer(new RegaliaLayer(renderer, e.getEntityModels()));
            }
        });
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> e.register(KEY_CHANGE));
        modBus.addListener(RegisterRenderStateModifiersEvent.class, e -> e.registerAvatarEntityModifier(new Looks()));
        // Častice kŕdľa vytvára Swarm sám; tu si len vezme ich obrázky.
        modBus.addListener(RegisterParticleProvidersEvent.class, e -> {
            e.registerSpriteSet(EliteContent.SWARM_MOTH.get(), sprites -> {
                Swarm.moths = sprites;
                return (options, level, x, y, z, xa, ya, za, random) -> null;
            });
            e.registerSpriteSet(EliteContent.SWARM_BUTTERFLY.get(), sprites -> {
                Swarm.butterflies = sprites;
                return (options, level, x, y, z, xa, ya, za, random) -> null;
            });
            e.registerSpriteSet(EliteContent.SWARM_FX.get(), sprites -> {
                Swarm.fx = sprites;
                return (options, level, x, y, z, xa, ya, za, random) -> null;
            });
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            while (KEY_CHANGE.consumeClick()) if (Minecraft.getInstance().screen == null) ClientPacketDistributor.sendToServer(EliteNetwork.Request.of(-1, EliteNetwork.Action.CHANGE, 0));
        });
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> Looks.clear());
        sk.realms.elite.necro.client.NecroClient.init(modBus);
        sk.realms.elite.trial.client.TrialClient.init(modBus);
        sk.realms.elite.client.review.ReviewCapture.initIfEnabled();
    }
}
