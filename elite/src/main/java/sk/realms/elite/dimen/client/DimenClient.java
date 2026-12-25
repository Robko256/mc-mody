package sk.realms.elite.dimen.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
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
import org.lwjgl.glfw.GLFW;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.dimen.DimenContent;
import sk.realms.elite.dimen.DimenNetwork;

/** Klientska časť Dimenzionistu a kláves jeho mocí: krátky stisk použije vybranú, podržaný otvorí koleso. */
public final class DimenClient {
    public static final KeyMapping KEY = new KeyMapping("key.realms_elite.rift", GLFW.GLFW_KEY_R, KeyMapping.Category.GAMEPLAY);
    private static final int HOLD = 6;
    /** Čo o sebe vie Dimenzionista; {@code null} = hráč ním nie je. */
    static DimenNetwork.@Nullable Hud now;
    static long since;
    private static int held = -1;

    private DimenClient() {
    }

    static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    static Identifier icon(String power) { return id("textures/gui/dimen/" + power + ".png"); }

    public static void init(IEventBus modBus) {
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
            held = -1;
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
        Minecraft mc = Minecraft.getInstance();
        if (now == null) held = -1;
        else while (KEY.consumeClick()) if (held < 0 && mc.screen == null) held = 0;
        if (held < 0) return;
        if (mc.screen != null || now == null || mc.player == null) held = -1;
        else if (!KEY.isDown()) {
            held = -1;
            mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            send(DimenNetwork.Action.USE, mc.player.isShiftKeyDown() ? 1 : 0);
        } else if (++held >= HOLD) {
            held = -1;
            mc.setScreen(new RiftWheel(now));
        }
    }
}
