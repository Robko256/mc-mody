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
import org.jspecify.annotations.Nullable;

/**
 * Model z drobných kociek, zapečený nástrojom tools/art/elite/vox (tie isté plochy a textúra ako v náhľade).
 * Každá časť má kosť, na ktorej visí, a kĺb, okolo ktorého sa otáča; svietiace plochy sa kreslia druhýkrát bez tieňa.
 */
public final class VoxelModel {
    private static final Map<Identifier, VoxelModel> LOADED = new HashMap<>();
    /** Vrchol: x, y, z (vzhľadom na kĺb, v kockách, osi modelu hráča), u, v. */
    private static final int STRIDE = 5;

    /** px, py, pz = kĺb v kockách (chodidlá 0, tvár do +z); normals = smery šiestich plôch (časť môže byť zapečená šikmo); seg = poradie článku látky od tela. */
    public record Part(String name, String bone, int seg, float px, float py, float pz, float[] all, byte[] faces, float[] lit, byte[] litFaces, Vector3f[] normals) {
    }

    public final List<Part> parts = new ArrayList<>();
    private final Identifier texture, glow;
    /** Veľkosť kocky postavy v blokoch a výška krku v kockách (predvolene 3 kocky na bod modelu). */
    public final float cube, neck;
    /** Postava má vlastné proporcie: jej časti sa točia okolo vlastných kĺbov, nie okolo kĺbov hráča. */
    public final boolean free;

    /** Načíta model assets/(mod)/voxel/(cesta).json; po prvý raz z disku, potom z pamäte. Volať z vykresľovacieho vlákna. */
    public static VoxelModel get(Identifier id) { return LOADED.computeIfAbsent(id, VoxelModel::new); }

