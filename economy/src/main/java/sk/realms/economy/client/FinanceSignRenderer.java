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
import sk.realms.economy.content.FinanceWallBlock;
import sk.realms.economy.finance.TradeBook;
import sk.realms.economy.world.FinanceWorld;

/**
 * Nápisy na blokoch míľnika 2: krieda na tabuli obchodnej stanice, mestá na smerovníku, mená dcér na erboch stromu a „ŠKODA“
 * na značke poisťovne. Súradnice sú v pixeloch bloku, stred x = 0, z = predok nápisu voči stredu (kladné je k hráčovi).
 */
public class FinanceSignRenderer implements BlockEntityRenderer<FinanceBlockEntity, FinanceSignRenderer.State> {
    private static final float LEFT = -18.5F, RIGHT = 18.5F, TOP = 21.5F, ROW = 4.1F, TEXT = 0.2F, TITLE = 0.4F;
    private static final int CHALK = 0xFFE8ECE4, GOLD = 0xFFF2D27A, WARN = 0xFFF07C68;

    private final Font font;

    public FinanceSignRenderer(BlockEntityRendererProvider.Context context) { font = context.font(); }

    /** {@code align}: 0 vľavo, 1 v strede, 2 vpravo. */
    private record Line(String text, float x, float y, float z, float scale, int color, int align) {
    }

    /** Nápis zmenšený tak, aby sa zmestil do šírky. */
    private Line centred(String text, float x, float y, float z, float width, float max, int color) {
        return new Line(text, x, y, z, Math.min(max, width / Math.max(1, font.width(text))), color, 1);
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
        state.lines = switch (be.getBlockState().getBlock()) {
            case FinancePanel.TradeBoard b -> compose(FinanceWorld.BoardData.parse(be.text()));
            case FinancePanel.Signpost b -> signpost();
            case FinancePanel.Tree b -> shields(be.text());
            case FinanceWallBlock.Plaque b when be.getBlockState().getValue(FinanceWallBlock.Plaque.STATE) == 1 ->
                    List.of(centred(I18n.get("realms_economy.plaque.damage"), 0, PLAQUE_Y, PLAQUE_Z, 15F, 0.42F, 0xFFFFFFFF));
            default -> List.of();
        };
        if (!state.lines.isEmpty()) state.facing = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
    }

