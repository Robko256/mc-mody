package sk.realms.elite.reign.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import sk.realms.economy.client.people.Outfit;
import sk.realms.economy.client.people.PersonLooks;
import sk.realms.economy.client.people.PersonModel;
import sk.realms.economy.client.people.PersonRenderer;
import sk.realms.economy.client.people.PersonState;
import sk.realms.economy.people.Look;
import sk.realms.elite.reign.FormEntity;

/** Stvorená bytosť v ľudskej podobe: na nerozoznanie od obyvateľov sveta. */
public class CreatedRenderer extends MobRenderer<FormEntity, PersonState, PersonModel<PersonState>> {
    public CreatedRenderer(EntityRendererProvider.Context context) { super(context, new PersonModel<>(context.bakeLayer(PersonRenderer.LAYER)), 0.5F); }

    @Override
    public PersonState createRenderState() { return new PersonState(); }

    @Override
    public void extractRenderState(FormEntity entity, PersonState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTicks, itemModelResolver);
        state.look = entity.look();
        state.stage = entity.stage();
        state.outfit = Outfit.PLAIN;
        state.isCrouching = entity.down();
    }

    @Override
    public Identifier getTextureLocation(PersonState state) { return PersonLooks.texture(state.look, state.stage, state.outfit, false); }

    @Override
    protected void scale(PersonState state, PoseStack pose) { pose.scale(0.9375F, 0.9375F * Look.height(state.look) / 100F, 0.9375F); }
}
