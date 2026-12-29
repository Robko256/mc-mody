package sk.realms.elite.arts.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Jednofarebné kvádre, z ktorých sú poskladané všetky veci mocí (reťaz, kladivo, ruky, múr). Nazbierajú sa a pošlú naraz. */
public final class Boxes {
    private record Box(Matrix4f m, float[] at, int color, int light) {
    }

    private static final int[][] SIDES = {{0, 4, 6, 2}, {1, 3, 7, 5}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 2, 3, 1}, {4, 5, 7, 6}};
    private final List<Box> solid = new ArrayList<>(), glow = new ArrayList<>();
    /** Svetlo, ktorým sa kreslia ďalšie obyčajné kvádre. */
    public int light = LightCoordsUtil.FULL_BRIGHT;

    /** Pevný kváder v osiach {@code m}. */
    public Boxes box(Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1, int color) {
        solid.add(new Box(new Matrix4f(m), new float[]{x0, y0, z0, x1, y1, z1}, 0xFF000000 | color, light));
        return this;
    }

    /** Kváder daný stredom a rozmermi. */
    public Boxes mid(Matrix4f m, float x, float y, float z, float w, float h, float d, int color) { return box(m, x - w / 2, y - h / 2, z - d / 2, x + w / 2, y + h / 2, z + d / 2, color); }

    /** Svietiaci kváder; farba aj s priehľadnosťou. */
    public Boxes shine(Matrix4f m, float x, float y, float z, float w, float h, float d, int color) {
        glow.add(new Box(new Matrix4f(m), new float[]{x - w / 2, y - h / 2, z - d / 2, x + w / 2, y + h / 2, z + d / 2}, color, LightCoordsUtil.FULL_BRIGHT));
        return this;
    }

    /** Hranol z bodu do bodu. */
    public Boxes beam(Matrix4f m, Vector3f a, Vector3f b, float thick, int color, boolean shines) {
        Vector3f d = new Vector3f(b).sub(a);
        float l = d.length();
        if (l < 1e-3F) return this;
        Matrix4f t = new Matrix4f(m).translate(a).rotate(new org.joml.Quaternionf().rotationTo(new Vector3f(0, 0, 1), d.div(l)));
        return shines ? shine(t, 0, 0, l / 2, thick, thick, l, color) : mid(t, 0, 0, l / 2, thick, thick, l, color);
    }

    public void draw(PoseStack pose, SubmitNodeCollector out) {
        if (!solid.isEmpty()) out.submitCustomGeometry(pose, RenderTypes.entityCutout(Solids.WHITE), (at, b) -> solid.forEach(x -> emit(x, at, b)));
        if (!glow.isEmpty()) out.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(Solids.WHITE), (at, b) -> glow.forEach(x -> emit(x, at, b)));
    }

    private static void emit(Box x, PoseStack.Pose at, VertexConsumer b) {
        Vector3f[] c = new Vector3f[8];
        for (int i = 0; i < 8; i++) c[i] = x.m.transformPosition(x.at[(i & 1) == 0 ? 0 : 3], x.at[(i & 2) == 0 ? 1 : 4], x.at[(i & 4) == 0 ? 2 : 5], new Vector3f());
        Vector3f n = new Vector3f();
        for (int f = 0; f < 6; f++) {
            float s = f % 2 == 0 ? -1 : 1;
            x.m.transformDirection(f < 2 ? s : 0, f == 2 || f == 3 ? s : 0, f > 3 ? s : 0, n);
            if (n.lengthSquared() > 1e-9F) n.normalize();
            for (int k = 0; k < 4; k++) {
                Vector3f p = c[SIDES[f][k]];
                b.addVertex(at, p.x, p.y, p.z).setColor(x.color).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(x.light).setNormal(at, n.x, n.y, n.z);
            }
        }
    }
}
