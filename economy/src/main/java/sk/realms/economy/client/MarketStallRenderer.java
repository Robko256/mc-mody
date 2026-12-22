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
import sk.realms.economy.commerce.MarketEvents;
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
        MarketEvents.@Nullable Kind event;
        @Nullable ItemStackRenderState props;
        @Nullable ItemStackRenderState garland;
        List<ItemStackRenderState> crates = List.of();
        String eventName = "";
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
        extractEvent(stall, state);
    }

    /**
     * Udalosť na trhu: pred prvým stánkom radu debny s ceduľou (prázdne pri nedostatku, plné pri prebytku), pri sviatku
     * vlajočky nad každým stánkom. Sú len na obraze, vo svete nič nepribudne.
     */
    private void extractEvent(MarketStallBlockEntity stall, State state) {
        state.event = null;
        state.props = state.garland = null;
        state.crates = List.of();
        if (stall.event().isEmpty() || stall.getLevel() == null) return;
        for (MarketEvents.Kind k : MarketEvents.Kind.values()) if (k.key().equals(stall.event())) state.event = k;
        if (state.event == null) return;
        boolean feast = state.event == MarketEvents.Kind.CITY_FEAST;
        if (feast) state.garland = model(stall, "event_garland");
        var level = stall.getLevel();
        var pos = stall.getBlockPos();
        var front = pos.relative(state.facing);
        for (int i = 1; i <= 2; i++) if (level.getBlockState(pos.relative(state.facing.getClockWise(), i)).getBlock() instanceof MarketStallBlock) return;
        if (!level.getBlockState(front).getCollisionShape(level, front).isEmpty()) return;
        state.props = model(stall, feast ? "event_feast" : state.event.sign < 0 ? "event_scarce" : "event_plenty");
        state.eventName = I18n.get("realms_economy.market_event." + stall.event());
        if (state.event.sign < 0) return;
        state.crates = new ArrayList<>();
        for (String id : state.event.goods) {
            ItemStackRenderState item = new ItemStackRenderState();
            items.updateForTopItem(item, new ItemStack(MarketService.item(id)), ItemDisplayContext.FIXED, level, null, 0);
            state.crates.add(item);
        }
    }

    /** Model bez vlastného predmetu: bežný predmet s odkazom na model rekvizity. */
    private ItemStackRenderState model(MarketStallBlockEntity stall, String name) {
        ItemStack stack = new ItemStack(net.minecraft.world.item.Items.STICK);
        stack.set(net.minecraft.core.component.DataComponents.ITEM_MODEL, net.minecraft.resources.Identifier.fromNamespaceAndPath("realms_economy", name));
        ItemStackRenderState out = new ItemStackRenderState();
        items.updateForTopItem(out, stack, ItemDisplayContext.NONE, stall.getLevel(), null, 0);
        return out;
    }

    private static final float PROP = 0.8F, PROP_Z = 1.45F;

    private void submitEvent(State state, PoseStack pose, SubmitNodeCollector out) {
        if (state.garland != null) {
            pose.pushPose();
            pose.translate(0, 1.32F + 0.5F, 0.47F);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            state.garland.submit(pose, out, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        if (state.props == null) return;
        pose.pushPose();
        pose.translate(0, 0, PROP_Z);
        pose.scale(PROP, PROP, PROP);
        pose.pushPose();
        pose.translate(0, 0.5F, 0);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        state.props.submit(pose, out, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
        for (int i = 0; i < Math.min(4, state.crates.size() * 2); i++) {
            // Tovar v dvoch plných debnách.
            ItemStackRenderState item = state.crates.get(i % state.crates.size());
            pose.pushPose();
            pose.translate((i < 2 ? 14.5F : -0.5F) / 16F + (i % 2 == 0 ? 0.17F : -0.17F), 7.6F / 16F, (i < 2 ? -2.5F : -6.5F) / 16F + (i % 2 == 0 ? 0.1F : -0.1F));
            pose.mulPose(Axis.XP.rotationDegrees(-65));
            pose.scale(0.42F, 0.42F, 0.42F);
            item.submit(pose, out, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        // Dlhší názov ide do dvoch riadkov, aby sa dal prečítať z diaľky.
        String[] words = font.width(state.eventName) > 40 ? state.eventName.split(" ", 2) : new String[] {state.eventName};
        int width = 1;
        for (String w : words) width = Math.max(width, font.width(w));
        float scale = Math.min(0.18F / 8F, 1.0F / width);
        pose.translate(-15F / 16F, 22F / 16F, 1.4F / 16F + 0.006F);
        pose.scale(scale, -scale, scale);
        for (int i = 0; i < words.length; i++) {
            out.submitText(pose, -font.width(words[i]) / 2F, -4F + (i - (words.length - 1) / 2F) * 10F, net.minecraft.network.chat.Component.literal(words[i]).getVisualOrderText(),
                    false, Font.DisplayMode.POLYGON_OFFSET, state.lightCoords, 0xFFFFF2D8, 0, 0);
        }
        pose.popPose();
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot()));
        if (state.event != null) submitEvent(state, pose, out);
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
        return new AABB(stall.getBlockPos()).expandTowards(0, 1.3, 0).inflate(stall.event().isEmpty() ? 0 : 3, 0, stall.event().isEmpty() ? 0 : 3);
    }
}
