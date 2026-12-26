package sk.realms.elite.phantom.client;

import java.util.function.IntUnaryOperator;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.Skin;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.arts.client.ArtsClient;
import sk.realms.elite.dimen.client.DimenClient;
import sk.realms.elite.phantom.Phantom.Power;
import sk.realms.elite.phantom.PhantomContent;
import sk.realms.elite.phantom.PhantomNetwork;
import sk.realms.elite.trial.Seat;

/** Klientska časť Prízraka. Kláves je spoločný s Dimenzionistom, lebo hráč je vždy len jeden z nich. */
public final class PhantomClient {
    public static final KeyMapping KEY = DimenClient.KEY;
    /** Čo o sebe vie Prízrak; {@code null} = hráč ním nie je. */
    static PhantomNetwork.@Nullable Hud now;
    /** Snímky: klamy sa kreslia tak, ako ich vidí cudzí hráč. */
    public static boolean stranger;
    private static long since;

    private PhantomClient() {
    }

    static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    static Identifier icon(String power) { return id("textures/gui/phantom/" + power + ".png"); }

    public static void init(IEventBus modBus) {
        ArtsClient.side(Seat.PHANTOM, new ArtsClient.Side() {
            @Override public Skin skin() { return Skin.MASK; }
            @Override public int powers() { return Power.values().length; }
            @Override public IntUnaryOperator rest() { return PhantomClient::wait; }
            @Override public IntUnaryOperator lasts() { return PhantomClient::lasts; }
            @Override public Component name(int i) { return Component.translatable("realms_elite.phantom.power." + Power.of(i).key()); }

            @Override
            public void icon(GuiGraphicsExtractor g, int i, int x, int y, int size, int tint) { g.blit(RenderPipelines.GUI_TEXTURED, PhantomClient.icon(Power.of(i).key()), x, y, 0, 0, size, size, 32, 32, 32, 32, tint); }

            @Override
            public void use(int i, boolean sneaking) {
                send(PhantomNetwork.Action.SELECT, i);
                send(PhantomNetwork.Action.USE, sneaking ? 1 : 0);
            }

            @Override
            public void wheel(Minecraft mc) {
                if (now != null) mc.setScreen(new MaskWheel(now));
            }
        });
        PhantomNetwork.onFx = Veils::accept;
        PhantomNetwork.onMask = Masks::accept;
        PhantomNetwork.onHud = h -> {
            now = h.selected() < 0 ? null : h;
            since = System.currentTimeMillis();
        };
        modBus.addListener(RegisterMenuScreensEvent.class, e -> e.register(PhantomContent.MENU.get(), PhantomScreen::new));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(PhantomContent.FIGMENT.get(), FigmentRenderer::new);
            e.registerEntityRenderer(PhantomContent.ARMY.get(), FalseArmyRenderer::new);
            e.registerEntityRenderer(PhantomContent.WALL.get(), FalseWallRenderer::new);
        });
        modBus.addListener(EntityRenderersEvent.AddLayers.class, e -> Masks.reload());
        // Za podobami členov (Looks): tvár prekryje aj magickú podobu.
        modBus.addListener(EventPriority.LOW, RegisterRenderStateModifiersEvent.class, e -> e.registerAvatarEntityModifier(new Masks()));
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAboveAll(id("phantom"), MaskHud::render));
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(RenderPlayerEvent.Pre.class, Masks::draw);
        bus.addListener(EventPriority.HIGH, RenderArmEvent.class, Masks::arm);
        bus.addListener(SubmitCustomGeometryEvent.class, Veils::submit);
        bus.addListener(ClientTickEvent.Post.class, e -> tick());
        bus.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            now = null;
            Veils.clear();
            Masks.clear();
        });
    }

    private static int elapsed() { return (int) ((System.currentTimeMillis() - since) / 50); }

    /** Koľko tikov ešte klam odpočíva; −1 = dnes už nepôjde. */
    static int wait(int power) {
        if (now == null || power >= now.waits().size()) return 0;
        int w = now.waits().get(power);
        return w < 0 ? -1 : Math.max(0, w - elapsed());
    }

    /** Koľko tikov ešte klam trvá. */
    static int lasts(int power) { return now == null || power >= now.lasts().size() ? 0 : Math.max(0, now.lasts().get(power) - elapsed()); }

    static void send(PhantomNetwork.Action action, long number) { ClientPacketDistributor.sendToServer(PhantomNetwork.Request.of(action, number)); }

    private static void tick() {
        Veils.tick();
        Minecraft mc = Minecraft.getInstance();
    }
}
