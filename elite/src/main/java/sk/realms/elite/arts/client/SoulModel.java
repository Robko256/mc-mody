package sk.realms.elite.arts.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** Duša ako malá lebka z kociek: otvára čeľusť a za ňou sa vlní chvost, ktorý sa smerom dozadu zužuje. */
public final class SoulModel {
    /** Celá výška v blokoch pri veľkosti 1. */
    private static final int LINKS = 7;

    private SoulModel() {
    }

    /**
     * @param yaw  kam sa lebka pozerá
     * @param size 1 = lebka široká asi pol bloku
     * @param jaw  0 zatvorená, 1 dokorán
     */
    public static void draw(PoseStack pose, SubmitNodeCollector out, float time, float yaw, float size, float jaw, float alpha, int tone, int light) {
        if (size <= 0.01F) return;
        Boxes b = new Boxes();
        int bone = Scenes.BONE, dark = Scenes.INK, a = (int) (255 * Mth.clamp(alpha, 0, 1)) << 24;
        Matrix4f m = new Matrix4f().rotateY(yaw).rotateX(Mth.sin(time * 0.09F) * 0.12F).rotateZ(Mth.sin(time * 0.07F) * 0.1F).scale(size * 0.5F);
        // Lebka: temeno, lícne kosti, očnice so svetlom a čeľusť.
        b.mid(m, 0, 0.2F, 0, 0.9F, 0.62F, 0.9F, bone).mid(m, 0, -0.18F, 0.06F, 0.7F, 0.2F, 0.72F, 0xC4B69E);
        for (int s = -1; s <= 1; s += 2) b.mid(m, s * 0.22F, 0.12F, 0.44F, 0.24F, 0.24F, 0.06F, dark).shine(m, s * 0.22F, 0.12F, 0.48F, 0.12F, 0.12F, 0.04F, a | light & 0xFFFFFF);
        b.mid(m, 0, -0.08F, 0.45F, 0.1F, 0.12F, 0.04F, dark);
        Matrix4f j = new Matrix4f(m).translate(0, -0.3F, -0.2F).rotateX(0.1F + jaw * 0.7F);
        b.mid(j, 0, -0.08F, 0.3F, 0.62F, 0.14F, 0.62F, bone);
        for (int i = 0; i < 4; i++) b.mid(j, -0.21F + i * 0.14F, 0.02F, 0.58F, 0.08F, 0.09F, 0.05F, 0xF3ECDD);
        // Chvost: každý článok sa kýve o kúsok neskôr než ten pred ním.
        Matrix4f t = new Matrix4f(m).translate(0, -0.1F, -0.4F);
        for (int i = 0; i < LINKS; i++) {
            float w = 0.62F * (1 - i / (float) LINKS);
            t.rotateX(-0.16F + Mth.sin(time * 0.16F - i * 0.8F) * 0.16F).rotateY(Mth.sin(time * 0.13F - i * 0.7F) * 0.24F).translate(0, 0.02F, -0.17F);
            b.shine(t, 0, 0, 0, w, w * 0.8F, 0.24F, a | (i % 2 == 0 ? tone : light) & 0xFFFFFF);
            t.translate(0, 0, -0.09F);
        }
        b.draw(pose, out);
    }
}
