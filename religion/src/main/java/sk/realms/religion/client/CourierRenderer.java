package sk.realms.religion.client;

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
import sk.realms.elite.client.InsectRenderer;
import sk.realms.elite.client.voxel.VoxelModel;
import sk.realms.elite.core.Order;
import sk.realms.religion.content.Courier;

/** Mora z kŕdľa pápeža, v nožičkách nesie zapečatený list (tools/art/religion/furniture.mjs, letter). */
public class CourierRenderer extends EntityRenderer<Courier, CourierRenderer.State> {
    private static final Identifier LETTER = CultClient.id("letter");

    public static final class State extends EntityRenderState {
        float yaw;
        boolean perched;
    }

    public CourierRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .2F;
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(Courier e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.yaw = e.getYRot(partial);
        s.perched = e.perched();
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        if (s.perched) {
            // Prilepená na skle: telo zvislo, krídla rozprestreté a pomaly dýchajú.
            float slow = .12F + .16F * (.5F + .5F * Mth.sin(s.ageInTicks * .06F));
            pose.pushPose();
            pose.translate(0, .4F, 0);
            pose.mulPose(Axis.YP.rotationDegrees(180 - s.yaw));
            pose.scale(-1, -1, 1);
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            InsectRenderer.wings(InsectRenderer.model(Order.piece(Order.MOTH, 0), true), pose, out, 1 / 44F, slow, slow * .8F, LightCoordsUtil.pack(12, LightCoordsUtil.sky(s.lightCoords)));
            pose.popPose();
            super.submit(s, pose, out, camera);
            return;
        }
        float phase = s.ageInTicks * .8F;
        int light = LightCoordsUtil.pack(Math.max(12, LightCoordsUtil.block(s.lightCoords)), LightCoordsUtil.sky(s.lightCoords));
        pose.pushPose();
        pose.translate(0, .5F - Mth.cos(phase) * .03F, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180 - s.yaw));
        pose.scale(-1, -1, 1);
        pose.pushPose();
        pose.mulPose(Axis.XP.rotation(-.75F));
        InsectRenderer.wings(InsectRenderer.model(Order.piece(Order.MOTH, 0), true), pose, out, 1 / 40F, .25F + Mth.cos(phase) * .8F, .2F + Mth.cos(phase - .55F) * .65F, light);
        pose.popPose();
        VoxelModel m = VoxelModel.get(LETTER);
        pose.translate(0, .4F, -.06F);
        pose.mulPose(Axis.ZP.rotation(Mth.sin(s.ageInTicks * .11F) * .09F));
        for (VoxelModel.Part part : m.parts) m.submit(part, pose, out, 1 / 44F, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.submit(s, pose, out, camera);
    }
}
