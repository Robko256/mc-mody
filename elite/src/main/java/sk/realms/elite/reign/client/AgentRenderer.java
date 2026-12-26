package sk.realms.elite.reign.client;

import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.client.Looks;
import sk.realms.elite.client.voxel.VoxelLayer;
import sk.realms.elite.reign.FormEntity;

/** Premenený agent: kostra hráča a na nej podoba z drobných kociek (tools/art/elite/vox/agents.mjs), tá istá ako pri prevzatí tela. */
public class AgentRenderer extends MobRenderer<FormEntity, AvatarRenderState, PlayerModel> {
    private static final Identifier EMPTY = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "textures/entity/look/empty.png");

    public AgentRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        addLayer(new VoxelLayer(this));
    }

    @Override
    public AvatarRenderState createRenderState() { return new AvatarRenderState(); }

    @Override
    public void extractRenderState(FormEntity entity, AvatarRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTicks, itemModelResolver);
        // Podobu pre vrstvu pridáva modify(): hra dáta vrstiev po tejto metóde maže.
        // Stav postavy kreslí hra vždy kresličom hráča, preto musí niesť aj prázdny skin.
        state.skin = Looks.skin(look(entity));
        state.showCape = false;
        state.isCrouching = entity.down();
        state.capeLean = Math.min(60, state.walkAnimationSpeed * 45);
        if (entity.down()) state.xRot = 40;
    }

    private static int look(FormEntity entity) { return Looks.AGENT + Math.clamp(entity.look(), 0, 11); }

    static void modify(FormEntity entity, AvatarRenderState state) {
        state.setRenderData(Looks.LOOK, look(entity));
        Morphs.agent(entity.getId(), state);
    }

    @Override
    public Identifier getTextureLocation(AvatarRenderState state) { return EMPTY; }
}
