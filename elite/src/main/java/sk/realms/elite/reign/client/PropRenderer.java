package sk.realms.elite.reign.client;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.phys.AABB;
import sk.realms.elite.reign.Prop;

/** Kufor, pierko a výjavy Red Moona: tie isté modely ako amoky, len nie sú živé. */
public class PropRenderer extends GeoEntityRenderer<Prop, PropRenderer.State> {
    public static final class State extends EntityRenderState implements AmokRenderer.Named {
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

    PropRenderer(EntityRendererProvider.Context context) {
        super(context, new AmokRenderer.Body<>(e -> "amok/" + e.model()));
        withRenderLayer(AutoGlowingGeoLayer::new);
        shadowRadius = 0;
    }

    @Override
    protected AABB getBoundingBoxForCulling(Prop e) { return super.getBoundingBoxForCulling(e).inflate(4); }

    @Override
    public State createRenderState(Prop e, Void nothing) { return new State(); }

    @Override
    public void extractRenderState(Prop e, State state, float partial) {
        state.model = "amok/" + e.model();
        super.extractRenderState(e, state, partial);
    }
}
