package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.MarketMenu;
import sk.realms.economy.net.MarketRequest;
import sk.realms.economy.net.MarketSnapshot;
import sk.realms.economy.world.MarketService;

/**
 * Trhovisko (trhový stánok) v knihe REALMS. Stužka <b>Obchod</b>: vľavo mriežka tovarov, ceny mesta, zásoba,
 * ponuky hráčov a sklad; vpravo množstvo a cena za kus, štyri obchody a inventár. Stužka <b>Moje objednávky</b>:
 * vľavo zoznam so zrušením, vpravo poplatok a lehota. Ceny prichádzajú zo servera ({@link MarketSnapshot}).
 */
public class MarketScreen extends FramedScreen<MarketMenu> {
    /** Miest v mriežke tovarov (9 × 2); pri viac tovaroch je posledné miesto prepínač strán. */
    static final int SLOTS = 18;
    private static final int GRID_COLS = 9;
    private static final int GRID_X = Ui.LX0 - 1;
    private static final int GRID_Y = Ui.TOP;
    private static final int CELL = 19;
    private static final int ROWS = 10;
    private static final int ROW_H = 14;
    private static final int LIST_Y = Ui.TOP + 3;
    private static final int TRADE_W = 86;

    private final UiButton[] goodButtons = new UiButton[SLOTS];
    /** Strana mriežky tovarov; -1 = ešte nenastavená (nastaví sa podľa vybraného tovaru). */
    private int page = -1;
    private UiButton collectButton;
    private UiButton buyButton;
    private UiButton sellButton;
    private UiButton orderBuyButton;
    private UiButton orderSellButton;
    private EditBox unitsBox;
    private EditBox priceBox;
    private String oldUnits = "16";
    private String oldPrice = "";
    private final UiButton[] cancelButtons = new UiButton[ROWS];

