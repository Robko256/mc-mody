package sk.realms.economy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.ExchangeBlock;
import sk.realms.economy.content.ExchangeBlockEntity;
import sk.realms.economy.world.InvestService.BoardData;

import java.util.ArrayList;
import java.util.List;

/**
 * Píše na bridlicu kurzovej tabule živé údaje: vľavo firmy s cenou a dennou zmenou, vpravo vývoj indexu a nálada
 * trhu. V kríze celá bridlica sčervenie, v rozmachu zozelenie. Súradnice sú v pixeloch bloku, stred tabule má x = 0.
 */
public class ExchangeBoardRenderer implements BlockEntityRenderer<ExchangeBlockEntity, ExchangeBoardRenderer.State> {
    /** Bridlica: x −36..36, y −8..26 voči spodku stredného bloku; jej predok je 4 px za stredom bloku. */
    private static final float LEFT = -34.5F, TABLE_RIGHT = 14.5F, CHART_LEFT = 18F, RIGHT = 34.5F, TOP = 24.5F, BOTTOM = -6.5F, FRONT = -4F + 0.06F;
    private static final float ROW = 3.15F, LINE = 0.22F, TEXT = 0.285F, TITLE = 0.42F;
    private static final int ROWS = 8, PAGE_TICKS = 160;
    private static final int CHALK = 0xFFE8ECE4, DIM = 0xFF9AA8AA, UP = 0xFF7CDC80, DOWN = 0xFFF07C68;

    private final Font font;

