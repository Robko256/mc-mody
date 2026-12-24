package sk.realms.governance.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import sk.realms.governance.core.Corps;

/** Vojak s prilbou, tunikou a štítom, kôň s čabrakou a katapult. Rozmery dielov sú aj v tools/art/gov_soldiers.py. */
public class SoldierModel extends HumanoidModel<SoldierRenderer.State> {
    private static final float SADDLE = 10;
    private final ModelPart brim, plume, tabard, shield, rightPad, leftPad, horse, engine, arm;
    private final ModelPart[] legs = new ModelPart[4];

    public SoldierModel(ModelPart root) {
        super(root, RenderTypes::entityCutout);
        brim = head.getChild("brim");
        plume = head.getChild("plume");
        tabard = body.getChild("tabard");
        shield = leftArm.getChild("shield");
        rightPad = rightArm.getChild("pad");
        leftPad = leftArm.getChild("pad");
        horse = root.getChild("horse");
        engine = root.getChild("engine");
        arm = engine.getChild("arm");
        for (int i = 0; i < 4; i++) legs[i] = horse.getChild("leg" + i);
    }

    private static PartDefinition add(PartDefinition to, String name, int u, int v, float x, float y, float z, float w, float h, float d, float grow, PartPose pose) {
        return to.addOrReplaceChild(name, CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d, new CubeDeformation(grow)), pose);
    }

    public static LayerDefinition layer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        PartDefinition root = mesh.getRoot(), head = root.getChild("head"), body = root.getChild("body"), right = root.getChild("right_arm"), left = root.getChild("left_arm");
        add(head, "brim", 0, 32, -5, -6, -5, 10, 1, 10, .3F, PartPose.ZERO);
        add(head, "plume", 44, 32, -.5F, -13, -3, 1, 5, 7, 0, PartPose.ZERO);
        add(body, "tabard", 64, 0, -4, 0, -2, 8, 12, 4, .35F, PartPose.ZERO);
        add(body.getChild("tabard"), "skirt", 64, 16, -4, 12, -2, 8, 6, 4, .5F, PartPose.ZERO);
        add(right, "pad", 88, 12, -3.5F, -3, -2.5F, 5, 3, 5, .1F, PartPose.ZERO);
        add(left, "pad", 88, 12, -1.5F, -3, -2.5F, 5, 3, 5, .1F, PartPose.ZERO);
        add(left, "shield", 88, 0, 3.4F, 1, -4, 1, 10, 7, 0, PartPose.ZERO);

        PartDefinition horse = root.addOrReplaceChild("horse", CubeListBuilder.create(), PartPose.offset(0, 24, 0));
        add(horse, "trunk", 0, 48, -5, -21, -10, 10, 10, 20, 0, PartPose.ZERO);
        add(horse, "cloth", 0, 96, -5.5F, -21.5F, -10.5F, 11, 9, 21, .2F, PartPose.ZERO);
        PartDefinition neck = add(horse, "neck", 60, 48, -2, -11, -3.5F, 4, 12, 7, 0, PartPose.offsetAndRotation(0, -17, -9, .55F, 0, 0));
        add(neck, "muzzle", 84, 48, -3, -15, -8.5F, 6, 5, 11, 0, PartPose.ZERO);
        add(neck, "ear0", 60, 68, -2.7F, -18, 1, 2, 3, 1, 0, PartPose.ZERO);
        add(neck, "ear1", 60, 68, .7F, -18, 1, 2, 3, 1, 0, PartPose.ZERO);
        for (int i = 0; i < 4; i++) add(horse, "leg" + i, 0, 80, -2, 0, -2, 4, 11, 4, 0, PartPose.offset(i % 2 == 0 ? -2.9F : 2.9F, -11, i < 2 ? -7.5F : 7.5F));
        add(horse, "tail", 18, 80, -1.5F, 0, 0, 3, 12, 3, 0, PartPose.offsetAndRotation(0, -20, 9.5F, .35F, 0, 0));

        PartDefinition engine = root.addOrReplaceChild("engine", CubeListBuilder.create(), PartPose.offset(0, 24, 0));
        for (int i = 0; i < 2; i++) {
            int s = i == 0 ? -1 : 1;
            add(engine, "beam" + i, 66, 70, s * 7.5F - 1.5F, -8, -13, 3, 3, 26, 0, PartPose.ZERO);
            add(engine, "post" + i, 30, 80, s * 7.5F - 1, -22, -3, 2, 14, 2, 0, PartPose.ZERO);
            for (int k = 0; k < 2; k++) add(engine, "wheel" + i + k, 66, 108, s * 10 - 1, -8, k == 0 ? -13 : 5, 2, 8, 8, 0, PartPose.ZERO);
        }
        for (int i = 0; i < 3; i++) add(engine, "bar" + i, 66, 100, -6, i == 1 ? -21.5F : -8, i == 0 ? -12 : i == 1 ? -3.5F : 9, 12, 3, 3, 0, PartPose.ZERO);
        PartDefinition arm = add(engine, "arm", 88, 100, -1, -1, -2, 2, 2, 18, 0, PartPose.offsetAndRotation(0, -9, -3, .15F, 0, 0));
        add(arm, "bucket", 88, 121, -2.5F, -2.5F, 15, 5, 2, 5, 0, PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(SoldierRenderer.State state) {
        super.setupAnim(state);
        boolean man = !state.engine, rider = man && state.kind == Corps.Kind.CAVALRY, foot = man && state.kind == Corps.Kind.INFANTRY;
        for (ModelPart p : new ModelPart[]{head, body, rightArm, leftArm, rightLeg, leftLeg}) p.visible = man;
        engine.visible = state.engine;
        horse.visible = rider;
        brim.visible = foot;
        brim.xScale = brim.zScale = 1.25F;
        plume.visible = rider;
        rightPad.visible = leftPad.visible = rider;
        shield.visible = foot || rider;
        tabard.visible = man;
        tabard.getChild("skirt").visible = !rider;
        tabard.getChild("skirt").zScale = 1 + Math.abs(rightLeg.xRot) * .8F;
        if (state.engine) arm.xRot = .15F + .03F * Mth.sin(state.ageInTicks * .05F);
        if (!rider) return;
        float pos = state.walkAnimationPos * .5F, speed = Math.min(1, state.walkAnimationSpeed);
        for (int i = 0; i < 4; i++) legs[i].xRot = Mth.cos(pos + (i == 0 || i == 3 ? 0 : Mth.PI)) * .9F * speed;
        float bob = Mth.abs(Mth.sin(pos)) * speed;
        for (ModelPart p : new ModelPart[]{head, body, rightArm, leftArm, rightLeg, leftLeg}) p.y -= SADDLE + bob;
        // Jazdec sedí obkročmo, nohy visia po bokoch koňa.
        rightLeg.xRot = leftLeg.xRot = -.75F;
        rightLeg.yRot = .35F;
        leftLeg.yRot = -.35F;
        rightLeg.zRot = .38F;
        leftLeg.zRot = -.38F;
        rightLeg.x = -3.4F;
        leftLeg.x = 3.4F;
        leftArm.xRot = -.6F;
    }
}
