package sk.realms.civilization.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.core.Act;
import sk.realms.civilization.core.Job;
import sk.realms.economy.client.people.PersonModel;
import sk.realms.economy.client.people.PersonState;
import sk.realms.civilization.world.CitizenEntity;

/** Vykreslenie obyvateľa: {@link PersonModel} s textúrou zloženou podľa pleti, vlasov, veku, odevu a práce. Meno sa zobrazí pri pohľade. */
public class CitizenRenderer extends MobRenderer<CitizenEntity, CitizenRenderer.State, PersonModel<CitizenRenderer.State>> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "citizen"), "main");

    private final DancerRenderer dancer;

    public CitizenRenderer(EntityRendererProvider.Context context) {
        super(context, new PersonModel<>(context.bakeLayer(LAYER)), 0.5F);
        dancer = new DancerRenderer(context);
        addLayer(new ItemInHandLayer<>(this));
    }

    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LAYER, PersonModel::layer);
    }

    /** Stav vykreslenia: vzhľad, práca a vekový stupeň. */
    public static final class State extends PersonState {
        Job job = Job.NONE;
        /** Večer v paláci: postavu kreslí {@link DancerRenderer}. */
        DancerRenderer.@org.jspecify.annotations.Nullable State dance;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CitizenEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTicks, this.itemModelResolver);
        state.look = entity.skin();
        state.stage = entity.stage();
        state.job = Job.values()[Math.min(entity.job(), Job.values().length - 1)];
        state.outfit = CitizenLooks.outfit(state.look, state.job, 0);
        state.asleep = entity.isSleeping();
        state.isPassenger = entity.sitting();
        state.dance = entity.act() == Act.NONE ? null : dancer.createRenderState(entity, partialTicks);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.dance == null) super.submit(state, poseStack, collector, camera);
        else dancer.submit(state.dance, poseStack, collector, camera);
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return CitizenLooks.texture(state.look, state.job, state.stage, 0);
    }

    @Override
    protected void scale(State state, PoseStack poseStack) {
        float tall = 0.9375F * (state.stage > 0 ? sk.realms.economy.people.Look.height(state.look) / 100F : 1);
        poseStack.scale(0.9375F, tall, 0.9375F);
        // Sediaci má boky na lavičke, nie chodidlá.
        if (state.isPassenger) poseStack.translate(0, 0.62F, 0);
    }
}
