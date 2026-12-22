package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.BoardMenu;
import sk.realms.economy.net.BoardSnapshot;
import sk.realms.economy.net.MarketSnapshot;
import sk.realms.economy.world.MarketService;

/**
 * Mestská nástenka v knihe REALMS (zadarmo, Fáza 1): stužka <b>Cenník</b> – vľavo všetky tovary mestského trhu
 * (mesto predá / kúpi, zmena za 7 dní), vpravo graf strednej ceny vybraného tovaru; stužka <b>Sadzba CB</b> – vľavo
 * sadzba, zmena, inflácia košíka a cieľ, vpravo vysvetlenie a graf indexu cien.
 */
public class BoardScreen extends FramedScreen<BoardMenu> {
    /** Riadkov cenníka na ľavej strane; pri viacerých tovaroch je posledný riadok prepínač strán. */
    private static final int ROWS = 13;
    private static final int ROW_H = 10;
    private static final int LIST_Y = Ui.TOP + 11;
    private static final int C_SELLS = Ui.LX0 + 106;
    private static final int C_BUYS = Ui.LX0 + 132;
    private static final int GRAPH_Y0 = 92;
    private static final int GRAPH_Y1 = 186;

    private int selected;
    private int page;

    public BoardScreen(BoardMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, false);
    }

    @Override
    protected Skin skin() {
        return Skin.BOARD;
    }

    @Override
    protected List<Component> tabs() {
        return List.of(Component.translatable("realms_economy.board.tab_prices"), Component.translatable("realms_economy.board.tab_rate"),
                Component.translatable("realms_economy.board.tab_exchange"));
    }

    @Override
    protected void initTab(int tab) {
    }

    /** Prepne záložku (aj pre scenár screenshotov). */
    public void showRate(boolean rate) {
        selectTab(rate ? 1 : 0);
    }

    /** Prepne na správy (scenár screenshotov). */
    public void showNews() {
        selectTab(2);
    }

    /** Vyberie tovar pre graf (aj pre scenár screenshotov). */
    public void select(int index) {
        selected = Math.max(0, index);
        BoardSnapshot s = menu.snapshot();
        if (s != null) page = selected / perPage(s.goods().size());
    }

    private static int perPage(int n) {
        return n <= ROWS ? ROWS : ROWS - 1;
    }

    private static int pages(int n) {
        return Math.max(1, (n + perPage(n) - 1) / perPage(n));
    }

    @Override
    protected List<Chip> chips() {
        BoardSnapshot s = menu.snapshot();
        if (s == null) return List.of();
        return List.of(new Chip(Component.translatable("realms_economy.board.day", s.day()), Ui.HEADER_TEXT));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        BoardSnapshot s = menu.snapshot();
        if (tab() == 0 && s != null) {
            int rx = (int) event.x() - leftPos;
            int ry = (int) event.y() - topPos - LIST_Y + 1;
            int row = ry / ROW_H;
            int n = s.goods().size();
            if (rx >= Ui.LX0 && rx <= Ui.LX1 && ry >= 0 && row < ROWS) {
                if (n > ROWS && row == ROWS - 1) {
                    page = (page + 1) % pages(n);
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
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        BoardSnapshot s = menu.snapshot();
        if (s == null || tab != 0) return;
        int n = s.goods().size();
        for (int i = 0; i < ROWS; i++) {
            boolean more = n > ROWS && i == ROWS - 1;
            if (rowGood(i, n) < 0 && !more) continue;
            int y = LIST_Y - 1 + i * ROW_H;
            if (!more && rowGood(i, n) == Math.min(selected, n - 1)) g.fill(Ui.LX0 - 2, y, Ui.LX1 + 2, y + ROW_H, Ui.ROW_SELECTED);
            else if (i % 2 == 0) g.fill(Ui.LX0 - 2, y, Ui.LX1 + 2, y + ROW_H, 0x14704020);
        }
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        BoardSnapshot s = menu.snapshot();
        if (s == null) {
            Ui.text(g, font, Component.translatable("realms_economy.counter.loading"), Ui.LX0, Ui.TOP, Ui.PAGE_W, Ui.INK_SOFT);
            return;
        }
        switch (tab) {
            case 1 -> rate(g, s);
            case 2 -> news(g, s);
            default -> prices(g, s);
        }
    }

    private void prices(GuiGraphicsExtractor g, BoardSnapshot s) {
        Ui.label(g, font, Component.translatable("realms_economy.board.col_good"), Ui.LX0, Ui.TOP, 70, Ui.INK_SOFT);
        Ui.labelRight(g, font, I18n.get("realms_economy.board.col_sells"), C_SELLS, Ui.TOP, Ui.INK_SOFT);
        Ui.labelRight(g, font, I18n.get("realms_economy.board.col_buys"), C_BUYS, Ui.TOP, Ui.INK_SOFT);
        Ui.labelRight(g, font, I18n.get("realms_economy.board.col_change"), Ui.LX1, Ui.TOP, Ui.INK_SOFT);
        List<MarketSnapshot.Good> goods = s.goods();
        int n = goods.size();
        if (n == 0) return;
        for (int row = 0; row < ROWS; row++) {
            int y = LIST_Y + row * ROW_H;
            if (n > ROWS && row == ROWS - 1) {
                Ui.text(g, font, Component.translatable("realms_economy.board.more", Math.min(page, pages(n) - 1) + 1, pages(n)),
                        Ui.LX0, y, Ui.PAGE_W, Ui.STAMP);
                continue;
            }
            int i = rowGood(row, n);
            if (i < 0) continue;
            MarketSnapshot.Good good = goods.get(i);
            Ui.text(g, font, new ItemStack(MarketService.item(good.item())).getHoverName(), Ui.LX0, y, 84, Ui.INK);
            Ui.textRight(g, font, good.ask() > 0 ? MarketScreen.priceShort(good.ask()) : "–", C_SELLS, y, Ui.INK);
            Ui.textRight(g, font, good.bid() > 0 ? MarketScreen.priceShort(good.bid()) : "–", C_BUYS, y, Ui.INK);
            Ui.textRight(g, font, MarketScreen.changeText(Math.abs(good.change7()) >= 1_000 ? Math.round(good.change7() / 100F) * 100 : good.change7()), Ui.LX1, y,
                    good.change7() > 0 ? Ui.RED : good.change7() < 0 ? Ui.GREEN : Ui.INK_SOFT);
        }
        // Pravá strana: vybraný tovar a graf.
        int sel = Math.min(selected, n - 1);
        MarketSnapshot.Good good = goods.get(sel);
        int rw = Ui.RX1 - Ui.RX0;
        Ui.label(g, font, Component.translatable("realms_economy.board.graph_label"), Ui.RX0, Ui.RTOP, rw, Ui.INK_SOFT);
        Ui.title(g, font, new ItemStack(MarketService.item(good.item())).getHoverName(), Ui.RX0, Ui.RTOP + 10, rw, Ui.INK);
        Ui.big(g, font, MarketScreen.price(good.mid()), Ui.RX0, Ui.RTOP + 30, rw, Ui.INK);
        Ui.text(g, font, Component.translatable("realms_economy.board.change_line", MarketScreen.changeText(good.change7())),
                Ui.RX0, Ui.RTOP + 54, rw, good.change7() > 0 ? Ui.RED : good.change7() < 0 ? Ui.GREEN : Ui.INK_SOFT);
        graph(g, sel < s.history().size() ? s.history().get(sel) : List.of(), Ui.STAMP);
        Ui.wrap(g, font, Component.translatable("realms_economy.board.click_hint"), Ui.RX0, 192, rw, Ui.INK_SOFT, 2);
    }

    /** Správy z burzy: najnovšie vľavo hore, najviac osem. */
    private void news(GuiGraphicsExtractor g, BoardSnapshot s) {
        if (s.news().isEmpty()) Ui.wrap(g, font, Component.translatable("realms_economy.board.news.none"), Ui.LX0, Ui.TOP, Ui.PAGE_W, Ui.INK_SOFT, 4);
        for (int i = 0; i < Math.min(8, s.news().size()); i++) {
            BoardSnapshot.News n = s.news().get(i);
            int x = i < 4 ? Ui.LX0 : Ui.RX0;
            int y = i < 4 ? Ui.TOP + i * 42 : Ui.RTOP + (i - 4) * 42;
            String key = "realms_economy.board.news." + n.type();
            Component subject = Component.translatable(n.subject());
            if (n.type().equals("exchange_hint")) {
                key += (n.amount() > 0 ? ".up." : ".down.") + n.variant();
                subject = Component.translatable("realms_economy.npc.sector." + n.subject());
            }
            if (n.type().startsWith("market_")) key += "." + n.subject();
            Ui.label(g, font, Component.translatable("realms_economy.board.day", n.day()), x, y, Ui.PAGE_W, Ui.INK_SOFT);
            Ui.wrap(g, font, Component.translatable(key, subject, CounterScreen.money(n.amount())), x, y + 10, Ui.PAGE_W,
                    n.type().equals("exchange_crisis") ? Ui.RED : n.type().equals("exchange_boom") ? Ui.GREEN : Ui.INK, 2);
        }
    }

    /** Poradie tovaru v riadku {@code row} aktuálnej strany, alebo -1. */
    private int rowGood(int row, int n) {
        int per = perPage(n);
        if (row >= per) return -1;
        int index = Math.min(page, pages(n) - 1) * per + row;
        return index < n ? index : -1;
    }

    private void rate(GuiGraphicsExtractor g, BoardSnapshot s) {
        int lw = Ui.PAGE_W;
        int rw = Ui.RX1 - Ui.RX0;
        int change = s.rateBps() - s.previousRateBps();
        Ui.label(g, font, Component.translatable("realms_economy.board.rate"), Ui.LX0, Ui.TOP, lw, Ui.INK_SOFT);
        Ui.big(g, font, CounterScreen.percent(s.rateBps()), Ui.LX0, Ui.TOP + 10, lw, Ui.INK);
        String changeText = s.rates().isEmpty() ? I18n.get("realms_economy.board.rate_first", s.periodDays())
                : change == 0 ? I18n.get("realms_economy.board.rate_same", s.rateDay())
                : I18n.get("realms_economy.board.rate_changed", (change > 0 ? "+" : "−") + CounterScreen.percent(Math.abs(change)), s.rateDay());
        Ui.label(g, font, Component.translatable("realms_economy.board.rate_change"), Ui.LX0, 96, lw, Ui.INK_SOFT);
        Ui.wrap(g, font, Component.literal(changeText), Ui.LX0, 106, lw,
                change > 0 ? Ui.RED : change < 0 ? Ui.GREEN : Ui.INK, 2);
        Ui.rule(g, Ui.LX0, Ui.LX1, 132);
        row(g, Component.translatable("realms_economy.board.inflation", s.periodDays()), MarketScreen.changeText(s.inflationBps()), 138,
                s.inflationBps() > s.targetBps() ? Ui.RED : Ui.GREEN);
        row(g, Component.translatable("realms_economy.board.target"), MarketScreen.changeText(s.targetBps()), 138 + Ui.LINE + 2, Ui.INK_SOFT);

        Ui.label(g, font, Component.translatable("realms_economy.board.rate_title"), Ui.RX0, Ui.RTOP, rw, Ui.INK_SOFT);
        Ui.wrap(g, font, Component.translatable("realms_economy.board.rate_explain"), Ui.RX0, Ui.RTOP + 11, rw, Ui.INK, 5);
        Ui.label(g, font, Component.translatable("realms_economy.board.basket_title", s.basket().size()), Ui.RX0, GRAPH_Y0 - 12, rw, Ui.INK_SOFT);
        graph(g, s.basket(), 0xFF2B3F5C);
    }

    /** Čiarový graf na pravej strane (jednotný graf rámca). */
    private void graph(GuiGraphicsExtractor g, List<Long> values, int color) {
        if (values.isEmpty()) {
            Ui.rule(g, Ui.RX0, Ui.RX1, GRAPH_Y1);
            Ui.text(g, font, Component.translatable("realms_economy.board.no_history"), Ui.RX0 + 2, GRAPH_Y1 - 14, Ui.RX1 - Ui.RX0, Ui.INK_SOFT);
            return;
        }
        Ui.lineChart(g, values, Ui.RX0, GRAPH_Y0, Ui.RX1, GRAPH_Y1, color, false);
    }

    private void row(GuiGraphicsExtractor g, Component label, String value, int y, int valueColor) {
        int vw = Ui.width(font, value, Ui.BOLD);
        Ui.text(g, font, label, Ui.LX0, y, Ui.PAGE_W - vw - 6, Ui.INK_SOFT);
        Ui.boldRight(g, font, value, Ui.LX1, y, valueColor);
    }
}
