package sk.realms.elite.dimen.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.client.voxel.VoxelModel;
import sk.realms.elite.dimen.GateBlockEntity;

/** Prstenec brány, otáčavé zámky a obraz druhej strany. Obraz je hotová kresba, svet za bránou sa nenačítava. */
public class GateRenderer implements BlockEntityRenderer<GateBlockEntity, GateRenderer.State> {
    static final String[] SCENES = {"land", "sea", "under", "nether", "end", "other"};
    private static final float CUBE = 1 / 24F, MIDDLE = 1.75F, RADIUS = 1.5F;
    private static final int LIT = 0xF000F0, SIDES = 40, RINGS = 7;
    private final Font font;

    public GateRenderer(BlockEntityRendererProvider.Context context) { font = Minecraft.getInstance().font; }

    public static class State extends BlockEntityRenderState {
        float angle, time, grown, eyeX, eyeY;
        int scene;
        boolean open, back;
        @Nullable Component name, toll;
    }

    static net.minecraft.resources.Identifier picture(int scene) { return DimenClient.id("textures/gate/" + (scene < 0 ? "empty" : SCENES[scene % SCENES.length]) + ".png"); }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public AABB getRenderBoundingBox(GateBlockEntity be) { return new AABB(be.getBlockPos()).inflate(2, 4, 2); }

    @Override
    public int getViewDistance() { return 128; }

