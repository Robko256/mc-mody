package sk.realms.elite.reign.client;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.animatable.GeoEntity;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.core.Kind;
import sk.realms.elite.core.Senti;
import sk.realms.elite.reign.FormEntity;

/**
 * Amoky (tools/art/elite/amoky) a akumovia (tools/art/elite/akumy): model a pohyby z GeckoLib. Telo si model vyberá samo (Behemoth sa v
 * zúrivosti zmení, žena má vlastnú podobu). Premenu z človeka alebo tvora kreslí {@link Morphs}.
 */
public class AmokRenderer<T extends FormEntity & GeoEntity> extends GeoEntityRenderer<T, AmokRenderer.State> {
    /** Stav, ktorý vie, aký model sa má kresliť. */
    interface Named extends GeoRenderState { String model(); }

    public static final class State extends LivingEntityRenderState implements Named {
        private final Map<DataTicket<?>, Object> data = new HashMap<>();
        String model = "";
        Morphs.@Nullable Turn turn;
        /** Divadlo: kam siahajú ruky s nitkami (v bodoch modelu) a ako je zatiahnutá opona. */
        float @Nullable [] hands;
        float veil;

        @Override
        public String model() { return model; }

        @Override
        public Map<DataTicket<?>, Object> getDataMap() { return data; }

        @Override
        public <D> void addGeckolibData(DataTicket<D> ticket, D value) { data.put(ticket, value); }

        @Override
        public boolean hasGeckolibData(DataTicket<?> ticket) { return data.containsKey(ticket); }
    }

    static final class Body<T extends Entity & GeoAnimatable> extends GeoModel<T> {
        private final Function<T, String> name;

        Body(Function<T, String> name) { this.name = name; }

        private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

        private static String of(GeoRenderState state) { return ((Named) state).model(); }

        @Override
        public Identifier getModelResource(GeoRenderState state) { return id("entity/" + of(state)); }

        @Override
        public Identifier getAnimationResource(T e) { return id("entity/" + name.apply(e)); }

        @Override
        public Identifier getTextureResource(GeoRenderState state) { return id("textures/entity/" + of(state) + ".png"); }
    }

    /** Kosti hláv podľa toho, ako ich pomenoval autor modelu; Kerberos má tri. */
    private static final String[] HEADS = {"head", "hlava", "hlava_s", "hlava_l", "hlava_r"};
    private final Function<T, String> name;
    private final float reach;
    private final boolean head;

    AmokRenderer(EntityRendererProvider.Context context, Kind kind, Function<T, String> name) {
        super(context, new Body<>(name));
        this.name = name;
        float scale = kind.scale() / 100F;
        head = !kind.rooted();
        reach = 2 * Math.max(1, scale);
        withRenderLayer(AutoGlowingGeoLayer::new);
        withScale(scale);
        shadowRadius = kind == Senti.RED_MOON ? 0 : 0.6F * Math.min(2, scale);
    }

    /** Krídla, chápadlá a mesiac siahajú ďalej než telo. */
    @Override
    protected AABB getBoundingBoxForCulling(T e) { return super.getBoundingBoxForCulling(e).inflate(reach); }

    @Override
    public State createRenderState(T e, Void nothing) { return new State(); }

    @Override
    public void extractRenderState(T e, State state, float partial) {
        state.model = name.apply(e);
        state.turn = Morphs.turn(e.getId());
        super.extractRenderState(e, state, partial);
        if (e instanceof sk.realms.elite.reign.AmokEntity a) state.scale *= a.grown(partial);
        state.hands = null;
        if (e instanceof sk.realms.elite.reign.AmokEntity a && a.look() > 0 && a.model().endsWith("theatre")) {
            state.veil = a.veil(partial);
            state.hands = new float[] {-10, 10};
            net.minecraft.world.phys.Vec3 right = net.minecraft.world.phys.Vec3.directionFromRotation(0, e.getYRot() + 90);
            for (sk.realms.elite.reign.Echo x : e.level().getEntitiesOfClass(sk.realms.elite.reign.Echo.class, e.getBoundingBox())) {
                float side = (float) (x.getPosition(partial).subtract(e.getPosition(partial)).dot(right) * 1600 / (Senti.THEATRE.scale() * e.getScale()));
                state.hands[side < 0 ? 0 : 1] = Mth.clamp(side, -17, 17);
            }
        }
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<State> pass, BoneSnapshots bones) {
        super.adjustModelBonesForRender(pass, bones);
        float[] hands = pass.renderState().hands;
        if (hands != null) {
            // Na veľkom javisku hrajú skutoční ľudia; bábky zmiznú a ruky vedú ich.
            for (String n : new String[] {"herec_r", "herec_l"}) bones.ifPresent(n, b -> b.setScale(0, 0, 0));
            bones.ifPresent("ruka_r", b -> b.setTranslateX(hands[0] + 10));
            bones.ifPresent("ruka_l", b -> b.setTranslateX(hands[1] - 10));
            float wide = 1 + 1.2F * pass.renderState().veil;
            for (String n : new String[] {"opona_r", "opona_l"}) bones.ifPresent(n, b -> b.setScaleX(wide));
        }
        if (!head) return;
        State s = pass.renderState();
        float yaw = Mth.clamp(s.yRot, -55, 55) * Mth.DEG_TO_RAD, pitch = Mth.clamp(s.xRot, -30, 30) * Mth.DEG_TO_RAD;
        for (String n : HEADS) bones.ifPresent(n, b -> b.setRotY(b.getRotY() - yaw).setRotX(b.getRotX() - pitch));
    }

    /** Kým sa mení, miesto tela je hmota, ktorá sa preberá do novej podoby. */
    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        if (!Morphs.play(state.turn, state, pose, out)) super.submit(state, pose, out, camera);
    }
}
