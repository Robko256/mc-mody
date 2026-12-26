package sk.realms.elite.client.voxel;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/** Držanie vejára pri boku a otvoreného pred sebou, keď ním zakladateľ zastavuje rany (META-INF/enumextensions.json). */
public final class FanPose {
    public static final EnumProxy<HumanoidModel.ArmPose> REST = new EnumProxy<>(HumanoidModel.ArmPose.class, false, false, (IArmPoseTransformer) FanPose::pose);
    public static final EnumProxy<HumanoidModel.ArmPose> WARD = new EnumProxy<>(HumanoidModel.ArmPose.class, false, false, (IArmPoseTransformer) FanPose::pose);

    private FanPose() {
    }

    /** Medzi pokojom a obranou ide ruka plynule spolu s tým, ako sa vejár rozvíja. */
    private static void pose(HumanoidModel<?> model, HumanoidRenderState state, HumanoidArm arm) {
        Fan.Held held = state.getRenderData(Fan.HELD);
        float open = held == null ? 0 : held.open(), lift = Mth.lerp(open, -0.35F, -1.2F), in = Mth.lerp(open, -0.12F, 0.3F);
        ModelPart hand = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        float side = arm == HumanoidArm.RIGHT ? -1 : 1;
        hand.xRot = lift + hand.xRot * Mth.lerp(open, 0.35F, 0.05F);
        hand.yRot = side * in;
        hand.zRot = 0;
    }
}
