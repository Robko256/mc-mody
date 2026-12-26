package sk.realms.elite.reign.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.client.voxel.VoxelModel;
import sk.realms.elite.reign.PlumeNetwork;

/** Obrazy Argosových mocí: vypnutý plášť, pávie koleso, zásah do kupoly, maska zo svetla na cudzej tvári a hlava z môr nad mestom. */
public final class Visions {
    /** Hlava nad mestom: veľkosť kocky v blokoch, veľkosť mory a ako dlho sa skladá (tiky). */
    private static final float HEAD = 0.88F, WING = 0.72F, GATHER = 50;
    private static final Identifier MASK = id("maska"), MASK_BLUE = id("maska_modra"), MOTH = id("mora"), FACE = id("tvar"), GLOW = id("ziara");
    private static int ticks;
    private static final Map<Integer, float[]> GLIDE = new HashMap<>(), WHEEL = new HashMap<>(), MASKS = new HashMap<>();
    private static final Map<Integer, Float> HIT = new HashMap<>(), GUST = new HashMap<>();
    private static PlumeNetwork.@Nullable Head head;
    private static float headSince;
    private static @Nullable List<float[]> face;

    private Visions() {
    }

    private static Identifier id(String name) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/svetlo/" + name + ".png"); }

    static void tick() {
        ticks++;
        // Pávie koleso stojí presne za ním: trup sa dorovná k hlave, aby nebolo natočené bokom.
        var level = Minecraft.getInstance().level;
        if (level != null) for (int id : WHEEL.keySet()) if (wheelLeft(id) > 0 && level.getEntity(id) instanceof net.minecraft.world.entity.LivingEntity e) e.setYBodyRot(Mth.rotLerp(0.5F, e.yBodyRot, e.getYHeadRot()));
    }

    /** Každý bod obrázka tváre je jedna mora: x, y, z v bodoch obrázka od stredu (tvár je mierne vypuklá) a farba. */
    private static List<float[]> face() {
        List<float[]> out = new java.util.ArrayList<>();
        try (var in = Minecraft.getInstance().getResourceManager().open(FACE); var image = com.mojang.blaze3d.platform.NativeImage.read(in)) {
            float w = image.getWidth(), h = image.getHeight();
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                int c = image.getPixel(x, y);
                if (c >>> 24 == 0) continue;
                float a = x + 0.5F - w / 2, b = h / 2 - y - 0.5F;
                out.add(new float[] {a, b, -a * a / w - b * b / h * 0.5F, c >> 16 & 255, c >> 8 & 255, c & 255});
            }
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return out;
    }

