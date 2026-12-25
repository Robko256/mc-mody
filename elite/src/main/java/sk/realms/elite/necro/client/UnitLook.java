package sk.realms.elite.necro.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.necro.Bond;
import sk.realms.elite.necro.ScytheItem;

/** Vojaka spoznať na pohľad: oči, znak Kosy na hrudi alebo duša v rebrách svietia farbou Nekromanta. Nový vojak vstáva zo zeme. */
final class UnitLook<S extends LivingEntityRenderState, M extends EntityModel<S>> extends RenderLayer<S, M> {
    private static final ContextKey<Integer> COLOR = new ContextKey<>(id("army_color"));
    /** O koľko blokov je telo ešte pod zemou. */
    private static final ContextKey<Float> SUNK = new ContextKey<>(id("army_sunk"));
    private static final Set<LivingEntity> SEEN = Collections.newSetFromMap(new WeakHashMap<>());
    private final Identifier[] glow = new Identifier[ScytheItem.COLORS.length];

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    UnitLook(RenderLayerParent<S, M> parent, String name) {
        super(parent);
        for (int i = 0; i < glow.length; i++) glow[i] = id("textures/entity/army/" + name + "_" + ScytheItem.COLORS[i] + ".png");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void attach(LivingEntityRenderer renderer, String name) { renderer.addLayer(new UnitLook(renderer, name)); }

    static void extract(LivingEntity e, LivingEntityRenderState state) {
        Bond b = Bond.of(e);
        if (b == null) return;
        state.setRenderData(COLOR, Math.floorMod(b.color(), ScytheItem.COLORS.length));
        float t = (e.level().getGameTime() - b.born() + state.partialTick) / Bond.RISE;
        if (t < 0 || t >= 1) return;
        if (SEEN.add(e)) Souls.rise(e, Math.floorMod(b.color(), ScytheItem.COLORS.length));
        float up = t * t * (3 - 2 * t);
        state.setRenderData(SUNK, (1 - up) * (e.getBbHeight() + 0.15F));
        // Kým sa hrabe von, trhá sebou a pozerá hore.
        state.xRot = Mth.lerp(up, -55, state.xRot);
        state.bodyRot += Mth.sin(t * 34) * 7 * (1 - t);
    }

    static void before(RenderLivingEvent.Pre<?, ?, ?> e) {
        Float d = e.getRenderState().getRenderData(SUNK);
        if (d != null) e.getPoseStack().translate(0, -d, 0);
    }

    static void after(RenderLivingEvent.Post<?, ?, ?> e) {
        Float d = e.getRenderState().getRenderData(SUNK);
        if (d != null) e.getPoseStack().translate(0, d, 0);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, S state, float yRot, float xRot) {
        Integer color = state.getRenderData(COLOR);
        if (color == null || state.isInvisible) return;
        out.submitModel(getParentModel(), state, pose, RenderTypes.eyes(glow[color]), light, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
    }
}
