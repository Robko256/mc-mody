package sk.realms.elite.beast.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import sk.realms.elite.beast.Beast;
import sk.realms.elite.beast.Beast.Breed;
import sk.realms.elite.client.voxel.VoxelLayer;
import sk.realms.elite.client.voxel.VoxelModel;

/** Pahrebník, Šepotka, Perorožec a Balvanec z drobných kociek: krok, dych, krídla z pier a poklona pred Alfou. */
final class WildRenderer extends EntityRenderer<Beast, WildRenderer.State> {
    static final class State extends LivingEntityRenderState {
        float wings, bow, attack;
    }

    private final Identifier model;
    private final Breed breed;

    WildRenderer(EntityRendererProvider.Context context, Breed breed) {
        super(context);
        this.breed = breed;
        model = BeastClient.id(breed.key());
        shadowRadius = switch (breed) {
            case SEPOTKA -> 0.35F;
            case PAHREBNIK -> 0.55F;
            case PEROROZEC -> 0.7F;
            case BALVANEC -> 1;
        };
    }

    /** Krídla a parohy siahajú ďalej než telo. */
    @Override
    protected AABB getBoundingBoxForCulling(Beast e) { return super.getBoundingBoxForCulling(e).inflate(1.5); }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(Beast e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.bodyRot = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot);
        s.yRot = Mth.wrapDegrees(Mth.rotLerp(partial, e.yHeadRotO, e.yHeadRot) - s.bodyRot);
        s.xRot = e.getXRot(partial);
        s.walkAnimationPos = e.walkAnimation.position(partial);
        s.walkAnimationSpeed = e.walkAnimation.speed(partial);
        s.scale = e.getScale();
        s.attack = e.getAttackAnim(partial);
        s.hasRedOverlay = e.hurtTime > 0 || e.deathTime > 0;
        s.deathTime = e.deathTime > 0 ? e.deathTime + partial : 0;
        s.wings = Mth.lerp(partial, e.wingsOld, e.wings);
        s.bow = Mth.lerp(partial, e.bowOld, e.bow);
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        VoxelModel m = VoxelModel.get(model);
        float t = s.ageInTicks, heavy = breed == Breed.BALVANEC ? 0.7F : 1, air = s.wings;
        float step = Mth.cos(s.walkAnimationPos * 0.6F * heavy) * Math.min(1, s.walkAnimationSpeed) * (1 - air), breath = Mth.sin(t * 0.07F), bite = Mth.sin(s.attack * Mth.PI), bow = Mth.sin(s.bow * Mth.HALF_PI);
        int light = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(s.lightCoords), 5), LightCoordsUtil.sky(s.lightCoords)), overlay = OverlayTexture.pack(0, s.hasRedOverlay);
        pose.pushPose();
        pose.scale(s.scale, s.scale, s.scale);
        pose.mulPose(Axis.YP.rotationDegrees(180 - s.bodyRot));
        if (s.deathTime > 0) pose.mulPose(Axis.ZP.rotationDegrees(Math.min(1, Mth.sqrt(Math.max(0, s.deathTime - 1) / 20 * 1.6F)) * 90));
        pose.scale(-1, -1, 1);
        if (air > 0) pose.translate(0, Mth.sin(t * 0.38F) * -0.06F * air, 0);
        // Poklona: predok klesne, zadok ostane.
        if (bow > 0) pose.mulPose(Axis.XP.rotation(bow * 0.16F));
        for (VoxelModel.Part p : m.parts) {
            pose.pushPose();
            pose.translate(p.px() * m.cube, -p.py() * m.cube, -p.pz() * m.cube);
            switch (p.bone()) {
                case "head" -> {
                    pose.mulPose(Axis.YP.rotationDegrees(Mth.clamp(s.yRot, -50, 50) * (1 - bow)));
                    pose.mulPose(Axis.XP.rotation(Mth.clamp(s.xRot, -30, 30) * Mth.DEG_TO_RAD * (1 - bow) + bow * 0.62F + bite * 0.45F + breath * 0.02F));
                }
                case "leg_a" -> pose.mulPose(Axis.XP.rotation(step * 0.75F + air * 0.7F - bow * 0.16F));
                case "leg_b" -> pose.mulPose(Axis.XP.rotation(-step * 0.75F + air * 0.85F - bow * 0.16F));
                case "wing_a", "wing_b" -> VoxelLayer.wing(pose, p.bone().equals("wing_a"), air, breed == Breed.SEPOTKA ? t * 2.4F : t);
                case "tail" -> {
                    pose.mulPose(Axis.YP.rotation(Mth.sin(t * 0.12F) * (breed == Breed.SEPOTKA ? 0.35F : 0.2F)));
                    pose.mulPose(Axis.XP.rotation(breath * 0.05F - air * 0.25F));
                }
                default -> { }
            }
            m.submit(p, pose, out, m.cube, light, overlay);
            pose.popPose();
        }
        pose.popPose();
        super.submit(s, pose, out, camera);
    }
}
