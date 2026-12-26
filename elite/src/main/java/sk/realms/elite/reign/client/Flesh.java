package sk.realms.elite.reign.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Odtlačok tela pre morfing: bytosť sa „nakreslí“ sem namiesto na obrazovku a z každého kvádra ostane jeho miesto, veľkosť a natočenie.
 * Berie sa z toho, čo kreslič práve posiela, preto funguje na hráča, tvory hry, modely GeckoLib aj podoby z drobných kociek a zachytí
 * ich aj s animáciou v tej chvíli.
 */
final class Flesh implements SubmitNodeCollector {
    /** Kváder: stred, polovičné rozmery a natočenie, v osiach sveta vzhľadom na chodidlá bytosti. */
    record Box(Vector3f at, Vector3f half, Quaternionf turn) {
        float volume() { return half.x * half.y * half.z * 8; }
    }

    /** Čo sa medzi snímkami nemení: na aké kvádre sa rozpadla ktorá časť z drobných plôch a ktoré kvádre vôbec treba kresliť. Vďaka tomu telo počas premeny nepreskočí. */
    static final class Memory {
        private final java.util.Map<Integer, List<float[]>> meshes = new java.util.HashMap<>();
        private int size = -1;
        private int[] kept = {};
    }

    /** Viac kvádrov by oko aj tak nerozlíšilo. */
    private static final int MOST = 240;
    private static final float THIN = 0.012F;
    /** Na koľko dielov sa delí najdlhšia strana časti z drobných plôch a aký najmenší diel ešte má zmysel (bloky). */
    private static final int CELLS = 10;
    private static final float FINE = 0.055F;
    private final List<Box> boxes = new ArrayList<>();
    private final Memory memory;
    private int order;

    Flesh(Memory memory) { this.memory = memory; }

    /** Kvádre od najväčšieho; drobné, ktoré ležia vnútri väčších, v zozname nie sú. */
    List<Box> boxes() {
        if (memory.size != boxes.size()) {
            memory.size = boxes.size();
            memory.kept = keep();
        }
        List<Box> out = new ArrayList<>(memory.kept.length);
        for (int i : memory.kept) out.add(boxes.get(i));
        return out;
    }

