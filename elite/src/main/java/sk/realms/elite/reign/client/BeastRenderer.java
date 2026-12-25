package sk.realms.elite.reign.client;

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
import sk.realms.elite.RealmsElite;
import sk.realms.elite.client.voxel.VoxelModel;
import sk.realms.elite.reign.FormEntity;

/** Strážca, pes, havran a bublina: model z drobných kociek s vlastnými kosťami (tools/art/elite/vox/forms.mjs). */
public class BeastRenderer extends EntityRenderer<FormEntity, BeastRenderer.State> {
    public static final class State extends LivingEntityRenderState {
        float attack;
        boolean down, unseen;
        int look;
    }

    private final Identifier model;
    private final boolean bubble, peafowl, sun;
    private final float zoom;

    public BeastRenderer(EntityRendererProvider.Context context, String name) { this(context, name, 1); }

    /** {@code zoom} = o koľko je model väčší, než ako bol nakreslený. */
    public BeastRenderer(EntityRendererProvider.Context context, String name, float zoom) {
        super(context);
        this.zoom = zoom;
        peafowl = name.equals("pav");
        sun = name.equals("senti_slnko");
        model = Identifier.fromNamespaceAndPath(RealmsElite.MODID, name);
        bubble = name.equals("bubble");
        shadowRadius = bubble || sun ? 0 : 0.6F * Math.min(2, zoom);
    }

    /** Model je väčší než telo (krídla, parohy, celá bublina); inak by na kraji obrazu zmizol. */
    @Override
    protected net.minecraft.world.phys.AABB getBoundingBoxForCulling(FormEntity e) { return super.getBoundingBoxForCulling(e).inflate(1.5 * zoom); }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(FormEntity e, State s, float partial) {
        super.extractRenderState(e, s, partial);
        s.bodyRot = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot);
        s.yRot = Mth.wrapDegrees(Mth.rotLerp(partial, e.yHeadRotO, e.yHeadRot) - s.bodyRot);
        s.xRot = e.getXRot(partial);
        s.walkAnimationPos = e.walkAnimation.position(partial);
        s.walkAnimationSpeed = e.walkAnimation.speed(partial);
        s.scale = e.getScale();
        s.attack = e.getAttackAnim(partial);
        s.down = e.down();
        s.look = e.look();
        s.unseen = PlumeClient.unseen(model.getPath());
        if (s.unseen) {
            s.nameTag = null;
            s.shadowPieces.clear();
        }
        s.hasRedOverlay = e.hurtTime > 0;
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        if (s.unseen) return;
        VoxelModel m = VoxelModel.get(peafowl ? model.withPath((s.look & 1) != 0 ? (s.look & 2) != 0 ? "pav_biely_vejar" : "pav_biely" : (s.look & 2) != 0 ? "pav_vejar" : "pav") : model);
        float t = s.ageInTicks, step = Mth.cos(s.walkAnimationPos * 0.6F) * Math.min(1, s.walkAnimationSpeed), breath = Mth.sin(t * 0.07F);
        int light = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(s.lightCoords), 7), LightCoordsUtil.sky(s.lightCoords)), overlay = OverlayTexture.pack(0, s.hasRedOverlay);
        pose.pushPose();
        pose.scale(s.scale * zoom, s.scale * zoom, s.scale * zoom);
        // Páv sa pri chôdzi kolíše, slnko sa pomaly nadvihuje.
        if (peafowl) pose.mulPose(Axis.ZP.rotation(step * 0.07F));
        if (sun) pose.translate(0, breath * 0.05F, 0);
        pose.mulPose(Axis.YP.rotationDegrees(bubble ? t * 0.8F : sun ? t * 0.3F : 180 - s.bodyRot));
        pose.scale(-1, -1, 1);
        if (bubble) pose.translate(0, breath * 0.03F, 0);
        if (s.down) {
            pose.translate(0, 0.12F, 0);
            pose.mulPose(Axis.XP.rotation(0.22F));
        }
        for (VoxelModel.Part p : m.parts) {
            pose.pushPose();
            pose.translate(p.px() * m.cube, -p.py() * m.cube, -p.pz() * m.cube);
            switch (p.bone()) {
                case "head" -> {
                    pose.mulPose(Axis.YP.rotationDegrees(Mth.clamp(s.yRot, -50, 50)));
                    pose.mulPose(Axis.XP.rotationDegrees(Mth.clamp(s.xRot, -30, 30) + (s.down ? 25 : 0)));
                }
                case "jaw" -> {
                    pose.mulPose(Axis.YP.rotationDegrees(Mth.clamp(s.yRot, -50, 50)));
                    pose.mulPose(Axis.XP.rotation(0.12F + 0.05F * breath + 0.6F * Mth.sin(s.attack * Mth.PI)));
                }
                case "leg_a" -> pose.mulPose(Axis.XP.rotation(step * 0.75F));
                case "leg_b" -> pose.mulPose(Axis.XP.rotation(-step * 0.75F));
                case "arm_a" -> pose.mulPose(Axis.XP.rotation(-step * 0.55F + 0.04F * breath - 1.7F * Mth.sin(s.attack * Mth.PI)));
                case "arm_b" -> pose.mulPose(Axis.XP.rotation(step * 0.55F - 0.04F * breath));
                case "wing_a", "wing_b" -> {
                    float side = p.bone().equals("wing_a") ? 1 : -1, beat = s.walkAnimationSpeed > 0.08F ? Mth.sin(t * 0.9F) * 0.8F : 0.95F + 0.05F * breath;
                    pose.mulPose(Axis.ZP.rotation(side * beat));
                }
                case "tail" -> {
                    pose.mulPose(Axis.YP.rotation(Mth.sin(t * 0.12F) * 0.2F));
                    pose.mulPose(Axis.XP.rotation(breath * 0.05F));
                }
                case "float" -> {
                    pose.translate(0, Mth.sin(t * 0.06F + p.px()) * 0.05F, 0);
                    pose.mulPose(Axis.YP.rotation(t * 0.01F));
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
