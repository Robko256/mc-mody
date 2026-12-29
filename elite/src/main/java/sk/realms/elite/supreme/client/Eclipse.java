package sk.realms.elite.supreme.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import sk.realms.elite.arts.client.Boxes;
import sk.realms.elite.supreme.SupremeService;

/** Podoba Supreme: čierne slnko so zlatým okrajom, zlomené kamenné kruhy a sedem malých svetov. Nemá ruky, telo ani tvár. */
final class Eclipse {
    private static final int BLACK = 0x020203, HOT = 0xFFE9A8, GOLD = 0xD9A83A, DARK = 0x2A2622;
    private static final int[] STONE = {0xF1ECE0, 0xDDD5C4, 0xE8E1D2}, WORLDS = {0x8A3FF0, 0xC8424A, 0x4A6FE0, 0xD9778F, 0xD98A3A, 0x5AA6D8, 0xC8C8D8};
    private static final int R = 9;
    private static final long RING = gaps(2, 3, 10, 16, 17), ORBIT = gaps(0, 1, 7, 8, 9, 20, 27, 28);

    private Eclipse() {
    }

    private static long gaps(int... all) {
        long out = 0;
        for (int i : all) out |= 1L << i;
        return out;
    }

    private static int tone(int color, float k) { return (int) ((color >> 16 & 255) * k) << 16 | (int) ((color >> 8 & 255) * k) << 8 | (int) ((color & 255) * k); }

    private static int glow(int color, float alpha) { return Mth.clamp((int) (255 * alpha), 0, 255) << 24 | color; }

    /** Kváder s vlastným svetlom; spodok a boky sú o odtieň tmavšie, aby mal tvar. */
    private static void solid(Boxes b, Matrix4f m, float x, float y, float z, float w, float h, float d, int color) {
        b.shine(m, x, y, z, w, h, d, 0xFF000000 | tone(color, 0.72F));
        b.shine(m, x, y, z + d * 0.02F + 0.02F, w * 0.86F, h * 0.94F, d, 0xFF000000 | color);
    }

    /** {@code near} 0 = ďaleko a odvrátený, 1 = pred hviezdou s rozžiarenými lúčmi; {@code t} čas v tikoch. */
    static void draw(PoseStack pose, SubmitNodeCollector out, Vec3 eye, float near, float t) {
        Vec3 at = SupremeService.AWAY.lerp(SupremeService.HERE, near).subtract(eye);
        float size = Mth.lerp(near, 0.72F, 0.4F), lit = Mth.lerp(near, 0.42F, 1), turn = (1 - near) * 0.5F;
        Boxes b = new Boxes();
        // Kameň aj zlato svietia samy, aby ich nestmavilo zhasnuté svetlo Dvora.
        Matrix4f base = new Matrix4f().scale(size).rotateY(turn);
        core(b, base, near, lit, t);
        ring(b, new Matrix4f(base).translate(0, 0, -4).rotateXYZ(0.25F, -0.3F, 0.2F + t * 0.0022F), 22, 24, 1.8F, 1.8F, RING, lit, false);
        ring(b, new Matrix4f(base).translate(0, 0, -6).rotateXYZ(-0.35F, 0.35F, -t * 0.0015F), 29, 36, 1, 1, ORBIT, lit, true);
        for (int i = 0; i < 7; i++) {
            float a = i / 7F * Mth.TWO_PI + 0.5F + t * 0.0035F, r = i % 2 == 1 ? 31 : 26.5F;
            Matrix4f m = new Matrix4f(base).translate(Mth.cos(a) * r, Mth.sin(a) * r * 0.92F, i % 2 == 1 ? 7 : -7).rotateXYZ(0.5F, 0.6F + i + t * 0.012F, 0.2F);
            solid(b, m, 0, 0, 0, 2.6F, 2.6F, 2.6F, tone(WORLDS[i], lit));
            solid(b, m, 0.4F, 1.6F, 0, 1.4F, 0.8F, 1.4F, tone(STONE[0], lit));
            solid(b, m, 0, -1.8F, 0, 1, 1.4F, 1, tone(DARK, lit));
        }
        for (int i = 0; i < 7; i++) {
            float a = (i - 3) * 0.42F, h = new float[] {7, 9, 11, 14, 11, 9, 7}[i], sway = Mth.sin(t * 0.03F + i) * 0.03F;
            Matrix4f m = new Matrix4f(base).translate(Mth.sin(a) * 17, -22 - Mth.cos(a) * 6, 2).rotateZ(a * 0.6F + sway);
            solid(b, m, 0, -h / 2, 0, 2, h, 1.4F, tone(STONE[i % 3], lit));
            solid(b, m, 0, 0, 0, 2.4F, 0.7F, 1.8F, tone(GOLD, lit));
            b.shine(m, 0, -h / 2, 0.8F, 0.6F, h * 0.6F * Math.max(0.1F, near), 0.4F, glow(HOT, lit));
        }
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        b.draw(pose, out);
        pose.popPose();
    }

