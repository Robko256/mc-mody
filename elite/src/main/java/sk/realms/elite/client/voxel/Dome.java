package sk.realms.elite.client.voxel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import sk.realms.elite.RealmsElite;

/** Kupola z pávích pier pred Argosom: polguľa, ktorá sa po lupeňoch rozvinie z púčika. Vo vlastných očiach je jej stred priehľadný. */
public final class Dome {
    private static final int AROUND = 78, RINGS = 14, PETALS = 13;
    private static final Identifier OTHERS = id("kupola"), OWN = id("kupola_moja");

    private Dome() {
    }

    private static Identifier id(String name) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/svetlo/" + name + ".png"); }

    static float back(float t) {
        t = Mth.clamp(t, 0, 1) - 1;
        return 1 + 2.3F * t * t * t + 1.3F * t * t;
    }

    /** Polguľa s polomerom 1 vyklenutá do +z; {@code open} = rozvinutie, {@code flash} = zásah (0–1). */
    public static void submit(PoseStack pose, SubmitNodeCollector out, float open, float flash, boolean own) {
        if (open <= 0.01F) return;
        int color = (int) (255 * Math.min(1, 0.82F + flash * 0.18F)) << 24 | 0xFFFFFF;
        out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(own ? OWN : OTHERS), (at, b) -> {
            float[][] ring = new float[2][(RINGS + 1) * 5];
            fill(ring[0], 0, open);
            for (int i = 0; i < AROUND; i++) {
                fill(ring[1], i + 1, open);
                for (int j = 0; j < RINGS; j++) {
                    vertex(at, b, ring[0], j, color);
                    vertex(at, b, ring[1], j, color);
                    vertex(at, b, ring[1], j + 1, color);
                    vertex(at, b, ring[0], j + 1, color);
                }
                float[] swap = ring[0];
                ring[0] = ring[1];
                ring[1] = swap;
            }
        });
    }

    private static void fill(float[] row, int i, float open) {
        float a = i / (float) AROUND * Mth.TWO_PI;
        int petal = (int) (i / (float) AROUND * PETALS + 0.5F) % PETALS;
        float v = Math.max(0.02F, back(open * 1.2F - petal * 5 % PETALS / (float) PETALS * 0.2F)), r = 0.55F + 0.45F * Math.min(1, v);
        for (int j = 0; j <= RINGS; j++) {
            float k = j / (float) RINGS, th = k * Mth.HALF_PI * v * 1.02F;
            row[j * 5] = Mth.sin(a) * Mth.sin(th) * r;
            row[j * 5 + 1] = Mth.cos(a) * Mth.sin(th) * r;
            row[j * 5 + 2] = Mth.cos(th) * r;
            row[j * 5 + 3] = 0.5F + Mth.sin(a) * k * 0.5F;
            row[j * 5 + 4] = 0.5F + Mth.cos(a) * k * 0.5F;
        }
    }

    private static void vertex(PoseStack.Pose at, VertexConsumer b, float[] row, int j, int color) {
        b.addVertex(at, row[j * 5], row[j * 5 + 1], row[j * 5 + 2]).setColor(color).setUv(row[j * 5 + 3], row[j * 5 + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(at, 0, 1, 0);
    }
}
