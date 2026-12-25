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
import net.minecraft.util.Mth;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.astral.BroodEntity;
import sk.realms.elite.client.voxel.VoxelModel;
import sk.realms.elite.core.Brood;
import sk.realms.elite.core.Order;

/** Hniezdo chovu: kvitnúca vetva a na nej vajíčka, húsenica, kukla alebo čerstvo vyliahnutý kus (tools/art/elite/vox/brood.mjs). */
public class BroodRenderer extends EntityRenderer<BroodEntity, BroodRenderer.State> {
    private static final float CUBE = 1F / 26;

    public static final class State extends EntityRenderState {
        int stage, piece;
        float yaw;
    }

    public BroodRenderer(EntityRendererProvider.Context context) { super(context); }

    private static VoxelModel model(String name) { return VoxelModel.get(Identifier.fromNamespaceAndPath(RealmsElite.MODID, "brood_" + name)); }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(BroodEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.stage = entity.stage();
        state.piece = entity.piece();
        state.yaw = entity.getYRot();
    }

    private static void draw(VoxelModel m, PoseStack pose, SubmitNodeCollector out, int light, float sway) {
        for (VoxelModel.Part part : m.parts) {
            pose.pushPose();
            pose.translate(part.px() * CUBE, -part.py() * CUBE, -part.pz() * CUBE);
            if (part.bone().equals("sway")) pose.mulPose(Axis.ZP.rotation(sway));
            if (part.bone().equals("crawl")) pose.mulPose(Axis.XP.rotation(sway * 2.5F));
            m.submit(part, pose, out, CUBE, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        float t = state.ageInTicks;
        String kind = Order.kind(state.piece) == Order.MOTH ? "_moth" : "_butterfly";
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-state.yaw));
        pose.scale(-1, -1, 1);
        draw(model("branch"), pose, out, state.lightCoords, 0);
        String stage = state.stage == Brood.EGG ? "egg" : state.stage == Brood.LARVA ? "larva" : state.stage == Brood.PUPA ? "pupa" : null;
        if (stage != null) draw(model(stage + kind), pose, out, state.lightCoords, Mth.sin(t * (state.stage == Brood.LARVA ? 0.12F : 0.05F)) * (state.stage == Brood.EGG ? 0 : 0.05F));
        if (state.stage == Brood.ADULT) {
            pose.translate(0, -29.5F * CUBE, 0);
            float beat = 0.5F + 0.38F * Mth.sin(t * 0.1F);
            InsectRenderer.wings(InsectRenderer.model(state.piece, true), pose, out, 1F / 30, beat, beat * 0.85F, state.lightCoords);
        }
        pose.popPose();
        super.submit(state, pose, out, camera);
    }
}
