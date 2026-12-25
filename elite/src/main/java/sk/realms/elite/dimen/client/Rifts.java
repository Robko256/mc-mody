package sk.realms.elite.dimen.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.dimen.Dimen.Power;
import sk.realms.elite.dimen.DimenNetwork.Effect;
import sk.realms.elite.dimen.DimenNetwork.Fx;

/**
 * Kresby mocí: praskliny, kruhy a hrany z rovných plôch, nie z častíc. Každá čiara má plné kobaltové jadro (viditeľné aj cez deň)
 * a svetlý obal. Ide len o obraz, o zásahu dávno rozhodol server.
 */
final class Rifts {
    private static final int WHITE = 0xEEF2FC, PALE = 0xD3E4FF, BLUE = 0x4F86FF, DEEP = 0x2450E0;
    private static final int LIT = 0xF000F0;

    private static final class Live {
        final Fx fx;
        final Effect kind;
        final long seed = System.nanoTime();
        int age;
        float yaw;

        Live(Fx fx) {
            this.fx = fx;
            kind = Effect.values()[fx.effect()];
        }
    }

    private static final List<Live> LIVE = new ArrayList<>();

    private Rifts() {
    }

    static void clear() { LIVE.clear(); }

    static void accept(Fx fx) {
        if (fx.effect() < 0 || fx.effect() >= Effect.values().length) return;
        Live l = new Live(fx);
        if (l.kind == Effect.STOP) {
            LIVE.removeIf(o -> o.fx.entity() != 0 ? o.fx.entity() == fx.entity() && (o.kind == Effect.CHARGE || o.kind == Effect.HOLD) : fx.entity() == 0 && o.kind == Effect.CAGE && o.fx.at().distanceToSqr(fx.at()) < 1);
            return;
        }
        LIVE.add(l);
    }

    static void tick() {
        if (Minecraft.getInstance().level == null) LIVE.clear();
        else if (!Minecraft.getInstance().isPaused()) LIVE.removeIf(l -> ++l.age > l.fx.ticks());
    }

    /** Ako ďaleko je sústredenie hráča (0–1), alebo −1. */
    static float charge(int entity, float partial) {
        for (Live l : LIVE) if (l.kind == Effect.CHARGE && l.fx.entity() == entity) return Math.clamp((l.age + partial) / l.fx.ticks(), 0, 1);
        return -1;
    }

    /** Práve skočil tento hráč? 1 = teraz, 0 = už nie. */
    static float jumped(int entity, float partial) {
        float best = 0;
        for (Live l : LIVE) if (l.kind == Effect.BLINK && l.fx.entity() == entity) best = Math.max(best, 1 - (l.age + partial) / 7);
        return best;
    }

    // ------------------------------------------------------------------ kreslenie

    /** Kreslí do dvoch vrstiev: plné plochy a svetlo. Súradnice sú voči kamere. */
    private record Pen(PoseStack.Pose at, VertexConsumer solid, @Nullable VertexConsumer light) {
        void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, double alpha) { quad(a, b, c, d, rgb, alpha, alpha); }

