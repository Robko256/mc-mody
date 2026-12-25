package sk.realms.elite.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import sk.realms.elite.RealmsElite;

/** Vrstva magickej podoby: 3D doplnky (RegaliaModel) a svietiace oči, kryštál a hmyzie znaky. */
public class RegaliaLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public static final ModelLayerLocation[] LAYERS = {new ModelLayerLocation(id("regalia_mask"), "main"), new ModelLayerLocation(id("regalia_coat"), "main")};
    private final RegaliaModel[] models = new RegaliaModel[LAYERS.length];
    private final Identifier[] textures = new Identifier[LAYERS.length], glows = new Identifier[LAYERS.length], skinGlows = new Identifier[LAYERS.length];

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, path); }

    public RegaliaLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityModelSet models) {
        super(parent);
        for (int i = 0; i < LAYERS.length; i++) {
            this.models[i] = new RegaliaModel(models.bakeLayer(LAYERS[i]));
            textures[i] = id("textures/entity/look/" + Looks.NAMES[i] + "_regalia.png");
            glows[i] = id("textures/entity/look/" + Looks.NAMES[i] + "_regalia_glow.png");
            skinGlows[i] = id("textures/entity/look/" + Looks.NAMES[i] + "_glow.png");
        }
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
        Integer look = state.getRenderData(Looks.LOOK);
        if (look == null || state.isInvisible) return;
        RegaliaModel model = models[look];
        out.submitModel(model, state, pose, RenderTypes.entityCutout(textures[look]), light, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
        out.submitModel(model, state, pose, RenderTypes.eyes(glows[look]), light, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
        out.submitModel(getParentModel(), state, pose, RenderTypes.eyes(skinGlows[look]), light, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
    }
}