    public MarketScreen(MarketMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, true);
    }

    @Override
    protected Skin skin() {
        return Skin.MARKET;
    }

    @Override
    protected List<Component> tabs() {
        return List.of(Component.translatable("realms_economy.market.tab_trade"), Component.translatable("realms_economy.market.tab_orders"),
                Component.translatable("realms_economy.market.tab_forward"));
    }

    @Override
    protected boolean showsInventory(int tab) {
        return true;
    }

    /** Dodávky vopred majú vlastné okno; záložka ho len otvorí. */
    @Override
    public void selectTab(int index) {
        if (index == 2) click(MarketMenu.BUTTON_FORWARD);
        else super.selectTab(index);
    }

    @Override
    protected void beforeTabChange(int from, int to) {
        saveValues();
    }

    private void saveValues() {
        if (unitsBox != null) oldUnits = unitsBox.getValue();
        if (priceBox != null) oldPrice = priceBox.getValue();
    }

    @Override
    protected void initTab(int tab) {
        unitsBox = null;
        priceBox = null;
        java.util.Arrays.fill(goodButtons, null);
        java.util.Arrays.fill(cancelButtons, null);
        collectButton = buyButton = sellButton = orderBuyButton = orderSellButton = null;
        if (tab == 0) initTrade(); else initOrders();
        refreshButtons();
    }

    private void initTrade() {
        for (int i = 0; i < SLOTS; i++) {
            final int slot = i;
            goodButtons[i] = button(GRID_X + (i % GRID_COLS) * CELL, GRID_Y + (i / GRID_COLS) * CELL, 18, 18, Component.empty(),
                    UiButton.Kind.SECONDARY, () -> clickSlot(slot));
        }
        collectButton = button(Ui.LX0, Ui.ACTION_Y, Ui.PAGE_W, Ui.ACTION_H, Component.translatable("realms_economy.market.collect"),
                UiButton.Kind.SECONDARY, () -> click(MarketMenu.BUTTON_COLLECT));
        unitsBox = addRenderableWidget(new EditBox(font, gx(Ui.RX0), gy(Ui.RTOP + 10), 60, 14, Component.translatable("realms_economy.market.units")));
        unitsBox.setMaxLength(4);
        unitsBox.setFilter(s -> s.isEmpty() || s.chars().allMatch(Character::isDigit));
        unitsBox.setValue(oldUnits.isEmpty() ? "16" : oldUnits);
        priceBox = addRenderableWidget(new EditBox(font, gx(Ui.RX0 + 90), gy(Ui.RTOP + 10), 86, 14, Component.translatable("realms_economy.market.price_field")));
        priceBox.setMaxLength(9);
        priceBox.setFilter(MarketScreen::validPriceText);
        priceBox.setValue(oldPrice);
        int y = Ui.RTOP + 32;
        buyButton = button(Ui.RX0, y, TRADE_W, 16, Component.translatable("realms_economy.market.buy"), UiButton.Kind.PRIMARY, () -> send(MarketRequest.BUY));
        sellButton = button(Ui.RX1 - TRADE_W, y, TRADE_W, 16, Component.translatable("realms_economy.market.sell"), UiButton.Kind.PRIMARY, () -> send(MarketRequest.SELL));
        orderBuyButton = button(Ui.RX0, y + 19, TRADE_W, 16, Component.translatable("realms_economy.market.order_buy"), UiButton.Kind.SECONDARY, () -> send(MarketRequest.ORDER_BUY));
        orderSellButton = button(Ui.RX1 - TRADE_W, y + 19, TRADE_W, 16, Component.translatable("realms_economy.market.order_sell"), UiButton.Kind.SECONDARY, () -> send(MarketRequest.ORDER_SELL));
    }

    private void initOrders() {
        for (int i = 0; i < ROWS; i++) {
            final int id = MarketMenu.BUTTON_CANCEL + i;
            cancelButtons[i] = button(Ui.LX1 - 42, LIST_Y - 3 + i * ROW_H, 42, 12, Component.translatable("realms_economy.market.cancel"),
                    UiButton.Kind.DANGER, () -> click(id));
        }
    }

    /** Cena za kus sa píše v celých eurách (bez centov). */
    static boolean validPriceText(String s) {
        return s.length() <= 7 && s.chars().allMatch(Character::isDigit);
    }

    /** Napísaná cena v celých eurách → vnútorné stotiny. */
    static long parsePrice(String s) {
        if (s.isEmpty()) return 0;
        try {
            return Long.parseLong(s) * 100;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Cena s menou, vždy celé eurá (názov a symbol meny z kľúča realms_economy.currency). */
    static String price(long cents) {
        return CounterScreen.money(cents / 100);
    }

    /** Cena bez meny (pre úzke stĺpce), celé eurá. */
    static String priceShort(long cents) {
        return Long.toString(cents / 100);
    }

    static String changeText(long bps) {
        String sign = bps > 0 ? "+" : bps < 0 ? "−" : "±";
        long a = Math.abs(bps);
        return sign + (a % 100 == 0 ? a / 100 + " %" : I18n.get("realms_economy.percent", a / 100, String.format("%02d", a % 100)));
    }

    /** Tovarov na jednu stranu mriežky: všetky, ak sa zmestia, inak o jeden menej kvôli prepínaču strán. */
    static int perPage(int n) {
        return n > SLOTS ? SLOTS - 1 : SLOTS;
    }

    static int pages(int n) {
        return Math.max(1, (n + perPage(n) - 1) / perPage(n));
    }

    private int page(int n) {
        if (page < 0) {
            MarketSnapshot s = menu.snapshot();
            page = s == null ? 0 : s.selected() / perPage(n);
        }
        return Math.min(page, pages(n) - 1);
    }

    private static boolean isPager(int slot, int n) {
        return n > SLOTS && slot == SLOTS - 1;
    }

    /** Poradie tovaru v katalógu na mieste {@code slot} aktuálnej strany, alebo -1. */
    private int slotGood(int slot, int n) {
        int per = perPage(n);
        if (slot >= per) return -1;
        int index = page(n) * per + slot;
        return index < n ? index : -1;
    }

    private void clickSlot(int slot) {
        MarketSnapshot s = menu.snapshot();
        int n = s == null ? MarketService.rules().goods().size() : s.goods().size();
        if (isPager(slot, n)) {
            page = (page(n) + 1) % pages(n);
            refreshButtons();
            return;
        }
        int index = slotGood(slot, n);
        if (index >= 0) click(MarketMenu.BUTTON_SELECT + index);
    }

    private void click(int buttonId) {
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, buttonId);
    }

    private long units() {
        String s = unitsBox.getValue();
        try {
            return s.isEmpty() ? 0 : Long.parseLong(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Odošle obchod (aj pre scenár screenshotov). Okamžitý obchod s napísanou cenou = limit ceny. */
    public void send(int action) {
        if (unitsBox == null) return;
        long units = units();
        long price = parsePrice(priceBox.getValue());
        if (units > 0) ClientPacketDistributor.sendToServer(new MarketRequest(menu.containerId, action, units, price));
    }

    /** Pre scenár screenshotov: napíše množstvo a cenu. */
    public void setTyped(String units, String price) {
        if (unitsBox == null) selectTab(0);
        unitsBox.setValue(units);
        priceBox.setValue(price);
        refreshButtons();
    }

    public void openOrders(boolean open) {
        selectTab(open ? 1 : 0);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshButtons();
    }

    private long inInventory(String item) {
        if (minecraft == null || minecraft.player == null) return 0;
        long n = 0;
        for (ItemStack stack : minecraft.player.getInventory().getNonEquipmentItems()) {
            if (!stack.isEmpty() && stack.getComponentsPatch().isEmpty()
                    && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(item)) {
                n += stack.getCount();
            }
        }
        return n;
    }

    private void refreshButtons() {
        MarketSnapshot s = menu.snapshot();
        int goods = s == null ? 0 : s.goods().size();
        if (tab() == 1) {
            int open = s == null ? 0 : s.orders().size();
            for (int i = 0; i < cancelButtons.length; i++) if (cancelButtons[i] != null) cancelButtons[i].visible = i < open;
            return;
        }
        if (unitsBox == null) return;
        for (int i = 0; i < goodButtons.length; i++) {
            int index = slotGood(i, goods);
            goodButtons[i].visible = index >= 0 || isPager(i, goods);
            goodButtons[i].selected(s != null && index >= 0 && index == s.selected());
        }
        if (goods > SLOTS) goodButtons[SLOTS - 1].setTooltip(Tooltip.create(
                Component.translatable("realms_economy.board.more", page(goods) + 1, pages(goods))));
        MarketSnapshot.Good g = s == null || s.goods().isEmpty() ? null : s.goods().get(Math.min(s.selected(), s.goods().size() - 1));
        long units = units();
        long price = parsePrice(priceBox.getValue());
        long have = g == null ? 0 : g.stored() + inInventory(g.item());
        collectButton.active = g != null && g.stored() > 0;
        int open = s == null ? 0 : s.orders().size();
        buyButton.active = g != null && units > 0 && s.balance() > 0;
        sellButton.active = g != null && units > 0 && have >= units;
        boolean canOrder = s != null && open < s.maxOrders() && price > 0 && units > 0;
        orderBuyButton.active = canOrder && s.balance() * 100 >= units * price;
        orderSellButton.active = canOrder && have >= units;
    }

    private MarketSnapshot.Good good(MarketSnapshot s) {
        return s.goods().get(Math.min(s.selected(), s.goods().size() - 1));
    }

    @Override
    protected Component heading() {
        MarketSnapshot s = menu.snapshot();
        if (tab() == 0 && s != null && !s.goods().isEmpty()) return new ItemStack(MarketService.item(good(s).item())).getHoverName();
        return super.heading();
    }

    @Override
    protected List<Chip> chips() {
        MarketSnapshot s = menu.snapshot();
        if (s == null) return List.of();
        return List.of(new Chip(Component.translatable("realms_economy.market.balance", CounterScreen.money(s.balance())), Ui.HEADER_TEXT));
    }

    @Override
    protected Status status() {
        MarketSnapshot s = menu.snapshot();
        if (s == null) return new Status(Component.translatable("realms_economy.counter.loading"), true);
        if (tab() == 0 && !s.messageKey().isEmpty()) {
            return new Status(Component.translatable(s.messageKey(), CounterScreen.money(s.messageAmount()), s.messageUnits(),
                    s.messageKey().endsWith("order_placed") ? price(s.messageAmount()) : ""), s.messageOk());
        }
        return null;
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        MarketSnapshot s = menu.snapshot();
        if (s == null || s.goods().isEmpty()) return;
        if (tab == 1) {
            ordersPage(g, s);
        } else {
            tradePage(g, s);
        }
        Ui.label(g, font, Component.translatable("realms_economy.ui.atm.inventory"), Ui.RX0, INVENTORY_TOP, Ui.RX1 - Ui.RX0, Ui.INK_SOFT);
    }

    private void tradePage(GuiGraphicsExtractor g, MarketSnapshot s) {
        int n = s.goods().size();
        for (int slot = 0; slot < SLOTS; slot++) {
            int x = GRID_X + (slot % GRID_COLS) * CELL + 1;
            int y = GRID_Y + (slot / GRID_COLS) * CELL + 1;
            if (isPager(slot, n)) {
                Ui.bold(g, font, Component.literal("»"), x + 5, y + 4, 10, Ui.STAMP);
                continue;
            }
            int i = slotGood(slot, n);
            if (i >= 0) g.item(new ItemStack(MarketService.item(s.goods().get(i).item())), x, y);
        }
        MarketSnapshot.Good good = good(s);
        int y = GRID_Y + 2 * CELL + 6;
        row(g, Component.translatable("realms_economy.market.city_sells"), good.ask() > 0 ? price(good.ask()) : I18n.get("realms_economy.market.none"), y, Ui.INK);
        row(g, Component.translatable("realms_economy.market.city_buys"), good.bid() > 0 ? price(good.bid()) : I18n.get("realms_economy.market.none"), y + Ui.LINE, Ui.INK);
        int[] levelColor = {Ui.RED, 0xFF8A5A14, Ui.GREEN, 0xFF2B3F5C};
        row(g, Component.translatable("realms_economy.market.stock"), I18n.get("realms_economy.market.stock_level." + good.stockLevel()),
                y + 2 * Ui.LINE, levelColor[Math.max(0, Math.min(3, good.stockLevel()))]);
        y += 3 * Ui.LINE + 4;
        Ui.rule(g, Ui.LX0, Ui.LX1, y);
        y += 5;
        Ui.label(g, font, Component.translatable("realms_economy.market.players"), Ui.LX0, y, Ui.PAGE_W, Ui.INK_SOFT);
        y += 10;
        if (s.sellers().isEmpty()) Ui.text(g, font, Component.translatable("realms_economy.market.no_sellers"), Ui.LX0, y, Ui.PAGE_W, Ui.INK_SOFT);
        else row(g, Component.translatable("realms_economy.market.seller_line", s.sellers().getFirst().qty()), price(s.sellers().getFirst().price()), y, Ui.INK);
        y += Ui.LINE;
        if (s.buyers().isEmpty()) Ui.text(g, font, Component.translatable("realms_economy.market.no_buyers"), Ui.LX0, y, Ui.PAGE_W, Ui.INK_SOFT);
        else row(g, Component.translatable("realms_economy.market.buyer_line", s.buyers().getFirst().qty()), price(s.buyers().getFirst().price()), y, Ui.INK);
        y += Ui.LINE + 2;
        Ui.rule(g, Ui.LX0, Ui.LX1, y);
        y += 3;
        row(g, Component.translatable("realms_economy.market.stored_label"), I18n.get("realms_economy.market.pieces", good.stored()), y, Ui.INK);
        row(g, Component.translatable("realms_economy.market.carried_label"), I18n.get("realms_economy.market.pieces", inInventory(good.item())), y + Ui.LINE, Ui.INK_SOFT);

        // Pravá strana: obchod.
        int rw = Ui.RX1 - Ui.RX0;
        Ui.label(g, font, Component.translatable("realms_economy.market.units"), Ui.RX0, Ui.RTOP, 60, Ui.INK_SOFT);
        Ui.label(g, font, Component.translatable("realms_economy.market.price_field"), Ui.RX0 + 90, Ui.RTOP, 86, Ui.INK_SOFT);
        Ui.wrap(g, font, Component.translatable("realms_economy.market.hint"), Ui.RX0, Ui.RTOP + 71, rw, Ui.INK_SOFT, 1);
    }

    private void ordersPage(GuiGraphicsExtractor g, MarketSnapshot s) {
        List<MarketSnapshot.MyOrder> orders = s.orders();
        if (orders.isEmpty()) Ui.wrap(g, font, Component.translatable("realms_economy.market.orders_empty"), Ui.LX0, LIST_Y, Ui.PAGE_W, Ui.INK_SOFT, 2);
        for (int i = 0; i < orders.size() && i < ROWS; i++) {
            MarketSnapshot.MyOrder o = orders.get(i);
            int y = LIST_Y + i * ROW_H;
            if (o.good() >= 0 && o.good() < s.goods().size()) {
                // Ikona tovaru (12 px) namiesto názvu – názvy sú dlhé, ikona sa zmestí vždy.
                g.pose().pushMatrix();
                g.pose().translate(Ui.LX0, y - 3);
                g.pose().scale(0.75F, 0.75F);
                g.item(new ItemStack(MarketService.item(s.goods().get(o.good()).item())), 0, 0);
                g.pose().popMatrix();
            }
            Component side = Component.translatable(o.side() == 0 ? "realms_economy.market.side_buy" : "realms_economy.market.side_sell");
            int sw = Ui.width(font, side.getString(), Ui.BOLD);
            Ui.bold(g, font, side, Ui.LX0 + 16, y, 60, o.side() == 0 ? Ui.GREEN : Ui.STAMP);
            Ui.text(g, font, Component.translatable("realms_economy.market.order_row", o.remaining(), price(o.price())),
                    Ui.LX0 + 16 + Math.min(60, sw) + 4, y, Ui.LX1 - 44 - (Ui.LX0 + 20 + Math.min(60, sw)), Ui.INK);
        }
        int rw = Ui.RX1 - Ui.RX0;
        Ui.label(g, font, Component.translatable("realms_economy.market.orders_count"), Ui.RX0, Ui.RTOP, rw, Ui.INK_SOFT);
        Ui.big(g, font, orders.size() + " / " + s.maxOrders(), Ui.RX0, Ui.RTOP + 10, rw, Ui.INK);
        int y = Ui.RTOP + 36;
        y += Ui.wrap(g, font, Component.translatable("realms_economy.market.fee_line", CounterScreen.percent(s.feeBps())), Ui.RX0, y, rw, Ui.INK_SOFT, 2);
        Ui.wrap(g, font, Component.translatable("realms_economy.market.orders_hint", MarketService.rules().orderDays()), Ui.RX0, y, rw, Ui.INK_SOFT, 2);
    }

    private void row(GuiGraphicsExtractor g, Component label, String value, int y, int valueColor) {
        int vw = Ui.width(font, value, Ui.BOLD);
        Ui.text(g, font, label, Ui.LX0, y, Ui.PAGE_W - vw - 6, Ui.INK_SOFT);
        Ui.boldRight(g, font, value, Ui.LX1, y, valueColor);
    }
}