    /** Článok {@code seg} tej istej látky; nultý visí na tele. */
    public Part link(String bone, int seg) {
        for (Part p : parts) if (p.seg == seg && p.bone.equals(bone)) return p;
        throw new IllegalStateException(texture + ": chýba článok " + bone + seg);
    }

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
            free = root.has("free") && root.get("free").getAsBoolean();
            float w = root.get("width").getAsFloat(), h = root.get("height").getAsFloat();
            for (var element : root.getAsJsonArray("parts")) {
                JsonObject p = element.getAsJsonObject();
                JsonArray pivot = p.getAsJsonArray("pivot"), data = p.getAsJsonArray("quads");
                int[] q = new int[data.size()];
                for (int i = 0; i < q.length; i++) q[i] = data.get(i).getAsInt();
                float[] at = {pivot.get(0).getAsFloat(), pivot.get(1).getAsFloat(), pivot.get(2).getAsFloat()};
                float[] turn = null;
                if (p.has("turn")) {
                    JsonArray t = p.getAsJsonArray("turn");
                    turn = new float[12];
                    for (int i = 0; i < 12; i++) turn[i] = t.get(i).getAsFloat();
                }
                int lit = 0;
                for (int i = 8; i < q.length; i += 9) lit += q[i];
                byte[] faces = new byte[q.length / 9], litFaces = new byte[lit];
                float[] all = vertices(q, at, turn, w, h, false, faces), glowing = vertices(q, at, turn, w, h, true, litFaces);
                parts.add(new Part(p.get("name").getAsString(), p.get("bone").getAsString(), p.has("seg") ? p.get("seg").getAsInt() : 0, at[0], at[1], at[2], all, faces, glowing, litFaces, normals(turn)));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Smery plôch v osiach modelu hráča (y dole, tvár do −z). */
    private static Vector3f[] normals(float @Nullable [] t) {
        Vector3f[] out = new Vector3f[6];
        for (int f = 0; f < 6; f++) {
            int a = f >> 1;
            float side = (f & 1) == 1 ? -1 : 1;
            out[f] = t == null ? new Vector3f(a == 0 ? side : 0, a == 1 ? -side : 0, a == 2 ? -side : 0) : new Vector3f(t[a] * side, -t[4 + a] * side, -t[8 + a] * side);
        }
        return out;
    }

    /** turn = natočenie časti (3 × 4 po riadkoch), {@code null} = kocky ležia v osiach. */
    private static float[] vertices(int[] q, float[] pivot, float @Nullable [] turn, float w, float h, boolean onlyLit, byte[] faces) {
        float[] out = new float[faces.length * 4 * STRIDE];
        int o = 0, n = 0;
        for (int i = 0; i < q.length; i += 9) {
            if (onlyLit && q[i + 8] == 0) continue;
            int f = q[i], axis = f >> 1, ua = axis == 0 ? 2 : 0, va = axis == 1 ? 2 : 1;
            faces[n++] = (byte) f;
            // Poradie vrcholov tak, aby plocha smerovala von.
            boolean flip = (axis == 2) == ((f & 1) == 1);
            for (int k = 0; k < 4; k++) {
                int c = flip ? 3 - k : k, dx = c == 1 || c == 2 ? q[i + 4] : 0, dy = c >= 2 ? q[i + 5] : 0;
                float[] at = new float[3];
                at[axis] = q[i + 1] + (f & 1 ^ 1);
                at[ua] = q[i + 2] + dx;
                at[va] = q[i + 3] + dy;
                float x = at[0], y = at[1], z = at[2];
                if (turn != null) for (int r = 0; r < 3; r++) at[r] = turn[r * 4] * x + turn[r * 4 + 1] * y + turn[r * 4 + 2] * z + turn[r * 4 + 3];
                out[o++] = at[0] - pivot[0];
                out[o++] = pivot[1] - at[1];
                out[o++] = pivot[2] - at[2];
                out[o++] = (q[i + 6] + dx) / w;
                out[o++] = (q[i + 7] + dy) / h;
            }
        }
        return out;
    }

    /** Pohyb plôch pri premene (client/Metamorph). Súradnice sú v bodoch modelu: x do strany, h výška od chodidiel, z dopredu. */
    public interface Warp {
        /** Vráti veľkosť plochy (0 = nevidno ju, 1 = je na mieste) a do {@code move} zapíše posun v bodoch. */
        float bend(float x, float h, float z, float[] move);

        /** Farba svetla na plochách, ktoré sú práve v pohybe. */
        int edge();
    }

    /** Ako {@link #submit}, ale plochy sú v pohybe premeny. */
    public void submit(Part part, PoseStack pose, SubmitNodeCollector out, float scale, int light, int overlay, Warp warp) {
        out.submitCustomGeometry(pose, RenderTypes.entityCutout(texture), (at, buffer) -> bent(at, buffer, part, part.all, part.faces, scale, light, overlay, warp, false));
        if (part.lit.length > 0) out.submitCustomGeometry(pose, RenderTypes.eyes(glow), (at, buffer) -> bent(at, buffer, part, part.lit, part.litFaces, scale, light, overlay, warp, false));
        out.submitCustomGeometry(pose, RenderTypes.lightning(), (at, buffer) -> bent(at, buffer, part, part.all, part.faces, scale, light, overlay, warp, true));
    }

    private void bent(PoseStack.Pose pose, VertexConsumer buffer, Part part, float[] data, byte[] faces, float s, int light, int overlay, Warp warp, boolean edge) {
        Matrix4fc matrix = pose.pose();
        Vector3f p = new Vector3f();
        Vector3f[] normals = new Vector3f[6];
        for (int f = 0; f < 6; f++) normals[f] = pose.transformNormal(part.normals[f].x, part.normals[f].y, part.normals[f].z, new Vector3f());
        float unit = cube * 16;
        float[] move = new float[3];
        for (int q = 0; q < faces.length; q++) {
            int at = q * 4 * STRIDE;
            float cx = 0, cy = 0, cz = 0;
            for (int k = 0; k < 4; k++) {
                cx += data[at + k * STRIDE] / 4;
                cy += data[at + k * STRIDE + 1] / 4;
                cz += data[at + k * STRIDE + 2] / 4;
            }
            java.util.Arrays.fill(move, 0);
            float size = warp.bend((part.px + cx) * unit, (part.py - cy) * unit, (part.pz - cz) * unit, move);
            if (size <= 0 || edge && size >= 1) continue;
            Vector3f n = normals[faces[q]], side = part.normals[faces[q]];
            float lift = edge ? 0.12F / unit : 0;
            int color = edge ? (int) (Math.min(1, 4 * size * (1 - size)) * 150) << 24 | warp.edge() : -1;
            for (int k = 0; k < 4; k++) {
                int v = at + k * STRIDE;
                matrix.transformPosition((cx + (data[v] - cx) * size + move[0] / unit + side.x * lift) * s, (cy + (data[v + 1] - cy) * size - move[1] / unit + side.y * lift) * s,
                        (cz + (data[v + 2] - cz) * size - move[2] / unit + side.z * lift) * s, p);
                if (edge) buffer.addVertex(p.x, p.y, p.z).setColor(color);
                else buffer.addVertex(p.x, p.y, p.z, -1, data[v + 3], data[v + 4], overlay, light, n.x, n.y, n.z);
            }
        }
    }

    /** Nakreslí jednu časť; pose má počiatok v jej kĺbe, scale = veľkosť jednej kocky v blokoch. */
    public void submit(Part part, PoseStack pose, SubmitNodeCollector out, float scale, int light, int overlay) {
        out.submitCustomGeometry(pose, RenderTypes.entityCutout(texture), (at, buffer) -> draw(at, buffer, part.all, part.faces, part.normals, scale, light, overlay));
        if (part.lit.length > 0) out.submitCustomGeometry(pose, RenderTypes.eyes(glow), (at, buffer) -> draw(at, buffer, part.lit, part.litFaces, part.normals, scale, light, overlay));
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer buffer, float[] data, byte[] faces, Vector3f[] sides, float s, int light, int overlay) {
        Matrix4fc matrix = pose.pose();
        Vector3f p = new Vector3f();
        Vector3f[] normals = new Vector3f[6];
        for (int f = 0; f < 6; f++) normals[f] = pose.transformNormal(sides[f].x, sides[f].y, sides[f].z, new Vector3f());
        for (int i = 0, v = 0; i < data.length; i += STRIDE, v++) {
            Vector3f n = normals[faces[v >> 2]];
            matrix.transformPosition(data[i] * s, data[i + 1] * s, data[i + 2] * s, p);
            buffer.addVertex(p.x, p.y, p.z, -1, data[i + 3], data[i + 4], overlay, light, n.x, n.y, n.z);
        }
    }
}
