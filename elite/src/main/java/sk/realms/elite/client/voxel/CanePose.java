package sk.realms.elite.client.voxel;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/** Držanie palice: ruka mierne vpredu, palica stojí zvislo na zemi (META-INF/enumextensions.json). */
public final class CanePose {
    public static final float LIFT = -0.66F;
    public static final EnumProxy<HumanoidModel.ArmPose> PROXY = new EnumProxy<>(HumanoidModel.ArmPose.class, false, false, (IArmPoseTransformer) (model, state, arm) -> {
        ModelPart hand = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        hand.xRot = LIFT + hand.xRot * 0.12F;
        hand.yRot = 0;
        hand.zRot = arm == HumanoidArm.RIGHT ? 0.1F : -0.1F;
    });

    private CanePose() {
    }
}
