package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.menu.BoardMenu;
import sk.realms.economy.net.BoardSnapshot;
import sk.realms.economy.net.MarketSnapshot;
import sk.realms.economy.world.MarketService;

/**
 * Mestská nástenka (zadarmo, Fáza 1): záložka <b>Cenník</b> – všetky tovary mestského trhu (mesto predá / kúpi, zmena za 7 dní),
 * po kliknutí na riadok graf strednej ceny; záložka <b>Sadzba CB</b> – základná sadzba, posledná zmena, inflácia košíka
 * a jedna veta, prečo (edukácia), s grafom indexu cien.
 */
public class BoardScreen extends AbstractContainerScreen<BoardMenu> {
    /** Skrátené texty sa hlásia do logu raz (kontrola screenshotov). */
    private static final java.util.Set<String> TRUNCATED = new java.util.HashSet<>();
    private static final Identifier BG = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "textures/gui/notice_board.png");
    private static final int W = 248;
    private static final int H = 210;
    private static final int ROW_Y = 31;
    private static final int ROW_H = 10;
    private static final int GRAPH_X0 = 12;
    private static final int GRAPH_X1 = 236;
    private static final int GRAPH_Y0 = 166;
    private static final int GRAPH_Y1 = 200;

    private Button pricesTab;
    private Button rateTab;
    private boolean rateOpen;
    private int selected;
    /** Strana cenníka, keď je tovarov viac ako riadkov. */
    private int page;

    public BoardScreen(BoardMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, W, H);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelY = 10_000;
    }

    @Override
    protected void init() {
        super.init();
        pricesTab = addRenderableWidget(Button.builder(Component.translatable("realms_economy.board.tab_prices"), b -> showRate(false))
                .bounds(leftPos + 128, topPos + 3, 56, 12).build());
        rateTab = addRenderableWidget(Button.builder(Component.translatable("realms_economy.board.tab_rate"), b -> showRate(true))
                .bounds(leftPos + 186, topPos + 3, 56, 12).build());
        showRate(rateOpen);
    }

    /** Prepne záložku (aj pre scenár screenshotov). */
    public void showRate(boolean rate) {
        rateOpen = rate;
        if (pricesTab != null) {
            pricesTab.active = rate;
            rateTab.active = !rate;
        }
    }

    /** Vyberie tovar pre graf (aj pre scenár screenshotov). */
    public void select(int index) {
        selected = Math.max(0, index);
        BoardSnapshot s = menu.snapshot();
        if (s != null) page = selected / MarketScreen.perPage(s.goods().size());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        BoardSnapshot s = menu.snapshot();
        if (!rateOpen && s != null) {
            int row = ((int) event.y() - topPos - ROW_Y + 1) / ROW_H;
            int rx = (int) event.x() - leftPos;
            int n = s.goods().size();
            if (rx >= 8 && rx <= 240 && event.y() >= topPos + ROW_Y - 1 && row >= 0 && row < MarketScreen.SLOTS) {
                if (n > MarketScreen.SLOTS && row == MarketScreen.SLOTS - 1) {
                    page = (page + 1) % MarketScreen.pages(n);
                    return true;
                }
                int index = rowGood(row, n);
                if (index >= 0) {
                    selected = index;
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BG, leftPos, topPos, 0.0F, 0.0F, W, H, 256, 256);
        BoardSnapshot s = menu.snapshot();
        if (s == null || rateOpen) return;
        int n = s.goods().size();
        for (int i = 0; i < MarketScreen.SLOTS; i++) {
            if (rowGood(i, n) < 0 && !(n > MarketScreen.SLOTS && i == MarketScreen.SLOTS - 1)) continue;
            int y = topPos + ROW_Y - 1 + i * ROW_H;
            if (rowGood(i, n) == selected) graphics.fill(leftPos + 8, y, leftPos + 240, y + ROW_H, 0xFFE8CF8C);
            else if (i % 2 == 0) graphics.fill(leftPos + 8, y, leftPos + 240, y + ROW_H, 0x22704020);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym) {
        BoardSnapshot s = menu.snapshot();
        graphics.text(font, title, titleLabelX, titleLabelY, MarketScreen.INK, false);
        if (s == null) {
            graphics.text(font, Component.translatable("realms_economy.counter.loading"), 12, 30, MarketScreen.INK_SOFT, false);
            return;
        }
        if (rateOpen) rate(graphics, s); else prices(graphics, s);
    }

    private void prices(GuiGraphicsExtractor graphics, BoardSnapshot s) {
        text(graphics, Component.translatable("realms_economy.board.day", s.day()), 12, 19, 100, MarketScreen.INK_SOFT);
        rightText(graphics, Component.translatable("realms_economy.board.col_sells").getString(), 140, 19, MarketScreen.INK_SOFT);
        rightText(graphics, Component.translatable("realms_economy.board.col_buys").getString(), 182, 19, MarketScreen.INK_SOFT);
        rightText(graphics, Component.translatable("realms_economy.board.col_change").getString(), 237, 19, MarketScreen.INK_SOFT);
        List<MarketSnapshot.Good> goods = s.goods();
        int n = goods.size();
        if (n > MarketScreen.SLOTS) {
            Component more = Component.translatable("realms_economy.board.more", Math.min(page, MarketScreen.pages(n) - 1) + 1, MarketScreen.pages(n));
            text(graphics, more, 12, ROW_Y + (MarketScreen.SLOTS - 1) * ROW_H, 224, MarketScreen.ACCENT);
        }
        for (int row = 0; row < MarketScreen.SLOTS; row++) {
            int i = rowGood(row, n);
            if (i < 0) continue;
            MarketSnapshot.Good g = goods.get(i);
            int y = ROW_Y + row * ROW_H;
            text(graphics, new ItemStack(MarketService.item(g.item())).getHoverName(), 12, y, 92, MarketScreen.INK);
            rightText(graphics, g.ask() > 0 ? MarketScreen.priceShort(g.ask()) : "–", 140, y, MarketScreen.INK);
            rightText(graphics, g.bid() > 0 ? MarketScreen.priceShort(g.bid()) : "–", 182, y, MarketScreen.INK);
            rightText(graphics, MarketScreen.changeText(g.change7()), 237, y,
                    g.change7() > 0 ? MarketScreen.RED : g.change7() < 0 ? MarketScreen.GREEN : MarketScreen.INK_SOFT);
        }
        int sel = Math.min(selected, goods.size() - 1);
        MarketSnapshot.Good g = goods.get(sel);
        text(graphics, Component.translatable("realms_economy.board.graph_good",
                new ItemStack(MarketService.item(g.item())).getHoverName(), MarketScreen.price(g.mid())), 12, 155, 224, MarketScreen.ACCENT);
        graph(graphics, sel < s.history().size() ? s.history().get(sel) : List.of(), 0xFF7A2A1E);
    }

    /** Poradie tovaru v riadku {@code row} aktuálnej strany, alebo -1. */
    private int rowGood(int row, int n) {
        int per = MarketScreen.perPage(n);
        if (row >= per) return -1;
        int index = Math.min(page, MarketScreen.pages(n) - 1) * per + row;
        return index < n ? index : -1;
    }

    private void rate(GuiGraphicsExtractor graphics, BoardSnapshot s) {
        text(graphics, Component.translatable("realms_economy.board.rate_title"), 12, 20, 224, MarketScreen.ACCENT);
        int change = s.rateBps() - s.previousRateBps();
        row(graphics, Component.translatable("realms_economy.board.rate"), CounterScreen.percent(s.rateBps()), 33, MarketScreen.INK);
        String changeText = s.rates().isEmpty() ? I18n.get("realms_economy.board.rate_first", s.periodDays())
                : change == 0 ? I18n.get("realms_economy.board.rate_same", s.rateDay())
                : I18n.get("realms_economy.board.rate_changed", (change > 0 ? "+" : "−") + CounterScreen.percent(Math.abs(change)), s.rateDay());
        row(graphics, Component.translatable("realms_economy.board.rate_change"), changeText, 44, change > 0 ? MarketScreen.RED : change < 0 ? MarketScreen.GREEN : MarketScreen.INK_SOFT);
        row(graphics, Component.translatable("realms_economy.board.inflation", s.periodDays()), MarketScreen.changeText(s.inflationBps()), 55,
                s.inflationBps() > s.targetBps() ? MarketScreen.RED : MarketScreen.GREEN);
        row(graphics, Component.translatable("realms_economy.board.target"), MarketScreen.changeText(s.targetBps()), 66, MarketScreen.INK_SOFT);
        int y = 82;
        for (FormattedCharSequence line : font.split(Component.translatable("realms_economy.board.rate_explain"), 224)) {
            graphics.text(font, line, 12, y, MarketScreen.INK_SOFT, false);
            y += 10;
        }
        text(graphics, Component.translatable("realms_economy.board.basket_title", s.basket().size()), 12, 155, 224, MarketScreen.ACCENT);
        graph(graphics, s.basket(), 0xFF2F4F7A);
    }

    /** Stĺpcový graf (relatívne k oknu): najvyššia a najnižšia hodnota sú popísané. */
    private void graph(GuiGraphicsExtractor graphics, List<Long> values, int color) {
        graphics.fill(GRAPH_X0, GRAPH_Y1, GRAPH_X1, GRAPH_Y1 + 1, MarketScreen.BRASS_DARK);
        if (values.isEmpty()) {
            graphics.text(font, Component.translatable("realms_economy.board.no_history"), GRAPH_X0 + 2, GRAPH_Y0 + 12, MarketScreen.INK_SOFT, false);
            return;
        }
        long min = values.stream().mapToLong(Long::longValue).min().orElse(0);
        long max = values.stream().mapToLong(Long::longValue).max().orElse(1);
        long lo = Math.max(0, min - Math.max(1, (max - min) / 4));
        long span = Math.max(1, max - lo);
        int n = values.size();
        int slot = Math.max(2, Math.min(16, (GRAPH_X1 - GRAPH_X0) / Math.max(1, n)));
        int bar = Math.max(1, slot - 2);
        int x = GRAPH_X1 - n * slot;
        for (int i = 0; i < n; i++) {
            int h = (int) Math.max(1, (values.get(i) - lo) * (GRAPH_Y1 - GRAPH_Y0) / span);
            int bx = x + i * slot;
            graphics.fill(bx, GRAPH_Y1 - h, bx + bar, GRAPH_Y1, i == n - 1 ? MarketScreen.BRASS : color);
        }
    }

    private void row(GuiGraphicsExtractor graphics, Component label, String value, int y, int valueColor) {
        int vw = font.width(value);
        text(graphics, label, 12, y, 236 - 12 - vw - 6, MarketScreen.INK_SOFT);
        graphics.text(font, value, 236 - vw, y, valueColor, false);
    }

    private void rightText(GuiGraphicsExtractor graphics, String text, int right, int y, int color) {
        graphics.text(font, text, right - font.width(text), y, color, false);
    }

    private void text(GuiGraphicsExtractor graphics, Component text, int x, int y, int maxWidth, int color) {
        String str = text.getString();
        if (font.width(str) > maxWidth) {
            if (TRUNCATED.add(str)) sk.realms.economy.RealmsEconomy.LOGGER.warn("[review] skrátený text: {}", str);
            str = font.plainSubstrByWidth(str, maxWidth - font.width("…")) + "…";
        }
        graphics.text(font, str, x, y, color, false);
    }
}
