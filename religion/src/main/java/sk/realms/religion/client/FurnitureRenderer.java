package sk.realms.religion.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.client.voxel.VoxelModel;
import sk.realms.religion.content.CryptFurniture;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.core.God;

/** Zariadenie krypty podľa boha: modely z tools/art/religion/furniture.mjs, 16 kociek na blok (znamenie na stene 8, trón 14; zakladateľ má trón z paláca Elity). */
public final class FurnitureRenderer implements BlockEntityRenderer<CryptFurniture.Body, FurnitureRenderer.State> {
    private static final Identifier THRONE = Identifier.fromNamespaceAndPath("realms_elite", "throne");
    /** Model sa volá ako blok; tieto majú aj zhasnutú podobu s príponou {@code _off}. */
    private static final Map<BlockState, Identifier> MODELS = new IdentityHashMap<>();

    private static Identifier model(BlockState b) {
        God god = God.values()[Math.min(b.getValue(CryptFurniture.GOD), God.values().length - 1)];
        if (b.is(CultContent.THRONE) && god == God.FOUNDER) return THRONE;
        boolean off = !b.getValue(CryptFurniture.LIT) && (b.is(CultContent.CANDELABRUM) || b.is(CultContent.ARCHIVE) || b.getBlock() instanceof CryptFurniture.Emblem);
        return CultClient.id(god.art(BuiltInRegistries.BLOCK.getKey(b.getBlock()).getPath() + (off ? "_off" : "")));
    }

    public static final class State extends BlockEntityRenderState {
        Identifier model = THRONE;
        float turn, cube;
        boolean wall, pale;
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(CryptFurniture.Body e, State s, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(e, s, partial, camera, breaking);
        BlockState b = e.getBlockState();
        s.model = MODELS.computeIfAbsent(b, FurnitureRenderer::model);
        s.wall = b.is(CultContent.WINDOW);
        s.pale = b.getValue(CryptFurniture.GOD) == God.PHANTOM.ordinal();
        s.cube = s.wall ? 1 / 8F : b.is(CultContent.THRONE) ? 1 / 14F : 1 / 16F;
        s.turn = -b.getValue(CryptFurniture.FACING).toYRot();
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        VoxelModel m = VoxelModel.get(s.model);
        pose.pushPose();
        pose.translate(.5F, .002F, .5F);
        pose.mulPose(Axis.YP.rotationDegrees(s.turn));
        // Vrcholy sú v osiach hráča (y nadol), preto pol otáčky okolo x.
        pose.mulPose(Axis.XP.rotationDegrees(180));
        // Mora na stene má hrubšie kocky a visí stredom na svojom bloku, chrbtom pri stene.
        if (s.wall) pose.translate(0, -.5F, .48F);
        int light = s.pale ? LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(s.lightCoords), 15), LightCoordsUtil.sky(s.lightCoords)) : s.lightCoords;
        for (VoxelModel.Part part : m.parts) m.submit(part, pose, out, s.cube, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(CryptFurniture.Body e) { return e.getBlockState().is(CultContent.WINDOW) || e.getBlockState().is(CultContent.THRONE) ? new AABB(e.getBlockPos()).inflate(5) : new AABB(e.getBlockPos()).inflate(2, 2, 2); }
}
