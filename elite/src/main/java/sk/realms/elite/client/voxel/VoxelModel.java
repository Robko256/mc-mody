package sk.realms.elite.client.voxel;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

/**
 * Model z drobných kociek, zapečený nástrojom tools/art/elite/vox (tie isté plochy a textúra ako v náhľade).
 * Každá časť má kosť, na ktorej visí, a kĺb, okolo ktorého sa otáča; svietiace plochy sa kreslia druhýkrát bez tieňa.
 */
public final class VoxelModel {
    private static final Map<Identifier, VoxelModel> LOADED = new HashMap<>();
    /** Vrchol: x, y, z (vzhľadom na kĺb, v kockách, osi modelu hráča), u, v. */
    private static final int STRIDE = 5;

    /** px, py, pz = kĺb v kockách (chodidlá 0, tvár do +z). */
    public record Part(String name, String bone, float px, float py, float pz, float[] all, byte[] faces, float[] lit, byte[] litFaces) {
    }

    public final List<Part> parts = new ArrayList<>();
    private final Identifier texture, glow;
    /** Veľkosť kocky postavy v blokoch a výška krku v kockách (predvolene 3 kocky na bod modelu). */
    public final float cube, neck;

    /** Načíta model assets/(mod)/voxel/(cesta).json; po prvý raz z disku, potom z pamäte. Volať z vykresľovacieho vlákna. */
    public static VoxelModel get(Identifier id) { return LOADED.computeIfAbsent(id, VoxelModel::new); }

    /** Po výmene balíka textúr sa modely načítajú znova. */
    public static void clear() { LOADED.clear(); }

    private VoxelModel(Identifier id) {
        texture = id.withPath("textures/voxel/" + id.getPath() + ".png");
        glow = id.withPath("textures/voxel/" + id.getPath() + "_glow.png");
        try (Reader in = Minecraft.getInstance().getResourceManager().openAsReader(id.withPath("voxel/" + id.getPath() + ".json"))) {
            JsonObject root = JsonParser.parseReader(in).getAsJsonObject();
            float size = root.has("size") ? root.get("size").getAsFloat() : 3;
            cube = 1 / (16 * size);
            neck = 24 * size;
            float w = root.get("width").getAsFloat(), h = root.get("height").getAsFloat();
            for (var element : root.getAsJsonArray("parts")) {
                JsonObject p = element.getAsJsonObject();
                JsonArray pivot = p.getAsJsonArray("pivot"), data = p.getAsJsonArray("quads");
                int[] q = new int[data.size()];
                for (int i = 0; i < q.length; i++) q[i] = data.get(i).getAsInt();
                float[] at = {pivot.get(0).getAsFloat(), pivot.get(1).getAsFloat(), pivot.get(2).getAsFloat()};
                int lit = 0;
                for (int i = 8; i < q.length; i += 9) lit += q[i];
                byte[] faces = new byte[q.length / 9], litFaces = new byte[lit];
                float[] all = vertices(q, at, w, h, false, faces), glowing = vertices(q, at, w, h, true, litFaces);
                parts.add(new Part(p.get("name").getAsString(), p.get("bone").getAsString(), at[0], at[1], at[2], all, faces, glowing, litFaces));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static float[] vertices(int[] q, float[] pivot, float w, float h, boolean onlyLit, byte[] faces) {
        float[] out = new float[faces.length * 4 * STRIDE];
        int o = 0, n = 0;
        for (int i = 0; i < q.length; i += 9) {
            if (onlyLit && q[i + 8] == 0) continue;
            int f = q[i], axis = f >> 1, ua = axis == 0 ? 2 : 0, va = axis == 1 ? 2 : 1;
            faces[n++] = (byte) f;
            // Poradie vrcholov tak, aby plocha smerovala von.
            boolean turn = (axis == 2) == ((f & 1) == 1);
            for (int k = 0; k < 4; k++) {
                int c = turn ? 3 - k : k, dx = c == 1 || c == 2 ? q[i + 4] : 0, dy = c >= 2 ? q[i + 5] : 0;
                float[] at = new float[3];
                at[axis] = q[i + 1] + (f & 1 ^ 1) - pivot[axis];
                at[ua] = q[i + 2] + dx - pivot[ua];
                at[va] = q[i + 3] + dy - pivot[va];
                out[o++] = at[0];
                out[o++] = -at[1];
                out[o++] = -at[2];
                out[o++] = (q[i + 6] + dx) / w;
                out[o++] = (q[i + 7] + dy) / h;
            }
        }
        return out;
    }

    /** Nakreslí jednu časť; pose má počiatok v jej kĺbe, scale = veľkosť jednej kocky v blokoch. */
    public void submit(Part part, PoseStack pose, SubmitNodeCollector out, float scale, int light, int overlay) {
        out.submitCustomGeometry(pose, RenderTypes.entityCutout(texture), (at, buffer) -> draw(at, buffer, part.all, part.faces, scale, light, overlay));
        if (part.lit.length > 0) out.submitCustomGeometry(pose, RenderTypes.eyes(glow), (at, buffer) -> draw(at, buffer, part.lit, part.litFaces, scale, light, overlay));
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer buffer, float[] data, byte[] faces, float s, int light, int overlay) {
        Matrix4fc matrix = pose.pose();
        Vector3f p = new Vector3f();
        Vector3f[] normals = new Vector3f[6];
        for (int f = 0; f < 6; f++) {
            float side = (f & 1) == 1 ? -1 : 1;
            normals[f] = pose.transformNormal(f >> 1 == 0 ? side : 0, f >> 1 == 1 ? -side : 0, f >> 1 == 2 ? -side : 0, new Vector3f());
        }
        for (int i = 0, v = 0; i < data.length; i += STRIDE, v++) {
            Vector3f n = normals[faces[v >> 2]];
            matrix.transformPosition(data[i] * s, data[i + 1] * s, data[i + 2] * s, p);
            buffer.addVertex(p.x, p.y, p.z, -1, data[i + 3], data[i + 4], overlay, light, n.x, n.y, n.z);
        }
    }
}