        /** {@code alpha} patrí bodom a, d; {@code far} bodom b, c. */
        void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb, double alpha, double far) {
            if (Math.max(alpha, far) < 0.016) return;
            int near = (int) (255 * Math.clamp(alpha, 0, 1)) << 24 | rgb, edge = (int) (255 * Math.clamp(far, 0, 1)) << 24 | rgb;
            // Plocha musí byť lícom ku kamere (počiatok), inak ju hra vynechá alebo stmaví.
            boolean turned = b.subtract(a).cross(d.subtract(a)).dot(a) > 0;
            for (Vec3 v : turned ? new Vec3[]{d, c, b, a} : new Vec3[]{a, b, c, d}) {
                int argb = v == a || v == d ? near : edge;
                // Svetlo je o kúsok ďalej než jadro, aby sa plochy nebili.
                if (light != null) light.addVertex(at, (float) (v.x * 1.006), (float) (v.y * 1.006), (float) (v.z * 1.006)).setColor(argb);
                else solid.addVertex(at, (float) v.x, (float) v.y, (float) v.z).setColor(argb).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIT).setNormal(at, 0, 1, 0);
            }
        }

        /** Čiara natočená ku kamere. */
        void line(Vec3 a, Vec3 b, double width, int rgb, double alpha) {
            Vec3 mid = a.add(b).scale(0.5), side = b.subtract(a).cross(mid);
            if (side.lengthSqr() < 1e-8) return;
            Vec3 w = side.normalize().scale(width * (light != null ? 7 : 1.7) / 2);
            if (light == null) quad(a.subtract(w), a.add(w), b.add(w), b.subtract(w), rgb, alpha);
            else {
                quad(a, a.add(w), b.add(w), b, BLUE, alpha * 0.6, 0);
                quad(a, a.subtract(w), b.subtract(w), b, BLUE, alpha * 0.6, 0);
            }
        }

        /** Kruh okolo osi z vektorov u, v. */
        void ring(Vec3 c, Vec3 u, Vec3 v, double r, double width, int rgb, double alpha, double from, double to) {
            int n = Math.max(6, (int) (Math.abs(to - from) * 6));
            Vec3 last = null;
            for (int i = 0; i <= n; i++) {
                double a = from + (to - from) * i / n;
                Vec3 p = c.add(u.scale(Math.cos(a) * r)).add(v.scale(Math.sin(a) * r));
                if (last != null) line(last, p, width, rgb, alpha);
                last = p;
            }
        }

        void ring(Vec3 c, double r, double width, int rgb, double alpha) { ring(c, X, Z, r, width, rgb, alpha, 0, Math.PI * 2); }
    }

    private static final Vec3 X = new Vec3(1, 0, 0), Y = new Vec3(0, 1, 0), Z = new Vec3(0, 0, 1);

    static void submit(SubmitCustomGeometryEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (LIVE.isEmpty() || mc.level == null) return;
        Vec3 camera = e.getLevelRenderState().cameraRenderState.pos;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        record Shot(Live l, Vec3 at, float t, Entity on) {
        }
        List<Shot> shots = new ArrayList<>();
        for (Live l : LIVE) {
            Entity on = l.fx.entity() == 0 ? null : mc.level.getEntity(l.fx.entity());
            Vec3 at = l.fx.at();
            if (on != null && follows(l.kind)) at = on.getPosition(partial);
            else if (follows(l.kind)) continue;
            shots.add(new Shot(l, at.subtract(camera), l.age + partial, on));
        }
        for (int pass = 0; pass < 2; pass++) {
            boolean light = pass == 1;
            e.getSubmitNodeCollector().submitCustomGeometry(e.getPoseStack(), light ? RenderTypes.lightning() : RenderTypes.entityTranslucentEmissive(DimenClient.id("textures/gate/white.png")), (pose, buffer) -> {
                Pen pen = light ? new Pen(pose, buffer, buffer) : new Pen(pose, buffer, null);
                for (Shot s : shots) draw(pen, s.l, s.at, s.t, s.on, camera);
            });
        }
    }

    private static boolean follows(Effect e) { return e == Effect.FIELD || e == Effect.CHARGE || e == Effect.HOLD || e == Effect.PIN || e == Effect.DEFLECT; }

    private static void draw(Pen p, Live l, Vec3 at, float t, @Nullable Entity on, Vec3 camera) {
        double q = Math.clamp(t / l.fx.ticks(), 0, 1), fade = Math.min(1, Math.min(t / 4, (l.fx.ticks() - t) / 6));
        double tall = on == null ? 1.8 : on.getBbHeight(), wide = on == null ? 0.6 : on.getBbWidth();
        switch (l.kind) {
            case BLINK -> {
                double open = Math.sin(Math.min(1, q * 1.15) * Math.PI);
                crack(p, at, 2.1, open, l.seed);
                crack(p, l.fx.to().subtract(camera), 2.1, open, l.seed + 1);
            }
            case FIELD -> field(p, at, t, fade, on == null ? 0 : on.getYRot());
            case CHARGE -> {
                for (int k = 0; k < 3; k++) {
                    double r = 0.75 + (1 - q) * (1.6 + k * 0.5), turn = t * 0.12 * (k % 2 == 0 ? 1 : -1);
                    for (int i = 0; i < 3; i++) p.ring(at.add(0, 0.15 + k * 0.75, 0), X, Z, r, 0.04, k == 1 ? BLUE : WHITE, 0.9 * fade, turn + i * 2.1, turn + i * 2.1 + 1.3);
                }
            }
            case CUT -> cut(p, l, at, q);
            case CRUSH -> {
                double r = Math.max(0.15, (t < 12 ? 1 - t / 12 : 0) * 4), late = Math.clamp((t - 12) / 8, 0, 1), a = 1 - late;
                for (int k = 0; k < 3; k++) {
                    double spin = t * 0.25 + k * 1.05;
                    Vec3 u = new Vec3(Math.cos(spin), 0, Math.sin(spin));
                    p.ring(at, u, Y, r, 0.07, k == 1 ? WHITE : BLUE, a, 0, Math.PI * 2);
                }
                p.ring(at, r, 0.07, WHITE, a);
                if (late > 0) for (int k = 0; k < 2; k++) p.ring(at, X, k == 0 ? Z : Y, 0.3 + late * 3.4, 0.12 * a, PALE, a, 0, Math.PI * 2);
                RandomSource random = RandomSource.create(l.seed);
                for (int i = 0; i < 16; i++) {
                    Vec3 d = direction(random);
                    if (late == 0) p.line(at.add(d.scale(r + 0.3)), at.add(d.scale(r + 1.1)), 0.05, i % 2 == 0 ? WHITE : BLUE, 0.9);
                }
            }
            case BLAST -> {
                for (int k = 0; k < 3; k++) {
                    double r = Math.max(0.1, (q * 1.25 - k * 0.12) * 5), a = 1 - q;
                    p.ring(at.add(0, (k - 1) * 0.35 * (1 - q), 0), r, 0.16 * (1 - q * 0.7), k == 1 ? WHITE : BLUE, a);
                }
                RandomSource random = RandomSource.create(l.seed);
                for (int i = 0; i < 22; i++) {
                    Vec3 d = direction(random).multiply(1, 0.45, 1);
                    p.line(at.add(d.scale(q * 4.4 + 0.4)), at.add(d.scale(q * 5 + 1.1)), 0.07 * (1 - q), i % 3 == 0 ? WHITE : BLUE, 1 - q);
                }
            }
            case HOLD -> {
                Vec3 c = at.add(0, tall / 2, 0);
                double r = Math.max(tall, wide) * 0.72;
                for (int k = 0; k < 3; k++) {
                    double s = t * (0.07 + k * 0.03) + k * 2;
                    p.ring(c, new Vec3(Math.cos(s), 0, Math.sin(s)), new Vec3(-Math.sin(s) * 0.55, 0.83, Math.cos(s) * 0.55), r + k * 0.08, 0.045, k == 1 ? BLUE : WHITE, 0.9 * fade, 0, Math.PI * 2);
                }
            }
            case PIN -> {
                for (int i = 0; i < 5; i++) {
                    double a = i * Math.PI * 2 / 5 + 0.3, r = wide * 0.5 + 0.35, down = Math.min(1, t / 3);
                    Vec3 foot = at.add(Math.cos(a) * r, 0, Math.sin(a) * r), top = at.add(Math.cos(a) * (r + 0.55), tall + 0.7, Math.sin(a) * (r + 0.55)).add(0, (1 - down) * 2, 0);
                    p.line(foot.add(0, (1 - down) * 2, 0), top, 0.09, WHITE, fade);
                    p.line(foot.add(0, 0.03, 0), at.add(0, 0.03, 0), 0.05, BLUE, fade);
                }
                p.ring(at.add(0, 0.04, 0), wide * 0.5 + 0.4, 0.06, BLUE, fade);
            }
            case CAGE -> cage(p, at, t, Math.min(1, t / 6), fade);
            case DEFLECT -> {
                for (int k = 0; k < 6; k++) {
                    double a = t * 0.11 + k * Math.PI / 3, r = 1.35;
                    Vec3 c = at.add(Math.cos(a) * r, tall / 2 + Math.sin(t * 0.08 + k) * 0.25, Math.sin(a) * r), side = new Vec3(-Math.sin(a), 0, Math.cos(a));
                    plate(p, c, side, 0.36, k % 2 == 0 ? BLUE : PALE, fade);
                }
            }
            case SHUT -> {
                Vec3 look = at.normalize(), u = look.cross(Y).normalize(), v = u.cross(look);
                double r = 1.5 * (1 - q) * (1 - q);
                p.ring(at, u, v, r + 0.02, 0.14 * (1 - q) + 0.02, WHITE, 1, 0, Math.PI * 2);
                p.line(at.subtract(u.scale(1.6 * q)), at.add(u.scale(1.6 * q)), 0.06 * (1 - q), PALE, 1 - q);
            }
            default -> { }
        }
    }

    private static Vec3 direction(RandomSource r) {
        double a = r.nextDouble() * Math.PI * 2, y = r.nextDouble() * 2 - 1, h = Math.sqrt(1 - y * y);
        return new Vec3(Math.cos(a) * h, y, Math.sin(a) * h);
    }

    /** Zvislá trhlina v priestore: biele okraje, za nimi hlboká modrá. */
    private static void crack(Pen p, Vec3 at, double tall, double open, long seed) {
        Vec3 side = new Vec3(-at.z, 0, at.x);
        if (open <= 0.02 || side.lengthSqr() < 0.01) return;
        side = side.normalize();
        RandomSource random = RandomSource.create(seed);
        int n = 9;
        Vec3 l0 = null, r0 = null;
        for (int i = 0; i <= n; i++) {
            double h = (double) i / n, half = Math.sin(h * Math.PI) * 0.42 * open, bend = (random.nextDouble() - 0.5) * 0.3, y = -0.1 + h * (tall + 0.3);
            Vec3 l = at.add(side.scale(bend - half - 0.02)).add(0, y, 0), r = at.add(side.scale(bend + half + 0.02)).add(0, y, 0);
            if (l0 != null) {
                p.quad(l0, l, r, r0, p.light == null ? 0x0A1238 : DEEP, p.light == null ? 0.95 : 0.35);
                p.line(l0, l, 0.06, WHITE, 1);
                p.line(r0, r, 0.06, BLUE, 1);
                if (i % 2 == 0) {
                    double out = (0.3 + random.nextDouble() * 0.6) * open;
                    p.line(l, l.subtract(side.scale(out)).add(0, 0.25 * out, 0), 0.03, WHITE, 0.9);
                    p.line(r, r.add(side.scale(out)).add(0, -0.25 * out, 0), 0.03, PALE, 0.9);
                }
            }
            l0 = l;
            r0 = r;
        }
    }

    /** Natiahnutý priestor: oblúky pred ním sa od neho pomaly odsúvajú a čím ďalej, tým sú redšie. */
    private static void field(Pen p, Vec3 at, float t, double fade, float yaw) {
        double mid = Math.toRadians(yaw) + Math.PI / 2, half = 1.15;
        int n = 9;
        for (int k = 0; k < n; k++) {
            double q = (k + t * 0.03) % n / n, r = 1.3 + Math.pow(q, 1.5) * (Power.DISTANCE.reach - 1.3), a = fade * Math.sin(Math.min(1, q * 1.1) * Math.PI);
            for (int h = 0; h < 4; h++) p.ring(at.add(0, 0.06 + h * 0.75, 0), X, Z, r, h == 0 ? 0.06 : 0.03, k % 2 == 0 ? WHITE : BLUE, a * (h == 0 ? 1 : 0.65), mid - half, mid + half);
        }
        for (int i = -4; i <= 4; i++) {
            double a = mid + i * half / 4;
            Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a));
            p.line(at.add(d.scale(1.3)).add(0, 0.06, 0), at.add(d.scale(Power.DISTANCE.reach)).add(0, 0.06, 0), 0.035, BLUE, fade * 0.8);
        }
    }

    /** Rez: tenký kosák letí dopredu a necháva po sebe prasklinu. */
    private static void cut(Pen p, Live l, Vec3 at, double q) {
        // Nižšie než oko, inak by kosák videl len ako čiaru z boku.
        at = at.add(0, -0.7, 0);
        Vec3 look = l.fx.to(), side = look.cross(Y);
        side = side.lengthSqr() < 0.001 ? X : side.normalize();
        Vec3 up = side.cross(look), tilt = side.scale(0.94).add(up.scale(0.34));
        double far = 1.2 + q * 8.6, a = q < 0.7 ? 1 : (1 - q) / 0.3;
        int n = 26;
        Vec3 i0 = null, o0 = null;
        for (int i = 0; i <= n; i++) {
            double s = (double) i / n * 2 - 1, ang = s * 0.85, thick = (1 - s * s) * 0.75;
            Vec3 d = look.scale(Math.cos(ang)).add(tilt.scale(Math.sin(ang)));
            Vec3 inner = at.add(d.scale(far - thick)), outer = at.add(d.scale(far));
            if (i0 != null) {
                p.quad(i0, inner, outer, o0, p.light == null ? 0x1A3BC0 : BLUE, a * (p.light == null ? 0.8 : 0.4));
                p.line(o0, outer, 0.08, WHITE, a);
            }
            i0 = inner;
            o0 = outer;
        }
        RandomSource random = RandomSource.create(l.seed);
        for (int k = 0; k < 7; k++) {
            double ang = (k - 3) * 0.24;
            Vec3 d = look.scale(Math.cos(ang)).add(tilt.scale(Math.sin(ang))), last = at.add(d.scale(1.1));
            for (int j = 1; j <= 5; j++) {
                Vec3 next = at.add(d.scale(1.1 + (far - 1.6) * j / 5)).add(direction(random).scale(0.14));
                p.line(last, next, 0.013, k % 2 == 0 ? PALE : BLUE, a * 0.8);
                last = next;
            }
        }
    }

    /** Klietka: hrubé biele hrany, posunuté rohy a modré steny. */
    private static void cage(Pen p, Vec3 c, float t, double grown, double fade) {
        double r = 3 * grown;
        Vec3[] v = new Vec3[8];
        for (int i = 0; i < 8; i++) v[i] = c.add((i & 1) == 0 ? -r : r, (i & 2) == 0 ? -r : r, (i & 4) == 0 ? -r : r);
        int[][] faces = {{0, 1, 3, 2}, {4, 5, 7, 6}, {0, 4, 6, 2}, {1, 5, 7, 3}, {2, 3, 7, 6}, {0, 1, 5, 4}};
        for (int[] f : faces) {
            p.quad(v[f[0]], v[f[1]], v[f[2]], v[f[3]], p.light == null ? 0x2450E0 : BLUE, fade * (p.light == null ? 0.17 : 0.06));
            Vec3 a = v[f[0]], u = v[f[1]].subtract(a), w = v[f[3]].subtract(a);
            for (int k = 1; k < 4; k++) {
                double at = (k + t * 0.004 * (k % 2 == 0 ? 1 : -1)) / 4;
                p.line(a.add(w.scale(at)), a.add(w.scale(at)).add(u), 0.03, BLUE, fade * 0.75);
                p.line(a.add(u.scale(at)), a.add(u.scale(at)).add(w), 0.03, BLUE, fade * 0.75);
            }
        }
        for (int i = 0; i < 8; i++) for (int bit = 1; bit < 8; bit <<= 1) if ((i & bit) == 0) {
            Vec3 a = v[i], d = v[i | bit].subtract(a);
            // Hrana je v tretine prerezaná a posunutá, ako všetko v jeho moci.
            Vec3 off = new Vec3(bit == 1 ? 0 : 0.12, bit == 2 ? 0 : 0.12, bit == 4 ? 0 : 0.12);
            p.line(a, a.add(d.scale(0.34)), 0.13, WHITE, fade);
            p.line(a.add(d.scale(0.36)).add(off), v[i | bit].add(off), 0.13, WHITE, fade);
        }
    }

    private static void plate(Pen p, Vec3 c, Vec3 side, double r, int rgb, double a) {
        Vec3 l = c.subtract(side.scale(r)), rr = c.add(side.scale(r)), up = c.add(0, r * 1.5, 0), dn = c.subtract(0, r * 1.5, 0);
        p.quad(l, up, rr, dn, rgb, a * 0.45);
        p.line(l, up, 0.04, WHITE, a);
        p.line(up, rr, 0.04, WHITE, a);
        p.line(rr, dn, 0.04, WHITE, a);
        p.line(dn, l, 0.04, WHITE, a);
    }
}
