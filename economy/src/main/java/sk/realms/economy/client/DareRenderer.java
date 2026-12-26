package sk.realms.economy.client;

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
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.content.DareEntity;

/** Dare cez GeckoLib: kostru, textúru aj pohyby robí {@code tools/art/kasino/dare.mjs}; tu sa pridá len pohľad hlavy za hráčom. */
final class DareRenderer extends GeoEntityRenderer<DareEntity, DareRenderer.State> {
    private static final Identifier BODY = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "entity/dare"), TEXTURE = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "textures/entity/dare.png");

    static final class State extends LivingEntityRenderState implements GeoRenderState {
        private final Map<DataTicket<?>, Object> data = new HashMap<>();
        boolean looks;

        @Override public Map<DataTicket<?>, Object> getDataMap() { return data; }
        @Override public <D> void addGeckolibData(DataTicket<D> ticket, D value) { data.put(ticket, value); }
        @Override public boolean hasGeckolibData(DataTicket<?> ticket) { return data.containsKey(ticket); }
    }

    DareRenderer(EntityRendererProvider.Context context) {
        super(context, new GeoModel<>() {
            @Override public Identifier getModelResource(GeoRenderState state) { return BODY; }
            @Override public Identifier getAnimationResource(DareEntity dare) { return BODY; }
            @Override public Identifier getTextureResource(GeoRenderState state) { return TEXTURE; }
        });
        withRenderLayer(AutoGlowingGeoLayer::new);
        withScale(1.22F);
        shadowRadius = .45F;
    }

    @Override protected AABB getBoundingBoxForCulling(DareEntity e) { return super.getBoundingBoxForCulling(e).inflate(1.5); }

    @Override public State createRenderState(DareEntity dare, Void nothing) { return new State(); }

    @Override
    public void extractRenderState(DareEntity dare, State state, float partial) {
        state.looks = dare.act().looks;
        super.extractRenderState(dare, state, partial);
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<State> pass, BoneSnapshots bones) {
        super.adjustModelBonesForRender(pass, bones);
        State s = pass.renderState();
        if (!s.looks) return;
        float yaw = Mth.clamp(s.yRot, -60, 60) * Mth.DEG_TO_RAD, pitch = Mth.clamp(s.xRot, -30, 30) * Mth.DEG_TO_RAD;
        bones.ifPresent("head", b -> b.setRotY(b.getRotY() - yaw).setRotX(b.getRotX() - pitch));
    }
}
