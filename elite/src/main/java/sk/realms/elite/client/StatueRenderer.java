package sk.realms.elite.client;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoBlockRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.astral.StatueEntity;
import sk.realms.elite.core.Kind;
import sk.realms.elite.core.Senti;

/** Sochy rezidencie: modely akumov a amokov s kamennou textúrou (tools/art/elite/rezidencia.py), svietia im len oči. */
public final class StatueRenderer extends GeoBlockRenderer<StatueEntity, StatueRenderer.State> {
    /** Najväčšia šírka a výška na podstavci, v blokoch. */
    private static final float WIDE = 2.7F, HIGH = 3.4F;

    public static final class State extends BlockEntityRenderState implements GeoRenderState {
        private final Map<DataTicket<?>, Object> data = new HashMap<>();
        String model = "";
        boolean stone;

        @Override public Map<DataTicket<?>, Object> getDataMap() { return data; }
        @Override public <D> void addGeckolibData(DataTicket<D> ticket, D value) { data.put(ticket, value); }
        @Override public boolean hasGeckolibData(DataTicket<?> ticket) { return data.containsKey(ticket); }
    }

    private static final class Body extends GeoModel<StatueEntity> {
        private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

        @Override public Identifier getModelResource(GeoRenderState s) { return id("entity/" + ((State) s).model); }
        @Override public Identifier getAnimationResource(StatueEntity e) { return id("entity/" + e.kind().model()); }
        @Override public Identifier getTextureResource(GeoRenderState s) { return id("textures/entity/" + (((State) s).stone ? "statue/" : "") + ((State) s).model + ".png"); }
    }

    public StatueRenderer(BlockEntityRendererProvider.Context context) {
        super(context, new Body());
        withRenderLayer(AutoGlowingGeoLayer::new);
    }

    /** Veľkí tvorovia sa na podstavec zmenšia, malý Behemoth sa zväčší. */
    static float scale(Kind k) {
        float s = k.scale() / 100F, grow = k == Senti.BEHEMOTH ? 2.2F : 1;
        return s * Math.min(grow, Math.min(WIDE / k.width(), HIGH / k.height()));
    }

    @Override public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(StatueEntity e, State s, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        s.model = e.kind().model();
        s.stone = !e.alive();
        super.extractRenderState(e, s, partial, camera, breaking);
        float size = scale(e.kind());
        s.addGeckolibData(SIZE, size);
    }

    private static final DataTicket<Float> SIZE = DataTicket.create("realms_elite_statue", Float.class);

    @Override
    public void scaleModelForRender(com.geckolib.renderer.base.RenderPassInfo<State> pass, float wide, float high) {
        Float size = pass.renderState().getGeckolibData(SIZE);
        super.scaleModelForRender(pass, size == null ? wide : size, size == null ? high : size);
    }

    @Override public int getViewDistance() { return 80; }
    @Override public AABB getRenderBoundingBox(StatueEntity e) { return new AABB(e.getBlockPos()).inflate(3, 1, 3).expandTowards(0, 4, 0); }
}
