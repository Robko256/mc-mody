package sk.realms.elite.beast.client;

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
import sk.realms.elite.RealmsElite;
import sk.realms.elite.beast.Beast;
import sk.realms.elite.beast.Beast.Breed;

/**
 * Pahrebník, Šepotka, Perorožec a Balvanec cez GeckoLib: kostru a textúru robí tools/art/elite/vox/geo.py, pohyby tools/art/motion/tvory.py.
 * Tu sa k pohybu pridá len pohľad hlavy; svietiace diely kreslí druhá vrstva z textúry *_glowmask.
 */
final class WildRenderer extends GeoEntityRenderer<Beast, WildRenderer.State> {
    static final class State extends LivingEntityRenderState implements GeoRenderState {
        private final Map<DataTicket<?>, Object> data = new HashMap<>();
        boolean bowing;

        @Override
        public Map<DataTicket<?>, Object> getDataMap() { return data; }

        @Override
        public <D> void addGeckolibData(DataTicket<D> ticket, D value) { data.put(ticket, value); }

        @Override
        public boolean hasGeckolibData(DataTicket<?> ticket) { return data.containsKey(ticket); }
    }

    private static final class Body extends GeoModel<Beast> {
        private final Identifier body, texture;

        Body(Breed breed) {
            body = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "entity/" + breed.key());
            texture = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/entity/beast/" + breed.key() + ".png");
        }

        @Override
        public Identifier getModelResource(GeoRenderState state) { return body; }

        @Override
        public Identifier getAnimationResource(Beast beast) { return body; }

        @Override
        public Identifier getTextureResource(GeoRenderState state) { return texture; }
    }

    private final Breed breed;

    WildRenderer(EntityRendererProvider.Context context, Breed breed) {
        super(context, new Body(breed));
        this.breed = breed;
        withRenderLayer(AutoGlowingGeoLayer::new);
        shadowRadius = switch (breed) {
            case SEPOTKA -> 0.35F;
            case PAHREBNIK -> 0.55F;
            case PEROROZEC -> 0.7F;
            case BALVANEC -> 1;
        };
    }

    /** Krídla a parohy siahajú ďalej než telo. */
    @Override
    protected AABB getBoundingBoxForCulling(Beast e) { return super.getBoundingBoxForCulling(e).inflate(1.5); }

    @Override
    public State createRenderState(Beast beast, Void nothing) { return new State(); }

    @Override
    public void extractRenderState(Beast beast, State state, float partial) {
        state.bowing = beast.bowing();
        super.extractRenderState(beast, state, partial);
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<State> pass, BoneSnapshots bones) {
        super.adjustModelBonesForRender(pass, bones);
        State s = pass.renderState();
        if (s.bowing) return;
        float yaw = Mth.clamp(s.yRot, -55, 55) * Mth.DEG_TO_RAD, pitch = Mth.clamp(s.xRot, -30, 30) * Mth.DEG_TO_RAD;
        // Perorožec má dlhý krk, pohľad si s hlavou rozdelia na polovicu.
        boolean neck = breed == Breed.PEROROZEC;
        float part = neck ? 0.5F : 1;
        bones.ifPresent("head", b -> b.setRotY(b.getRotY() - yaw * part).setRotX(b.getRotX() - pitch * part));
        if (neck) bones.ifPresent("neck", b -> b.setRotY(b.getRotY() - yaw * part).setRotX(b.getRotX() - pitch * part));
    }
}
