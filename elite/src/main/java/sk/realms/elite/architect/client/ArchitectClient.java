package sk.realms.elite.architect.client;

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
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.mind.Emotion;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.architect.Architect.Power;
import sk.realms.elite.architect.ArchitectContent;
import sk.realms.elite.architect.ArchitectNetwork;
import sk.realms.elite.arts.client.ArtsClient;
import sk.realms.elite.dimen.client.DimenClient;
import sk.realms.elite.trial.Seat;

/** Klientska časť Architekta mysle. Kláves je spoločný s ostatnými členmi, lebo hráč je vždy len jeden z nich. */
public final class ArchitectClient {
    public static final KeyMapping KEY = DimenClient.KEY;
    private static final ArchitectNetwork.Sight BLIND = new ArchitectNetwork.Sight(-1, java.util.List.of());
    /** Čo o sebe vie Architekt; {@code null} = hráč ním nie je. */
    static ArchitectNetwork.@Nullable Hud now;
    /** Koho práve vníma. */
    static ArchitectNetwork.Sight sight = BLIND;
    private static long since;

    private ArchitectClient() {
    }

    static Component tr(String key, Object... args) { return Component.translatable("realms_elite.architect." + key, args); }

    static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    static Identifier icon(String name) { return id("textures/gui/architect/" + name + ".png"); }

    /** Obrázok emócie; −1 = človek je pokojný. */
    static Identifier feeling(int emotion) { return icon(emotion < 0 ? "calmness" : Emotion.values()[emotion].name().toLowerCase(java.util.Locale.ROOT)); }

    static Component emotion(int emotion) { return emotion < 0 ? tr("calm") : Component.translatable(Emotion.values()[emotion].key()); }

    static void draw(GuiGraphicsExtractor g, Identifier icon, int x, int y, int size, int tint) { g.blit(RenderPipelines.GUI_TEXTURED, icon, x, y, 0, 0, size, size, 32, 32, 32, 32, tint); }

    public static void init(IEventBus modBus) {
        ArtsClient.side(Seat.MIND_ARCHITECT, new ArtsClient.Side() {
            @Override public Skin skin() { return Skin.MIND; }
            @Override public int powers() { return Power.values().length; }
            @Override public IntUnaryOperator rest() { return ArchitectClient::wait; }
            @Override public IntUnaryOperator lasts() { return ArchitectClient::lasts; }
            @Override public Component name(int i) { return tr("power." + Power.of(i).key()); }

            @Override
            public void icon(GuiGraphicsExtractor g, int i, int x, int y, int size, int tint) { g.blit(RenderPipelines.GUI_TEXTURED, ArchitectClient.icon(Power.of(i).key()), x, y, 0, 0, size, size, 32, 32, 32, 32, tint); }

            @Override
            public void use(int i, boolean sneaking) {
                send(ArchitectNetwork.Action.SELECT, i);
                send(ArchitectNetwork.Action.USE, sneaking ? 1 : 0);
            }

            @Override
            public void wheel(Minecraft mc) {
                if (now != null) mc.setScreen(new MindWheel(now));
            }
        });
        ArchitectNetwork.onFx = Thoughts::accept;
        ArchitectNetwork.onSigns = s -> Thoughts.signs(s.on());
        ArchitectNetwork.onSight = s -> sight = s;
        ArchitectNetwork.onHud = h -> {
            now = h.selected() < 0 ? null : h;
            if (now == null) sight = BLIND;
            since = System.currentTimeMillis();
        };
        modBus.addListener(RegisterMenuScreensEvent.class, e -> e.register(ArchitectContent.MENU.get(), ArchitectScreen::new));
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAboveAll(id("architect"), MindHud::render));
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(SubmitCustomGeometryEvent.class, Thoughts::submit);
        bus.addListener(ClientTickEvent.Post.class, e -> tick());
        bus.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            now = null;
            sight = BLIND;
            Thoughts.clear();
        });
    }

    private static int left(java.util.List<Integer> of, int power) {
        return power < 0 || power >= of.size() ? 0 : Math.max(0, of.get(power) - (int) ((System.currentTimeMillis() - since) / 50));
    }

    /** Koľko tikov ešte moc odpočíva. */
    static int wait(int power) { return now == null ? 0 : left(now.waits(), power); }

    /** Koľko tikov ešte moc trvá. */
    static int lasts(int power) { return now == null ? 0 : left(now.lasts(), power); }

    static void send(ArchitectNetwork.Action action, int number) { ClientPacketDistributor.sendToServer(ArchitectNetwork.Request.of(action, number)); }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) Thoughts.clear();
        else if (!mc.isPaused()) Thoughts.tick(mc.level);
    }
}