    /** Čas obrazov v tikoch; stojí, keď stojí hra. */
    static float now() { return ticks + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false); }

    static void clear() {
        GLIDE.clear();
        WHEEL.clear();
        MASKS.clear();
        HIT.clear();
        GUST.clear();
        head = null;
        face = null;
    }

    static void accept(PlumeNetwork.Fx f) {
        switch (f.kind()) {
            case PlumeNetwork.GLIDE -> GLIDE.put(f.entity(), new float[] {glide(f.entity(), 0), now(), f.ticks() > 0 ? 1 : 0});
            case PlumeNetwork.WHEEL -> WHEEL.put(f.entity(), new float[] {now(), f.ticks()});
            case PlumeNetwork.MASK, PlumeNetwork.MASK_BLUE -> {
                float[] m = MASKS.get(f.entity());
                MASKS.put(f.entity(), new float[] {m == null || m[1] < now() ? now() : m[0], now() + f.ticks(), f.kind() == PlumeNetwork.MASK_BLUE ? 1 : 0});
            }
            case PlumeNetwork.HIT -> HIT.put(f.entity(), now());
            case PlumeNetwork.SNAP_FX -> GUST.put(f.entity(), now());
            default -> { }
        }
    }

    static void accept(PlumeNetwork.Head h) {
        head = h;
        headSince = now();
    }

    public static boolean gliding(int entity) { return GLIDE.get(entity) instanceof float[] g && g[2] > 0; }

    /** Ako veľmi je plášť vypnutý na kĺzanie (0–1). */
    public static float glide(int entity, float time) {
        float[] g = GLIDE.get(entity);
        if (g == null) return 0;
        float k = Morphs.smooth(0, 8, now() - g[1]);
        return g[0] + (g[2] - g[0]) * k;
    }

    /** Vietor po lusknutí: plášť nadvihne a zase klesne. */
    public static float gust(int entity, float time) {
        Float at = GUST.get(entity);
        float t = at == null ? 99 : now() - at;
        return t > 40 ? 0 : Morphs.smooth(6, 10, t) - Morphs.smooth(12, 40, t);
    }

    /** Zásah do kupoly (1 = práve teraz). */
    public static float hit(int entity, float time) {
        Float at = HIT.get(entity);
        return at == null ? 0 : Math.max(0, 1 - (now() - at) / 9);
    }

    /** Sekundy od roztvorenia pávieho kolesa a koľko mu ešte zostáva; 0 = nie je. */
    public static float wheel(int entity) { return WHEEL.get(entity) instanceof float[] w ? (now() - w[0]) / 20 : 0; }

    public static float wheelLeft(int entity) { return WHEEL.get(entity) instanceof float[] w ? (w[0] + w[1] - now()) / 20 : 0; }

    /** Jedna mora otočená k divákovi; krídla sa zužujú a rozširujú ako pri mávaní. */
    static void moth(PoseStack.Pose at, VertexConsumer out, Quaternionf eye, float x, float y, float z, float size, float beat, int color) {
        float wide = size * (0.55F + 0.45F * Mth.sin(beat));
        Vector3f a = eye.transform(new Vector3f(wide, 0, 0)), b = eye.transform(new Vector3f(0, size, 0));
        for (int i = 0; i < 4; i++) {
            float u = i == 0 || i == 3 ? -1 : 1, v = i < 2 ? -1 : 1;
            out.addVertex(at, x + a.x * u + b.x * v, y + a.y * u + b.y * v, z + a.z * u + b.z * v).setColor(color).setUv(u * 0.5F + 0.5F, 0.5F - v * 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(at, 0, 1, 0);
        }
    }

    static void submit(SubmitCustomGeometryEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || MASKS.isEmpty() && head == null) return;
        float now = now(), part = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var cam = e.getLevelRenderState().cameraRenderState;
        PoseStack pose = e.getPoseStack();
        MASKS.values().removeIf(m -> now > m[1] + 8);
        MASKS.forEach((entity, m) -> {
            Entity who = mc.level.getEntity(entity);
            if (who == null || who == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) return;
            float show = Morphs.smooth(0, 7, now - m[0]) * (1 - Morphs.smooth(m[1], m[1] + 8, now));
            face(who, part, show, m[2] > 0, pose, e.getSubmitNodeCollector(), cam.pos);
        });
        if (head == null) return;
        float t = now - headSince;
        if (t > head.ticks()) head = null;
        else head(head, t, pose, e.getSubmitNodeCollector(), cam.pos, cam.orientation);
    }

    /** Svetelný obrys masky pred tvárou, dve krídla sa jemne chvejú. Tak je vidieť, že sa cez človeka práve pozerá alebo hovorí Argos. */
    private static void face(Entity who, float part, float show, boolean blue, PoseStack pose, SubmitNodeCollector out, Vec3 eye) {
        if (show <= 0.01F) return;
        Vec3 at = who.getEyePosition(part).subtract(eye);
        float size = Mth.clamp(who.getBbWidth() / 0.6F, 0.6F, 3), far = Math.max(0.3F, who.getBbWidth() * 0.52F), t = now();
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(Axis.YP.rotationDegrees(-who.getYHeadRot()));
        pose.mulPose(Axis.XP.rotationDegrees(who.getViewXRot(part)));
        pose.translate(0, 0.02F, far);
        int color = (int) (235 * show) << 24 | 0xFFFFFF;
        float w = 0.44F * size * (0.7F + 0.3F * show), h = 0.33F * size;
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotation(side * (0.42F + Mth.sin(t * 0.35F) * 0.12F)));
            float x = side * w, u = side > 0 ? 0 : 1;
            out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(blue ? MASK_BLUE : MASK), (p, b) -> {
                corner(p, b, 0, -h, 0.5F, 1, color);
                corner(p, b, x, -h, u, 1, color);
                corner(p, b, x, h, u, 0, color);
                corner(p, b, 0, h, 0.5F, 0, color);
            });
            pose.popPose();
        }
        pose.popPose();
    }

    private static void corner(PoseStack.Pose p, VertexConsumer b, float x, float y, float u, float v, int color) {
        b.addVertex(p, x, y, 0).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, 0, 1, 0);
    }

    /** Obrovská hlava v maske zložená z môr: priletia zo všetkých strán, držia tvar a nakoniec sa rozletia. */
    private static void head(PlumeNetwork.Head h, float t, PoseStack pose, SubmitNodeCollector out, Vec3 eye, Quaternionf cam) {
        if (face == null) face = face();
        List<float[]> dots = face;
        pose.pushPose();
        pose.translate(h.x() - eye.x, h.y() - eye.y, h.z() - eye.z);
        float yaw = -h.yaw() * Mth.DEG_TO_RAD + Mth.sin(t * 0.03F) * 0.12F, nod = Mth.sin(t * 0.045F) * 0.05F;
        Quaternionf turn = new Quaternionf().rotateY(yaw).rotateX(nod);
        float glow = Morphs.smooth(0, GATHER, t) * (1 - Morphs.smooth(h.ticks() - GATHER, h.ticks() - 4, t));
        out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(GLOW), (p, b) -> {
            Vector3f v = new Vector3f();
            for (int i = 0; i < 4; i++) {
                float u = i == 0 || i == 3 ? -1 : 1, k = i < 2 ? -1 : 1;
                turn.transform(v.set(u * 48, k * 48, -14));
                b.addVertex(p, v.x, v.y, v.z).setColor((int) (255 * glow) << 24 | 0xFFFFFF).setUv(u * 0.5F + 0.5F, 0.5F - k * 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, 0, 1, 0);
            }
        });
        out.order(1).submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(MOTH), (p, b) -> {
            Vector3f v = new Vector3f();
            for (int i = 0; i < dots.size(); i++) {
                float[] d = dots.get(i);
                float seed = i * 0.6180F % 1, in = Morphs.smooth(seed * GATHER * 0.5F, seed * GATHER * 0.5F + GATHER * 0.5F, t), away = Morphs.smooth(h.ticks() - GATHER + seed * 20, h.ticks() - 4, t), off = 1 - in + away;
                turn.transform(v.set(d[0], d[1], d[2]).mul(HEAD));
                float angle = i * 2.399F + t * 0.05F, r = off * (24 + seed * 40);
                v.add(Mth.cos(angle) * r, off * (seed * 18 - 8) + Mth.sin(t * 0.13F + i) * 0.09F, Mth.sin(angle) * r);
                int color = (int) (255 * Mth.clamp(1.15F - off, 0, 1)) << 24 | (int) d[3] << 16 | (int) d[4] << 8 | (int) d[5];
                moth(p, b, cam, v.x, v.y, v.z, WING * (0.8F + seed * 0.4F), t * 0.7F + i * 1.7F, color);
            }
        });
        pose.popPose();
    }
}
