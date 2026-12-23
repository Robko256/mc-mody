package sk.realms.civilization.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.content.SiteBoardBlockEntity;
import sk.realms.civilization.core.Material;

/** Text na tabuli stavby: čo sa stavia, hotové %, stav a čo chýba v sklade. */
public class SiteBoardRenderer implements BlockEntityRenderer<SiteBoardBlockEntity, SiteBoardRenderer.State> {
    /** Papier v modeli (tools/art/civ/bloky_c2.py): šírka 22, výška 14 pixelov, spodok 9, predok 9,1. */
    private static final float WIDTH = 20.5F / 16F, TOP = 22.6F / 16F, FRONT = 1.75F / 16F;
    private static final int INK = 0xFF2A1D10, RED = 0xFF9B2C1F, GREEN = 0xFF2F5D2A;

    private final Font font;

    public SiteBoardRenderer(BlockEntityRendererProvider.Context context) { font = context.font(); }

    private record Line(String text, int color, float height) {
    }

    public static class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        List<Line> lines = List.of();
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(SiteBoardBlockEntity be, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, camera, breakProgress);
        state.facing = be.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        state.lines = new ArrayList<>();
        if (be.name().isEmpty()) return;
        state.lines.add(new Line(I18n.get(be.name()) + " · " + be.percent() + " %", INK, 3.2F));
        List<int[]> missing = be.missing();
        state.lines.add(new Line(I18n.get(be.status()), missing.isEmpty() ? GREEN : RED, 2.4F));
        for (int i = 0; i < Math.min(3, missing.size()); i++) {
            state.lines.add(new Line(I18n.get("realms_civilization.board.missing", missing.get(i)[1], I18n.get(Material.values()[missing.get(i)[0]].translationKey())), INK, 2.1F));
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot()));
        float y = TOP;
        for (Line l : state.lines) {
            float h = l.height / 16F, scale = Math.min(h / 9F, WIDTH / Math.max(1, font.width(l.text)));
            pose.pushPose();
            pose.translate(0, y, FRONT);
            pose.scale(scale, -scale, scale);
            out.submitText(pose, -font.width(l.text) / 2F, 0, Component.literal(l.text).getVisualOrderText(), false, Font.DisplayMode.POLYGON_OFFSET, state.lightCoords, l.color, 0, 0);
            pose.popPose();
            y -= h + 0.4F / 16F;
        }
        pose.popPose();
    }
}
