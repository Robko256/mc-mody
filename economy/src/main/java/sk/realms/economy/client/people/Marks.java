package sk.realms.economy.client.people;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import sk.realms.economy.RealmsEconomy;

/** Značka nad hlavou svedka alebo stráže ({@link sk.realms.economy.people.Person#mark}): vždy otočená ku kamere, jemne sa hojdá. */
public final class Marks {
    /** Štyri obrázky 16 × 16 vedľa seba (tools/art/civ/znacky.py). */
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "textures/entity/marks.png");
    public static final int COUNT = 4;
    private static final int FULL = 0xF000F0;
    private static final float SIZE = .27F;

    private Marks() {
    }

    public static void submit(PersonState s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        if (s.mark <= 0 || s.mark > COUNT || s.isInvisible) return;
        float u0 = (s.mark - 1) / (float) COUNT, u1 = s.mark / (float) COUNT;
        pose.pushPose();
        pose.translate(0, s.boundingBoxHeight + .55F + Mth.sin(s.ageInTicks * .16F) * .04F, 0);
        pose.mulPose(camera.orientation);
        out.submitCustomGeometry(pose, RenderTypes.text(TEXTURE), (p, v) -> {
            corner(p, v, -SIZE, -SIZE, u0, 1);
            corner(p, v, SIZE, -SIZE, u1, 1);
            corner(p, v, SIZE, SIZE, u1, 0);
            corner(p, v, -SIZE, SIZE, u0, 0);
        });
        pose.popPose();
    }

    private static void corner(PoseStack.Pose p, VertexConsumer v, float x, float y, float u, float w) { v.addVertex(p, x, y, 0).setColor(0xFFFFFFFF).setUv(u, w).setLight(FULL); }
}
