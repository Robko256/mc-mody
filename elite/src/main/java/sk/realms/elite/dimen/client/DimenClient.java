package sk.realms.elite.dimen.client;

import java.util.function.IntUnaryOperator;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import sk.realms.economy.client.ui.Skin;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.arts.client.ArtsClient;
import sk.realms.elite.dimen.Dimen.Power;
import sk.realms.elite.dimen.DimenContent;
import sk.realms.elite.dimen.DimenNetwork;
import sk.realms.elite.trial.Seat;

/** Klientska časť Dimenzionistu a kláves jeho mocí: krátky stisk použije vybranú, podržaný otvorí koleso. */
public final class DimenClient {
    public static final KeyMapping KEY = new KeyMapping("key.realms_elite.rift", GLFW.GLFW_KEY_R, KeyMapping.Category.GAMEPLAY);
    /** Čo o sebe vie Dimenzionista; {@code null} = hráč ním nie je. */
    static DimenNetwork.@Nullable Hud now;
    static long since;

    private DimenClient() {
    }

    static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    static Identifier icon(String power) { return id("textures/gui/dimen/" + power + ".png"); }

    public static void init(IEventBus modBus) {
        ArtsClient.side(Seat.DIMENSIONIST, new ArtsClient.Side() {
            @Override public Skin skin() { return Skin.RIFT; }
            @Override public int powers() { return Power.values().length; }
            @Override public IntUnaryOperator rest() { return DimenClient::wait; }
            @Override public IntUnaryOperator lasts() { return i -> 0; }
            @Override public Component name(int i) { return Component.translatable("realms_elite.dimen.power." + Power.of(i).key()); }

            @Override
            public void icon(GuiGraphicsExtractor g, int i, int x, int y, int size, int tint) { g.blit(RenderPipelines.GUI_TEXTURED, DimenClient.icon(Power.of(i).key()), x, y, 0, 0, size, size, 32, 32, 32, 32, tint); }

            @Override
            public void use(int i, boolean sneaking) {
                send(DimenNetwork.Action.SELECT, i);
                send(DimenNetwork.Action.USE, sneaking ? 1 : 0);
            }

            @Override
            public void wheel(Minecraft mc) {
                if (now != null) mc.setScreen(new RiftWheel(now));
            }
        });
        DimenNetwork.onFx = Rifts::accept;
        DimenNetwork.onHud = DimenClient::accept;
        modBus.addListener(RegisterMenuScreensEvent.class, e -> e.register(DimenContent.MENU.get(), DimenScreen::new));
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> e.register(KEY));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerBlockEntityRenderer(DimenContent.GATE_BE.get(), GateRenderer::new);
            e.registerBlockEntityRenderer(DimenContent.ANCHOR_BE.get(), AnchorRenderer::new);
        });
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAboveAll(id("rift"), RiftHud::render));
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(SubmitCustomGeometryEvent.class, Rifts::submit);
        bus.addListener(ClientTickEvent.Post.class, e -> tick());
        bus.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            now = null;
            Rifts.clear();
        });
    }

    private static void accept(DimenNetwork.Hud h) {
        now = h.selected() < 0 ? null : h;
        since = System.currentTimeMillis();
    }

    /** Koľko tikov ešte moc odpočíva. */
    static int wait(int power) {
        if (now == null || power >= now.waits().size()) return 0;
        return Math.max(0, now.waits().get(power) - (int) ((System.currentTimeMillis() - since) / 50));
    }

    static void send(DimenNetwork.Action action, long number) { ClientPacketDistributor.sendToServer(DimenNetwork.Request.of(action, number)); }

    private static void tick() {
        Rifts.tick();
    }
}
