package sk.realms.elite.reign.client;

import com.geckolib.animatable.GeoAnimatable;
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
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.core.Senti;
import sk.realms.elite.reign.AmokEntity;

/** Amoky a ich veci: modely z tools/art/elite/amoky, pohyby pokoj, chod a moc. Telo si model vyberá samo (Behemoth sa v zúrivosti zmení). */
public class AmokRenderer extends GeoEntityRenderer<AmokEntity, AmokRenderer.State> {
    /** Stav, ktorý vie, aký model sa má kresliť. */
    interface Named extends GeoRenderState { String model(); }

    public static final class State extends LivingEntityRenderState implements Named {
        private final Map<DataTicket<?>, Object> data = new HashMap<>();
        String model = "";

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
        public Identifier getModelResource(GeoRenderState state) { return id("entity/amok/" + of(state)); }

        @Override
        public Identifier getAnimationResource(T e) { return id("entity/amok/" + name.apply(e)); }

        @Override
        public Identifier getTextureResource(GeoRenderState state) { return id("textures/entity/amok/" + of(state) + ".png"); }
    }

    private final float reach;
    private final boolean head;

    AmokRenderer(EntityRendererProvider.Context context, Senti kind) {
        super(context, new Body<>(AmokEntity::model));
        float scale = kind.scale / 100F;
        head = !kind.rooted();
        reach = 2 * Math.max(1, scale);
        withRenderLayer(AutoGlowingGeoLayer::new);
        withScale(scale);
        shadowRadius = kind == Senti.RED_MOON ? 0 : 0.6F * Math.min(2, scale);
    }

    /** Krídla, chápadlá a mesiac siahajú ďalej než telo. */
    @Override
    protected AABB getBoundingBoxForCulling(AmokEntity e) { return super.getBoundingBoxForCulling(e).inflate(reach); }

    @Override
    public State createRenderState(AmokEntity e, Void nothing) { return new State(); }

    @Override
    public void extractRenderState(AmokEntity e, State state, float partial) {
        state.model = e.model();
        super.extractRenderState(e, state, partial);
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<State> pass, BoneSnapshots bones) {
        super.adjustModelBonesForRender(pass, bones);
        if (!head) return;
        State s = pass.renderState();
        float yaw = Mth.clamp(s.yRot, -55, 55) * Mth.DEG_TO_RAD, pitch = Mth.clamp(s.xRot, -30, 30) * Mth.DEG_TO_RAD;
        bones.ifPresent("head", b -> b.setRotY(b.getRotY() - yaw).setRotX(b.getRotX() - pitch));
    }
}
