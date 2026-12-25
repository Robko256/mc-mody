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
import sk.realms.elite.RealmsElite;
import sk.realms.elite.client.voxel.VoxelModel;
import sk.realms.elite.core.Order;
import sk.realms.elite.world.InsectEntity;

/** Dvanásť vlastných druhov s výraznou siluetou z mála kociek (tools/art/elite/vox/insects.mjs); premenený kus je fialový alebo ružový a svieti. */
public class InsectRenderer extends EntityRenderer<InsectEntity, InsectRenderer.State> {
    private static final float CUBE = 1F / 46;

    public static final class State extends EntityRenderState {
        int piece;
        boolean owned, resting, hurt;
        float yaw;
    }

    public InsectRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.14F;
    }

    public static VoxelModel model(int piece, boolean owned) {
        return VoxelModel.get(Identifier.fromNamespaceAndPath(RealmsElite.MODID, (Order.kind(piece) == Order.MOTH ? "moth_" : "butterfly_") + Order.species(piece) + (owned ? "_own" : "")));
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(InsectEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.piece = entity.piece();
        state.owned = entity.owned();
        state.resting = entity.resting() || entity.isNoAi();
        state.hurt = entity.hurtTime > 0 || entity.deathTime > 0;
        state.yaw = Mth.rotLerp(partialTicks, entity.yBodyRotO, entity.yBodyRot);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        boolean moth = Order.kind(state.piece) == Order.MOTH;
        float t = state.ageInTicks, phase = t * (moth ? 1.35F : 0.85F);
        // Sediaci hmyz krídla len pomaly otvára, letiaci nimi máva a telo sa pri každom zábere pohupuje.
        float beat = state.resting ? 0.5F + 0.38F * Mth.sin(t * 0.1F) : 0.25F + Mth.cos(phase) * 0.95F;
        pose.pushPose();
        pose.translate(0, state.resting ? 0.07F : 0.14F - Mth.cos(phase) * 0.025F, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180 - state.yaw));
        pose.scale(-1, -1, 1);
        if (!state.resting) pose.mulPose(Axis.XP.rotation(-0.22F));
        int light = state.owned ? LightCoordsUtil.pack(Math.max(11, LightCoordsUtil.block(state.lightCoords)), LightCoordsUtil.sky(state.lightCoords)) : state.lightCoords;
        wings(model(state.piece, state.owned), pose, out, CUBE, beat, state.resting ? beat * 0.85F : 0.2F + Mth.cos(phase - 0.55F) * 0.8F, light, OverlayTexture.pack(0, state.hurt));
        pose.popPose();
        super.submit(state, pose, out, camera);
    }

    /** Nakreslí telo a štyri krídla; fore a hind = zdvih predných a zadných krídel v radiánoch. */
    public static void wings(VoxelModel model, PoseStack pose, SubmitNodeCollector out, float cube, float fore, float hind, int light) {
        wings(model, pose, out, cube, fore, hind, light, OverlayTexture.NO_OVERLAY);
    }

    private static void wings(VoxelModel model, PoseStack pose, SubmitNodeCollector out, float cube, float fore, float hind, int light, int overlay) {
        for (VoxelModel.Part part : model.parts) {
            pose.pushPose();
            pose.translate(part.px() * cube, -part.py() * cube, -part.pz() * cube);
            if (!part.bone().equals("body")) pose.mulPose(Axis.ZP.rotation((part.bone().endsWith("_l") ? -1 : 1) * (part.bone().startsWith("fore") ? fore : hind)));
            model.submit(part, pose, out, cube, light, overlay);
            pose.popPose();
        }
    }
}
