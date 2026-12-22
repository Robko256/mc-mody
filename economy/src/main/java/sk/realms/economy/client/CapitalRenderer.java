package sk.realms.economy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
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
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.content.CapitalBlockEntity;
import sk.realms.economy.content.CapitalPanel;
import sk.realms.economy.world.CapitalService;

/** Piesok a sklo hodín, rameno váh s cenami dvoch miest, nápis na závore a meno firmy na úradnom stole. */
public class CapitalRenderer implements BlockEntityRenderer<CapitalBlockEntity, CapitalRenderer.State> {
    /** Miesta zhodné s modelmi (tools/art/capital_models.py): súradnice modelu 0–48 krát mierka bloku. */
    private static final float GLASS = 1.2F, SCALES = 1.55F;
    private static final int GOLD = 0xFFF3D36B, CREAM = 0xFFF4E6C6;

    private final Font font;
    private final ItemModelResolver items;

    public CapitalRenderer(BlockEntityRendererProvider.Context context) {
        font = context.font();
        items = context.itemModelResolver();
    }

    /** Voľný model a posun jeho stredu voči stredu spodku bloku. */
    private record Piece(ItemStackRenderState model, float x, float y, float z, float scale) {
    }

    /** Nápis na prednej ploche: stred textu, najväčšia šírka a výška písma v bodoch modelu krát mierka. */
    private record Label(String text, float x, float y, float z, float width, float height, int color) {
    }

    public static class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        List<Piece> pieces = List.of();
        List<Label> labels = List.of();
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(CapitalBlockEntity be, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, camera, breakProgress);
        CapitalService.Sign sign = CapitalService.Sign.parse(be.text());
        state.facing = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        state.pieces = new ArrayList<>();
        state.labels = new ArrayList<>();
        Level level = be.getLevel();
        if (level == null) return;
        state.lightCoords = LevelRenderer.getLightCoords(level, be.getBlockPos().relative(state.facing).above());
        switch (be.getBlockState().getBlock()) {
            case CapitalPanel.Hourglass h -> {
                state.pieces.add(new Piece(model("hourglass_sand_" + Math.max(0, Math.min(6, sign.stage)), level), 0, 24 * GLASS / 16, 0, GLASS));
                state.pieces.add(new Piece(model("hourglass_glass", level), 0, 24 * GLASS / 16, 0, GLASS));
            }
            case CapitalPanel.Scales s -> {
                int tilt = Math.max(0, Math.min(3, sign.stage));
                state.pieces.add(new Piece(model("scales_arm_" + tilt, level), 0, 24 * SCALES / 16, 0, SCALES));
                float left = 18.5F + 5.5F * tilt / 3, right = 18.5F - 5.5F * tilt / 3;
                if (!sign.good.isEmpty()) {
                    // Kôpka má spodok v strede modelu a kreslí sa posunutá o svoje miesto na miske.
                    state.pieces.add(new Piece(model("scales_pile_" + pile(sign.good), level), (7.7F - 24.2F) * SCALES / 16, (left + 1.4F) * SCALES / 16, 0, SCALES));
                    price(state, sign.buy, 7.7F, left - 1.5F);
                    price(state, sign.sell, 40.3F, right - 1.5F);
                }
            }
            case CapitalPanel.Toll t -> {
                state.labels.add(new Label(I18n.get("realms_economy.capital.sign.toll").toUpperCase(Locale.ROOT), (20 - 24) / 16F, (sign.toll > 0 ? 29.8F : 27.5F) / 16, (21.9F - 24) / 16, 12.5F / 16, 5.4F / 16, GOLD));
                if (sign.toll > 0) state.labels.add(new Label(CounterScreen.money(sign.toll), (20 - 24) / 16F, 24.4F / 16, (21.9F - 24) / 16, 12F / 16, 4.2F / 16, CREAM));
            }
            case CapitalPanel.Desk d -> {
                String kind = I18n.get("realms_economy.capital.sign." + (sign.sub.isEmpty() ? "city" : sign.sub));
                boolean own = !sign.name.isEmpty();
                state.labels.add(new Label((own ? sign.name : I18n.get("realms_economy.capital.sign.office")).toUpperCase(Locale.ROOT), 0, 37.2F / 16, (32.3F - 24) / 16, 38F / 16, 4.2F / 16, GOLD));
                state.labels.add(new Label(kind, 0, 33F / 16, (32.3F - 24) / 16, 36F / 16, 3F / 16, CREAM));
            }
            default -> {
            }
        }
    }

    private static void price(State s, long euro, float x, float y) {
        s.labels.add(new Label(CounterScreen.money(euro), (x - 24) * SCALES / 16, y * SCALES / 16, (16.5F - 24) * SCALES / 16, 7.4F * SCALES / 16, 3.4F * SCALES / 16, GOLD));
    }

    /** Vzhľad kôpky podľa tovaru. */
    private static String pile(String good) {
        String id = good.substring(good.indexOf(':') + 1);
        if (id.contains("gold")) return "gold";
        if (id.contains("iron") || id.contains("copper")) return "metal";
        if (id.contains("log") || id.contains("plank")) return "wood";
        if (id.contains("wool") || id.contains("glass")) return "wool";
        if (id.contains("leather")) return "leather";
        if (id.contains("coal")) return "coal";
        if (id.contains("diamond") || id.contains("emerald")) return "gem";
        if (id.contains("brick") || id.contains("clay")) return "clay";
        return id.contains("stone") ? "stone" : "food";
    }

    private ItemStackRenderState model(String name, Level level) {
        ItemStack stack = new ItemStack(Items.STICK);
        stack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, name));
        ItemStackRenderState out = new ItemStackRenderState();
        items.updateForTopItem(out, stack, ItemDisplayContext.NONE, level, null, 0);
        return out;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0F, 0.5F);
        // Modely majú predok na sever.
        pose.mulPose(Axis.YP.rotationDegrees(180 - state.facing.toYRot()));
        for (Piece p : state.pieces) {
            if (p.model.isEmpty()) continue;
            pose.pushPose();
            pose.translate(p.x, p.y, p.z);
            pose.scale(p.scale, p.scale, p.scale);
            p.model.submit(pose, out, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        for (Label l : state.labels) {
            int w = Math.max(1, font.width(l.text));
            float scale = Math.min(l.height / 8, l.width / w);
            pose.pushPose();
            pose.translate(l.x, l.y, l.z - 0.005F);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.scale(scale, -scale, scale);
            out.submitText(pose, -w / 2F, -4F, Component.literal(l.text).getVisualOrderText(), false, Font.DisplayMode.POLYGON_OFFSET, state.lightCoords, l.color, 0, 0);
            pose.popPose();
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(CapitalBlockEntity be) { return new AABB(be.getBlockPos()).inflate(3, 5, 3); }
}