    /** Obe strany smerovníka: meno mesta a dni cesty. */
    private List<Line> signpost() {
        List<Line> out = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            TradeBook.City c = TradeBook.City.values()[i];
            String text = I18n.get(c.translationKey()) + " · " + FinanceScreen.days(c.days);
            for (float z : new float[]{3.56F, -1.56F}) out.add(centred(text, (i == 0 ? 2F : -2F) * Math.signum(z), i == 0 ? 21.5F : 11.5F, z, 31F, 0.4F, 0xFF2A1808));
        }
        return out;
    }

    /** Stredy erbov v modeli stromu (tools/art/finance_models.py, BRANCH) voči časti s údajmi; model má predok na sever, preto je x zrkadlené. */
    private static final float[][] SHIELD = {{17, 11}, {-17, 11}, {18, 28}, {-18, 28}, {32, -1}, {-32, -1}, {32, 19}, {-32, 19}};

    private List<Line> shields(String json) {
        if (json.isEmpty()) return List.of();
        String[] names = GSON.fromJson(json, String[].class);
        List<Line> out = new ArrayList<>();
        for (int i = 0; i < Math.min(names.length, SHIELD.length); i++) {
            String[] words = I18n.get(names[i]).split(" ", 2); // dlhé meno na dva riadky
            boolean two = words.length == 2 && font.width(words[0] + words[1]) > 48;
            if (!two) out.add(centred(I18n.get(names[i]), SHIELD[i][0], SHIELD[i][1], 12.9F, 13F, 0.36F, 0xFFFFF1C8));
            else for (int k = 0; k < 2; k++) out.add(centred(words[k], SHIELD[i][0], SHIELD[i][1] + 1.7F - k * 3.4F, 12.9F, 13F, 0.36F, 0xFFFFF1C8));
        }
        return out;
    }

    /** Najbližší voz veľkým písmom, ostatné v riadkoch pod ním. */
    private List<Line> compose(FinanceWorld.BoardData d) {
        List<Line> out = new ArrayList<>();
        float y = TOP;
        if (d.rows.isEmpty()) {
            out.add(new Line(I18n.get("realms_economy.trade.board.title"), LEFT, TOP, FRONT, TITLE, GOLD, 0));
            String empty = I18n.get("realms_economy.trade.board.empty");
            out.add(new Line(empty, LEFT, TOP - 6.5F, FRONT, Math.min(TITLE, (RIGHT - LEFT) / font.width(empty)), CHALK, 0));
        } else {
            FinanceWorld.BoardData.Row n = d.rows.getFirst();
            String head = I18n.get("realms_economy.trade.board." + (n.export() ? "arrives_there" : "arrives_here"), FinanceScreen.in(n.days())).toUpperCase(java.util.Locale.ROOT);
            out.add(new Line(head, LEFT, y, FRONT, Math.min(TITLE, (RIGHT - LEFT) / font.width(head)), GOLD, 0));
            String what = FinanceScreen.item(n.good()) + " " + n.units() + " " + I18n.get("realms_economy.tradeui.pieces") + (n.export() ? " » " + I18n.get("realms_economy.tradeui.short." + n.city()) : "");
            out.add(new Line(what, LEFT, y - 5.2F, FRONT, Math.min(TITLE, (RIGHT - LEFT) / font.width(what)), CHALK, 0));
            y -= 11.2F;
        }
        for (FinanceWorld.BoardData.Row r : d.rows.stream().skip(1).limit(d.storms.isEmpty() ? 5 : 4).toList()) {
            String when = FinanceScreen.in(r.days());
            String what = FinanceScreen.item(r.good()) + " " + r.units() + (r.export() ? " » " : " « ") + I18n.get("realms_economy.tradeui.short." + r.city());
            out.add(new Line(font.plainSubstrByWidth(what, (int) ((RIGHT - LEFT) / TEXT) - font.width(when) - 6), LEFT, y, FRONT, TEXT, CHALK, 0));
            out.add(new Line(when, RIGHT, y, FRONT, TEXT, r.days() <= 1 ? GOLD : CHALK, 2));
            y -= ROW;
        }
        for (int c : d.storms) out.add(new Line(I18n.get("realms_economy.trade.board.storm", I18n.get(TradeBook.City.values()[c].translationKey())), LEFT, -4.5F + c * 3.4F, FRONT, TEXT, WARN, 0));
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
            pose.translate(l.x, l.y, l.z);
            if (l.z < -1.5F && l.z > -1.6F) pose.mulPose(Axis.YP.rotationDegrees(180)); // zadná strana smerovníka
            pose.scale(l.scale, -l.scale, l.scale);
            out.submitText(pose, -font.width(l.text) * l.align / 2F, -3.5F, Component.literal(l.text).getVisualOrderText(), false, Font.DisplayMode.POLYGON_OFFSET,
                    state.lightCoords, l.color, 0, 0);
            pose.popPose();
        }
        pose.popPose();
    }

    /** Predok bridlice voči stredu bloku (zhodný s modelom {@code trade_board}). */
    private static final float FRONT = -4.92F;
    /** Červený pás značky poisťovne. */
    private static final float PLAQUE_Y = 9.8F, PLAQUE_Z = -3.4F;
    private static final com.google.gson.Gson GSON = new com.google.gson.Gson();

    @Override
    public AABB getRenderBoundingBox(FinanceBlockEntity be) { return new AABB(be.getBlockPos()).inflate(3, 3, 3); }
}
