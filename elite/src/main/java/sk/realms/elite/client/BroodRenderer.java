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

/** Kvety, koruna a kukla s človekom (tools/art/elite/vox/pav.mjs). */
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
        // Kvet, kukla aj koruna majú vlastnú slabú žiaru.
        int light = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(s.lightCoords), 9), LightCoordsUtil.sky(s.lightCoords));
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-s.yaw));
        pose.scale(-1, -1, 1);
        switch (s.kind) {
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