    public ExchangeBoardRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
    }

    /** Text so zarovnaním: {@code align} 0 vľavo, 1 vpravo. */
    private record Line(String text, float x, float y, float scale, int color, int align) {
    }

    /** Štvoruholník; body idú proti smeru hodinových ručičiek od ľavého dolného. */
    private record Quad(float ax, float ay, float bx, float by, float cx, float cy, float dx, float dy, int color) {
        static Quad rect(float x0, float y0, float x1, float y1, int color) { return new Quad(x0, y0, x1, y0, x1, y1, x0, y1, color); }

        /** Čiara rovnakej hrúbky v každom sklone. */
        static Quad line(float x0, float y0, float x1, float y1, int color) {
            float len = Math.max(0.001F, (float) Math.hypot(x1 - x0, y1 - y0));
            float nx = -(y1 - y0) / len * LINE, ny = (x1 - x0) / len * LINE;
            return new Quad(x0 - nx, y0 - ny, x1 - nx, y1 - ny, x1 + nx, y1 + ny, x0 + nx, y0 + ny, color);
        }
    }

    public static class State extends BlockEntityRenderState {
        Direction facing = Direction.NORTH;
        List<Line> lines = List.of();
        List<Quad> quads = List.of();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ExchangeBlockEntity board, State state, float partialTicks, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(board, state, partialTicks, camera, breakProgress);
        state.facing = board.getBlockState().getValue(ExchangeBlock.FACING);
        long time = board.getLevel() == null ? 0 : board.getLevel().getGameTime();
        List<Line> lines = new ArrayList<>();
        List<Quad> quads = new ArrayList<>();
        compose(board.data(), time, lines, quads);
        state.lines = lines;
        state.quads = quads;
    }

    private void compose(BoardData d, long time, List<Line> lines, List<Quad> quads) {
        quads.add(Quad.rect(-36, -8, 36, 26, d.mood < 0 ? 0xFF4A1A1C : d.mood > 0 ? 0xFF1C3F2A : 0xFF262E34));
        quads.add(Quad.rect(LEFT, TOP - 5.4F, RIGHT, TOP - 5.1F, 0xFFC79A3A));
        lines.add(new Line(I18n.get("realms_economy.exchange.board.title"), LEFT, TOP - 2.2F, TITLE, 0xFFF2D27A, 0));
        long today = d.index.isEmpty() ? 0 : d.index.getLast();
        if (!d.index.isEmpty()) lines.add(new Line(MarketScreen.changeText(today), RIGHT, TOP - 2.2F, TITLE, color(today), 1));
        if (d.rows.isEmpty()) {
            lines.add(new Line(I18n.get("realms_economy.exchange.board.empty"), LEFT, TOP - 8.5F, TEXT, DIM, 0));
            return;
        }
        int pages = (d.rows.size() + ROWS - 1) / ROWS;
        int from = (int) (time / PAGE_TICKS % pages) * ROWS;
        for (int i = 0; i < ROWS && from + i < d.rows.size(); i++) {
            BoardData.Row r = d.rows.get(from + i);
            float y = TOP - 7.1F - i * ROW;
            if (i % 2 == 1) quads.add(Quad.rect(LEFT - 0.5F, y - ROW / 2, TABLE_RIGHT + 0.5F, y + ROW / 2, 0x18FFFFFF));
            String price = r.price() == 0 ? "–" : ExchangeScreen.price(r.price());
            lines.add(new Line(font.plainSubstrByWidth(I18n.get(r.name()), 86), LEFT, y, TEXT, CHALK, 0));
            lines.add(new Line(price, TABLE_RIGHT - 13.6F, y, TEXT, CHALK, 1));
            if (r.price() > 0) lines.add(new Line(MarketScreen.changeText(r.day()), TABLE_RIGHT, y, TEXT, color(r.day()), 1));
        }
        chart(d.index, lines, quads);
        if (d.mood != 0) {
            lines.add(new Line(I18n.get("realms_economy.exchange.board." + (d.mood < 0 ? "crisis" : "boom")), CHART_LEFT, BOTTOM + 4F, TITLE,
                    d.mood < 0 ? DOWN : UP, 0));
        }
    }

    /** Vývoj celej burzy: súčet denných zmien indexu ako lomená čiara. */
    private static void chart(List<Long> index, List<Line> lines, List<Quad> quads) {
        float top = TOP - 9.5F, bottom = BOTTOM + 7.5F;
        lines.add(new Line(I18n.get("realms_economy.exchange.board.index"), CHART_LEFT, TOP - 7.1F, TEXT, DIM, 0));
        for (int i = 0; i <= 3; i++) {
            float y = bottom + (top - bottom) * i / 3;
            quads.add(Quad.rect(CHART_LEFT, y, RIGHT, y + 0.12F, 0x30FFFFFF));
        }
        if (index.size() < 2) return;
        double[] v = new double[index.size() + 1];
        double min = 0, max = 0;
        for (int i = 0; i < index.size(); i++) {
            v[i + 1] = v[i] + index.get(i);
            min = Math.min(min, v[i + 1]);
            max = Math.max(max, v[i + 1]);
        }
        double span = Math.max(100, max - min);
        float step = (RIGHT - CHART_LEFT) / (v.length - 1);
        for (int i = 1; i < v.length; i++) {
            float y0 = (float) (bottom + (v[i - 1] - min) / span * (top - bottom));
            float y1 = (float) (bottom + (v[i] - min) / span * (top - bottom));
            float x0 = CHART_LEFT + (i - 1) * step;
            quads.add(Quad.line(x0, y0, x0 + step, y1, v[i] >= v[i - 1] ? UP : DOWN));
        }
    }

    private static int color(long bps) { return bps > 0 ? UP : bps < 0 ? DOWN : DIM; }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot()));
        pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
        List<Quad> quads = state.quads;
        int light = state.lightCoords;
        out.submitCustomGeometry(pose, RenderTypes.textBackground(), (p, buffer) -> {
            // Každá ďalšia vrstva je o kúsok bližšie k hráčovi, aby sa plochy neprekrývali v jednej rovine.
            for (int i = 0; i < quads.size(); i++) quad(p, buffer, quads.get(i), FRONT + (i == 0 ? 0 : 0.04F), light);
        });
        for (Line l : state.lines) {
            pose.pushPose();
            pose.translate(l.x, l.y, FRONT + 0.08F);
            pose.scale(l.scale, -l.scale, l.scale);
            float x = l.align == 1 ? -font.width(l.text) : 0;
            out.submitText(pose, x, -3.5F, Component.literal(l.text).getVisualOrderText(), false, Font.DisplayMode.POLYGON_OFFSET, light, l.color, 0, 0);
            pose.popPose();
        }
        pose.popPose();
    }

    private static void quad(PoseStack.Pose p, VertexConsumer buffer, Quad q, float z, int light) {
        buffer.addVertex(p, q.ax, q.ay, z).setColor(q.color).setLight(light);
        buffer.addVertex(p, q.bx, q.by, z).setColor(q.color).setLight(light);
        buffer.addVertex(p, q.cx, q.cy, z).setColor(q.color).setLight(light);
        buffer.addVertex(p, q.dx, q.dy, z).setColor(q.color).setLight(light);
    }

    @Override
    public AABB getRenderBoundingBox(ExchangeBlockEntity board) {
        return new AABB(board.getBlockPos()).inflate(2, 1, 2);
    }
}
