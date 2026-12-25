package sk.realms.elite.judge.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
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
import sk.realms.elite.RealmsElite;
import sk.realms.elite.dimen.client.DimenClient;
import sk.realms.elite.judge.JudgeContent;
import sk.realms.elite.judge.JudgeNetwork;

/** Klientska časť Sudcu. Kláves je spoločný s Dimenzionistom a Prízrakom, lebo hráč je vždy len jeden z nich. */
public final class JudgeClient {
    public static final KeyMapping KEY = DimenClient.KEY;
    private static final int HOLD = 6;
    /** Čo o sebe vie Sudca; {@code null} = hráč ním nie je. */
    static JudgeNetwork.@Nullable Hud now;
    private static long since;
    private static int held = -1;

    private JudgeClient() {
    }

    static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    static Identifier icon(String name) { return id("textures/gui/judge/" + name + ".png"); }

    public static void init(IEventBus modBus) {
        JudgeNetwork.onFx = Bonds::accept;
        JudgeNetwork.onRings = r -> Circles.rings(r.rings());
        JudgeNetwork.onSigns = s -> Bonds.signs(s.on());
        JudgeNetwork.onHud = h -> {
            now = h.selected() < 0 ? null : h;
            since = System.currentTimeMillis();
        };
        modBus.addListener(RegisterMenuScreensEvent.class, e -> e.register(JudgeContent.MENU.get(), JudgeScreen::new));
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAboveAll(id("judge"), LawHud::render));
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(SubmitCustomGeometryEvent.class, e -> {
            Circles.submit(e);
            Bonds.submit(e);
        });
        bus.addListener(ClientTickEvent.Post.class, e -> tick());
        bus.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            now = null;
            held = -1;
            clear();
        });
    }

    private static void clear() {
        Circles.clear();
        Bonds.clear();
    }

    private static int elapsed() { return (int) ((System.currentTimeMillis() - since) / 50); }

    /** Koľko tikov ešte moc odpočíva; záporné = koľko herných dní. */
    static int wait(int power) {
        if (now == null || power >= now.waits().size()) return 0;
        int w = now.waits().get(power);
        return w < 0 ? w : Math.max(0, w - elapsed());
    }

    /** Koľko tikov ešte moc trvá. */
    static int lasts(int power) { return now == null || power >= now.lasts().size() ? 0 : Math.max(0, now.lasts().get(power) - elapsed()); }

    static void send(JudgeNetwork.Action action, long number) { ClientPacketDistributor.sendToServer(JudgeNetwork.Request.of(action, number)); }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) clear();
        else if (!mc.isPaused()) {
            Circles.tick(mc.level);
            Bonds.tick(mc.level);
        }
        if (now == null) {
            held = -1;
            return;
        }
        while (KEY.consumeClick()) if (held < 0 && mc.screen == null) held = 0;
        if (held < 0) return;
        if (mc.screen != null || mc.player == null) held = -1;
        else if (!KEY.isDown()) {
            held = -1;
            send(JudgeNetwork.Action.USE, mc.player.isShiftKeyDown() ? 1 : 0);
        } else if (++held >= HOLD) {
            held = -1;
            mc.setScreen(new LawWheel(now));
        }
    }
}
