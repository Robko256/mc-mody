package sk.realms.economy.client;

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
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.FinanceBlockEntity;
import sk.realms.economy.content.FinancePanel;
import sk.realms.economy.finance.TradeBook;
import sk.realms.economy.world.FinanceWorld;

/** Píše kriedou na tabuľu obchodnej stanice najbližšie príchody a odchody vozov. Súradnice sú v pixeloch bloku, stred x = 0. */
public class TradeBoardRenderer implements BlockEntityRenderer<FinanceBlockEntity, TradeBoardRenderer.State> {
    private static final float LEFT = -18.5F, RIGHT = 18.5F, TOP = 21.5F, ROW = 4.1F, TEXT = 0.27F, TITLE = 0.4F;
    private static final int CHALK = 0xFFE8ECE4, DIM = 0xFF9AA8AA, GOLD = 0xFFF2D27A, WARN = 0xFFF07C68;

    private final Font font;

    public TradeBoardRenderer(BlockEntityRendererProvider.Context context) { font = context.font(); }

    private record Line(String text, float x, float y, float scale, int color, boolean right) {
    }

    public static class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        List<Line> lines = List.of();
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(FinanceBlockEntity be, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTicks, camera, breakProgress);
        state.lines = be.getBlockState().getBlock() instanceof FinancePanel.TradeBoard ? compose(FinanceWorld.BoardData.parse(be.text())) : List.of();
        if (!state.lines.isEmpty()) state.facing = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
    }

    private List<Line> compose(FinanceWorld.BoardData d) {
        List<Line> out = new ArrayList<>();
        out.add(new Line(I18n.get("realms_economy.trade.board.title"), LEFT, TOP, TITLE, GOLD, false));
        float y = TOP - 5.6F;
        for (FinanceWorld.BoardData.Row r : d.rows) {
            String when = FinanceScreen.in(r.days());
            String what = FinanceScreen.item(r.good()) + " " + r.units() + (r.export() ? " » " : " « ") + I18n.get("realms_economy.tradeui.short." + r.city());
            out.add(new Line(font.plainSubstrByWidth(what, (int) ((RIGHT - LEFT) / TEXT) - font.width(when) - 6), LEFT, y, TEXT, CHALK, false));
            out.add(new Line(when, RIGHT, y, TEXT, r.days() <= 1 ? GOLD : CHALK, true));
            y -= ROW;
        }
        if (d.rows.isEmpty()) out.add(new Line(I18n.get("realms_economy.trade.board.empty"), LEFT, y, TEXT, DIM, false));
        for (int c : d.storms) out.add(new Line(I18n.get("realms_economy.trade.board.storm", I18n.get(TradeBook.City.values()[c].translationKey())), LEFT, -4.5F + c * 3.4F, TEXT, WARN, false));
        return out;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        if (state.lines.isEmpty()) return;
        pose.pushPose();
        pose.translate(0.5F, 0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot()));
        pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
        for (Line l : state.lines) {
            pose.pushPose();
            pose.translate(l.x, l.y, FRONT);
            pose.scale(l.scale, -l.scale, l.scale);
            out.submitText(pose, l.right ? -font.width(l.text) : 0, -3.5F, Component.literal(l.text).getVisualOrderText(), false, Font.DisplayMode.POLYGON_OFFSET,
                    state.lightCoords, l.color, 0, 0);
            pose.popPose();
        }
        pose.popPose();
    }

    /** Predok bridlice voči stredu bloku (zhodný s modelom {@code trade_board}). */
    private static final float FRONT = -2.4F;

    @Override
    public AABB getRenderBoundingBox(FinanceBlockEntity be) { return new AABB(be.getBlockPos()).inflate(2, 1, 2); }
}
