package sk.realms.elite.arts.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;

/**
 * Telo bytosti ako skutočné kusy aj s textúrou. Bytosť sa „nakreslí“ sem namiesto na obrazovku, každý kváder modelu ostane samostatný kus
 * a ten sa dá rozrezať, rozobrať na kocky, posunúť alebo otočiť. Preto môže moc pohnúť telom ktoréhokoľvek tvora bez vlastného modelu.
 */
final class Solids implements SubmitNodeCollector {
    static final Identifier WHITE = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/gate/white.png");

    /** Jedna plocha; vrchol = x, y, z, u, v, nx, ny, nz. */
    record Face(RenderType type, int color, int overlay, int light, float[][] at) {
    }

    /** Kus tela: celý kváder, jeho odrezok alebo samostatná plocha. */
    static final class Piece {
        final List<Face> faces;
        final Vector3f mid = new Vector3f();

        Piece(List<Face> faces) {
            this.faces = faces;
            int n = 0;
            for (Face f : faces) for (float[] v : f.at) {
                mid.add(v[0], v[1], v[2]);
                n++;
            }
            if (n > 0) mid.div(n);
        }
    }

    /** Miesto hlavy: stred a tri polosi (doprava, hore, dopredu) aj s dĺžkou. */
    record Head(Vector3f at, Vector3f right, Vector3f up, Vector3f front) {
    }

    /** Kam sa kus posunie; {@code null} = nekreslí sa. */
    interface Move { @Nullable Matrix4f at(Piece p, int i); }

    final List<Piece> pieces = new ArrayList<>();
    @Nullable Head head;
    private final @Nullable Consumer<Model<?>> pose;
    private final boolean only;

    private Solids(@Nullable Consumer<Model<?>> pose, boolean only) {
        this.pose = pose;
        this.only = only;
    }

    /** Kým sa telo sníma, udalosti kreslenia naň nesmú siahnuť. */
    static boolean busy;

    /** Odtlačok tela v tejto chvíli, v osiach sveta vzhľadom na chodidlá. */
    static Solids of(LivingEntity e, float partial) {
        LivingEntityRenderState s = (LivingEntityRenderState) Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(e, partial);
        return of(s, null, false);
    }

    static Solids of(LivingEntityRenderState s, @Nullable Consumer<Model<?>> pose, boolean headOnly) {
        Solids out = new Solids(pose, headOnly);
        boolean was = busy;
        busy = true;
        try {
            Minecraft mc = Minecraft.getInstance();
            mc.getEntityRenderDispatcher().getRenderer(s).submit(s, new PoseStack(), out, mc.gameRenderer.getGameRenderState().levelRenderState.cameraRenderState);
        } finally {
            busy = was;
        }
        return out;
    }

    // ------------------------------------------------------------------ kreslenie

    /** Nakreslí kusy; {@code tint} sa násobí s farbou textúry. */
    static void draw(List<Piece> all, PoseStack pose, SubmitNodeCollector out, int tint, Move move) {
        record Part(Face f, @Nullable Matrix4f m) {
        }
        Map<RenderType, List<Part>> by = new IdentityHashMap<>();
        for (int i = 0; i < all.size(); i++) {
            Matrix4f m = move.at(all.get(i), i);
            if (m != null) for (Face f : all.get(i).faces) by.computeIfAbsent(f.type, k -> new ArrayList<>()).add(new Part(f, m));
        }
        by.forEach((type, parts) -> out.submitCustomGeometry(pose, type, (at, b) -> {
            Vector3f p = new Vector3f(), n = new Vector3f();
            for (Part x : parts) {
                float[][] v = x.f.at;
                int color = mix(x.f.color, tint);
                for (int k = 1; k + 1 < v.length; k += 2) for (float[] c : new float[][]{v[0], v[k], v[k + 1], v[Math.min(k + 2, v.length - 1)]}) {
                    x.m.transformPosition(c[0], c[1], c[2], p);
                    x.m.transformDirection(c[5], c[6], c[7], n);
                    if (n.lengthSquared() > 1e-9F) n.normalize();
                    b.addVertex(at, p.x, p.y, p.z).setColor(color).setUv(c[3], c[4]).setOverlay(x.f.overlay).setLight(x.f.light).setNormal(at, n.x, n.y, n.z);
                }
            }
        }));
    }

    static int mix(int a, int b) {
        if (b == -1) return a;
        int out = 0;
        for (int s = 0; s < 32; s += 8) out |= ((a >>> s & 255) * (b >>> s & 255) / 255) << s;
        return out;
    }

    // ------------------------------------------------------------------ rezanie