    private int[] keep() {
        List<Integer> by = new ArrayList<>(), out = new ArrayList<>();
        for (int i = 0; i < boxes.size(); i++) by.add(i);
        by.sort((a, b) -> Float.compare(boxes.get(b).volume(), boxes.get(a).volume()));
        Vector3f d = new Vector3f();
        next:
        for (int i : by) {
            if (out.size() >= MOST) break;
            Box b = boxes.get(i);
            for (int j : out) {
                Box o = boxes.get(j);
                o.turn.transformInverse(b.at.sub(o.at, d));
                float r = Math.max(b.half.x, Math.max(b.half.y, b.half.z)) * 0.8F;
                if (Math.abs(d.x) + r < o.half.x && Math.abs(d.y) + r < o.half.y && Math.abs(d.z) + r < o.half.z) continue next;
            }
            out.add(i);
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    private void add(Matrix4f pose, float x0, float y0, float z0, float x1, float y1, float z1) {
        Vector3f x = pose.transformDirection(x1 - x0, 0, 0, new Vector3f()), y = pose.transformDirection(0, y1 - y0, 0, new Vector3f()), z = pose.transformDirection(0, 0, z1 - z0, new Vector3f());
        box(pose.transformPosition((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, new Vector3f()), x, y, z);
    }

    private void box(Vector3f at, Vector3f x, Vector3f y, Vector3f z) {
        float w = x.length(), h = y.length(), d = z.length();
        if (!at.isFinite() || w + h + d < 0.05F || w + h + d > 60) return;
        Vector3f ax = axis(x, w, new Vector3f(1, 0, 0)), ay = axis(y, h, new Vector3f(0, 1, 0));
        if (w < 1e-4F) ax.set(ay).cross(axis(z, d, new Vector3f(0, 0, 1)));
        if (h < 1e-4F) ay.set(axis(z, d, new Vector3f(0, 0, 1))).cross(ax);
        if (ax.lengthSquared() < 0.5F || ay.lengthSquared() < 0.5F) return;
        // Zrkadlené pózy hry by inak natočenie prevrátili; kvádru je jedno, ktorým smerom ukazuje tretia os.
        Vector3f az = new Vector3f(ax).cross(ay).normalize();
        ay.set(az).cross(ax).normalize();
        boxes.add(new Box(at, new Vector3f(Math.max(w / 2, THIN), Math.max(h / 2, THIN), Math.max(d / 2, THIN)), new Matrix3f(ax, ay, az).getNormalizedRotation(new Quaternionf())));
    }

    private static Vector3f axis(Vector3f v, float length, Vector3f otherwise) { return length < 1e-4F ? otherwise : new Vector3f(v).div(length); }

    private void part(ModelPart part, PoseStack pose) {
        if (part.visible) part.visit(pose, (at, path, i, c) -> add(at.pose(), c.minX / 16, c.minY / 16, c.minZ / 16, c.maxX / 16, c.maxY / 16, c.maxZ / 16));
    }

    @Override
    public <S> void submitModel(Model<? super S> model, S state, PoseStack pose, RenderType type, int light, int overlay, int tint, @Nullable TextureAtlasSprite sprite, int outline, ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
        model.setupAnim(state);
        part(model.root(), pose);
    }

    @Override
    public void submitModelPart(ModelPart part, PoseStack pose, RenderType type, int light, int overlay, @Nullable TextureAtlasSprite sprite, boolean sheeted, boolean foil, int tint, ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling, int outline) { part(part, pose); }

    @Override
    public void submitCustomGeometry(PoseStack pose, RenderType type, CustomGeometryRenderer renderer) {
        // Svietiace plochy ležia na tých istých miestach ako telo pod nimi.
        if (type.toString().contains("eyes")) return;
        int turn = order++;
        List<float[]> known = memory.meshes.get(turn);
        if (known != null) {
            for (float[] b : known) add(pose.last().pose(), b[0], b[1], b[2], b[3], b[4], b[5]);
            return;
        }
        Points p = new Points();
        renderer.render(pose.last(), p);
        float[] v = p.at;
        int quads = p.n / 12;
        if (quads == 0) return;
        if (quads % 6 == 0 && cubes(v, quads)) return;
        Matrix4f back = new Matrix4f(pose.last().pose()).invert();
        Vector3f q = new Vector3f();
        for (int i = 0; i < p.n; i += 3) {
            back.transformPosition(v[i], v[i + 1], v[i + 2], q);
            v[i] = q.x;
            v[i + 1] = q.y;
            v[i + 2] = q.z;
        }
        known = pieces(v, quads, pose.last().pose().getScale(new Vector3f()).y);
        memory.meshes.put(turn, known);
        for (float[] b : known) add(pose.last().pose(), b[0], b[1], b[2], b[3], b[4], b[5]);
    }

    /** Podoba z tisícov malých plôch: časť tela sa rozdelí mriežkou, v každom dieli ostane presný rozmer povrchu a susedné diely, ktoré spolu tvoria kváder, sa spoja. */
    private static List<float[]> pieces(float[] v, int quads, float scale) {
        float[] min = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE}, max = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (int i = 0; i < quads * 12; i++) {
            min[i % 3] = Math.min(min[i % 3], v[i]);
            max[i % 3] = Math.max(max[i % 3], v[i]);
        }
        float cell = Math.max(FINE / Math.max(scale, 1e-3F), Math.max(max[0] - min[0], Math.max(max[1] - min[1], max[2] - min[2])) / CELLS) * 1.0001F;
        java.util.TreeMap<Integer, float[]> grid = new java.util.TreeMap<>();
        for (int k = 0; k < quads; k++) {
            float[] low = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE}, high = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
            for (int i = 0; i < 12; i++) {
                low[i % 3] = Math.min(low[i % 3], v[k * 12 + i]);
                high[i % 3] = Math.max(high[i % 3], v[k * 12 + i]);
            }
            int[] a = new int[3], b = new int[3];
            for (int n = 0; n < 3; n++) {
                // Plocha presne na hranici dielov patrí len jednému z nich.
                a[n] = (int) ((low[n] - min[n]) / cell + 1e-3F);
                b[n] = Math.max(a[n], (int) ((high[n] - min[n]) / cell - 1e-3F));
            }
            for (int x = a[0]; x <= b[0]; x++) for (int y = a[1]; y <= b[1]; y++) for (int z = a[2]; z <= b[2]; z++) {
                float[] c = grid.computeIfAbsent(x << 16 | y << 8 | z, i -> new float[] {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE});
                int[] at = {x, y, z};
                for (int n = 0; n < 3; n++) {
                    c[n] = Math.min(c[n], Math.max(low[n], min[n] + at[n] * cell));
                    c[n + 3] = Math.max(c[n + 3], Math.min(high[n], min[n] + (at[n] + 1) * cell));
                }
            }
        }
        List<float[]> out = new ArrayList<>(grid.values());
        for (boolean moved = true; moved; ) {
            moved = false;
            for (int i = 0; i < out.size(); i++) for (int j = out.size() - 1; j > i; j--) if (joins(out.get(i), out.get(j), cell)) {
                float[] a = out.get(i), b = out.remove(j);
                for (int n = 0; n < 3; n++) {
                    a[n] = Math.min(a[n], b[n]);
                    a[n + 3] = Math.max(a[n + 3], b[n + 3]);
                }
                moved = true;
            }
        }
        return out;
    }

    /** Dva diely sa spoja, keď sa dotýkajú a v ostatných dvoch smeroch majú skoro rovnaké okraje. */
    private static boolean joins(float[] a, float[] b, float cell) {
        int apart = 0;
        for (int n = 0; n < 3; n++) {
            boolean same = Math.abs(a[n] - b[n]) < cell * 0.3F && Math.abs(a[n + 3] - b[n + 3]) < cell * 0.3F;
            if (same) continue;
            if (++apart > 1 || a[n] - b[n + 3] > cell * 0.1F || b[n] - a[n + 3] > cell * 0.1F) return false;
        }
        return true;
    }

    /** Kreslič, ktorý pošle celé telo naraz po kvádroch (GeckoLib): každých šesť plôch, ktoré spolu tvoria kváder, je jeden. */
    private boolean cubes(float[] v, int quads) {
        List<Box> before = new ArrayList<>(boxes);
        Vector3f a = new Vector3f(), b = new Vector3f(), c = new Vector3f(), x = new Vector3f(), y = new Vector3f(), z = new Vector3f(), d = new Vector3f();
        for (int k = 0; k < quads; k += 6) {
            int o = k * 12;
            a.set(v[o], v[o + 1], v[o + 2]);
            b.set(v[o + 3], v[o + 4], v[o + 5]);
            c.set(v[o + 9], v[o + 10], v[o + 11]);
            b.sub(a, x);
            c.sub(a, y);
            x.cross(y, z);
            boolean flat = x.lengthSquared() < 1e-9F || y.lengthSquared() < 1e-9F;
            if (!flat) {
                x.normalize();
                y.normalize();
                z.normalize();
            }
            if (flat || Math.abs(x.dot(y)) > 0.02F) {
                boxes.clear();
                boxes.addAll(before);
                return false;
            }
            float[] low = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE}, high = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
            float[][] on = new float[3][24];
            for (int i = 0; i < 24; i++) {
                d.set(v[o + i * 3], v[o + i * 3 + 1], v[o + i * 3 + 2]).sub(a);
                for (int n = 0; n < 3; n++) {
                    float s = on[n][i] = d.dot(n == 0 ? x : n == 1 ? y : z);
                    low[n] = Math.min(low[n], s);
                    high[n] = Math.max(high[n], s);
                }
            }
            for (int n = 0; n < 3; n++) for (float s : on[n]) if (s - low[n] > 1e-3F && high[n] - s > 1e-3F) {
                boxes.clear();
                boxes.addAll(before);
                return false;
            }
            Vector3f at = new Vector3f(a).fma((low[0] + high[0]) / 2, x).fma((low[1] + high[1]) / 2, y).fma((low[2] + high[2]) / 2, z);
            box(at, new Vector3f(x).mul(high[0] - low[0]), new Vector3f(y).mul(high[1] - low[1]), new Vector3f(z).mul(high[2] - low[2]));
        }
        return true;
    }

