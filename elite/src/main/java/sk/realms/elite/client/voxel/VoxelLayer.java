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
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.client.Looks;
import sk.realms.elite.client.Metamorph;

/** Magická podoba namiesto skinu: časti modelu z drobných kociek na kostiach hráča, látka sa hýbe s krokom a vetrom. */
public class VoxelLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** Výška bokov postavy s vlastnými proporciami v kockách. */
    private static final float HIP = 23;

    public VoxelLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) { super(parent); }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        Integer look = state.getRenderData(Looks.LOOK);
        Metamorph.Shift shift = state.getRenderData(Looks.SHIFT);
        if (shift != null && !state.isInvisible) {
            if (shift.from >= 0) draw(shift.from, shift.drawn(state.ageInTicks, true), pose, out, light, state);
            if (shift.to >= 0) draw(shift.to, shift.drawn(state.ageInTicks, false), pose, out, light, state);
            return;
        }
        if (look == null || state.isInvisible) return;
        draw(look, null, pose, out, light, state);
        Fan.Held fan = state.getRenderData(Fan.HELD);
        if (fan != null) {
            pose.pushPose();
            getParentModel().root().translateAndRotate(pose);
            ModelPart hand = fan.arm() == HumanoidArm.LEFT ? getParentModel().leftArm : getParentModel().rightArm;
            hand.translateAndRotate(pose);
            Fan.hand(pose, out, fan.open(), hand.yRot, LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(light), 8), LightCoordsUtil.sky(light)), OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        if (Looks.NAMES[look].equals("mask")) eyes(state, getParentModel(), pose, out);
    }

    private void draw(int look, VoxelModel.@Nullable Warp warp, PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state) {
        // Vlastná žiara: aj v úplnej tme ostane postava čitateľná.
        light = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(light), 8), LightCoordsUtil.sky(light));
        PlayerModel body = getParentModel();
        int overlay = OverlayTexture.pack(0, state.hasRedOverlay);
        VoxelModel model = VoxelModel.get(Looks.model(look));
        for (VoxelModel.Part part : model.parts) {
            pose.pushPose();
            body.root().translateAndRotate(pose);
            if (model.free) own(model, part, body, state, pose);
            else attach(model, part, body, state, pose);
            if (warp == null) model.submit(part, pose, out, model.cube, light, overlay);
            else model.submit(part, pose, out, model.cube, light, overlay, warp);
            pose.popPose();
        }
    }

    /** Sto očí: na plášti zo pierok sa otvoria svietiace oči a jedno za druhým žmurkajú. */
    private static void eyes(AvatarRenderState state, PlayerModel body, PoseStack pose, SubmitNodeCollector out) {
        float open = sk.realms.elite.reign.client.PlumeClient.eyes(state.id);
        if (open <= 0) return;
        VoxelModel eye = VoxelModel.get(net.minecraft.resources.Identifier.fromNamespaceAndPath(sk.realms.elite.RealmsElite.MODID, "oko"));
        for (int row = 0; row < 5; row++) for (int i = 0; i < 3 + row % 2; i++) {
            float x = (i - (2 + row % 2) / 2F) * 0.25F, blink = Mth.clamp(Math.abs(Mth.sin(state.ageInTicks * 0.06F + row * 1.7F + i * 2.3F)) * 4, 0.1F, 1) * open;
            pose.pushPose();
            body.root().translateAndRotate(pose);
            body.body.translateAndRotate(pose);
            pose.translate(x, 0.16F + row * 0.23F, 0.36F + row * 0.05F);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.scale(1, blink, 1);
            for (VoxelModel.Part part : eye.parts) {
                pose.pushPose();
                float cube = 1 / 110F;
                pose.translate(part.px() * cube, -part.py() * cube, -part.pz() * cube);
                eye.submit(part, pose, out, cube, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
            pose.popPose();
        }
    }

    /** Postava s vlastnými proporciami: z hráča berie len uhly kĺbov. */
    private static void own(VoxelModel model, VoxelModel.Part part, PlayerModel body, AvatarRenderState state, PoseStack pose) {
        ModelPart bone = switch (part.bone()) {
            case "head" -> body.head;
            case "right_arm" -> body.rightArm;
            case "left_arm" -> body.leftArm;
            case "right_leg" -> body.rightLeg;
            case "left_leg" -> body.leftLeg;
            default -> null;
        };
        float hip = (model.neck - HIP) * model.cube;
        if (state.isCrouching && bone != body.rightLeg && bone != body.leftLeg) {
            pose.translate(0, hip, 0);
            pose.mulPose(Axis.XP.rotation(body.body.xRot));
            pose.translate(0, -hip, 0);
        }
        pose.translate(part.px() * model.cube, (model.neck - part.py()) * model.cube, -part.pz() * model.cube);
        if (bone != null) {
            pose.mulPose(new Quaternionf().rotationZYX(bone.zRot, bone.yRot, bone.xRot));
            return;
        }
        float breath = Mth.sin(state.ageInTicks * 0.07F);
        switch (part.bone()) {
            case "tail" -> {
                pose.mulPose(Axis.YP.rotation(Mth.sin(state.ageInTicks * 0.1F) * 0.22F));
                pose.mulPose(Axis.XP.rotation(breath * 0.05F));
            }
            case "wing_a", "wing_b" -> wing(pose, part.bone().equals("wing_a"), state.getRenderDataOrDefault(Looks.WINGS, 0F), state.ageInTicks);
            default -> { }
        }
    }

    /** Krídlo z pier: zložené pozdĺž chrbta (open 0) alebo roztiahnuté a mávajúce (open 1). */
    public static void wing(PoseStack pose, boolean left, float open, float time) {
        float beat = Mth.sin(time * 0.38F), out = Mth.lerp(open, 0.45F + 0.03F * Mth.sin(time * 0.07F), 1.1F + 0.5F * beat);
        pose.mulPose(Axis.XP.rotation(Mth.lerp(open, 0.3F, 0.1F)));
        pose.mulPose(Axis.ZP.rotation(left ? out : -out));
    }

    private static void attach(VoxelModel model, VoxelModel.Part part, PlayerModel body, AvatarRenderState state, PoseStack pose) {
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
        // Voľné diely visia na trupe (kĺb trupu je krk).
        pose.translate(part.px() * model.cube, (model.neck - part.py()) * model.cube, -part.pz() * model.cube);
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
            // Rúcho bez nôh: dolná časť sa hýbe vcelku ako zvon, len jemne za krokom.
            case "robe" -> {
                float step = body.rightLeg.xRot * 0.1F;
                pose.mulPose(Axis.XP.rotation(state.isPassenger ? -0.9F : lean * 0.3F + rise * 0.15F + wind * 0.6F + Math.abs(step) * 0.6F - (state.isCrouching ? body.body.xRot : 0)));
                pose.mulPose(Axis.ZP.rotation(step * 0.7F + state.capeLean2 * 0.2F * Mth.DEG_TO_RAD));
            }
            // Oblúky a črepy okolo hlavy sa vznášajú, stuhy vejú aj bez pohybu.
            case "halo" -> {
                pose.translate(0, Mth.sin(state.ageInTicks * 0.05F) * 0.035F, 0);
                pose.mulPose(Axis.ZP.rotation(Mth.sin(state.ageInTicks * 0.031F) * 0.045F));
            }
            case "ribbon_r", "ribbon_l" -> {
                float side = part.bone().equals("ribbon_r") ? 1 : -1;
                pose.mulPose(Axis.ZP.rotation(side * (Mth.sin(state.ageInTicks * 0.06F + side) * 0.07F + lean * 0.25F)));
                pose.mulPose(Axis.XP.rotation(Math.min(1.2F, lean * 0.6F + Mth.cos(state.ageInTicks * 0.045F + side) * 0.06F)));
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
            if (model.free) pose.translate(right ? -0.3125F : 0.3125F, 0.125F, 0);
            else pose.translate(part.px() * model.cube, (model.neck - part.py()) * model.cube, 0);
            pose.mulPose(Axis.ZP.rotation(right ? 0.1F : -0.1F));
            model.submit(part, pose, out, model.cube, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

}
