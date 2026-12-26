package sk.realms.economy.client.people;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.npc.villager.Villager;
import sk.realms.economy.people.Look;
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
        state.stage = entity.stage();
        state.asleep = entity.isSleeping();
        state.outfit = Outfits.of(entity.garb());
    }

    @Override
    public Identifier getTextureLocation(PersonState state) { return PersonModel.TEXTURE; }

    @Override
    protected void scale(PersonState state, PoseStack poseStack) {
        poseStack.scale(0.9375F, 0.9375F * Look.height(state.look) / 100F, 0.9375F);
    }
}
