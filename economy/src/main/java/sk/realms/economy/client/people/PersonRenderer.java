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

    /** Kto kľačí a dokedy (čas hodín v milisekundách): iný mod ho na chvíľu zrazí na kolená, je to len obraz. */
    private static final java.util.Map<Integer, long[]> KNEEL = new java.util.HashMap<>();
    private static final float DROP = 350;

    public static void kneel(int entity, int ticks) {
        long now = net.minecraft.util.Util.getMillis();
        long[] k = KNEEL.get(entity);
        KNEEL.put(entity, new long[] {k == null || k[1] < now ? now : k[0], now + ticks * 50L});
        if (KNEEL.size() > 256) KNEEL.values().removeIf(v -> v[1] < now);
    }

    private static float kneeling(int entity) {
        long[] k = KNEEL.get(entity);
        if (k == null) return 0;
        long now = net.minecraft.util.Util.getMillis();
        if (now > k[1]) KNEEL.remove(entity);
        float t = Math.clamp(Math.min((now - k[0]) / DROP, (k[1] - now) / DROP), 0, 1);
        return t * t * (3 - 2 * t);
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
        state.kneel = kneeling(entity.getId());
        state.outfit = Outfits.of(entity.garb());
        state.isPassenger |= entity.seated();
        var g = entity.gesture();
        state.gestureTime = g == null ? 1 : (entity.tickCount + partialTicks - entity.gestureAt()) / g.ticks;
        state.gesture = state.gestureTime < 1 ? g : null;
        state.mark = entity.mark();
        Speech.extract(entity.said(), state);
    }

    @Override
    public void submit(PersonState state, PoseStack pose, net.minecraft.client.renderer.SubmitNodeCollector out, net.minecraft.client.renderer.state.level.CameraRenderState camera) {
        super.submit(state, pose, out, camera);
        Marks.submit(state, pose, out, camera);
        Speech.submit(state, pose, out, camera);
    }

    @Override
    public Identifier getTextureLocation(PersonState state) { return PersonModel.TEXTURE; }

    @Override
    protected void scale(PersonState state, PoseStack poseStack) {
        if (state.kneel > 0) poseStack.translate(0, 0.6F * state.kneel, 0);
        poseStack.scale(0.9375F, 0.9375F * Life.tall(state.look, state.age), 0.9375F);
    }
}
