package sk.realms.elite.arts.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.common.NeoForge;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import sk.realms.economy.client.ui.Skin;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.arts.Act;
import sk.realms.elite.arts.ArtsContent;
import sk.realms.elite.arts.ArtsNetwork;
import sk.realms.elite.dimen.client.DimenClient;
import sk.realms.elite.trial.Seat;

/**
 * Klávesy šiestich členov na jednom mieste: R úder (podržať = koleso), G keď ich je veľa, C úder do konca, dvojitý medzerník pohyb,
 * Alt + 1 až 8 ostatné moci. Kláves len povie, čo hráč chce; či to ide, rozhodne server.
 */
public final class ArtsClient {
    public static final KeyMapping CROWD = new KeyMapping("key.realms_elite.crowd", GLFW.GLFW_KEY_G, KeyMapping.Category.GAMEPLAY), FINISH = new KeyMapping("key.realms_elite.finish", GLFW.GLFW_KEY_C, KeyMapping.Category.GAMEPLAY);
    /** Ten istý pohyb ako dvojitý medzerník; treba ho tomu, komu dvojitý medzerník zapína lietanie. */
    public static final KeyMapping DASH = new KeyMapping("key.realms_elite.dash", GLFW.GLFW_KEY_X, KeyMapping.Category.GAMEPLAY);
    static final KeyMapping[] POWERS = new KeyMapping[8];
    private static final int HOLD = 4, TWICE = 7;

    static {
        for (int i = 0; i < POWERS.length; i++) POWERS[i] = new KeyMapping("key.realms_elite.power." + (i + 1), KeyConflictContext.IN_GAME, KeyModifier.ALT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_1 + i, KeyMapping.Category.GAMEPLAY);
    }

    /** Čo člen dodá spoločným klávesom: farbu, svoje moci a koleso. Moci sú v poradí kolesa. */
    public interface Side {
        Skin skin();

        int powers();

        void icon(GuiGraphicsExtractor g, int power, int x, int y, int size, int tint);

        IntUnaryOperator rest();

        IntUnaryOperator lasts();

        Component name(int power);

        void use(int power, boolean sneaking);

        void wheel(Minecraft mc);

        /** Kým to platí, klávesy patria niečomu inému (Vládca sa pozerá očami zvieraťa). */
        default boolean away() { return false; }
    }

    private static final Map<Seat, Side> SIDES = new EnumMap<>(Seat.class);
    private static ArtsNetwork.@Nullable Hud now;
    private static long since;
    private static int held = -1, sinceJump = 99, last = -1;
    /** Mieri na niekoho na dosah úderu do konca; sú okolo aspoň traja. Počíta sa štyrikrát za sekundu. */
    static boolean aimed, crowd;
    private static boolean jumped;

    private ArtsClient() {
    }

    /** Znak alebo vlna, ktoré si kreslí sám klient (staršie moci členov). */
    public static void emblem(sk.realms.elite.arts.ArtsNetwork.Emblem what, net.minecraft.world.entity.@org.jspecify.annotations.Nullable Entity on, net.minecraft.world.phys.Vec3 at, boolean breaks) {
        Scenes.accept(new sk.realms.elite.arts.ArtsNetwork.Fx(sk.realms.elite.arts.ArtsNetwork.Show.EMBLEM.ordinal(), 0, on == null ? 0 : on.getId(), at, at, breaks ? 26 : 22, what.ordinal() + (breaks ? 100 : 0), java.util.List.of()));
    }

    public static void wave(net.minecraft.world.phys.Vec3 at, int radius, int color) {
        Scenes.accept(new sk.realms.elite.arts.ArtsNetwork.Fx(sk.realms.elite.arts.ArtsNetwork.Show.WAVE.ordinal(), 0, 0, at, at, 12 + radius * 2, radius, java.util.List.of(color)));
    }

    public static void side(Seat seat, Side side) { SIDES.put(seat, side); }

    static @Nullable Seat seat() { return now == null ? null : Seat.of(now.seat()); }

    static @Nullable Side side() { return now == null ? null : SIDES.get(seat()); }

    /** Naposledy použitá moc z kolesa alebo čísla; −1 = žiadna. */
    static int last() {
        Side s = side();
        return s == null || last >= s.powers() ? -1 : last;
    }

