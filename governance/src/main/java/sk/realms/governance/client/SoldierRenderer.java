package sk.realms.governance.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import sk.realms.governance.RealmsGovernance;
import sk.realms.governance.core.Corps;
import sk.realms.governance.world.SoldierEntity;

/** Vojak: výstroj podľa druhu vojska, štyri tváre a látka vo farbe krajiny. */
public class SoldierRenderer extends MobRenderer<SoldierEntity, SoldierRenderer.State, SoldierModel> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(id("soldier"), "main");
    private static final Identifier[][] BODY = new Identifier[Corps.Kind.values().length][4];
    private static final Identifier CLOTH = id("textures/entity/soldier/cloth.png");

    static {
        for (Corps.Kind k : Corps.Kind.values()) for (int i = 0; i < 4; i++) BODY[k.ordinal()][i] = id("textures/entity/soldier/" + k.name().toLowerCase(java.util.Locale.ROOT) + "_" + i + ".png");
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsGovernance.MODID, path); }

    public static final class State extends HumanoidRenderState {
        Corps.Kind kind = Corps.Kind.MILITIA;
        boolean engine;
        int color, face;
    }

    public SoldierRenderer(EntityRendererProvider.Context context) {
        super(context, new SoldierModel(context.bakeLayer(LAYER)), .5F);
        addLayer(new Cloth(this));
        addLayer(new ItemInHandLayer<>(this));
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(SoldierEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTicks, itemModelResolver);
        state.kind = entity.kind();
        state.engine = entity.engine();
        state.color = 0xFF000000 | entity.color();
        state.face = Math.floorMod(entity.getUUID().hashCode(), 4);
    }

    @Override
    public Identifier getTextureLocation(State state) { return BODY[state.kind.ordinal()][state.face]; }

    @Override
    protected void scale(State state, PoseStack pose) {
        float size = state.engine ? 1.3F : .9375F;
        pose.scale(size, size, size);
    }

    /** Tunika, štít, chochol a čabraka zafarbené farbou krajiny. */
    private static final class Cloth extends RenderLayer<State, SoldierModel> {
        Cloth(SoldierRenderer parent) { super(parent); }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector out, int light, State state, float yRot, float xRot) {
            if (!state.engine) coloredCutoutModelCopyLayerRender(getParentModel(), CLOTH, pose, out, light, state, state.color, 0);
        }
    }
}