    /** Rozreže kusy rovinou {@code n·x = d}. Vráti časť pod rovinou a nad ňou; na reze je plocha danej farby, telo teda nie je duté. */
    static List<List<Piece>> cut(List<Piece> all, Vector3f n, float d, int color) {
        List<Piece> low = new ArrayList<>(), high = new ArrayList<>();
        for (Piece p : all) {
            List<Face> a = new ArrayList<>(), b = new ArrayList<>();
            List<Vector3f> edge = new ArrayList<>();
            int light = 0;
            for (Face f : p.faces) {
                List<float[]> under = new ArrayList<>(5), over = new ArrayList<>(5);
                light = f.light;
                for (int i = 0; i < f.at.length; i++) {
                    float[] v = f.at[i], w = f.at[(i + 1) % f.at.length];
                    float dv = side(v, n, d), dw = side(w, n, d);
                    (dv <= 0 ? under : over).add(v);
                    if (dv <= 0 == dw <= 0) continue;
                    float[] m = new float[8];
                    float k = dv / (dv - dw);
                    for (int j = 0; j < 8; j++) m[j] = v[j] + (w[j] - v[j]) * k;
                    under.add(m);
                    over.add(m);
                    edge.add(new Vector3f(m[0], m[1], m[2]));
                }
                if (under.size() > 2) a.add(new Face(f.type, f.color, f.overlay, f.light, under.toArray(float[][]::new)));
                if (over.size() > 2) b.add(new Face(f.type, f.color, f.overlay, f.light, over.toArray(float[][]::new)));
            }
            if (p.faces.size() > 3 && edge.size() > 4) {
                Face cap = cap(edge, n, color, light);
                a.add(cap);
                b.add(cap);
            }
            if (!a.isEmpty()) low.add(new Piece(a));
            if (!b.isEmpty()) high.add(new Piece(b));
        }
        return List.of(low, high);
    }

    private static float side(float[] v, Vector3f n, float d) { return v[0] * n.x + v[1] * n.y + v[2] * n.z - d; }

    private static Face cap(List<Vector3f> edge, Vector3f n, int color, int light) {
        Vector3f mid = new Vector3f(), x = new Vector3f(), y = new Vector3f();
        for (Vector3f v : edge) mid.add(v);
        mid.div(edge.size());
        edge.getFirst().sub(mid, x).normalize();
        n.cross(x, y).normalize();
        edge.sort(java.util.Comparator.comparingDouble(v -> Math.atan2(new Vector3f(v).sub(mid).dot(y), new Vector3f(v).sub(mid).dot(x))));
        // Každý roh reze dostane dve susedné steny, druhý výskyt netreba.
        List<float[]> out = new ArrayList<>();
        Vector3f last = null;
        for (Vector3f v : edge) {
            if (last != null && last.distanceSquared(v) < 1e-7F) continue;
            out.add(new float[]{v.x, v.y, v.z, 0.5F, 0.5F, n.x, n.y, n.z});
            last = v;
        }
        return new Face(RenderTypes.entityCutout(WHITE), color, OverlayTexture.NO_OVERLAY, light, out.toArray(float[][]::new));
    }

    /** Rozoberie kvádre na kocky so stranou približne {@code side}; každá má na všetkých stenách textúru toho miesta, z ktorého je. */
    static List<Piece> chips(List<Piece> all, float side, int most) {
        List<Piece> out = new ArrayList<>();
        for (Piece p : all) {
            Vector3f[] axes = p.faces.size() == 6 ? axes(p) : null;
            if (axes == null) {
                out.add(p);
                continue;
            }
            int nx = parts(axes[1], side), ny = parts(axes[2], side), nz = parts(axes[3], side);
            if (nx * ny * nz == 1 || out.size() + nx * ny * nz > most) {
                out.add(p);
                continue;
            }
            float[][][] where = new float[6][4][];
            for (int f = 0; f < 6; f++) for (int v = 0; v < 4; v++) {
                float[] c = p.faces.get(f).at[v];
                Vector3f d = new Vector3f(c[0], c[1], c[2]).sub(axes[0]);
                where[f][v] = new float[]{Math.round(d.dot(axes[1]) / axes[1].lengthSquared()), Math.round(d.dot(axes[2]) / axes[2].lengthSquared()), Math.round(d.dot(axes[3]) / axes[3].lengthSquared())};
            }
            for (int x = 0; x < nx; x++) for (int y = 0; y < ny; y++) for (int z = 0; z < nz; z++) {
                // Čo je celé vnútri, nikto neuvidí.
                if (x > 0 && x < nx - 1 && y > 0 && y < ny - 1 && z > 0 && z < nz - 1) continue;
                float[] lo = {(float) x / nx, (float) y / ny, (float) z / nz}, hi = {(x + 1F) / nx, (y + 1F) / ny, (z + 1F) / nz};
                List<Face> faces = new ArrayList<>(6);
                for (int f = 0; f < 6; f++) faces.add(chip(p.faces.get(f), where[f], axes, lo, hi));
                out.add(new Piece(faces));
            }
        }
        return out;
    }

