package sk.realms.elite.dimen.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.client.voxel.VoxelModel;
import sk.realms.elite.dimen.AnchorBlock;

/** Priestorová kotva s pomaly otáčavým prstencom. */
public class AnchorRenderer implements BlockEntityRenderer<AnchorBlock.Body, AnchorRenderer.State> {
    private static final float CUBE = 1 / 32F;

    public AnchorRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static class State extends BlockEntityRenderState {
        float time;
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(AnchorBlock.Body be, State s, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(be, s, partial, camera, breaking);
        s.time = be.getLevel() == null ? 0 : be.getLevel().getGameTime() % 72000 + partial;
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        VoxelModel m = VoxelModel.get(DimenClient.id("anchor"));
        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        pose.mulPose(Axis.XP.rotationDegrees(180));
        for (VoxelModel.Part part : m.parts) {
            pose.pushPose();
            pose.translate(part.px() * CUBE, -part.py() * CUBE, -part.pz() * CUBE);
            if (part.name().equals("ring")) {
                pose.translate(0, (float) Math.sin(s.time * 0.05) * 0.03F, 0);
                pose.mulPose(Axis.YP.rotation(s.time * 0.03F));
            }
            m.submit(part, pose, out, CUBE, s.lightCoords, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        pose.popPose();
    }
}
