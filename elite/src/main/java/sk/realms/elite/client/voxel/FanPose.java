package sk.realms.elite.client.voxel;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/** Držanie vejára pri boku a otvoreného pred sebou, keď ním zakladateľ zastavuje rany (META-INF/enumextensions.json). */
public final class FanPose {
    public static final EnumProxy<HumanoidModel.ArmPose> REST = new EnumProxy<>(HumanoidModel.ArmPose.class, false, false, (IArmPoseTransformer) (model, state, arm) -> pose(arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm, arm, -0.85F, 0.12F));
    public static final EnumProxy<HumanoidModel.ArmPose> WARD = new EnumProxy<>(HumanoidModel.ArmPose.class, false, false, (IArmPoseTransformer) (model, state, arm) -> pose(arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm, arm, -1.35F, 0.55F));

    private FanPose() {
    }

    private static void pose(ModelPart hand, HumanoidArm arm, float lift, float in) {
        float side = arm == HumanoidArm.RIGHT ? -1 : 1;
        hand.xRot = lift + hand.xRot * 0.1F;
        hand.yRot = side * in;
        hand.zRot = 0;
    }
}
