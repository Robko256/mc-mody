package sk.realms.elite.client.voxel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import sk.realms.elite.client.Looks;

/** Magická podoba namiesto skinu: časti modelu z drobných kociek na kostiach hráča, látka sa hýbe s krokom a vetrom. */
public class VoxelLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** Kocka postavy v blokoch: 3 kocky na bod modelu, 16 bodov na blok. */
    public static final float CUBE = 1F / 48;

    public VoxelLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) { super(parent); }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        Integer look = state.getRenderData(Looks.LOOK);
        if (look == null || state.isInvisible) return;
        // Vlastná žiara: aj v úplnej tme ostane postava čitateľná.
        light = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(light), 8), LightCoordsUtil.sky(light));
        PlayerModel body = getParentModel();
        int overlay = OverlayTexture.pack(0, state.hasRedOverlay);
        VoxelModel model = VoxelModel.get(Looks.model(look));
        for (VoxelModel.Part part : model.parts) {
            pose.pushPose();
            body.root().translateAndRotate(pose);
            attach(part, body, state, pose);
            model.submit(part, pose, out, CUBE, light, overlay);
            pose.popPose();
        }
    }

    private static void attach(VoxelModel.Part part, PlayerModel body, AvatarRenderState state, PoseStack pose) {
        ModelPart bone = switch (part.bone()) {
            case "head" -> body.head;
            case "right_arm" -> body.rightArm;
            case "left_arm" -> body.leftArm;
            case "right_leg" -> body.rightLeg;
            case "left_leg" -> body.leftLeg;
            default -> body.body;
        };
        bone.translateAndRotate(pose);
        if (bone != body.body || part.bone().equals("body")) return;
        // Voľné diely visia na trupe (kĺb trupu je krk, 72 kociek nad zemou).
        pose.translate(part.px() * CUBE, (72 - part.py()) * CUBE, -part.pz() * CUBE);
        float wind = Mth.sin(state.ageInTicks * 0.055F + part.px()) * 0.025F, lean = Math.max(0, state.capeLean) * Mth.DEG_TO_RAD, rise = state.capeFlap * Mth.DEG_TO_RAD;
        switch (part.bone()) {
            case "cape" -> {
                pose.mulPose(Axis.XP.rotation(Math.min(1.5F, 0.04F + lean * 0.55F + rise * 0.6F + wind + (state.isCrouching ? 0.25F : 0))));
                pose.mulPose(Axis.ZP.rotation(state.capeLean2 * 0.5F * Mth.DEG_TO_RAD));
            }
            case "skirt_r", "skirt_l" -> {
                ModelPart leg = part.bone().equals("skirt_r") ? body.rightLeg : body.leftLeg;
                float follow = state.isPassenger ? 0.9F : 0.55F;
                pose.mulPose(Axis.XP.rotation(leg.xRot * follow + wind - (state.isCrouching ? body.body.xRot : 0)));
                pose.mulPose(Axis.ZP.rotation((part.bone().equals("skirt_r") ? 1 : -1) * (0.02F + Math.abs(leg.xRot) * 0.08F) + (state.isPassenger ? leg.zRot : 0)));
            }
            case "mantle" -> {
                pose.mulPose(Axis.ZP.rotation(body.rightArm.zRot * 0.7F));
                pose.mulPose(Axis.XP.rotation(Mth.clamp(body.rightArm.xRot * 0.45F, -0.9F, 0.6F) + wind));
            }
            default -> {
            }
        }
    }

    /** Ruka z prvej osoby; pose je pripravená tak ako pre obyčajnú ruku hráča. */
    public static void arm(PoseStack pose, SubmitNodeCollector out, int light, int look, HumanoidArm arm) {
        VoxelModel model = VoxelModel.get(Looks.model(look));
        boolean right = arm == HumanoidArm.RIGHT;
        for (VoxelModel.Part part : model.parts) {
            if (!part.bone().equals(right ? "right_arm" : "left_arm")) continue;
            pose.pushPose();
            pose.translate(part.px() * CUBE, (72 - part.py()) * CUBE, 0);
            pose.mulPose(Axis.ZP.rotation(right ? 0.1F : -0.1F));
            model.submit(part, pose, out, CUBE, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

}
