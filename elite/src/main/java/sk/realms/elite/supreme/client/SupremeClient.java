package sk.realms.elite.supreme.client;

import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Input;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.GuideHudLayer;
import sk.realms.economy.client.ui.Ui;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.astral.AstralService;
import sk.realms.elite.core.Supreme;
import sk.realms.elite.supreme.Prologue;
import sk.realms.elite.supreme.SupremeMenu;
import sk.realms.elite.supreme.SupremeNetwork;

/** Čo zakladateľ zo Supreme vidí: čierne slnko nad Dvorom, stmavnutý svet, biele oči cudzincov, vety a úvodnú scénu. */
public final class SupremeClient {
    private static final Identifier LAYER = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "supreme");
    private static SupremeNetwork.Sight sight = new SupremeNetwork.Sight(0, 0, 2);
    /** Vždy hodnota v tomto a predošlom tiku: ako blízko je, ako svieti hviezda, ako je tma na obrazovke. */
    private static final float[] near = new float[2], star = new float[2], black = new float[2];
    private static int time;
    private static SupremeNetwork.@Nullable Line line;
    private static int lineAge;
    private static int shot, shotAge;
    private static @Nullable CameraType before;

    private SupremeClient() {
    }

    public static void init(IEventBus modBus) {
        SupremeNetwork.onSight = s -> {
            // Pri príchode na Dvor je hneď tam, kde má byť, neprilieta spod zeme.
            if (sight.where() == SupremeNetwork.NOWHERE) near[0] = near[1] = s.where() == SupremeNetwork.NEAR ? 1 : 0;
            sight = s;
        };
        SupremeNetwork.onLine = l -> {
            line = l;
            lineAge = 0;
        };
        SupremeNetwork.onScene = SupremeClient::scene;
        modBus.addListener(RegisterMenuScreensEvent.class, e -> e.register(SupremeMenu.TYPE.get(), SupremeScreen::new));
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAboveAll(LAYER, SupremeClient::render));
        GuideHudLayer.quiet(() -> shot > 0);
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(ClientTickEvent.Post.class, e -> tick());
        bus.addListener(SubmitCustomGeometryEvent.class, SupremeClient::submit);
        bus.addListener(ViewportEvent.ComputeFogColor.class, e -> {
            float p = shade((float) e.getPartialTick());
            if (p <= 0) return;
            e.setRed(Mth.lerp(p, e.getRed(), 0.022F));
            e.setGreen(Mth.lerp(p, e.getGreen(), 0.014F));
            e.setBlue(Mth.lerp(p, e.getBlue(), 0.034F));
        });
        bus.addListener(ViewportEvent.RenderFog.class, e -> {
            float p = shade((float) e.getPartialTick());
            if (p <= 0) return;
            e.setNearPlaneDistance(Mth.lerp(p, e.getNearPlaneDistance(), 30));
            e.setFarPlaneDistance(Mth.lerp(p, e.getFarPlaneDistance(), 120));
        });
        // Svetlo Dvora zoslabne; robí sa to na pripravenom stave svetla, takže farby ostanú, len stmavnú.
        bus.addListener(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre.class, e -> {
            float p = shade(1);
            var light = Minecraft.getInstance().gameRenderer.getGameRenderState().lightmapRenderState;
            if (p <= 0 || !light.needsUpdate) return;
            light.skyFactor *= 1 - 0.72F * p;
            light.blockFactor *= 1 - 0.35F * p;
            light.ambientColor = new org.joml.Vector3f(light.ambientColor).mul(1 - 0.6F * p);
        });
        bus.addListener(ViewportEvent.ComputeCameraAngles.class, e -> {
            float[] c = camera((float) e.getPartialTick());
            if (c == null) return;
            e.setYaw(c[0]);
            e.setPitch(c[1]);
        });
        bus.addListener(EventPriority.LOWEST, CalculateDetachedCameraDistanceEvent.class, e -> {
            float[] c = camera(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
            if (c != null) e.setDistance(c[2]);
        });
        bus.addListener(EventPriority.HIGHEST, RenderGuiLayerEvent.Pre.class, e -> {
            if (shot > 0 && !e.getName().equals(LAYER)) e.setCanceled(true);
        });
        // Načítavanie Dvora aj sveta je počas scény len tma.
        bus.addListener(net.neoforged.neoforge.client.event.ScreenEvent.Render.Post.class, e -> {
            if (black[1] > 0.02F && (shot > 0 || loading(e.getScreen()))) e.getGuiGraphics().fill(0, 0, e.getScreen().width, e.getScreen().height, 0xFF000000);
        });
        bus.addListener(MovementInputUpdateEvent.class, e -> {
            if (shot == 0) return;
            if (e.getInput().keyPresses.jump() && shot > Prologue.DARK && shot < Prologue.OUT) ClientPacketDistributor.sendToServer(new SupremeNetwork.Skip());
            e.getInput().keyPresses = Input.EMPTY;
            e.getInput().moveVector = net.minecraft.world.phys.Vec2.ZERO;
        });
        bus.addListener(EventPriority.HIGHEST, InputEvent.InteractionKeyMappingTriggered.class, e -> {
            if (shot == 0) return;
            e.setCanceled(true);
            e.setSwingHand(false);
        });
        bus.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            if (before != null) Minecraft.getInstance().options.setCameraType(before);
            before = null;
            sight = new SupremeNetwork.Sight(0, 0, 2);
            line = null;
            shot = 0;
            for (float[] f : new float[][] {near, star, black}) f[0] = f[1] = 0;
        });
    }

    /** Prebieha úvodná scéna? (Aj pre snímanie.) */
    public static int shot() { return shot; }

    private static boolean court() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.dimension() == AstralService.ASTRAL && !sk.realms.elite.client.AstralSky.mind();
    }

    private static float now(float[] f, float part) { return Mth.lerp(part, f[0], f[1]); }

    /** Koľko svetla Dvora zhasne. */
    private static float shade(float part) { return court() ? Mth.clamp(Math.max(now(near, part), now(star, part) * 0.3F), 0, 1) : 0; }

    /** Násobok farby oblohy. */
    public static Vector4f sky() {
        float l = 1 - 0.82F * shade(1);
        return new Vector4f(l, l, l, 1);
    }

    /** Farba dielu okna s morou podľa toho, na ktorej strane leží; komu Supreme nič neposiela, ten vidí obyčajné okno. */
    public static int glass(float side) {
        int part = side > 0.5F ? Supreme.AUTHORITY : side < -0.5F ? Supreme.ESSENCE : Supreme.CHANGE;
        if ((sight.asleep() & part) != 0) return 0xFF2B2A33;
        return sight.mood() == 1 ? 0xFF97939E : -1;
    }

    // ------------------------------------------------------------------ čas

    private static void go(float[] f, float to, float step) {
        f[0] = f[1];
        f[1] = f[1] < to ? Math.min(to, f[1] + step) : Math.max(to, f[1] - step);
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        time++;
        int w = sight.where();
        go(near, w == SupremeNetwork.NEAR ? 1 : 0, 0.016F);
        go(star, w == SupremeNetwork.NEAR ? 1 : w == SupremeNetwork.CALLING ? 0.4F : 0, 0.03F);
        go(black, shot == Prologue.DARK || shot == Prologue.OUT || black[1] > 0.5F && loading(mc.screen) ? 1 : 0, shot == Prologue.DARK ? 1 : 0.035F);
        if (line != null && ++lineAge > line.ticks()) line = null;
        if (shot == 0) return;
        shotAge++;
        LocalPlayer p = mc.player;
        if (court()) {
            // Hráč stojí čelom k nemu; otáča sa len kamera.
            p.setYRot(180);
            p.setXRot(-8);
            p.yRotO = 180;
            p.xRotO = -8;
            p.yHeadRot = p.yBodyRot = 180;
        }
    }

    // ------------------------------------------------------------------ úvodná scéna

    private static boolean loading(net.minecraft.client.gui.screens.@Nullable Screen s) { return s instanceof net.minecraft.client.gui.screens.LevelLoadingScreen; }

    private static void scene(int next) {
        Minecraft mc = Minecraft.getInstance();
        if (next > 0 && before == null) {
            before = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
        if (next == 0 && before != null) {
            mc.options.setCameraType(before);
            before = null;
        }
        if (next == Prologue.DARK) black[0] = black[1] = 1;
        shot = next;
        shotAge = 0;
    }

    /** Zábery: odkiaľ kam ide smer kamery, sklon a odstup a za koľko tikov. */
    private static final float[][] SHOTS = {null, {180, 0, 4, 180, 0, 4, 1}, {238, 22, 8, 199, -10, 6, 160}, {199, -10, 6, 187, -16, 4.6F, 150}, {-58, 6, 2.7F, -76, 3, 2.2F, 110},
            {194, -16, 4.2F, 188, -15, 3.6F, 80}, {-100, 14, 4.4F, -62, 2, 2.8F, 250}, {184, -14, 4.6F, 198, -13, 7, 130}, {198, -13, 7, 200, -15, 8, 40}};

    private static float @Nullable [] camera(float part) {
        if (shot <= 0 || shot >= SHOTS.length || !court()) return null;
        float[] s = SHOTS[shot];
        float k = Mth.clamp((shotAge + part) / s[6], 0, 1);
        k = k * k * (3 - 2 * k);
        return new float[] {Mth.lerp(k, s[0], s[3]), Mth.lerp(k, s[1], s[4]), Mth.lerp(k, s[2], s[5])};
    }

    // ------------------------------------------------------------------ kreslenie

    private static void submit(SubmitCustomGeometryEvent e) {
        Minecraft mc = Minecraft.getInstance();
        float part = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var cam = e.getLevelRenderState().cameraRenderState;
        if (line != null && line.entity() >= 0 && mc.level != null) {
            Entity who = mc.level.getEntity(line.entity());
            if (who != null) eyes(who, part, e.getPoseStack(), e.getSubmitNodeCollector(), cam.pos);
        }
        if (!court() || sight.where() == SupremeNetwork.NOWHERE) return;
        float n = now(near, part), s = now(star, part);
        n = n * n * (3 - 2 * n);
        Eclipse.draw(e.getPoseStack(), e.getSubmitNodeCollector(), cam.pos, n, time + part);
        if (shot == Prologue.GIFT) Eclipse.gift(e.getPoseStack(), e.getSubmitNodeCollector(), cam.pos, shotAge + part);
        if (s > 0.01F) Eclipse.star(e.getPoseStack(), e.getSubmitNodeCollector(), cam.pos, s, time + part);
    }

    /** Biele svietiace oči cudzinca; na tvári hocijakého tvora podľa jeho výšky očí a šírky hlavy. */
    private static void eyes(Entity who, float part, com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.SubmitNodeCollector out, net.minecraft.world.phys.Vec3 cam) {
        var at = who.getEyePosition(part).subtract(cam);
        float size = Mth.clamp(who.getBbWidth() / 0.6F, 0.5F, 2.5F), pulse = 1 + Mth.sin((time + part) * 0.25F) * 0.1F;
        org.joml.Matrix4f m = new org.joml.Matrix4f().rotateY(-who.getYHeadRot() * Mth.DEG_TO_RAD).rotateX(who.getViewXRot(part) * Mth.DEG_TO_RAD);
        var b = new sk.realms.elite.arts.client.Boxes();
        for (int side = -1; side <= 1; side += 2) {
            float x = side * 0.125F * size, z = 0.27F * size;
            b.shine(m, x, 0, z, 0.13F * size, 0.07F * size, 0.02F, 0xFFFFFFFF).shine(m, x, 0, z, 0.19F * size * pulse, 0.12F * size * pulse, 0.03F, 0x60FFF3D0).shine(m, x, 0, z, 0.3F * size * pulse, 0.2F * size * pulse, 0.035F, 0x26FFF3D0);
        }
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        b.draw(pose, out);
        pose.popPose();
    }

    private static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        float part = delta.getGameTimeDeltaPartialTick(false), dark = now(black, part);
        int w = g.guiWidth(), h = g.guiHeight();
        if (shot > 0) {
            int bar = h / 9;
            g.fill(0, 0, w, bar, 0xFF000000);
            g.fill(0, h - bar, w, h, 0xFF000000);
        }
        if (dark > 0.003F) g.fill(0, 0, w, h, (int) (255 * dark) << 24);
        Font font = mc.font;
        if (shot > Prologue.DARK && shot < Prologue.OUT) {
            Component skip = Component.translatable("realms_elite.supreme.skip", mc.options.keyJump.getTranslatedKeyMessage());
            Ui.textRight(g, font, skip.getString(), w - 10, h - h / 18 - 4, 0xFF6D7179);
        }
        if (line == null || mc.screen != null && shot == 0) return;
        float show = Mth.clamp(Math.min(lineAge + part, line.ticks() - lineAge - part) / 10, 0, 1);
        if (show <= 0.02F) return;
        Component text = Ui.in(Ui.TITLE, SupremeNetwork.text(line.words()));
        List<FormattedCharSequence> rows = font.split(text, Math.min(400, w - 30));
        int high = 15, y = (shot > 0 ? h - h / 9 - 14 : h - 62) - rows.size() * high;
        for (FormattedCharSequence row : rows) {
            int half = font.width(row) / 2;
            g.fill(w / 2 - half - 6, y - 2, w / 2 + half + 6, y + high - 2, (int) (110 * show) << 24);
            g.text(font, row, w / 2 - half, y, (int) (255 * show) << 24 | 0xF6E9C4, false);
            y += high;
        }
    }
}
