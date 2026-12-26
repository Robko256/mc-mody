package sk.realms.elite.client.mesh;

import com.geckolib.animation.state.BoneSnapshot;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.cache.model.GeoLocator;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Kosť GeckoLibu s ľubovoľnými plochami namiesto kociek. Látka (rúcho, plášť) sa neláme v kĺbe, ale ohýba: {@link Bend} hovorí,
 * v akej výške sa vrcholy začnú točiť podľa inej kosti a kde sa točia celé.
 */
final class MeshBone extends GeoBone {
    /** Ohyb podľa kosti {@code by}: nad {@code from} žiadny, pod {@code to} celý (výšky v bodoch modelu). */
    record Bend(GeoBone by, float from, float to) {
        float at(float y) {
            float t = Math.clamp((from - y) / (from - to), 0, 1);
            return t * t * (3 - 2 * t);
        }
    }

    /** Vrchol: x, y, z (v blokoch), u, v. */
    private static final int STRIDE = 5;
    private final float[] vertices, normals;
    /** Ku každému vrcholu poradie jeho ohybu v {@link #levels}. */
    private final byte[] level;
    private final Bend[] bends;
    private final float[][] levels;

    MeshBone(GeoBone parent, String name, GeoBone[] children, float x, float y, float z, float[] vertices, float[] normals, Bend[] bends) {
        super(parent, name, children, new GeoLocator[0], x, y, z, 0, 0, 0);
        this.vertices = vertices;
        this.normals = normals;
        this.bends = bends;
        level = new byte[vertices.length / STRIDE];
        var seen = new java.util.ArrayList<float[]>();
        for (int v = 0; v < level.length; v++) {
            float[] w = new float[bends.length];
            for (int b = 0; b < w.length; b++) w[b] = Math.round(bends[b].at(vertices[v * STRIDE + 1] * 16) * 24) / 24F;
            int at = 0;
            while (at < seen.size() && !java.util.Arrays.equals(seen.get(at), w)) at++;
            if (at == seen.size()) seen.add(w);
            level[v] = (byte) at;
        }
        levels = seen.toArray(float[][]::new);
    }

    @Override
    public <R extends GeoRenderState> void render(RenderPassInfo<R> pass, PoseStack pose, VertexConsumer out, int light, int overlay, int color) {
        if (vertices.length == 0 || frameSnapshot != null && frameSnapshot.isHidden()) return;
        Matrix4f[] at = new Matrix4f[levels.length];
        Matrix3f[] side = new Matrix3f[levels.length];
        for (int i = 0; i < at.length; i++) {
            at[i] = new Matrix4f(pose.last().pose());
            side[i] = new Matrix3f(pose.last().normal());
            for (int b = 0; b < bends.length; b++) {
                BoneSnapshot turn = bends[b].by.frameSnapshot;
                float w = levels[i][b];
                if (turn == null || w == 0) continue;
                float x = turn.getRotX() * w, y = turn.getRotY() * w, z = turn.getRotZ() * w, px = bends[b].by.pivotX() / 16, py = bends[b].by.pivotY() / 16, pz = bends[b].by.pivotZ() / 16;
                at[i].translate(px, py, pz).rotateZ(z).rotateY(y).rotateX(x).translate(-px, -py, -pz);
                side[i].rotateZ(z).rotateY(y).rotateX(x);
            }
        }
        Vector3f p = new Vector3f(), n = new Vector3f();
        for (int v = 0, i = 0; v < level.length; v++, i += STRIDE) {
            int q = v / 4 * 3, l = level[v];
            at[l].transformPosition(vertices[i], vertices[i + 1], vertices[i + 2], p);
            side[l].transform(normals[q], normals[q + 1], normals[q + 2], n);
            out.addVertex(p.x, p.y, p.z, color, vertices[i + 3], vertices[i + 4], overlay, light, n.x, n.y, n.z);
        }
    }
}
