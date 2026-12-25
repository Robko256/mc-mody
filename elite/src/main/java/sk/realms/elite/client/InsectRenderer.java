package sk.realms.elite.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.core.Order;
import sk.realms.elite.world.InsectEntity;

/** Divá mora je sivá a divý motýľ biely; premenené sú fialové a zlaté. */
public class InsectRenderer extends MobRenderer<InsectEntity, InsectRenderer.State, InsectModel> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(id("insect"), "main");
    private static final Identifier[] TEXTURES = {id("textures/entity/insect/moth_wild.png"), id("textures/entity/insect/moth.png"),
            id("textures/entity/insect/butterfly_wild.png"), id("textures/entity/insect/butterfly.png")};

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    public static final class State extends LivingEntityRenderState {
        boolean moth, owned, resting;
    }

    public InsectRenderer(EntityRendererProvider.Context context) { super(context, new InsectModel(context.bakeLayer(LAYER)), 0.12F); }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(InsectEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.moth = entity.kind() == Order.MOTH;
        state.owned = entity.owned();
        state.resting = entity.resting();
    }

    @Override
    public Identifier getTextureLocation(State state) { return TEXTURES[(state.moth ? 0 : 2) + (state.owned ? 1 : 0)]; }

    @Override
    protected void scale(State state, PoseStack pose) { pose.scale(0.6F, 0.6F, 0.6F); }
}