    private static Face chip(Face f, float[][] where, Vector3f[] axes, float[] lo, float[] hi) {
        int fixed = 0;
        for (int a = 0; a < 3; a++) if (where[0][a] == where[1][a] && where[1][a] == where[2][a] && where[2][a] == where[3][a]) fixed = a;
        int s = (fixed + 1) % 3, t = (fixed + 2) % 3;
        float[][] uv = new float[4][];
        for (int v = 0; v < 4; v++) uv[(int) where[v][s] * 2 + (int) where[v][t]] = f.at[v];
        float[][] out = new float[4][];
        for (int v = 0; v < 4; v++) {
            float[] k = new float[3];
            for (int a = 0; a < 3; a++) k[a] = where[v][a] > 0.5F ? hi[a] : lo[a];
            Vector3f at = new Vector3f(axes[0]).fma(k[0], axes[1]).fma(k[1], axes[2]).fma(k[2], axes[3]);
            float u = 0, w = 0;
            for (int i = 0; i < 4; i++) if (uv[i] != null) {
                float q = (i > 1 ? k[s] : 1 - k[s]) * (i % 2 == 1 ? k[t] : 1 - k[t]);
                u += uv[i][3] * q;
                w += uv[i][4] * q;
            }
            out[v] = new float[]{at.x, at.y, at.z, u, w, f.at[v][5], f.at[v][6], f.at[v][7]};
        }
        return new Face(f.type, f.color, f.overlay, f.light, out);
    }

    private static int parts(Vector3f axis, float side) { return Math.clamp(Math.round(axis.length() / side), 1, 6); }

    /** Roh kvádra a jeho tri hrany; {@code null}, keď je plochý. */
    private static Vector3f @Nullable [] axes(Piece p) {
        float[][] f = p.faces.getFirst().at;
        if (f.length != 4) return null;
        Vector3f a = new Vector3f(f[0][0], f[0][1], f[0][2]), x = new Vector3f(f[1][0], f[1][1], f[1][2]).sub(a), y = new Vector3f(f[3][0], f[3][1], f[3][2]).sub(a), n = new Vector3f(x).cross(y), z = null;
        if (n.length() < 1e-5F) return null;
        n.normalize();
        float least = Float.MAX_VALUE;
        for (Face o : p.faces) for (float[] v : o.at) {
            Vector3f d = new Vector3f(v[0], v[1], v[2]).sub(a);
            if (Math.abs(d.dot(n)) > 5e-3F && d.length() < least) {
                least = d.length();
                z = d;
            }
        }
        return z == null || x.length() < 5e-3F || y.length() < 5e-3F ? null : new Vector3f[]{a, x, y, z};
    }

    // ------------------------------------------------------------------ zber

    private void take(Consumer<Taker> source, RenderType type) {
        if (only || type.toString().contains("eyes")) return;
        Taker t = new Taker(type);
        source.accept(t);
        t.close();
        for (int i = 0; i < t.done.size(); ) {
            boolean cube = i + 6 <= t.done.size() && corners(t.done, i) == 8;
            pieces.add(new Piece(new ArrayList<>(t.done.subList(i, i += cube ? 6 : 1))));
        }
    }

    /** Koľko rôznych rohov má šesť plôch od {@code from}; kváder ich má osem. */
    private static int corners(List<Face> all, int from) {
        List<float[]> seen = new ArrayList<>(9);
        for (int i = from; i < from + 6; i++) next:for (float[] v : all.get(i).at) {
            for (float[] s : seen) if (Math.abs(s[0] - v[0]) + Math.abs(s[1] - v[1]) + Math.abs(s[2] - v[2]) < 1e-3F) continue next;
            if (seen.size() == 8) return 9;
            seen.add(v);
        }
        return seen.size();
    }

    private static final class Taker implements VertexConsumer {
        private final RenderType type;
        private final List<Face> done = new ArrayList<>();
        private float[][] at = new float[4][];
        private int n, color = -1, overlay = OverlayTexture.NO_OVERLAY, light;

        private Taker(RenderType type) { this.type = type; }

