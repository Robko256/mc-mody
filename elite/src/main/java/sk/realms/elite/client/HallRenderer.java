package sk.realms.elite.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.astral.AstralBlocks;
import sk.realms.elite.astral.AstralContent;
import sk.realms.elite.client.voxel.VoxelModel;

/** Trón, kreslá a stôl siedmich: modely z tools/art/elite/vox/hall.mjs, 8 kociek na blok. */
public final class HallRenderer implements BlockEntityRenderer<AstralBlocks.FurnitureEntity, HallRenderer.State> {
    private static final Identifier THRONE = id("throne"), CHAIR = id("chair"), TABLE = id("table");

    private static Identifier id(String name) { return Identifier.fromNamespaceAndPath(RealmsElite.MODID, name); }

    public static final class State extends BlockEntityRenderState {
        Identifier model = CHAIR;
        float turn;
        double x, z;
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(AstralBlocks.FurnitureEntity e, State s, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(e, s, partial, camera, breaking);
        BlockState b = e.getBlockState();
        s.model = b.is(AstralContent.THRONE) ? THRONE : b.is(AstralContent.TABLE) ? TABLE : CHAIR;
        s.turn = AstralBlocks.Chair.turn(b);
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        VoxelModel m = VoxelModel.get(s.model);
        pose.pushPose();
        pose.translate(0.5F, 0.002F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(s.turn));
        // Vrcholy sú v osiach hráča (y nadol), preto pol otáčky okolo x.
        pose.mulPose(Axis.XP.rotationDegrees(180));
        for (VoxelModel.Part part : m.parts) m.submit(part, pose, out, 1 / 8F, s.lightCoords, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(AstralBlocks.FurnitureEntity e) { return new AABB(e.getBlockPos()).inflate(8, 7, 8); }
}
