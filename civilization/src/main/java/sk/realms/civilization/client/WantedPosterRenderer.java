package sk.realms.civilization.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.content.WantedPosterBlockEntity;
import sk.realms.civilization.core.Law;
import sk.realms.civilization.world.LawService;

/** Kresba na plagáte: tvár hľadaného, alebo len tmavý obrys s otáznikom, jeho kabát a pokuta. */
public class WantedPosterRenderer implements BlockEntityRenderer<WantedPosterBlockEntity, WantedPosterRenderer.State> {
    private static final int INK = 0xFF2A1D10, RED = 0xFF9B2C1F, SHADE = 0xFF3A3036;
    /** Predok papiera (tools/art/civ/znacky.py, model wanted_poster). */
    private static final float FRONT = -8 / 16F + .62F / 16;

    private final Font font;
    private final ItemModelResolver items;

    public WantedPosterRenderer(BlockEntityRendererProvider.Context context) {
        font = context.font();
        items = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        @Nullable Identifier skin;
        String title = "", name = "", fine = "";
        @Nullable ItemStackRenderState coat;
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(WantedPosterBlockEntity be, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, camera, breakProgress);
        state.facing = be.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        state.title = I18n.get("realms_civilization.poster.title");
        state.name = be.name().isEmpty() ? I18n.get("realms_civilization.poster.crime." + Law.Crime.values()[Math.floorMod(be.crime(), Law.Crime.values().length)].key()) : be.name();
        state.fine = be.fine() + " €";
        state.skin = be.who().isEmpty() ? null : skin(be.who());
        ItemStack coat = LawService.coatItem(be.coat());
        state.coat = null;
        if (!coat.isEmpty()) {
            state.coat = new ItemStackRenderState();
            items.updateForTopItem(state.coat, coat, ItemDisplayContext.GUI, be.getLevel(), null, 0);
        }
    }

    private static @Nullable Identifier skin(String who) {
        try {
            UUID id = UUID.fromString(who);
            var net = Minecraft.getInstance().getConnection();
            var info = net == null ? null : net.getPlayerInfo(id);
            return (info == null ? DefaultPlayerSkin.get(id) : info.getSkin()).body().texturePath();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(.5F, .5F, .5F);
        pose.mulPose(Axis.YP.rotationDegrees(-s.facing.toYRot()));
        pose.translate(0, 0, FRONT);
        text(s, pose, out, s.title, .325F, .1F, .56F, INK);
        float half = s.coat == null ? .19F : .115F, y = s.coat == null ? .02F : .09F;
        if (s.skin != null) {
            out.submitCustomGeometry(pose, RenderTypes.entityCutout(s.skin), (p, v) -> {
                quad(p, v, -half, y - half, half, y + half, .002F, 8, 8, 16, 16, 0xFFFFFFFF, s.lightCoords);
                quad(p, v, -half * 1.07F, y - half * 1.07F, half * 1.07F, y + half * 1.07F, .006F, 40, 8, 48, 16, 0xFFFFFFFF, s.lightCoords);
            });
        } else {
            out.submitCustomGeometry(pose, RenderTypes.textBackground(), (p, v) -> {
                flat(p, v, -half, y - half, half, y + half, .002F, SHADE, s.lightCoords);
                flat(p, v, -half * 1.25F, y - half * 1.45F, half * 1.25F, y - half, .002F, SHADE, s.lightCoords);
            });
            text(s, pose, out, "?", y + half * .62F, half * 1.25F, .4F, 0xFFE2CEA4);
        }
        if (s.coat != null) {
            pose.pushPose();
            pose.translate(0, y - half - .08F, .01F);
            pose.scale(.25F, .25F, .01F);
            s.coat.submit(pose, out, s.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        text(s, pose, out, s.name, -.23F, .07F, .6F, INK);
        text(s, pose, out, s.fine, -.315F, .09F, .6F, RED);
        pose.popPose();
    }

    /** Riadok vycentrovaný na plagáte; {@code top} je jeho horný okraj, {@code high} výška, {@code wide} najväčšia šírka. */
    private void text(State s, PoseStack pose, SubmitNodeCollector out, String t, float top, float high, float wide, int color) {
        float k = Math.min(high / 9, wide / Math.max(1, font.width(t)));
        pose.pushPose();
        pose.translate(0, top + (high - k * 9) / -2, .008F);
        pose.scale(k, -k, k);
        out.submitText(pose, -font.width(t) / 2F, 0, Component.literal(t).getVisualOrderText(), false, Font.DisplayMode.POLYGON_OFFSET, s.lightCoords, color, 0, 0);
        pose.popPose();
    }

    private static void quad(PoseStack.Pose p, VertexConsumer v, float x0, float y0, float x1, float y1, float z, int u0, int v0, int u1, int v1, int color, int light) {
        float[][] c = {{x0, y0, u0, v1}, {x1, y0, u1, v1}, {x1, y1, u1, v0}, {x0, y1, u0, v0}};
        for (float[] q : c) v.addVertex(p, q[0], q[1], z).setColor(color).setUv(q[2] / 64, q[3] / 64).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, 1);
    }

    private static void flat(PoseStack.Pose p, VertexConsumer v, float x0, float y0, float x1, float y1, float z, int color, int light) {
        float[][] c = {{x0, y0}, {x1, y0}, {x1, y1}, {x0, y1}};
        for (float[] q : c) v.addVertex(p, q[0], q[1], z).setColor(color).setLight(light);
    }
}
