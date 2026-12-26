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

/** Obrazy Argosových mocí: kĺzanie s pávím chvostom, pávie koleso, zásah do kupoly, maska zo svetla a žiara v očiach na cudzej tvári a hlava z môr nad mestom ({@link Visage}). */
public final class Visions {
    /** Hlava nad mestom: polomer tváre v blokoch, veľkosť mory, šírka žiary za ňou a ako dlho sa skladá (tiky). */
    private static final float HEAD = 23, WING = 1.3F, GLOWS = 110, GATHER = 50;
    private static final Identifier MASK = id("maska"), MASK_BLUE = id("maska_modra"), MOTH = id("mora"), PLAIN = id("mora_biela"), GLOW = id("ziara");
    /** Farby tmavých môr koruny a masky. */
    private static final int[] DARK = {0x2A1E42, 0x1B132C, 0x3A2A5C, 0x21173A, 0x150F22};
    private static int ticks;
    private static final Map<Integer, float[]> GLIDE = new HashMap<>(), WHEEL = new HashMap<>(), MASKS = new HashMap<>(), GAZES = new HashMap<>(), SCENTS = new HashMap<>();
    /** Náklon tela v zákrute pri lete a kĺzaní (radiány): predošlý a terajší tik. */
    private static final Map<Integer, float[]> BANK = new HashMap<>();
    private static final Map<Integer, Float> HIT = new HashMap<>(), GUST = new HashMap<>();
    private static PlumeNetwork.@Nullable Head head;
    private static float headSince, talk, mouth;
    private static @Nullable List<Visage.Mote> face;

    private Visions() {
    }

    private static Identifier id(String name) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/svetlo/" + name + ".png"); }

    static void tick() {
        ticks++;
        // Pávie koleso stojí presne za ním: trup sa dorovná k hlave, aby nebolo natočené bokom.
        var level = Minecraft.getInstance().level;
        if (level != null) for (int id : WHEEL.keySet()) if (wheelLeft(id) > 0 && level.getEntity(id) instanceof net.minecraft.world.entity.LivingEntity e) e.setYBodyRot(Mth.rotLerp(0.5F, e.yBodyRot, e.getYHeadRot()));
        if (level == null) return;
        for (var p : level.players()) {
            boolean flies = gliding(p.getId()) || sk.realms.elite.client.Looks.of(p.getUUID()) == sk.realms.elite.core.Reign.MOTH;
            float[] b = BANK.get(p.getId());
            if (b == null && !flies) continue;
            float was = b == null ? 0 : b[1], to = flies ? Mth.clamp(Mth.wrapDegrees(p.getYRot() - p.yRotO) * 0.07F, -0.6F, 0.6F) : 0, now = Mth.lerp(0.14F, was, to);
            if (!flies && Math.abs(now) < 0.004F) BANK.remove(p.getId());
            else BANK.put(p.getId(), new float[] {was, now});
            // Pri kĺzaní telo ide tam, kam letí, nie za hlavou.
            if (gliding(p.getId())) p.setYBodyRot(Mth.rotLerp(0.35F, p.yBodyRot, p.getYRot()));
        }
    }