    private static void core(Boxes b, Matrix4f m, float near, float lit, float t) {
        for (int y = -R; y <= R; y++) {
            float w = Mth.sqrt(Math.max(0, R * R - y * y)), deep = 1 + 0.7F * w * 0.8F;
            int half = Math.round(w);
            b.mid(m, 0, y, 0, half * 2 + 1, 1, 1, BLACK);
            if (half > 2) b.mid(m, 0, y, 0, half * 1.4F, 1, deep, BLACK);
        }
        for (int x = -R - 1; x <= R + 1; x++) for (int y = -R - 1; y <= R + 1; y++) {
            float d = Mth.sqrt(x * x + y * y);
            if (d > R + 0.3F && d <= R + 1.35F) b.shine(m, x, y, -0.6F, 1, 1, 0.8F, glow(HOT, 0.25F + 0.75F * lit));
        }
        for (int i = 0; i < 28; i++) {
            // Dlhé lúče pomaly dýchajú; odvrátený ich má stiahnuté.
            float a = i / 28F * Mth.TWO_PI, l = (i % 4 == 0 ? R * 0.95F : i % 2 == 0 ? R * 0.5F : R * 0.25F) * (0.12F + 0.88F * near) * (1 + Mth.sin(t * 0.05F + i * 1.3F) * 0.08F);
            Matrix4f ray = new Matrix4f(m).rotateZ(a - Mth.HALF_PI);
            b.shine(ray, 0, R + 2 + l / 2, -1, i % 4 == 0 ? 0.8F : 0.5F, l, 0.5F, glow(i % 4 == 0 ? HOT : 0xF2C766, lit));
        }
    }

    private static void ring(Boxes b, Matrix4f m, float r, int n, float w, float d, long gaps, float lit, boolean gold) {
        float l = Mth.TWO_PI * r / n * 1.02F;
        for (int i = 0; i < n; i++) {
            if ((gaps >> i & 1) != 0) continue;
            Matrix4f p = new Matrix4f(m).rotateZ(i / (float) n * Mth.TWO_PI);
            solid(b, p, r, 0, 0, w, l, d, tone(gold ? GOLD : STONE[i % 3], lit));
            if (!gold && i % 3 == 0) solid(b, p, r, 0, 0, w * 0.35F, l * 0.6F, d + 0.5F, tone(GOLD, lit));
        }
    }