        private void close() {
            if (n < 4) return;
            done.add(new Face(type, color, overlay, light, at));
            at = new float[4][];
            n = 0;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            close();
            at[n++] = new float[]{x, y, z, 0, 0, 0, 1, 0};
            return this;
        }

        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return setColor(a << 24 | r << 16 | g << 8 | b); }
        @Override public VertexConsumer setLineWidth(float width) { return this; }

        @Override
        public VertexConsumer setColor(int c) {
            color = c;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            at[n - 1][3] = u;
            at[n - 1][4] = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            overlay = u & 0xFFFF | v << 16;
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            light = u & 0xFFFF | v << 16;
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            at[n - 1][5] = x;
            at[n - 1][6] = y;
            at[n - 1][7] = z;
            return this;
        }
    }

    @Override
    public <S> void submitModel(Model<? super S> model, S state, PoseStack at, RenderType type, int light, int overlay, int tint, @Nullable TextureAtlasSprite sprite, int outline, ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
        model.setupAnim(state);
        if (pose != null) pose.accept(model);
        if (head == null) model.root().visit(at, (p, path, i, c) -> {
            if (head != null || !path.endsWith("head")) return;
            Matrix4f m = p.pose();
            head = new Head(m.transformPosition((c.minX + c.maxX) / 32, (c.minY + c.maxY) / 32, (c.minZ + c.maxZ) / 32, new Vector3f()), m.transformDirection((c.maxX - c.minX) / 32, 0, 0, new Vector3f()),
                    m.transformDirection(0, (c.minY - c.maxY) / 32, 0, new Vector3f()), m.transformDirection(0, 0, (c.minZ - c.maxZ) / 32, new Vector3f()));
        });
        take(t -> model.renderToBuffer(at, sprite == null ? t : sprite.wrap(t), light, overlay, tint), type);
    }

    @Override
    public void submitModelPart(ModelPart part, PoseStack at, RenderType type, int light, int overlay, @Nullable TextureAtlasSprite sprite, boolean sheeted, boolean foil, int tint, ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling, int outline) {
        take(t -> part.render(at, sprite == null ? t : sprite.wrap(t), light, overlay, tint), type);
    }

    @Override
    public void submitCustomGeometry(PoseStack at, RenderType type, CustomGeometryRenderer renderer) { take(t -> renderer.render(at.last(), t), type); }

    /** Pokľaknutie: humanoid sadne na päty s rukami za chrbtom, ostatným stačí sklonená hlava (telo zníži kreslič). */
    static void kneel(Model<?> model, float k) {
        if (!(model instanceof HumanoidModel<?> h)) return;
        for (ModelPart leg : new ModelPart[]{h.rightLeg, h.leftLeg}) {
            leg.xRot = leg.xRot * (1 - k) + 1.5F * k;
            leg.y -= 1.5F * k;
            leg.z += 1.5F * k;
        }
        h.rightArm.xRot = h.rightArm.xRot * (1 - k) + 0.7F * k;
        h.leftArm.xRot = h.leftArm.xRot * (1 - k) + 0.7F * k;
        h.rightArm.zRot = -0.35F * k;
        h.leftArm.zRot = 0.35F * k;
        h.rightArm.yRot = h.leftArm.yRot = 0;
        h.head.xRot = h.head.xRot * (1 - k) + 0.6F * k;
    }

    // Čo do tela nepatrí.
    @Override public OrderedSubmitNodeCollector order(int order) { return this; }
    @Override public void submitShadow(PoseStack pose, float radius, List<EntityRenderState.ShadowPiece> pieces) { }
    @Override public void submitNameTag(PoseStack pose, @Nullable Vec3 at, int offset, Component name, boolean through, int light, double distance, CameraRenderState camera) { }
    @Override public void submitText(PoseStack pose, float x, float y, FormattedCharSequence text, boolean shadow, Font.DisplayMode mode, int light, int color, int background, int outline) { }
    @Override public void submitFlame(PoseStack pose, EntityRenderState state, Quaternionf turn) { }
    @Override public void submitLeash(PoseStack pose, EntityRenderState.LeashState leash) { }
    @Override public void submitMovingBlock(PoseStack pose, MovingBlockRenderState state) { }
    @Override public void submitBlockModel(PoseStack pose, RenderType type, List<BlockStateModelPart> parts, int[] tints, int light, int overlay, int outline) { }
    @Override public void submitBreakingBlockModel(PoseStack pose, BlockStateModel model, long seed, int progress) { }
    @Override public void submitItem(PoseStack pose, ItemDisplayContext context, int light, int overlay, int outline, int[] tints, List<BakedQuad> quads, ItemStackRenderState.FoilType foil) { }
    @Override public void submitParticleGroup(ParticleGroupRenderer group) { }
}
