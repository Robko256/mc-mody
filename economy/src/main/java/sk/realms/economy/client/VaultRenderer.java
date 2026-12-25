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
import sk.realms.economy.content.VaultDoorBlock;
import sk.realms.economy.content.VaultEntity;

/** Krídlo trezorových dverí: koleso sa pretočí, potom sa krídlo odklopí okolo ľavého pántu. Modely robí {@code tools/art/vault.py}. */
public class VaultRenderer implements BlockEntityRenderer<VaultEntity, VaultRenderer.State> {
    /** Pánt voči stredu otvoru (bloky), koľko z pohybu točí koleso a uhol otvoreného krídla. */
    private static final float HINGE_X = 21.4F / 16, HINGE_Z = 6 / 16F, WHEEL = .35F, SWING = 108, SPIN = 300;

    private final ItemModelResolver items;

    public VaultRenderer(BlockEntityRendererProvider.Context context) { items = context.itemModelResolver(); }

    public static class State extends BlockEntityRenderState {
        float yaw, spin, swing;
        @Nullable ItemStackRenderState leaf, wheel;
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(VaultEntity be, State s, float partial, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(be, s, partial, camera, breaking);
        s.leaf = null;
        Level level = be.getLevel();
        if (level == null || !(be.getBlockState().getBlock() instanceof VaultDoorBlock)) return;
        Direction face = be.getBlockState().getValue(VaultDoorBlock.FACING);
        s.yaw = switch (face) { case EAST -> 90; case NORTH -> 180; case WEST -> 270; default -> 0; };
        s.lightCoords = LevelRenderer.getLightCoords(level, be.getBlockPos().relative(face).above());
        float t = be.opened(partial);
        s.spin = smooth(t / WHEEL) * SPIN;
        s.swing = smooth((t - WHEEL) / (1 - WHEEL)) * SWING;
        s.leaf = model("vault_leaf", level);
        s.wheel = model("vault_wheel", level);
    }

    private static float smooth(float t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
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
        if (s.leaf == null || s.wheel == null) return;
        pose.pushPose();
        pose.translate(.5F, 1.5F, .5F);
        pose.mulPose(Axis.YP.rotationDegrees(s.yaw));
        pose.translate(-HINGE_X, 0, HINGE_Z);
        pose.mulPose(Axis.YP.rotationDegrees(-s.swing));
        pose.translate(HINGE_X, 0, -HINGE_Z);
        s.leaf.submit(pose, out, s.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.mulPose(Axis.ZP.rotationDegrees(-s.spin));
        s.wheel.submit(pose, out, s.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(VaultEntity be) { return new AABB(be.getBlockPos()).inflate(3); }
}
