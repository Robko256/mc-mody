package sk.realms.elite.reign.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;
import sk.realms.elite.reign.ReignContent;
import sk.realms.elite.reign.ReignMenu;

/** Klávesy, okno a telá Autority a Esencie. Kto zakladateľom nie je, tomu server želania zahodí. */
public final class ReignClient {
    public static final KeyMapping KEY = new KeyMapping("key.realms_elite.reign", GLFW.GLFW_KEY_G, KeyMapping.Category.GAMEPLAY), STEP = new KeyMapping("key.realms_elite.step", GLFW.GLFW_KEY_X, KeyMapping.Category.GAMEPLAY);

    private ReignClient() {
    }

    public static void init(IEventBus modBus) {
        PlumeClient.init(modBus);
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> {
            e.register(KEY);
            e.register(STEP);
        });
        modBus.addListener(RegisterMenuScreensEvent.class, e -> e.register(ReignContent.MENU.get(), ReignScreen::new));
        modBus.addListener(net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent.class, e -> e.registerEntityModifier(AgentRenderer.class, AgentRenderer::modify));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(ReignContent.AGENT.get(), AgentRenderer::new);
            e.registerEntityRenderer(ReignContent.HUMAN.get(), CreatedRenderer::new);
            e.registerEntityRenderer(ReignContent.GUARD.get(), c -> new BeastRenderer(c, "guard"));
            e.registerEntityRenderer(ReignContent.HOUND.get(), c -> new BeastRenderer(c, "hound"));
            e.registerEntityRenderer(ReignContent.RAVEN.get(), c -> new BeastRenderer(c, "raven"));
            ReignContent.SENTI.forEach((k, t) -> e.registerEntityRenderer(t.get(), c -> new AmokRenderer(c, k)));
            e.registerEntityRenderer(ReignContent.ECHO.get(), EchoRenderer::new);
            e.registerEntityRenderer(ReignContent.PROP.get(), PropRenderer::new);
            e.registerEntityRenderer(ReignContent.PEAFOWL.get(), c -> new BeastRenderer(c, "pav"));
            e.registerEntityRenderer(ReignContent.BUBBLE.get(), c -> new BeastRenderer(c, "bubble"));
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            while (KEY.consumeClick()) ask(ReignMenu.KEY_OPEN);
            while (STEP.consumeClick()) ask(ReignMenu.KEY_STEP);
        });
    }

    private static void ask(int what) { if (Minecraft.getInstance().screen == null) ClientPacketDistributor.sendToServer(new ReignMenu.Request(-1, what, 0, "")); }
}
