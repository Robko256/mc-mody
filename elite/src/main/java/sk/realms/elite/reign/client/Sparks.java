package sk.realms.elite.reign.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Vector3f;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.reign.PlumeNetwork.Glimpse;

/** Krátke obrazy mocí namiesto častíc hry: pár môr, ktoré sa rozletia, kruh, ktorý prebehne po zemi, a vlákno od jedného k druhému. */
final class Sparks {
    private static final float MOTHS = 20, RING = 16, THREAD = 14, FEATHERS = 20;
    /** Naraz ich môže byť vidieť len toľko; najstaršie ustúpia. */
    private static final int MOST = 60;
    private static final Identifier MOTH = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/svetlo/mora_biela.png"), GLOW = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/svetlo/ziara.png"), FEATHER = PlumeClient.icon("pierko");

    private record Spark(Glimpse g, float since) {
        float life() { return g.kind() == Glimpse.MOTHS ? MOTHS : g.kind() == Glimpse.RING ? RING : g.kind() == Glimpse.FEATHERS ? FEATHERS : THREAD; }
    }

    private static final List<Spark> ALL = new ArrayList<>();

    private Sparks() {
    }

    static boolean none() { return ALL.isEmpty(); }

    static void clear() { ALL.clear(); }

    static void accept(Glimpse g) {
        if (ALL.size() >= MOST) ALL.removeFirst();
        ALL.add(new Spark(g, Visions.now()));
    }

    static void submit(PoseStack pose, SubmitNodeCollector out, CameraRenderState cam) {
        if (ALL.isEmpty()) return;
        float now = Visions.now();
        ALL.removeIf(s -> now - s.since > s.life());
        for (Spark s : ALL) {
            Glimpse g = s.g;
            float t = (now - s.since) / s.life();
            pose.pushPose();
            pose.translate(g.x() - cam.pos.x, g.y() - cam.pos.y, g.z() - cam.pos.z);
            switch (g.kind()) {
                case Glimpse.MOTHS -> out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(MOTH), (p, b) -> moths(p, b, cam, g, t, s.since));
                case Glimpse.FEATHERS -> out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(FEATHER), (p, b) -> feathers(p, b, g, t));
                case Glimpse.RING -> out.submitCustomGeometry(pose, RenderTypes.eyes(GLOW), (p, b) -> ring(p, b, g, t));
                default -> out.submitCustomGeometry(pose, RenderTypes.eyes(GLOW), (p, b) -> thread(p, b, cam, g, t));
            }
            pose.popPose();
        }
    }

    private static void moths(PoseStack.Pose p, VertexConsumer b, CameraRenderState cam, Glimpse g, float t, float seed) {
        int alpha = (int) (255 * Math.min(1, (1 - t) * 3)) << 24;
        for (int i = 0; i < g.count(); i++) {
            float own = (i * 0.618F + seed * 0.37F) % 1, angle = i * 2.4F + own * 2 + t * 2.4F, r = g.dx() * 0.6F + t * (0.7F + own * 0.9F);
            Visions.moth(p, b, cam.orientation, Mth.cos(angle) * r, (own - 0.3F) * 0.8F + t * (0.5F + own), Mth.sin(angle) * r, 0.1F + 0.05F * own, t * 26 + i, alpha | g.color() & 0xFFFFFF);
        }
    }

    private static void ring(PoseStack.Pose p, VertexConsumer b, Glimpse g, float t) {
        float k = 1 - (1 - t) * (1 - t), r = Math.max(0.2F, g.dx() * k), wide = 0.18F + 0.03F * g.dx() * (1 - t);
        int color = fade(g.color(), 1 - t), parts = Math.clamp((int) (g.dx() * 5), 24, 96);
        for (int i = 0; i < parts; i++) {
            float a = Mth.TWO_PI * i / parts, c = Mth.TWO_PI * (i + 1) / parts;
            put(p, b, Mth.cos(a) * (r - wide), Mth.sin(a) * (r - wide), 0, color);
            put(p, b, Mth.cos(c) * (r - wide), Mth.sin(c) * (r - wide), 0, color);
            put(p, b, Mth.cos(c) * (r + wide), Mth.sin(c) * (r + wide), 1, color);
            put(p, b, Mth.cos(a) * (r + wide), Mth.sin(a) * (r + wide), 1, color);
        }
    }

    /** Pri odvete letia perá hrotom von do kruhu; z vejára letí pred ním celý rozvinutý chvost, otočený k nemu, a rastie. */
    private static void feathers(PoseStack.Pose p, VertexConsumer b, Glimpse g, float t) {
        Vector3f way = new Vector3f(g.dx(), g.dy(), g.dz());
        boolean round = way.lengthSquared() < 1e-4F;
        float k = round ? 1 - (1 - t) * (1 - t) : t;
        int color = (int) (255 * Math.min(1, (1 - t) * 2.5F)) << 24 | 0xFFFFFF;
        Vector3f right = new Vector3f(way).cross(0, 1, 0);
        if (right.lengthSquared() < 1e-4F) right.set(1, 0, 0);
        right.normalize();
        Vector3f up = new Vector3f(right).cross(way);
        for (int i = 0; i < g.count(); i++) {
            Vector3f to, side, at;
            float half;
            if (round) {
                float a = Mth.TWO_PI * i / g.count();
                to = new Vector3f(Mth.cos(a), i % 2 * 0.12F, Mth.sin(a)).normalize();
                side = new Vector3f(to).cross(0, 1, 0).normalize().rotateAxis(t * 9 + i, to.x, to.y, to.z);
                at = new Vector3f(to).mul(0.6F + k * 9);
                half = 0.42F;
            } else {
                float a = (i / (g.count() - 1F) - 0.5F) * 2.9F;
                to = new Vector3f(up).mul(Mth.cos(a)).add(new Vector3f(right).mul(Mth.sin(a)));
                side = new Vector3f(to).cross(way).normalize();
                half = 0.35F + k * 0.75F;
                at = new Vector3f(way).mul(1.2F + k * 14).add(new Vector3f(to).mul(half * 2.2F));
            }
            // Obrázok pierka má hrot vpravo hore, preto stojí na uhlopriečke.
            Vector3f u = new Vector3f(to).add(side).mul(half), v = new Vector3f(to).sub(side).mul(half);
            feather(p, b, at.x - u.x - v.x, at.y - u.y - v.y, at.z - u.z - v.z, 0, 1, color);
            feather(p, b, at.x + u.x - v.x, at.y + u.y - v.y, at.z + u.z - v.z, 1, 1, color);
            feather(p, b, at.x + u.x + v.x, at.y + u.y + v.y, at.z + u.z + v.z, 1, 0, color);
            feather(p, b, at.x - u.x + v.x, at.y - u.y + v.y, at.z - u.z + v.z, 0, 0, color);
        }
    }

    private static void feather(PoseStack.Pose p, VertexConsumer b, float x, float y, float z, float u, float v, int color) { b.addVertex(p, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, 0, 1, 0); }

    private static void put(PoseStack.Pose p, VertexConsumer b, float x, float z, float v, int color) { corner(p, b, x, 0.04F, z, v, color); }

    /** Vlákno vyšľahne dopredu, jeho začiatok ho dobehne a zmizne. */
    private static void thread(PoseStack.Pose p, VertexConsumer b, CameraRenderState cam, Glimpse g, float t) {
        float front = Morphs.smooth(0, 0.4F, t), tail = Morphs.smooth(0.35F, 1, t);
        Vector3f way = new Vector3f(g.dx(), g.dy(), g.dz()), eye = new Vector3f((float) (cam.pos.x - g.x()), (float) (cam.pos.y - g.y()), (float) (cam.pos.z - g.z()));
        Vector3f side = new Vector3f(way).cross(eye);
        if (side.lengthSquared() < 1e-5F) return;
        side.normalize(0.055F);
        int color = fade(g.color(), 1 - tail * 0.5F), n = 12;
        for (int i = 0; i < n; i++) {
            float a = Mth.lerp(i / (float) n, tail, front), c = Mth.lerp((i + 1) / (float) n, tail, front), ya = sway(a, way), yc = sway(c, way);
            corner(p, b, way.x * a - side.x, way.y * a + ya - side.y, way.z * a - side.z, 0, color);
            corner(p, b, way.x * c - side.x, way.y * c + yc - side.y, way.z * c - side.z, 0, color);
            corner(p, b, way.x * c + side.x, way.y * c + yc + side.y, way.z * c + side.z, 1, color);
            corner(p, b, way.x * a + side.x, way.y * a + ya + side.y, way.z * a + side.z, 1, color);
        }
    }

    private static float sway(float k, Vector3f way) { return Mth.sin(k * Mth.PI) * Math.min(1.2F, way.length() * 0.06F) + Mth.sin(k * 14) * 0.05F; }

    private static int fade(int color, float k) {
        k = Mth.clamp(k, 0, 1);
        return 0xFF000000 | (int) ((color >> 16 & 255) * k) << 16 | (int) ((color >> 8 & 255) * k) << 8 | (int) ((color & 255) * k);
    }

    private static void corner(PoseStack.Pose p, VertexConsumer b, float x, float y, float z, float v, int color) {
        b.addVertex(p, x, y, z).setColor(color).setUv(0.5F, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(p, 0, 1, 0);
    }
}
