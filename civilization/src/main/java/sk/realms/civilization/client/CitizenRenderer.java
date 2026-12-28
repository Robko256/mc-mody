package sk.realms.civilization.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import sk.realms.civilization.core.Act;
import sk.realms.civilization.core.Job;
import sk.realms.economy.client.people.PersonModel;
import sk.realms.economy.client.people.PersonState;
import sk.realms.civilization.world.CitizenEntity;

/** Vykreslenie obyvateľa: {@link PersonModel} oblečený podľa pleti, vlasov, veku, odevu a práce. Meno sa zobrazí pri pohľade. */
public class CitizenRenderer extends MobRenderer<CitizenEntity, CitizenRenderer.State, PersonModel<CitizenRenderer.State>> {
    private final DancerRenderer dancer;

    public CitizenRenderer(EntityRendererProvider.Context context) {
        super(context, new PersonModel<>(), 0.5F);
        dancer = new DancerRenderer(context);
        addLayer(new ItemInHandLayer<>(this));
    }

    /** Stav vykreslenia: vzhľad, práca a vek. */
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
        state.age = entity.age();
        state.job = Job.values()[Math.min(entity.job(), Job.values().length - 1)];
        String dress = entity.garb();
        state.outfit = dress.equals(state.job.key()) ? CitizenLooks.outfit(state.look, state.job, 0) : sk.realms.economy.client.people.Outfits.of(dress);
        state.asleep = entity.isSleeping();
        state.isPassenger = entity.sitting();
        var g = entity.gesture();
        state.gestureTime = g == null ? 1 : (entity.tickCount + partialTicks - entity.gestureAt()) / g.ticks;
        state.gesture = state.gestureTime < 1 ? g : null;
        state.mark = entity.mark();
        sk.realms.economy.client.people.Speech.extract(entity.said(), state);
        state.dance = entity.act() == Act.NONE ? null : dancer.createRenderState(entity, partialTicks);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.dance == null) super.submit(state, poseStack, collector, camera);
        else dancer.submit(state.dance, poseStack, collector, camera);
        sk.realms.economy.client.people.Marks.submit(state, poseStack, collector, camera);
        sk.realms.economy.client.people.Speech.submit(state, poseStack, collector, camera);
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return PersonModel.TEXTURE;
    }

    @Override
    protected void scale(State state, PoseStack poseStack) {
        float tall = 0.9375F * sk.realms.economy.people.Life.tall(state.look, state.age);
        poseStack.scale(0.9375F, tall, 0.9375F);
        // Sediaci má boky na lavičke, nie chodidlá.
        if (state.isPassenger) poseStack.translate(0, 0.62F, 0);
    }
}
