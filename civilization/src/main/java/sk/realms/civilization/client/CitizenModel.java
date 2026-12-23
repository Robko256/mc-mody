package sk.realms.civilization.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Look;

/** Postava obyvateľa: ľudské telo s nosom, sukňou, účesmi, bradou a pokrývkou hlavy. Rozmery dielov sú aj v tools/art/civ/postavy.py. */
public class CitizenModel extends HumanoidModel<CitizenRenderer.State> {
    private final ModelPart bun, braid, longHair, beard, brim, crown, cap, skirt, jacket;

    public CitizenModel(ModelPart root) {
        super(root, RenderTypes::entityCutout);
        bun = head.getChild("bun");
        braid = head.getChild("braid");
        longHair = head.getChild("long_hair");
        beard = head.getChild("beard");
        brim = head.getChild("brim");
        crown = head.getChild("crown");
        cap = head.getChild("cap");
        skirt = body.getChild("skirt");
        jacket = body.getChild("jacket");
    }

    public static LayerDefinition layer() {
        MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
        PartDefinition head = mesh.getRoot().getChild("head"), body = mesh.getRoot().getChild("body");
        CubeDeformation loose = new CubeDeformation(0.6F);
        head.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(64, 0).addBox(-1.0F, -4.0F, -5.0F, 2.0F, 2.0F, 1.0F), PartPose.ZERO);
        head.addOrReplaceChild("bun", CubeListBuilder.create().texOffs(72, 0).addBox(-2.0F, -7.5F, 3.6F, 4.0F, 4.0F, 3.0F), PartPose.ZERO);
        head.addOrReplaceChild("braid", CubeListBuilder.create().texOffs(88, 0).addBox(-1.0F, -2.0F, 3.0F, 2.0F, 10.0F, 2.0F), PartPose.ZERO);
        head.addOrReplaceChild("long_hair", CubeListBuilder.create().texOffs(96, 0).addBox(-4.0F, -0.5F, 2.6F, 8.0F, 7.0F, 2.0F, new CubeDeformation(0.3F)), PartPose.ZERO);
        head.addOrReplaceChild("beard", CubeListBuilder.create().texOffs(64, 8).addBox(-3.0F, -1.5F, -4.6F, 6.0F, 4.0F, 1.0F), PartPose.ZERO);
        head.addOrReplaceChild("brim", CubeListBuilder.create().texOffs(64, 16).addBox(-7.0F, -7.0F, -7.0F, 14.0F, 1.0F, 14.0F), PartPose.ZERO);
        head.addOrReplaceChild("crown", CubeListBuilder.create().texOffs(64, 32).addBox(-4.0F, -10.6F, -4.0F, 8.0F, 4.0F, 8.0F, loose), PartPose.ZERO);
        head.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(96, 32).addBox(-4.0F, -8.6F, -4.0F, 8.0F, 2.0F, 8.0F, new CubeDeformation(0.75F)), PartPose.ZERO);
        body.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(64, 46).addBox(-4.5F, 0.0F, -2.5F, 9.0F, 11.0F, 5.0F), PartPose.offset(0.0F, 9.3F, 0.0F));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(CitizenRenderer.State state) {
        super.setupAnim(state);
        boolean female = Look.female(state.look), grown = state.stage > 0;
        int style = Look.style(state.look);
        Job job = state.job;
        bun.visible = female && style == 4;
        braid.visible = female && style == 5;
        longHair.visible = female ? style == 2 || style == 3 : style == 3;
        beard.visible = CitizenLooks.beard(state.look, state.stage) == 3;
        brim.visible = job == Job.FARMER;
        crown.visible = job == Job.FARMER || job == Job.COOK;
        cap.visible = job == Job.BUILDER || job == Job.FORESTER || job == Job.BREWER || job == Job.TEACHER || job == Job.HEALER;
        // V posteli bez klobúka.
        if (state.asleep) brim.visible = crown.visible = cap.visible = false;
        skirt.visible = (female || job == Job.TEACHER || job == Job.HEALER) && !state.isPassenger;
        skirt.zScale = 1 + Math.abs(rightLeg.xRot) * 1.3F;
        jacket.visible = grown;
        // Ženy majú útlejšie ramená, deti väčšiu hlavu.
        rightArm.xScale = leftArm.xScale = female || !grown ? 0.82F : 1;
        float big = 1 + Math.max(0, 0.93F - state.scale) * 0.75F;
        head.xScale = head.yScale = head.zScale = big;
    }
}
