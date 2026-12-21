package sk.realms.economy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.MarketStallBlock;
import sk.realms.economy.content.MarketStallBlockEntity;
import sk.realms.economy.world.MarketService;

import java.util.ArrayList;
import java.util.List;

/**
 * Kreslí na stánku meno majiteľa (štít nad markízou) a tovary, ktoré majiteľ ponúka (stoja na prednej hrane pultu).
 * V rade stánkov tak hráč z diaľky vidí, čí je ktorý a čo predáva.
 */
public class MarketStallRenderer implements BlockEntityRenderer<MarketStallBlockEntity, MarketStallRenderer.State> {
    /** Štít nad markízou (model vrchnej polovice): x 1–14, y 13,25–18,75, predná stena z = 14,5 (pri pohľade na sever). */
    private static final float SIGN_X = 0.5F / 16F;
    private static final float SIGN_Y = 1F + 16F / 16F;
    private static final float SIGN_Z = -(14.5F / 16F - 0.5F) + 0.004F;
    private static final float SIGN_WIDTH = 9.5F / 16F;
    private static final float SIGN_TEXT_HEIGHT = 2.5F / 16F;
    private static final int INK = 0xFF3A2A18;

    private final Font font;
    private final ItemModelResolver items;

    public MarketStallRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
        this.items = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        String name = "";
        List<ItemStackRenderState> goods = new ArrayList<>();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MarketStallBlockEntity stall, State state, float partialTicks, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(stall, state, partialTicks, camera, breakProgress);
        state.facing = stall.getBlockState().getValue(MarketStallBlock.FACING);
        state.name = stall.owner() == null ? I18n.get("realms_economy.market.stall_city") : stall.ownerName();
        state.goods = new ArrayList<>();
        int seed = (int) stall.getBlockPos().asLong();
        for (String id : stall.shown()) {
            ItemStackRenderState item = new ItemStackRenderState();
            items.updateForTopItem(item, new ItemStack(MarketService.item(id)), ItemDisplayContext.FIXED, stall.getLevel(), null, seed++);
            state.goods.add(item);
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot()));
        // Meno majiteľa na štíte: zmenšené, aby sa zmestilo aj dlhé meno.
        if (!state.name.isEmpty()) {
            int width = Math.max(1, font.width(state.name));
            float scale = Math.min(SIGN_TEXT_HEIGHT / 8F, SIGN_WIDTH / width);
            pose.pushPose();
            pose.translate(SIGN_X, SIGN_Y, SIGN_Z);
            pose.scale(scale, -scale, scale);
            out.submitText(pose, -width / 2F, -4F, net.minecraft.network.chat.Component.literal(state.name).getVisualOrderText(),
                    false, Font.DisplayMode.POLYGON_OFFSET, state.lightCoords, INK, 0, 0);
            pose.popPose();
        }
        // Ponúkaný tovar: stojí v rade na prednej hrane pultu.
        int n = state.goods.size();
        for (int i = 0; i < n; i++) {
            ItemStackRenderState item = state.goods.get(i);
            if (item.isEmpty()) continue;
            pose.pushPose();
            float x = (i - (n - 1) / 2F) * 0.3F;
            pose.translate(x, 12F / 16F + 0.16F, 0.5F - 1.2F / 16F);
            pose.scale(0.32F, 0.32F, 0.32F);
            item.submit(pose, out, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(MarketStallBlockEntity stall) {
        return new AABB(stall.getBlockPos()).expandTowards(0, 1.3, 0);
    }
}