    @Override
    public void extractRenderState(GateBlockEntity be, State s, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(be, s, partial, camera, breaking);
        long game = be.getLevel() == null ? 0 : be.getLevel().getGameTime();
        if (be.born < 0) be.born = game;
        s.angle = -be.getBlockState().getValue(HorizontalDirectionalBlock.FACING).toYRot();
        s.time = game % 72000 + partial;
        float t = Math.clamp((game - be.born + partial) / 22F, 0, 1);
        s.grown = 1 - (1 - t) * (1 - t) * (1 - t);
        s.scene = be.scene();
        s.open = be.open();
        Vec3 to = camera.subtract(Vec3.atBottomCenterOf(be.getBlockPos()).add(0, MIDDLE, 0));
        double a = Math.toRadians(-s.angle);
        double x = to.x * Math.cos(a) + to.z * Math.sin(a), z = -to.x * Math.sin(a) + to.z * Math.cos(a), far = Math.max(1.5, to.length());
        s.eyeX = (float) (x / far);
        s.eyeY = (float) (to.y / far);
        s.back = z < 0;
        boolean near = to.lengthSqr() < 20 * 20 && !be.name().isEmpty();
        s.name = near ? Component.literal(be.name()) : null;
        s.toll = near && be.toll() > 0 ? Component.translatable("realms_elite.dimen.sign.toll", be.toll()) : null;
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        VoxelModel m = VoxelModel.get(DimenClient.id("gate"));
        pose.pushPose();
        pose.translate(0.5F, MIDDLE, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(s.angle));
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(180));
        for (VoxelModel.Part part : m.parts) {
            pose.pushPose();
            pose.translate(part.px() * CUBE, -part.py() * CUBE, -part.pz() * CUBE);
            // Rozrezané polovice sa pri otvorení zosunú na miesto, zámky potom krúžia.
            if (part.name().equals("up")) pose.translate((1 - s.grown) * 0.5F, -(1 - s.grown) * 0.35F, 0);
            if (part.name().equals("studs")) pose.mulPose(Axis.ZP.rotation(s.time * (s.open ? 0.012F : 0.002F) + (1 - s.grown) * 4));
            m.submit(part, pose, out, CUBE, s.lightCoords, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        pose.popPose();
        // Kým brána nikam nevedie alebo je zavretá, vnútri je len tma s hviezdami.
        boolean view = s.open && s.scene >= 0;
        RenderType disc = RenderTypes.entityCutout(picture(view ? s.scene : -1));
        float r = RADIUS * s.grown;
        out.submitCustomGeometry(pose, disc, (at, b) -> disc(at, b, s, r, view));
        out.submitCustomGeometry(pose, RenderTypes.lightning(), (at, b) -> glow(at, b, s, r, view));
        if (s.name != null) {
            pose.translate(0, RADIUS + (s.toll == null ? 0.88F : 1.08F), 0);
            if (s.back) pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.translate(0, 0, 0.02F);
            pose.scale(0.02F, -0.02F, 0.02F);
            sign(out, pose, s.name, 0, 0xFFEEF2FC);
            if (s.toll != null) sign(out, pose, s.toll, 11, 0xFF8FC3FF);
        }
        pose.popPose();
    }

    private void sign(SubmitNodeCollector out, PoseStack pose, Component text, float y, int color) {
        var line = text.getVisualOrderText();
        out.submitText(pose, -font.width(line) / 2F, y, line, false, Font.DisplayMode.NORMAL, LIT, color, 0xC00A0F24, 0);
    }

    private static void disc(PoseStack.Pose at, VertexConsumer b, State s, float r, boolean view) {
        for (int k = 0; k < RINGS; k++) for (int i = 0; i < SIDES; i++) {
            float r0 = r * k / RINGS, r1 = r * (k + 1) / RINGS;
            corner(at, b, s, r0, i, view);
            corner(at, b, s, r1, i, view);
            corner(at, b, s, r1, i + 1, view);
            corner(at, b, s, r0, i + 1, view);
        }
    }

    private static void corner(PoseStack.Pose at, VertexConsumer b, State s, float r, int i, boolean view) {
        double a = i * Math.PI * 2 / SIDES, q = r / RADIUS;
        float x = (float) Math.cos(a) * r, y = (float) Math.sin(a) * r;
        // Hladina sa jemne vlní; obraz sa posúva podľa toho, odkiaľ sa človek pozerá, preto pôsobí hlboko.
        double wave = Math.sin(q * 11 - s.time * 0.16) * 0.007 * q;
        double u = Math.cos(a) * (q * 0.41 + wave) * (s.back ? -1 : 1) - s.eyeX * 0.075 * (s.back ? -1 : 1), v = -Math.sin(a) * (q * 0.41 + wave) + s.eyeY * 0.075;
        if (!view) {
            double t = s.time * 0.006, c = Math.cos(t), n = Math.sin(t), w = u * c - v * n;
            v = u * n + v * c;
            u = w;
        }
        int shade = q > 0.99 ? 0xFF6FA0FF : q > 0.8 ? 0xFFD0E0FF : -1;
        b.addVertex(at, x, y, 0).setColor(shade).setUv((float) Math.clamp(0.5 + u, 0.004, 0.996), (float) Math.clamp(0.5 + v, 0.004, 0.996)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIT).setNormal(at, 0, 1, 0);
    }

    /** Svetlo pri okraji a dva pomalé kruhy na hladine. */
    private static void glow(PoseStack.Pose at, VertexConsumer b, State s, float r, boolean view) {
        for (float z : new float[]{0.02F, -0.02F}) {
            band(at, b, r * 0.8F, r, z, 0x004F86FF, view ? 0xB04F86FF : 0x604F86FF);
            band(at, b, r * 0.965F, r * 1.01F, z, 0x40D3E4FF, 0xD0EEF2FF);
            if (view) for (int k = 0; k < 2; k++) {
                float q = (s.time * 0.008F + k * 0.5F) % 1, w = r * (0.15F + q * 0.8F);
                band(at, b, w, w + 0.05F, z, 0x00D3E4FF, (int) (70 * Math.sin(q * Math.PI)) << 24 | 0xD3E4FF);
            }
        }
    }

    private static void band(PoseStack.Pose at, VertexConsumer b, float r0, float r1, float z, int c0, int c1) {
        for (int i = 0; i < SIDES; i++) {
            float a = (float) (i * Math.PI * 2 / SIDES), n = (float) ((i + 1) * Math.PI * 2 / SIDES);
            float ca = (float) Math.cos(a), sa = (float) Math.sin(a), cn = (float) Math.cos(n), sn = (float) Math.sin(n);
            b.addVertex(at, ca * r0, sa * r0, z).setColor(c0);
            b.addVertex(at, ca * r1, sa * r1, z).setColor(c1);
            b.addVertex(at, cn * r1, sn * r1, z).setColor(c1);
            b.addVertex(at, cn * r0, sn * r0, z).setColor(c0);
        }
    }
}
