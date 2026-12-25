package sk.realms.economy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.content.SlidingDoorBlock;
import sk.realms.economy.content.SlidingDoorEntity;

/** Tri krídla posuvných dverí: krajné sa zasunú každé na svoju stranu, stredné po vlastnej koľajnici za pravé (modely tools/art/posuvne.py). */
public class SlidingDoorRenderer implements BlockEntityRenderer<SlidingDoorEntity, SlidingDoorRenderer.State> {
    /** Krídla zľava doprava pri pohľade spredu: poloha a posun pri otvorení (bloky). */
    private static final float[] AT = {-1, 0, 1}, WAY = {-1, 2, 1};
    private static final String[] LEAF = {"sliding_leaf_left", "sliding_leaf_middle", "sliding_leaf_right"};

    private final ItemModelResolver items;

    public SlidingDoorRenderer(BlockEntityRendererProvider.Context context) { items = context.itemModelResolver(); }

    public static class State extends BlockEntityRenderState {
        float yaw, open;
        final ItemStackRenderState[] leaves = new ItemStackRenderState[3];
        boolean ready;
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(SlidingDoorEntity be, State s, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(be, s, partial, camera, breaking);
        s.ready = false;
        Level level = be.getLevel();
        if (level == null || !(be.getBlockState().getBlock() instanceof SlidingDoorBlock)) return;
        Direction face = be.getBlockState().getValue(SlidingDoorBlock.FACING);
        s.yaw = switch (face) { case EAST -> 90; case NORTH -> 180; case WEST -> 270; default -> 0; };
        s.lightCoords = LevelRenderer.getLightCoords(level, be.getBlockPos().relative(face).above());
        float t = be.opened(partial);
        s.open = t * t * (3 - 2 * t);
        for (int i = 0; i < 3; i++) s.leaves[i] = model(LEAF[i] + (((SlidingDoorBlock) be.getBlockState().getBlock()).rows() == 2 ? "_low" : ""), level);
        s.ready = true;
    }

    private ItemStackRenderState model(String name, Level level) {
        ItemStack stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, name));
        ItemStackRenderState out = new ItemStackRenderState();
        items.updateForTopItem(out, stack, ItemDisplayContext.NONE, level, null, 0);
        return out;
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        if (!s.ready) return;
        pose.pushPose();
        pose.translate(.5F, 1.5F, .5F);
        pose.mulPose(Axis.YP.rotationDegrees(s.yaw));
        for (int i = 0; i < 3; i++) {
            pose.pushPose();
            pose.translate(AT[i] + WAY[i] * s.open, 0, 0);
            s.leaves[i].submit(pose, out, s.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(SlidingDoorEntity be) { return new AABB(be.getBlockPos()).inflate(4); }
}