    /** Dar: mora zo svetla vyletí zo slnka, oblúkom obletí človeka a sadne mu na rameno, kde sa začne premena. */
    static void gift(PoseStack pose, SubmitNodeCollector out, Vec3 eye, float age) {
        float k = Mth.clamp((age - 12) / 66, 0, 1);
        if (k <= 0) return;
        k = 1 - (1 - k) * (1 - k);
        Vec3 at = path(k), next = path(Math.min(1, k + 0.02F)), d = k > 0.97F ? new Vec3(0.3, 0, -1) : next.subtract(at);
        float gone = Mth.clamp((age - 88) / 12, 0, 1), size = Mth.lerp(k, 0.2F, 0.075F) * (1 - gone);
        if (size <= 0.001F) return;
        float flap = Mth.sin(age * (k > 0.97F ? 0.25F : 1.1F)) * (k > 0.97F ? 0.35F : 0.85F) + 0.25F;
        Boxes b = new Boxes();
        Matrix4f m = new Matrix4f().rotateX(0.95F).rotateY((float) Mth.atan2(d.x, d.z)).scale(size);
        b.shine(m, 0, 0, 0, 0.9F, 0.9F, 5, glow(0x9A4DFF, 1));
        b.shine(m, 0, 0.2F, 2.9F, 1.2F, 1.1F, 1.2F, glow(0xD9A8FF, 1));
        for (int side = -1; side <= 1; side += 2) {
            b.shine(new Matrix4f(m).translate(side * 0.5F, 0.4F, 3.4F).rotateY(side * 0.5F), 0, 0, 1, 0.25F, 0.25F, 2, glow(0xD9A8FF, 1));
            Matrix4f w = new Matrix4f(m).rotateZ(side * flap);
            b.shine(w, side * 1.7F, 0, 1.4F, 2.6F, 0.3F, 2.6F, glow(0xFBF4FF, 1));
            b.shine(w, side * 4, 0, 1.9F, 2.2F, 0.3F, 3, glow(0xD9A8FF, 1));
            b.shine(w, side * 5.5F, 0, 2.4F, 1, 0.3F, 2, glow(0x9A4DFF, 1));
            b.shine(w, side * 1.6F, 0, -1.2F, 2.4F, 0.3F, 2.4F, glow(0xD9A8FF, 1));
            b.shine(w, side * 2.6F, 0, -2.6F, 1.6F, 0.3F, 1.6F, glow(0x9A4DFF, 1));
        }
        pose.pushPose();
        pose.translate(at.x - eye.x, at.y - eye.y, at.z - eye.z);
        b.draw(pose, out);
        pose.popPose();
    }

    private static Vec3 path(float k) {
        Vec3 star = SupremeService.STAR, a = SupremeService.HERE, c = star.add(9, 6.5, -5), e = star.add(0.42, 1.6, 0.12);
        return a.scale((1 - k) * (1 - k)).add(c.scale(2 * k * (1 - k))).add(e.scale(k * k));
    }

    /** Sedemcípa hviezda v dlažbe sa rozžiari zlatom od stredu von. */
    static void star(PoseStack pose, SubmitNodeCollector out, Vec3 eye, float light, float t) {
        Vec3 at = SupremeService.STAR.subtract(eye);
        Boxes b = new Boxes();
        Matrix4f m = new Matrix4f().translate(0, 0.03F, 0);
        float r = 10.6F * Math.min(1, light * 1.4F);
        int c = glow(HOT, light * (0.85F + Mth.sin(t * 0.08F) * 0.1F)), soft = glow(0xE8B040, light * 0.35F);
        Vector3f[] tip = new Vector3f[7];
        for (int i = 0; i < 7; i++) tip[i] = new Vector3f(Mth.sin(i / 7F * Mth.TWO_PI) * r, 0, -Mth.cos(i / 7F * Mth.TWO_PI) * r);
        for (int i = 0; i < 7; i++) {
            b.beam(m, tip[i], tip[(i + 3) % 7], 0.05F, c, true);
            b.beam(new Matrix4f(m).translate(0, -0.01F, 0), tip[i], tip[(i + 3) % 7], 0.16F, soft, true);
        }
        for (int i = 0; i < 48; i++) {
            float a = i / 48F * Mth.TWO_PI, n = (i + 1) / 48F * Mth.TWO_PI;
            b.beam(m, new Vector3f(Mth.sin(a) * r, 0, Mth.cos(a) * r), new Vector3f(Mth.sin(n) * r, 0, Mth.cos(n) * r), 0.07F, c, true);
        }
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        b.draw(pose, out);
        pose.popPose();
    }
}
