package sk.realms.economy.client.people;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.npc.villager.Villager;
import sk.realms.economy.people.Life;
import sk.realms.economy.people.Person;

/** Ľudia v budovách Economy (úradníci, predavači, návštevníci): tá istá postava ako obyvatelia osady, odev podľa povolania. */
public class PersonRenderer<T extends Villager & Person> extends MobRenderer<T, PersonState, PersonModel<PersonState>> {
    public PersonRenderer(EntityRendererProvider.Context context) {
        super(context, new PersonModel<>(), 0.5F);
        addLayer(new ItemInHandLayer<>(this));
    }

    @Override
    public PersonState createRenderState() { return new PersonState(); }

    @Override
    public void extractRenderState(T entity, PersonState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTicks, this.itemModelResolver);
        state.look = entity.look();
        state.age = entity.age();
        state.asleep = entity.isSleeping();
        state.outfit = Outfits.of(entity.garb());
        state.isPassenger |= entity.seated();
        var g = entity.gesture();
        state.gestureTime = g == null ? 1 : (entity.tickCount + partialTicks - entity.gestureAt()) / g.ticks;
        state.gesture = state.gestureTime < 1 ? g : null;
        state.mark = entity.mark();
    }

    @Override
    public void submit(PersonState state, PoseStack pose, net.minecraft.client.renderer.SubmitNodeCollector out, net.minecraft.client.renderer.state.level.CameraRenderState camera) {
        super.submit(state, pose, out, camera);
        Marks.submit(state, pose, out, camera);
    }

    @Override
    public Identifier getTextureLocation(PersonState state) { return PersonModel.TEXTURE; }

    @Override
    protected void scale(PersonState state, PoseStack poseStack) {
        poseStack.scale(0.9375F, 0.9375F * Life.tall(state.look, state.age), 0.9375F);
    }
}
