package sk.realms.world.client;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import sk.realms.world.RealmsWorld;
import sk.realms.world.client.review.Live;
import sk.realms.world.folk.Folk;
import sk.realms.world.folk.Folks;

/** Kreslenie postáv národov cez GeckoLib. */
public final class WorldClient {
    private WorldClient() {
    }

    public static void init(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> Folks.ALL.forEach((k, t) -> e.registerEntityRenderer(t.get(), c -> new FolkRenderer(c, k))));
        Live.initIfEnabled();
    }

    static final class State extends LivingEntityRenderState implements GeoRenderState {
        private final Map<DataTicket<?>, Object> data = new HashMap<>();

        @Override
        public Map<DataTicket<?>, Object> getDataMap() { return data; }

        @Override
        public <D> void addGeckolibData(DataTicket<D> ticket, D value) { data.put(ticket, value); }

        @Override
        public boolean hasGeckolibData(DataTicket<?> ticket) { return data.containsKey(ticket); }
    }

    private static final class Body extends GeoModel<Folk> {
        private final Identifier body, texture;

        Body(String key) {
            body = RealmsWorld.id("entity/" + key);
            texture = RealmsWorld.id("textures/entity/" + key + ".png");
        }

        @Override
        public Identifier getModelResource(GeoRenderState state) { return body; }

        @Override
        public Identifier getAnimationResource(Folk folk) { return body; }

        @Override
        public Identifier getTextureResource(GeoRenderState state) { return texture; }
    }

    private static final class FolkRenderer extends GeoEntityRenderer<Folk, State> {
        FolkRenderer(EntityRendererProvider.Context context, Folks.Kind kind) {
            super(context, new Body(kind.key()));
            withRenderLayer(AutoGlowingGeoLayer::new);
            shadowRadius = kind.width() * 0.6F;
        }

        /** Zbrane, krídla a rohy siahajú ďalej než telo. */
        @Override
        protected AABB getBoundingBoxForCulling(Folk e) { return super.getBoundingBoxForCulling(e).inflate(2.5); }

        @Override
        public State createRenderState(Folk folk, Void nothing) { return new State(); }

        @Override
        public void adjustModelBonesForRender(RenderPassInfo<State> pass, BoneSnapshots bones) {
            super.adjustModelBonesForRender(pass, bones);
            State s = pass.renderState();
            bones.ifPresent("head", b -> b.setRotY(b.getRotY() - Mth.clamp(s.yRot, -50, 50) * Mth.DEG_TO_RAD).setRotX(b.getRotX() - Mth.clamp(s.xRot, -30, 30) * Mth.DEG_TO_RAD));
        }
    }
}
