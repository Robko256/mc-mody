package sk.realms.religion.client;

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
import sk.realms.elite.client.voxel.VoxelModel;
import sk.realms.religion.content.CryptFurniture;
import sk.realms.religion.content.CultContent;

/** Oltár, lavica, svietnik a znak mory: modely z tools/art/religion/furniture.mjs, 16 kociek na blok (mora na stene 8, trón z paláca Elity 14). */
public final class FurnitureRenderer implements BlockEntityRenderer<CryptFurniture.Body, FurnitureRenderer.State> {
    private static final Identifier ALTAR = CultClient.id("altar"), PEW = CultClient.id("pew"), LAMP = CultClient.id("candelabrum"), DARK = CultClient.id("candelabrum_off"), MARK = CultClient.id("mark"), WINDOW = CultClient.id("window"), GIFT = CultClient.id("gift"), ARCHIVE = CultClient.id("archive"), CLOSED = CultClient.id("archive_off"), DESK = CultClient.id("desk"), CURTAIN = CultClient.id("curtain"), DISPLAY = CultClient.id("display"), SHOPSIGN = CultClient.id("shopsign"),
            THRONE = Identifier.fromNamespaceAndPath("realms_elite", "throne");

    public static final class State extends BlockEntityRenderState {
        Identifier model = PEW;
        float turn;
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(CryptFurniture.Body e, State s, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(e, s, partial, camera, breaking);
        BlockState b = e.getBlockState();
        s.model = b.is(CultContent.ALTAR) ? ALTAR : b.is(CultContent.MARK) ? MARK : b.is(CultContent.GIFT) ? GIFT : b.is(CultContent.WINDOW) ? WINDOW : b.is(CultContent.THRONE) ? THRONE : b.is(CultContent.CANDELABRUM) ? b.getValue(CryptFurniture.LIT) ? LAMP : DARK
                : b.is(CultContent.ARCHIVE) ? b.getValue(CryptFurniture.LIT) ? ARCHIVE : CLOSED : b.is(CultContent.DESK) ? DESK : b.is(CultContent.CURTAIN) ? CURTAIN : b.is(CultContent.DISPLAY) ? DISPLAY : b.is(CultContent.SHOPSIGN) ? SHOPSIGN : PEW;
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
        boolean wall = s.model == WINDOW;
        if (wall) pose.translate(0, -.5F, .48F);
        for (VoxelModel.Part part : m.parts) m.submit(part, pose, out, wall ? 1 / 8F : s.model == THRONE ? 1 / 14F : 1 / 16F, s.lightCoords, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(CryptFurniture.Body e) { return e.getBlockState().is(CultContent.WINDOW) || e.getBlockState().is(CultContent.THRONE) ? new AABB(e.getBlockPos()).inflate(5) : new AABB(e.getBlockPos()).inflate(1.5, 2, 1.5); }
}