    private static boolean prey(LocalPlayer p, net.minecraft.world.entity.LivingEntity e) {
        var bond = sk.realms.elite.necro.Bond.of(e);
        var kin = sk.realms.elite.beast.Kin.of(e);
        return e != p && e.isAlive() && !e.isSpectator() && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand) && (bond == null || !bond.owner().equals(p.getUUID())) && (kin == null || !kin.owner().equals(p.getUUID()));
    }

    private static void look(LocalPlayer p) {
        if (p.tickCount % 5 != 0) return;
        var near = p.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, p.getBoundingBox().inflate(18), e -> prey(p, e));
        var eye = p.getEyePosition();
        var look = p.getViewVector(1);
        aimed = near.stream().anyMatch(e -> e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) > 0.97 && p.hasLineOfSight(e));
        crowd = near.stream().filter(e -> e.distanceToSqr(p) < 100).limit(3).count() == 3;
    }

    static int wait(Act a) { return now == null || a.ordinal() >= now.waits().size() ? 0 : Math.max(0, now.waits().get(a.ordinal()) - (int) ((System.currentTimeMillis() - since) / 50)); }

    /** Moc vybraná na kolese alebo číslom sa hneď použije. */
    public static void power(int i) {
        Side s = side();
        LocalPlayer p = Minecraft.getInstance().player;
        if (s == null || p == null || i < 0 || i >= s.powers()) return;
        last = i;
        s.use(i, p.isShiftKeyDown());
    }

    public static void init(IEventBus modBus) {
        ArtsNetwork.onHud = h -> {
            if (now == null || now.seat() != h.seat()) last = -1;
            now = h.seat() < 0 ? null : h;
            since = System.currentTimeMillis();
        };
        ArtsNetwork.onFx = Scenes::accept;
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> {
            e.register(CROWD);
            e.register(FINISH);
            e.register(DASH);
            for (KeyMapping k : POWERS) e.register(k);
        });
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> e.registerEntityRenderer(ArtsContent.MAZE_WALL.get(), MazeWallRenderer::new));
        modBus.addListener(RegisterRenderStateModifiersEvent.class, ArtsClient::states);
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAboveAll(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "arts"), ArtsHud::render));
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOW, RenderLivingEvent.Pre.class, Scenes::before);
        bus.addListener(RenderLivingEvent.Post.class, Scenes::after);
        bus.addListener(SubmitCustomGeometryEvent.class, Scenes::submit);
        bus.addListener(ClientTickEvent.Post.class, e -> tick());
        bus.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            now = null;
            held = -1;
            Scenes.clear();
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void states(RegisterRenderStateModifiersEvent e) { e.registerEntityModifier((Class) LivingEntityRenderer.class, (entity, state) -> Scenes.mark((net.minecraft.world.entity.Entity) entity, (net.minecraft.client.renderer.entity.state.EntityRenderState) state)); }

    private static void send(Act a) { ClientPacketDistributor.sendToServer(new ArtsNetwork.Request(a.ordinal())); }

    /** Klikol a má ho kto použiť? Kliky sa zbierajú len vtedy, keď hráč koná za člena, inak by zmizli Argosovi. */
    private static boolean clicked(KeyMapping k, boolean free) {
        boolean out = false;
        while (k.consumeClick()) out = true;
        return out && free;
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) Scenes.clear();
        else if (!mc.isPaused()) Scenes.tick();
        Side s = side();
        if (s == null || mc.player == null || s.away()) {
            held = -1;
            return;
        }
        look(mc.player);
        boolean free = mc.screen == null;
        if (clicked(CROWD, free)) send(Act.CROWD);
        if (clicked(FINISH, free)) send(Act.FINISH);
        if (clicked(DASH, free)) send(Act.DASH);
        for (int i = 0; i < POWERS.length; i++) if (clicked(POWERS[i], free)) power(i);
        dash(mc, free);
        KeyMapping key = DimenClient.KEY;
        if (clicked(key, free) && held < 0) held = 0;
        if (held < 0) return;
        if (!free) held = -1;
        else if (!key.isDown()) {
            held = -1;
            send(Act.STRIKE);
        } else if (++held >= HOLD) {
            held = -1;
            s.wheel(mc);
        }
    }

    private static void dash(Minecraft mc, boolean free) {
        boolean down = mc.options.keyJump.isDown();
        sinceJump++;
        if (down && !jumped && free) {
            if (sinceJump <= TWICE && !mc.player.getAbilities().mayfly && !mc.player.isInWater()) {
                send(Act.DASH);
                sinceJump = 99;
            } else sinceJump = 0;
        }
        jumped = down;
    }

    static List<Act> acts() { return List.of(Act.values()); }
}
