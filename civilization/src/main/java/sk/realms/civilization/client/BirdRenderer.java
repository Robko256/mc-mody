package sk.realms.civilization.client;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.world.BirdEntity;

/** Holub a hus cez GeckoLib. Model má dvojnásobnú hustotu, preto sa kreslí v polovici (tools/art/civ/vtaky.py). */
final class BirdRenderer extends GeoEntityRenderer<BirdEntity, BirdRenderer.State> {
    static final class State extends LivingEntityRenderState implements GeoRenderState {
        private final Map<DataTicket<?>, Object> data = new HashMap<>();
        BirdEntity.Kind kind = BirdEntity.Kind.PIGEON;
        String skin = "pigeon_grey";

        @Override
        public Map<DataTicket<?>, Object> getDataMap() { return data; }

        @Override
        public <D> void addGeckolibData(DataTicket<D> ticket, D value) { data.put(ticket, value); }

        @Override
        public boolean hasGeckolibData(DataTicket<?> ticket) { return data.containsKey(ticket); }
    }

    private static final class Body extends GeoModel<BirdEntity> {
        private static Identifier of(String path) { return Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, path); }

        @Override
        public Identifier getModelResource(GeoRenderState state) { return of("entity/" + ((State) state).kind.key()); }

        @Override
        public Identifier getAnimationResource(BirdEntity bird) { return of("entity/" + bird.kind().key()); }

        @Override
        public Identifier getTextureResource(GeoRenderState state) { return of("textures/entity/bird/" + ((State) state).skin + ".png"); }
    }

    BirdRenderer(EntityRendererProvider.Context context) {
        super(context, new Body());
        withScale(0.55F);
        shadowRadius = 0.18F;
    }

    /** Rozprestreté krídla siahajú ďalej než telo. */
    @Override
    protected AABB getBoundingBoxForCulling(BirdEntity e) { return super.getBoundingBoxForCulling(e).inflate(0.8); }

    @Override
    public State createRenderState(BirdEntity bird, Void nothing) { return new State(); }

    @Override
    public void extractRenderState(BirdEntity bird, State state, float partial) {
        state.kind = bird.kind();
        state.skin = bird.skin();
        super.extractRenderState(bird, state, partial);
    }
}