    /** Náklon v zákrute, kladný doprava. */
    public static float bank(int entity) {
        float[] b = BANK.get(entity);
        return b == null ? 0 : Mth.lerp(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false), b[0], b[1]);
    }

    /** Čas obrazov v tikoch; stojí, keď stojí hra. */
    static float now() { return ticks + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false); }

    static void clear() {
        GLIDE.clear();
        WHEEL.clear();
        MASKS.clear();
        GAZES.clear();
        SCENTS.clear();
        BANK.clear();
        HIT.clear();
        GUST.clear();
        Acts.clear();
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
            case PlumeNetwork.GAZE, PlumeNetwork.GAZE_BLUE -> GAZES.put(f.entity(), new float[] {now(), now() + f.ticks(), f.kind() == PlumeNetwork.GAZE_BLUE ? 1 : 0});
            case PlumeNetwork.SCENT -> SCENTS.put(f.entity(), new float[] {SCENTS.get(f.entity()) instanceof float[] m ? m[0] : now(), now() + f.ticks()});
            case PlumeNetwork.TALK -> talk = now() + f.ticks();
            case PlumeNetwork.HOST -> Morphs.host(f.entity(), f.ticks());
            case PlumeNetwork.VANISH -> Morphs.vanish(f.entity(), f.ticks() - 1);
            case PlumeNetwork.RETURN -> Morphs.back(f.entity(), f.ticks() - 1);
            case PlumeNetwork.GROW -> Morphs.grow(f.entity());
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

    /** Jedna mora: dve krídla sa skladajú okolo tela, každé je polovica obrázka. */
    private static void moth(PoseStack.Pose at, VertexConsumer out, Vector3f mid, Vector3f side, Vector3f up, Vector3f face, float size, float beat, int color) {
        float open = 0.25F + 0.55F * Mth.sin(beat), c = Mth.cos(open) * size, s = Mth.sin(open) * size;
        for (int w = -1; w <= 1; w += 2) for (int i = 0; i < 4; i++) {
            float u = i == 0 || i == 3 ? 0 : w, v = (i < 2 ? -1 : 1) * size;
            out.addVertex(at, mid.x + side.x * u * c + face.x * Math.abs(u) * s + up.x * v, mid.y + side.y * u * c + face.y * Math.abs(u) * s + up.y * v, mid.z + side.z * u * c + face.z * Math.abs(u) * s + up.z * v)
                    .setColor(color).setUv(u * 0.5F + 0.5F, v > 0 ? 0 : 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(at, 0, 1, 0);
        }
    }

    static void submit(SubmitCustomGeometryEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || MASKS.isEmpty() && GAZES.isEmpty() && SCENTS.isEmpty() && head == null && Acts.none() && !Morphs.dying()) return;
        float now = now(), part = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var cam = e.getLevelRenderState().cameraRenderState;
        PoseStack pose = e.getPoseStack();
        Acts.submit(pose, e.getSubmitNodeCollector(), cam);
        Morphs.vanish(pose, e.getSubmitNodeCollector(), cam);
        MASKS.values().removeIf(m -> now > m[1] + 8);
        MASKS.forEach((entity, m) -> {
            Entity who = mc.level.getEntity(entity);
            if (who == null || who == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) return;
            float show = Morphs.smooth(0, 7, now - m[0]) * (1 - Morphs.smooth(m[1], m[1] + 8, now));
            face(who, part, show, m[2] > 0, pose, e.getSubmitNodeCollector(), cam.pos);
        });
        GAZES.values().removeIf(m -> now > m[1] + 4);
        GAZES.forEach((entity, m) -> {
            Entity who = mc.level.getEntity(entity);
            if (who != null && (who != mc.getCameraEntity() || !mc.options.getCameraType().isFirstPerson())) gaze(who, part, m[2] > 0, pose, e.getSubmitNodeCollector(), cam.pos);
        });
        SCENTS.values().removeIf(m -> now > m[1] + 10);
        SCENTS.forEach((entity, m) -> {
            Entity who = mc.level.getEntity(entity);
            if (who != null) scent(who, part, Morphs.smooth(0, 10, now - m[0]) * (1 - Morphs.smooth(m[1], m[1] + 10, now)), pose, e.getSubmitNodeCollector(), cam.pos, cam.orientation);
        });
        if (head == null) return;
        float t = now - headSince;
        if (t > head.ticks()) head = null;
        else head(head, t, pose, e.getSubmitNodeCollector(), cam.pos);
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
        float w = 0.33F * size * (0.7F + 0.3F * show), h = 0.25F * size;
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

    /** Fialová žiara okolo človeka so silným citom; vidí ju len Argos, kým letí ako akuma. */
    private static void scent(Entity who, float part, float show, PoseStack pose, SubmitNodeCollector out, Vec3 eye, Quaternionf cam) {
        Vec3 at = who.getPosition(part).add(0, who.getBbHeight() * 0.6, 0).subtract(eye);
        // Zďaleka sa žiara zväčší, aby sa dal človek nájsť aj cez ulicu.
        float pulse = 1 + Mth.sin(now() * 0.16F + who.getId()) * 0.1F, r = (1.5F + (float) Math.min(1.6, at.length() * 0.04)) * pulse;
        int c = (int) (255 * show), color = 0xFF000000 | c << 16 | c << 8 | c;
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(cam);
        out.submitCustomGeometry(pose, RenderTypes.eyes(GLOW), (p, b) -> {
            for (float k = 0.45F; k <= 1; k += 0.55F) {
                corner(p, b, -r * k, -r * k * 1.25F, 0, 1, color);
                corner(p, b, r * k, -r * k * 1.25F, 1, 1, color);
                corner(p, b, r * k, r * k * 1.25F, 1, 0, color);
                corner(p, b, -r * k, r * k * 1.25F, 0, 0, color);
            }
        });
        pose.popPose();
    }

    /** V kom Argos je, tomu len svietia oči; veľké bytosti majú oči vlastné. */
    private static void gaze(Entity who, float part, boolean blue, PoseStack pose, SubmitNodeCollector out, Vec3 eye) {
        if (who.getBbWidth() > 0.9F) return;
        Vec3 at = who.getEyePosition(part).subtract(eye);
        float size = who.getBbWidth() / 0.6F, r = 0.075F * size * (1 + Mth.sin(now() * 0.2F) * 0.12F);
        int color = blue ? 0xFF9CC0FF : 0xFFE2C8FF;
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(Axis.YP.rotationDegrees(-who.getYHeadRot()));
        pose.mulPose(Axis.XP.rotationDegrees(who.getViewXRot(part)));
        pose.translate(0, 0, 0.29F * size);
        out.submitCustomGeometry(pose, RenderTypes.eyes(GLOW), (p, b) -> {
            for (int side = -1; side <= 1; side += 2) for (int k = 1; k <= 2; k++) {
                float x = side * 0.115F * size, w = r * k, h = r * k * 0.62F;
                corner(p, b, x - w, -h, 0, 1, color);
                corner(p, b, x + w, -h, 1, 1, color);
                corner(p, b, x + w, h, 1, 0, color);
                corner(p, b, x - w, h, 0, 0, color);
            }
        });
        pose.popPose();
    }

    private static void corner(PoseStack.Pose p, VertexConsumer b, float x, float y, float u, float v, int color) {
        b.addVertex(p, x, y, 0).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, 0, 1, 0);
    }

    /** Obrovská hlava v maske zložená z môr: priletia zo všetkých strán, držia tvar a nakoniec sa rozletia. */
    private static void head(PlumeNetwork.Head h, float t, PoseStack pose, SubmitNodeCollector out, Vec3 eye) {
        if (face == null) face = Visage.motes();
        List<Visage.Mote> dots = face;
        pose.pushPose();
        pose.translate(h.x() - eye.x, h.y() - eye.y, h.z() - eye.z);
        float yaw = -h.yaw() * Mth.DEG_TO_RAD + Mth.sin(t * 0.03F) * 0.14F, nod = 0.3F + Mth.sin(t * 0.045F) * 0.06F;
        Quaternionf turn = new Quaternionf().rotateY(yaw).rotateX(nod);
        float glow = Morphs.smooth(0, GATHER, t) * (1 - Morphs.smooth(h.ticks() - GATHER, h.ticks() - 4, t));
        out.submitCustomGeometry(pose, RenderTypes.eyes(GLOW), (p, b) -> {
            // Z malých dielov: hmla sa počíta v rohoch a jeden veľký štvorec by v nej celý zmizol.
            Vector3f v = new Vector3f();
            int color = 0xFF000000 | (int) (255 * glow) * 0x10101, n = 10;
            for (int gx = 0; gx < n; gx++) for (int gy = 0; gy < n; gy++) for (int i = 0; i < 4; i++) {
                float u = (gx + (i == 0 || i == 3 ? 0 : 1)) / (float) n, k = (gy + (i < 2 ? 0 : 1)) / (float) n;
                turn.transform(v.set((u - 0.5F) * GLOWS, (k - 0.5F) * GLOWS, -9));
                b.addVertex(p, v.x, v.y, v.z).setColor(color).setUv(u, 1 - k).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, 0, 1, 0);
            }
        });
        mouth = Mth.lerp(0.3F, mouth, now() < talk ? 0.09F + 0.07F * Mth.sin(t * 0.9F) * Mth.cos(t * 0.37F) : 0);
        out.submitCustomGeometry(pose, RenderTypes.entityCutout(MOTH), (p, b) -> swarm(dots, 0, h, t, turn, p, b));
        out.submitCustomGeometry(pose, RenderTypes.entityCutout(PLAIN), (p, b) -> swarm(dots, 1, h, t, turn, p, b));
        out.submitCustomGeometry(pose, RenderTypes.eyes(PLAIN), (p, b) -> swarm(dots, 2, h, t, turn, p, b));
        pose.popPose();
    }

    /** {@code part}: 0 tmavé mory, 1 zafarbené, 2 oči ešte raz ako čisté svetlo. */
    private static void swarm(List<Visage.Mote> dots, int part, PlumeNetwork.Head h, float t, Quaternionf turn, PoseStack.Pose p, VertexConsumer b) {
        Vector3f v = new Vector3f(), side = new Vector3f(), up = new Vector3f(), out = new Vector3f();
        for (int i = 0; i < dots.size(); i++) {
            Visage.Mote d = dots.get(i);
            if (part != 1 ? d.color() != (part == 0 ? 0 : 0xFFFFFF) : d.color() == 0) continue;
            float seed = i * 0.6180F % 1, in = Morphs.smooth(seed * GATHER * 0.5F, seed * GATHER * 0.5F + GATHER * 0.5F, t), away = Morphs.smooth(h.ticks() - GATHER + seed * 20, h.ticks() - 4, t), off = 1 - in + away;
            v.set(d.x(), d.y() - d.jaw() * mouth, d.z());
            if (d.loose()) v.rotateZ(Mth.sin(t * 0.008F + i) * 0.35F).mul(1 + Mth.sin(t * 0.02F + i * 1.3F) * 0.06F);
            turn.transform(v.mul(HEAD));
            float angle = i * 2.399F + t * 0.05F, r = off * (26 + seed * 44), size = WING * d.size() * Mth.clamp(1.2F - off, 0, 1);
            if (size <= 0.02F) continue;
            v.add(Mth.cos(angle) * r, off * (seed * 18 - 8) + Mth.sin(t * 0.13F + i) * 0.1F, Mth.sin(angle) * r);
            turn.transform(d.side(), side);
            turn.transform(d.up(), up);
            turn.transform(d.out(), out);
            // Oči sú pokojné, okraj krídel sa chveje najviac.
            float beat = t * (d.color() == 0xFFFFFF ? 0.25F : 0.55F + seed * 0.3F) + i * 1.7F;
            moth(p, b, v, side, up, out, size, beat, 0xFF000000 | (part == 0 ? DARK[i % DARK.length] : d.color()));
        }
    }
}
