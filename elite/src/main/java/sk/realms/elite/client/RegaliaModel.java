package sk.realms.elite.client;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/**
 * 3D doplnky magických podôb na kostre hráča: plecia a dlhý plášť (maska), vlasy, polmaska, golier a viazanka (kabát)
 * a šosy kabáta, ktoré sa pri chôdzi rozhŕňajú podľa nôh. Rozloženie textúry je v tools/art/elite/gen.py (R0, R1).
 */
public class RegaliaModel extends PlayerModel {
    private final ModelPart cape, front, frontRight, back, sideLeft, sideRight;

    public RegaliaModel(ModelPart root) {
        super(root, false);
        cape = body.hasChild("cape") ? body.getChild("cape") : null;
        front = body.getChild("skirt_fl");
        frontRight = body.getChild("skirt_fr");
        back = body.getChild("skirt_b");
        sideLeft = body.getChild("skirt_sl");
        sideRight = body.getChild("skirt_sr");
    }

    private static CubeListBuilder box(int u, int v, float x, float y, float z, float w, float h, float d, float grow) {
        return CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d, new CubeDeformation(grow));
    }

    private static PartDefinition bare(MeshDefinition mesh) { return mesh.getRoot().clearRecursively(); }

    private static void skirt(PartDefinition body, int length) {
        body.addOrReplaceChild("skirt_fl", box(0, 48, -4.4F, 0, -0.5F, 4, length, 1, 0.02F), PartPose.offset(0, 10, -2.5F));
        body.addOrReplaceChild("skirt_fr", box(10, 48, 0.4F, 0, -0.5F, 4, length, 1, 0.02F), PartPose.offset(0, 10, -2.5F));
        body.addOrReplaceChild("skirt_b", box(20, 48, -4.5F, 0, -0.5F, 9, length == 11 ? 12 : length, 1, 0.02F), PartPose.offset(0, 10, 2.5F));
        body.addOrReplaceChild("skirt_sl", box(40, 48, -0.5F, 0, -2.5F, 1, length, 5, 0.02F), PartPose.offset(-4.5F, 10, 0));
        body.addOrReplaceChild("skirt_sr", box(52, 48, -0.5F, 0, -2.5F, 1, length, 5, 0.02F), PartPose.offset(4.5F, 10, 0));
    }

    /** Maska a plášť. */
    public static LayerDefinition mask() {
        MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
        PartDefinition root = bare(mesh), body = root.getChild("body");
        body.addOrReplaceChild("yoke", box(0, 0, -5, -0.7F, -3, 10, 2, 6, 0.1F), PartPose.ZERO);
        body.addOrReplaceChild("collar", box(36, 0, -5, -4, 1.6F, 10, 4, 1, 0), PartPose.rotation(0.16F, 0, 0));
        body.addOrReplaceChild("clasp", box(60, 0, -4.6F, -0.4F, -3.7F, 2, 2, 1, 0), PartPose.ZERO);
        body.addOrReplaceChild("gem", box(68, 0, -1, 0.6F, -3.1F, 2, 3, 1, 0), PartPose.ZERO);
        // Plecia plášťa sedia na rukách a hýbu sa s nimi.
        PartDefinition right = root.getChild("right_arm"), left = root.getChild("left_arm");
        right.addOrReplaceChild("cap_r", box(0, 11, -3.5F, -2.5F, -2.5F, 5, 5, 5, 0.2F), PartPose.ZERO);
        right.addOrReplaceChild("rim_r", box(20, 11, -4, 2.3F, -3, 6, 2, 6, -0.15F), PartPose.ZERO);
        left.addOrReplaceChild("cap_l", box(44, 11, -1.5F, -2.5F, -2.5F, 5, 5, 5, 0.2F), PartPose.ZERO);
        left.addOrReplaceChild("rim_l", box(64, 11, -2, 2.3F, -3, 6, 2, 6, -0.15F), PartPose.ZERO);
        body.addOrReplaceChild("cape", box(0, 24, -8, 0, -0.5F, 16, 23, 1, 0), PartPose.offset(0, 0.3F, 3.3F));
        skirt(body, 11);
        return LayerDefinition.create(mesh, 128, 128);
    }

    /** Kabát a polmaska. */
    public static LayerDefinition coat() {
        MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
        PartDefinition root = bare(mesh), head = root.getChild("head"), body = root.getChild("body");
        head.addOrReplaceChild("lock_top", box(0, 0, -3.5F, -9.2F, -4.6F, 7, 1, 8, 0.15F), PartPose.rotation(-0.07F, 0, 0));
        head.addOrReplaceChild("lock_crest", box(30, 0, -0.6F, -9.9F, -4.3F, 4, 1, 6, 0), PartPose.rotation(-0.1F, 0, 0.1F));
        head.addOrReplaceChild("tuft_f1", box(50, 0, -4.7F, -8.5F, -5.1F, 3, 3, 1, 0), PartPose.rotation(-0.05F, 0, 0.06F));
        head.addOrReplaceChild("tuft_f2", box(58, 0, -1.5F, -8.7F, -5.3F, 3, 2, 1, 0), PartPose.rotation(-0.08F, 0, 0));
        head.addOrReplaceChild("tuft_f3", box(66, 0, 1.7F, -8.5F, -5.1F, 3, 3, 1, 0), PartPose.rotation(-0.05F, 0, -0.06F));
        head.addOrReplaceChild("tuft_b", box(74, 0, -4, -8, 4.2F, 8, 6, 1, 0), PartPose.rotation(0.08F, 0, 0));
        head.addOrReplaceChild("nape", box(92, 0, -3, -2.4F, 4.0F, 6, 2, 1, 0), PartPose.rotation(0.12F, 0, 0));
        head.addOrReplaceChild("tuft_l", box(0, 11, -5.2F, -8, -2, 1, 4, 5, 0), PartPose.ZERO);
        head.addOrReplaceChild("tuft_r", box(16, 11, 4.2F, -8, -2, 1, 4, 5, 0), PartPose.ZERO);
        head.addOrReplaceChild("visor", box(32, 11, -4.5F, -5.2F, -4.7F, 9, 2, 1, 0), PartPose.ZERO);
        head.addOrReplaceChild("nose", box(52, 11, -1, -3.2F, -4.7F, 2, 1, 1, 0), PartPose.ZERO);
        body.addOrReplaceChild("collar_b", box(0, 24, -4.5F, -3, 1.5F, 9, 4, 1, 0), PartPose.rotation(0.1F, 0, 0));
        body.addOrReplaceChild("collar_l", box(20, 24, -5, -2.6F, -2.2F, 1, 3, 4, 0), PartPose.rotation(0, 0, -0.16F));
        body.addOrReplaceChild("collar_r", box(30, 24, 4, -2.6F, -2.2F, 1, 3, 4, 0), PartPose.rotation(0, 0, 0.16F));
        body.addOrReplaceChild("jabot", box(40, 24, -1.5F, 0.2F, -3.1F, 3, 4, 1, 0), PartPose.ZERO);
        body.addOrReplaceChild("brooch", box(48, 24, -2, 0.9F, -3.6F, 4, 1, 1, 0), PartPose.ZERO);
        skirt(body, 13);
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(AvatarRenderState state) {
        super.setupAnim(state);
        if (cape != null) cape.rotateBy(new Quaternionf().rotateX((5 + state.capeLean / 2 + state.capeFlap) * Mth.DEG_TO_RAD).rotateZ(state.capeLean2 / 2 * Mth.DEG_TO_RAD));
        // Šosy: noha, ktorá ide dopredu, odhrnie predný diel; zadná zadný.
        float right = rightLeg.xRot, left = leftLeg.xRot;
        front.xRot = Math.min(0, right) * 0.85F - 0.04F;
        frontRight.xRot = Math.min(0, left) * 0.85F - 0.04F;
        back.xRot = Math.max(0, Math.max(right, left)) * 0.85F + 0.07F;
        float sway = Math.abs(right) * 0.18F + 0.05F;
        sideLeft.zRot = sway;
        sideRight.zRot = -sway;
    }
}
