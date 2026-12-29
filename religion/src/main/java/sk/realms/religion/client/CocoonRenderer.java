package sk.realms.religion.client;

import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import sk.realms.religion.content.CocoonEntity;

/** Kukla cez GeckoLib (schválená podoba, upravuje sa v Blockbenchi): zavretá, a keď sa z nej rodí, trčí z nej ruka. */
final class CocoonRenderer extends GeoEntityRenderer<CocoonEntity, CocoonRenderer.State> {
    /** Reťaze v sieni končia vo výške, na ktorú vyjde kukla v tejto mierke. */
    static final float SCALE = .85F;

    static final class State extends LivingEntityRenderState implements GeoRenderState {
        private final Map<DataTicket<?>, Object> data = new HashMap<>();
        String art = "cocoon";

        @Override
        public Map<DataTicket<?>, Object> getDataMap() { return data; }

        @Override
        public <D> void addGeckolibData(DataTicket<D> ticket, D value) { data.put(ticket, value); }

        @Override
        public boolean hasGeckolibData(DataTicket<?> ticket) { return data.containsKey(ticket); }
    }

    private static String art(CocoonEntity e) { return e.state() == CocoonEntity.RACK ? "rack" : e.state() == CocoonEntity.OPEN ? "cocoon_open" : "cocoon"; }

    private static final class Body extends GeoModel<CocoonEntity> {
        @Override
        public Identifier getModelResource(GeoRenderState state) { return CultClient.id("entity/cult/" + ((State) state).art); }

        @Override
        public Identifier getAnimationResource(CocoonEntity e) { return CultClient.id("entity/cult/" + art(e)); }

        @Override
        public Identifier getTextureResource(GeoRenderState state) { return CultClient.id("textures/entity/cult/" + ((State) state).art + ".png"); }
    }

    CocoonRenderer(EntityRendererProvider.Context context) {
        super(context, new Body());
        withScale(SCALE);
        withRenderLayer(AutoGlowingGeoLayer::new);
        shadowRadius = .3F;
    }

    @Override
    protected AABB getBoundingBoxForCulling(CocoonEntity e) { return super.getBoundingBoxForCulling(e).inflate(.6); }

    @Override
    public State createRenderState(CocoonEntity e, Void nothing) { return new State(); }

    @Override
    public void extractRenderState(CocoonEntity e, State s, float partial) {
        s.art = art(e);
        super.extractRenderState(e, s, partial);
        s.lightCoords = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(s.lightCoords), 7), LightCoordsUtil.sky(s.lightCoords));
        s.addGeckolibData(DataTickets.PACKED_LIGHT, s.lightCoords);
    }
}
