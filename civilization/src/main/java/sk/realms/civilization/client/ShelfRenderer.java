package sk.realms.civilization.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.content.ShelfBlockEntity;

/** Tovar na regáli: na oboch policiach po štyroch kusoch, viditeľný zo všetkých strán. */
public class ShelfRenderer implements BlockEntityRenderer<ShelfBlockEntity, ShelfRenderer.State> {
    private final ItemModelResolver items;

    public ShelfRenderer(BlockEntityRendererProvider.Context context) { items = context.itemModelResolver(); }

    public static class State extends BlockEntityRenderState {
        List<ItemStackRenderState> goods = List.of();
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(ShelfBlockEntity be, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, camera, breakProgress);
        state.goods = new ArrayList<>();
        int seed = (int) be.getBlockPos().asLong();
        for (var item : be.goods()) {
            ItemStackRenderState s = new ItemStackRenderState();
            items.updateForTopItem(s, item.create(), ItemDisplayContext.FIXED, be.getLevel(), null, seed++);
            state.goods.add(s);
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        for (int i = 0; i < state.goods.size(); i++) {
            int corner = i % 4;
            pose.pushPose();
            pose.translate(corner % 2 == 0 ? 0.28 : 0.72, (i < 4 ? 9.0 : 2.0) / 16 + 0.17, corner < 2 ? 0.28 : 0.72);
            pose.mulPose(Axis.YP.rotationDegrees(45 + 90 * (corner == 0 ? 2 : corner == 1 ? 1 : corner == 2 ? 3 : 0)));
            pose.scale(0.36F, 0.36F, 0.36F);
            state.goods.get(i).submit(pose, out, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }
}
