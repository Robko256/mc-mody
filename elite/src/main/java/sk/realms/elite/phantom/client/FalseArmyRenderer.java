package sk.realms.elite.phantom.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import sk.realms.economy.client.people.PersonState;
import sk.realms.economy.people.Look;
import sk.realms.elite.phantom.FalseArmy;

/** Dvadsaťštyri strážcov z jednej entity: každý má vlastnú tvár, krok aj zbraň. */
final class FalseArmyRenderer extends EntityRenderer<FalseArmy, FalseArmyRenderer.State> {
    static final class State extends EntityRenderState {
        final List<PersonState> men = new ArrayList<>();
    }

    private final EntityRendererProvider.Context context;

    FalseArmyRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.context = context;
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    protected AABB getBoundingBoxForCulling(FalseArmy a) { return a.getBoundingBox().inflate(18, 6, 18); }

    @Override
    public void extractRenderState(FalseArmy a, State s, float partial) {
        super.extractRenderState(a, s, partial);
        s.men.clear();
        double age = a.age(partial);
        boolean march = a.marching(partial);
        for (int i = 0; i < FalseArmy.FIGURES; i++) {
            Vec3 at = a.figure(i, partial);
            if (at == null) continue;
            long seed = a.seed() * 31L + i;
            int look = Look.random(new Random(seed * 0x9E3779B97F4A7C15L), false);
            PersonState p = Masks.person(look, i % 7 == 3 ? 2 : 1, "guard");
            p.x = at.x;
            p.y = at.y;
            p.z = at.z;
            p.ageInTicks = (float) age + i * 13;
            p.partialTick = partial;
            p.distanceToCameraSq = s.distanceToCameraSq;
            p.lightCoords = LevelRenderer.getLightCoords(a.level(), BlockPos.containing(at.x, at.y + 0.5, at.z));
            p.bodyRot = a.facing();
            // Keď stoja, každý sa občas obzrie.
            p.yRot = march ? 0 : (float) Math.sin(age * 0.03 + i * 1.7) * 14;
            p.walkAnimationPos = (float) (Math.min(age, FalseArmy.MARCH) * 0.36 + i % 2 * 0.4);
            p.walkAnimationSpeed = march ? 0.7F : (float) Math.max(0, 0.7 - (age - FalseArmy.MARCH) * 0.1);
            ItemStack weapon = new ItemStack(i < FalseArmy.ROW ? Items.SHIELD : i % 3 == 0 ? Items.IRON_SWORD : Items.IRON_SPEAR);
            if (i < FalseArmy.ROW) {
                context.getItemModelResolver().updateForTopItem(p.leftHandItemState, weapon, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, a.level(), null, i);
                p.leftArmPose = HumanoidModel.ArmPose.ITEM;
                weapon = new ItemStack(Items.IRON_SWORD);
            }
            context.getItemModelResolver().updateForTopItem(p.rightHandItemState, weapon, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, a.level(), null, i);
            p.rightHandItemStack = weapon;
            p.rightArmPose = HumanoidModel.ArmPose.ITEM;
            s.men.add(p);
        }
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        for (PersonState p : s.men) {
            pose.pushPose();
            pose.translate(p.x - s.x, p.y - s.y, p.z - s.z);
            Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(p).submit(p, pose, out, camera);
            pose.popPose();
        }
    }
}
