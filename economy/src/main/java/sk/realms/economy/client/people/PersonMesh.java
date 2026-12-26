package sk.realms.economy.client.people;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import org.joml.Vector3f;

/**
 * Diely ľudí mesta: odevy, hlavy, účesy a veci do rúk ako jednoduché kvádre v jednej spoločnej textúre. Súbor {@code people.bin} pripravuje
 * tools/art/ludia. Plocha buď má farbu priamo v textúre, alebo patrí do priehradky (pleť, vlasy, tri farby odevu, oči) a farbu dostane pri kreslení.
 */
public final class PersonMesh {
    public static final String FILE = "/assets/realms_economy/people.bin";
    public static final int SKIN = 1, HAIR = 2, CLOTH = 3, IRIS = 6, SLOTS = 7;
    /** Svetlo plochy, ktorá svieti sama (plameň sviečky). */
    private static final int LIT = 0xF000F0;
    private static PersonMesh all;

    private final Map<String, Part> parts = new HashMap<>();

    /** Jeden diel. {@code covers}: pokrývka hlavy skrýva temeno, {@code hides}: aj celé vlasy. {@code pitch}: o koľko stupňov vec v ruke zdvihne ruku. */
    public record Part(String name, boolean covers, boolean hides, int[] colors, boolean hangs, boolean both, int pitch, Map<String, Quads> bones) {
    }

    /** Plochy jednej kosti zoradené od najväčšej: zďaleka stačí nakresliť začiatok ({@code mid}, {@code far}). */
    public static final class Quads {
        final int count, mid, far;
        final byte[] normals, slots;
        /** Štyri rohy plochy: x, y, z v blokoch od kĺbu, u, v. */
        final float[] corners;

        private Quads(DataInputStream in, int w, int h) throws IOException {
            count = in.readUnsignedShort();
            mid = in.readUnsignedShort();
            far = in.readUnsignedShort();
            normals = new byte[count * 3];
            slots = new byte[count];
            corners = new float[count * 20];
            for (int q = 0, c = 0; q < count; q++) {
                in.readFully(normals, q * 3, 3);
                slots[q] = in.readByte();
                for (int k = 0; k < 4; k++) {
                    for (int a = 0; a < 3; a++) corners[c++] = in.readShort() / 8192F;
                    corners[c++] = in.readUnsignedShort() / 16F / w;
                    corners[c++] = in.readUnsignedShort() / 16F / h;
                }
            }
        }

        public int count() { return count; }

        /** {@code detail}: 0 celé, 1 bez drobností, 2 len veľké plochy. {@code bend}: ohyb látky sukne, alebo null. */
        void draw(PoseStack.Pose pose, VertexConsumer out, int light, int overlay, int color, int[] tints, int detail, Bend bend) {
            int n = detail == 0 ? count : detail == 1 ? mid : far;
            Vector3f v = new Vector3f(), normal = new Vector3f();
            for (int q = 0, c = 0; q < n; q++) {
                normal.set(normals[q * 3] / 127F, normals[q * 3 + 1] / 127F, normals[q * 3 + 2] / 127F);
                if (bend != null) bend.normal(normal);
                pose.transformNormal(normal, normal);
                int slot = slots[q] & 15, tint = slot == 0 ? color : multiply(tints[slot], color), lit = slots[q] >= 16 ? LIT : light;
                for (int k = 0; k < 4; k++, c += 5) {
                    v.set(corners[c], corners[c + 1], corners[c + 2]);
                    if (bend != null) bend.point(v);
                    pose.pose().transformPosition(v);
                    out.addVertex(v.x, v.y, v.z, tint, corners[c + 3], corners[c + 4], overlay, lit, normal.x, normal.y, normal.z);
                }
            }
        }

        private static int multiply(int a, int b) {
            if (b == -1) return a;
            int out = 0;
            for (int sh = 0; sh <= 24; sh += 8) out |= (a >>> sh & 255) * (b >>> sh & 255) / 255 << sh;
            return out;
        }
    }

    /** Sukňa a kabát pod pásom: v chôdzi ich nohy vytláčajú dopredu a dozadu, sediacemu ležia na kolenách. */
    static final class Bend {
        private final float front, back, sit, sin, cos;

        Bend(float right, float left, boolean sitting) {
            sit = sitting ? right : 0;
            // Noha dopredu má záporný uhol a dopredu je −z.
            front = sitting ? 0 : (float) Math.tan(Math.min(0, Math.max(-0.5F, Math.min(right, left)))) * 0.85F;
            back = sitting ? 0 : (float) Math.tan(Math.max(0, Math.min(0.5F, Math.max(right, left)))) * 0.85F;
            sin = (float) Math.sin(sit / 2);
            cos = (float) Math.cos(sit / 2);
        }

        void point(Vector3f v) {
            float deep = Math.max(0, v.y);
            if (sit != 0) {
                float a = sit * Math.min(1, deep / 0.12F), s = (float) Math.sin(a), c = (float) Math.cos(a), y = v.y, z = v.z;
                v.y = y * c - z * s;
                v.z = y * s + z * c;
                return;
            }
            v.z += v.z < 0 ? deep * front * Math.min(1, -v.z / 0.12F) : deep * back * Math.min(1, v.z / 0.12F);
        }

        void normal(Vector3f n) {
            if (sit != 0) n.set(n.x, n.y * cos - n.z * sin, n.y * sin + n.z * cos);
        }
    }

    public static PersonMesh get() {
        if (all == null) try (InputStream in = PersonMesh.class.getResourceAsStream(FILE)) {
            all = new PersonMesh(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return all;
    }

    private PersonMesh(InputStream raw) throws IOException {
        DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw)));
        int w = in.readUnsignedShort(), h = in.readUnsignedShort();
        for (int n = in.readUnsignedShort(); n > 0; n--) {
            String name = in.readUTF();
            boolean covers = in.readBoolean(), hides = in.readBoolean();
            int used = in.readUnsignedByte();
            int[] colors = new int[used];
            for (int i = 0; i < 3; i++) {
                int c = in.readInt();
                if (i < used) colors[i] = c;
            }
            int bones = in.readUnsignedByte();
            boolean hangs = in.readBoolean(), both = in.readBoolean();
            int pitch = in.readUnsignedByte();
            Map<String, Quads> map = new HashMap<>();
            for (int b = 0; b < bones; b++) {
                String bone = in.readUTF();
                map.put(bone, new Quads(in, w, h));
            }
            parts.put(name, new Part(name, covers, hides, colors, hangs, both, pitch, map));
        }
    }

    public Part part(String name) {
        Part p = parts.get(name);
        if (p == null) throw new IllegalArgumentException("Chýba diel človeka " + name);
        return p;
    }

    public Map<String, Part> parts() { return parts; }
}
