package sk.realms.civilization.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.world.CitizenEntity;
import sk.realms.civilization.world.CivilizationService;

/**
 * Vykreslenie obyvateľa: ľudská postava (geometria ako postava hráča, vlastná vrstva modelu) s vlastnými
 * stredovekými odevmi – 12 originálnych textúr, nepárne = ženy s útlejšími rukami. Meno sa zobrazí pri pohľade.
 */
public class CitizenRenderer extends MobRenderer<CitizenEntity, CitizenRenderer.State, HumanoidModel<CitizenRenderer.State>> {
    public static final ModelLayerLocation WIDE = new ModelLayerLocation(Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "citizen"), "main");
    public static final ModelLayerLocation SLIM = new ModelLayerLocation(Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "citizen_slim"), "main");
    private static final Identifier[] TEXTURES = new Identifier[CivilizationService.SKINS];

    static {
        for (int i = 0; i < TEXTURES.length; i++) {
            TEXTURES[i] = Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "textures/entity/citizen/citizen_" + i + ".png");
        }
    }

    private final HumanoidModel<State> wide;
    private final HumanoidModel<State> slim;

    public CitizenRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(WIDE), RenderTypes::entityTranslucent), 0.5F);
        this.wide = this.model;
        this.slim = new HumanoidModel<>(context.bakeLayer(SLIM), RenderTypes::entityTranslucent);
        addLayer(new ItemInHandLayer<>(this));
    }

    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(WIDE, () -> LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64));
        event.registerLayerDefinition(SLIM, () -> LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, true), 64, 64));
    }

    /** Stav vykreslenia s číslom textúry. */
    public static final class State extends HumanoidRenderState {
        int skin;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CitizenEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTicks, this.itemModelResolver);
        state.skin = Math.floorMod(entity.skin(), TEXTURES.length);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        this.model = state.skin % 2 == 1 ? slim : wide;
        super.submit(state, poseStack, collector, camera);
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return TEXTURES[state.skin];
    }

    @Override
    protected void scale(State state, PoseStack poseStack) {
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
    }
}
