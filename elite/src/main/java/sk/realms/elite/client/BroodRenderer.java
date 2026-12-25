package sk.realms.elite.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.astral.BroodEntity;
import sk.realms.elite.client.voxel.VoxelModel;

/** Vajcia, húsenice, kukly, kvety a koruna (tools/art/elite/vox/pav.mjs). */
public class BroodRenderer extends EntityRenderer<BroodEntity, BroodRenderer.State> {
    private static final float CUBE = 1F / 26;

    public static final class State extends EntityRenderState {
        int kind;
        float yaw;
    }

    public BroodRenderer(EntityRendererProvider.Context context) { super(context); }

    private static VoxelModel model(String name) { return VoxelModel.get(Identifier.fromNamespaceAndPath(RealmsElite.MODID, name)); }

    @Override
    protected AABB getBoundingBoxForCulling(BroodEntity e) { return super.getBoundingBoxForCulling(e).inflate(1.5); }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(BroodEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.kind = entity.kind();
        state.yaw = entity.getYRot();
    }

    private static void draw(String name, PoseStack pose, SubmitNodeCollector out, int light, float cube) {
        VoxelModel m = model(name);
        for (VoxelModel.Part part : m.parts) {
            pose.pushPose();
            pose.translate(part.px() * cube, -part.py() * cube, -part.pz() * cube);
            m.submit(part, pose, out, cube, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        float t = s.ageInTicks;
        // Vajcia, kukly aj koruna majú vlastnú slabú žiaru.
        int light = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(s.lightCoords), 9), LightCoordsUtil.sky(s.lightCoords));
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-s.yaw));
        pose.scale(-1, -1, 1);
        switch (s.kind) {
            case BroodEntity.NEST -> draw("hniezdo", pose, out, s.lightCoords, CUBE);
            case BroodEntity.FIRST, BroodEntity.EGG -> {
                boolean first = s.kind == BroodEntity.FIRST;
                draw("hniezdo", pose, out, s.lightCoords, first ? CUBE * 1.5F : CUBE);
                pose.translate(0, first ? -0.14F : -0.08F, 0);
                // Vajce sa občas zakolíše.
                pose.mulPose(Axis.ZP.rotation(Mth.sin(t * 0.5F) * 0.07F * Math.max(0, Mth.sin(t * 0.045F) - 0.4F)));
                draw(first ? "vajce_b" : "vajce", pose, out, light, first ? CUBE * 2.6F : CUBE * 1.4F);
            }
            case BroodEntity.BRANCH -> draw("brood_branch", pose, out, s.lightCoords, CUBE * 1.3F);
            case BroodEntity.LARVA, BroodEntity.FED -> {
                draw("brood_branch", pose, out, light, CUBE * 1.3F);
                pose.translate(0, -1.2F, 0);
                pose.mulPose(Axis.XP.rotation(Mth.sin(t * 0.09F) * 0.05F));
                float full = s.kind == BroodEntity.FED ? 1.5F : 1.1F;
                draw("husenica", pose, out, light, CUBE * full);
            }
            case BroodEntity.COCOON, BroodEntity.SEEKER -> {
                // Visí zo stropu na vlákne; tá, čo pozná svoju obeť, sa trhá.
                pose.translate(0, -1.5F, 0);
                float sway = s.kind == BroodEntity.SEEKER ? Mth.sin(t * 0.35F) * 0.12F : Mth.sin(t * 0.04F + s.yaw) * 0.05F;
                pose.mulPose(Axis.ZP.rotation(sway));
                out.submitCustomGeometry(pose, net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads(), (at, b) -> {
                    float w = 0.012F, y = -9;
                    b.addVertex(at, -w, 0, 0).setColor(0xB0D8C8F0);
                    b.addVertex(at, w, 0, 0).setColor(0xB0D8C8F0);
                    b.addVertex(at, w, y, 0).setColor(0x40D8C8F0);
                    b.addVertex(at, -w, y, 0).setColor(0x40D8C8F0);
                    b.addVertex(at, 0, 0, -w).setColor(0xB0D8C8F0);
                    b.addVertex(at, 0, 0, w).setColor(0xB0D8C8F0);
                    b.addVertex(at, 0, y, w).setColor(0x40D8C8F0);
                    b.addVertex(at, 0, y, -w).setColor(0x40D8C8F0);
                });
                draw("kuklicka", pose, out, light, CUBE * (s.kind == BroodEntity.SEEKER ? 1.5F : 1.15F));
            }
            case BroodEntity.FLOWER -> {
                pose.mulPose(Axis.ZP.rotation(Mth.sin(t * 0.05F + s.yaw) * 0.04F));
                draw("brood_branch", pose, out, light, CUBE * 1.1F);
            }
            case BroodEntity.CROWN -> {
                pose.translate(0, -0.02F + Mth.sin(t * 0.08F) * 0.015F, 0);
                draw("koruna", pose, out, light, CUBE);
            }
            default -> {
                pose.mulPose(Axis.ZP.rotation(Mth.sin(t * 0.03F) * 0.015F));
                pose.translate(0, 0.3F, 0);
                draw("kukla", pose, out, light, 1F / 19);
            }
        }
        pose.popPose();
        super.submit(s, pose, out, camera);
    }
}