    /** Zbiera len miesta vrcholov. */
    private static final class Points implements VertexConsumer {
        private float[] at = new float[1536];
        private int n;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (n + 3 > at.length) at = java.util.Arrays.copyOf(at, at.length * 2);
            at[n++] = x;
            at[n++] = y;
            at[n++] = z;
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) { return this; }

        @Override
        public VertexConsumer setColor(int color) { return this; }

        @Override
        public VertexConsumer setUv(float u, float v) { return this; }

        @Override
        public VertexConsumer setUv1(int u, int v) { return this; }

        @Override
        public VertexConsumer setUv2(int u, int v) { return this; }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) { return this; }

        @Override
        public VertexConsumer setLineWidth(float width) { return this; }
    }

    @Override
    public OrderedSubmitNodeCollector order(int order) { return this; }

    @Override
    public void submitShadow(PoseStack pose, float radius, List<EntityRenderState.ShadowPiece> pieces) { }

    @Override
    public void submitNameTag(PoseStack pose, @Nullable Vec3 at, int offset, Component name, boolean through, int light, double distance, CameraRenderState camera) { }

    @Override
    public void submitText(PoseStack pose, float x, float y, FormattedCharSequence text, boolean shadow, Font.DisplayMode mode, int light, int color, int background, int outline) { }

    @Override
    public void submitFlame(PoseStack pose, EntityRenderState state, Quaternionf turn) { }

    @Override
    public void submitLeash(PoseStack pose, EntityRenderState.LeashState leash) { }

    @Override
    public void submitMovingBlock(PoseStack pose, MovingBlockRenderState state) { }

    @Override
    public void submitBlockModel(PoseStack pose, RenderType type, List<BlockStateModelPart> parts, int[] tints, int light, int overlay, int outline) { }

    @Override
    public void submitBreakingBlockModel(PoseStack pose, BlockStateModel model, long seed, int progress) { }

    @Override
    public void submitItem(PoseStack pose, ItemDisplayContext context, int light, int overlay, int outline, int[] tints, List<BakedQuad> quads, ItemStackRenderState.FoilType foil) { }

    @Override
    public void submitParticleGroup(ParticleGroupRenderer group) { }
}
