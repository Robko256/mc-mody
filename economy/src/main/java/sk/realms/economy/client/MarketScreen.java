package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.menu.MarketMenu;
import sk.realms.economy.net.MarketRequest;
import sk.realms.economy.net.MarketSnapshot;
import sk.realms.economy.world.MarketService;

/**
 * Trhovisko (trhový stánok). Hore mriežka tovarov a karta vybraného tovaru (ceny mesta, zásoba), pod ňou zostatok,
 * sklad a najlepšie ponuky hráčov, dole množstvo a cena za kus s tlačidlami. „Moje objednávky“ sa otvoria cez celé okno.
 * Ceny prichádzajú zo servera ({@link MarketSnapshot}), klient nič nepočíta.
 */
public class MarketScreen extends AbstractContainerScreen<MarketMenu> {
    /** Skrátené texty sa hlásia do logu raz (kontrola screenshotov). */
    private static final java.util.Set<String> TRUNCATED = new java.util.HashSet<>();
    private static final Identifier BG = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "textures/gui/market_stall.png");
    private static final int W = 248;
    private static final int H = 246;
    static final int INK = 0xFF3A2614;
    static final int INK_SOFT = 0xFF6B5034;
    static final int GREEN = 0xFF2E6B2E;
    static final int RED = 0xFF8B2020;
    static final int ACCENT = 0xFF7A2A1E;
    static final int PAPER = 0xFFEEE2C4;
    static final int PAPER_ROW = 0xFFE4D5B0;
    static final int BRASS = 0xFFB08434;
    static final int BRASS_DARK = 0xFF7A5A24;
    static final int BRASS_HI = 0xFFF0D07A;

    private static final int GRID_X = 8;
    private static final int GRID_Y = 16;
    private static final int GRID_COLS = 6;
    /** Miest v mriežke; pri viac tovaroch je posledné miesto prepínač strán. */
    static final int SLOTS = 12;
    private static final int CARD_X = 124;
    private static final int RIGHT = 240;
    private static final int ROWS = 10;
    private static final int ROWS_Y = 40;

    private final Button[] goodButtons = new Button[SLOTS];
    /** Strana mriežky tovarov; -1 = ešte nenastavená (nastaví sa podľa vybraného tovaru). */
    private int page = -1;
    private Button collectButton;
    private Button ordersButton;
    private Button buyButton;
    private Button sellButton;
    private Button orderBuyButton;
    private Button orderSellButton;
    private EditBox unitsBox;
    private EditBox priceBox;
    private Button closeOrders;
    private final Button[] cancelButtons = new Button[ROWS];
    private boolean ordersOpen;

    public MarketScreen(MarketMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, W, H);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
    }

    @Override
    protected void init() {
        super.init();
        int x = leftPos;
        int y = topPos;
        String oldUnits = unitsBox == null ? "" : unitsBox.getValue();
        String oldPrice = priceBox == null ? "" : priceBox.getValue();
        int goods = MarketService.rules().goods().size();
        for (int i = 0; i < goodButtons.length; i++) {
            final int slot = i;
            goodButtons[i] = addRenderableWidget(Button.builder(Component.empty(), b -> clickSlot(slot))
                    .bounds(x + GRID_X + (i % GRID_COLS) * 18, y + GRID_Y + (i / GRID_COLS) * 18, 18, 18).build());
            goodButtons[i].visible = slotGood(i, goods) >= 0 || isPager(i, goods);
        }
        collectButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.market.collect"), b -> click(MarketMenu.BUTTON_COLLECT))
                .bounds(x + 8, y + 84, 110, 13).build());
        ordersButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.market.orders", 0), b -> openOrders(true))
                .bounds(x + CARD_X, y + 84, RIGHT - CARD_X, 13).build());

        unitsBox = addRenderableWidget(new EditBox(font, x + 44, y + 102, 34, 12, Component.translatable("realms_economy.market.units")));
        unitsBox.setMaxLength(4);
        unitsBox.setFilter(s -> s.isEmpty() || s.chars().allMatch(Character::isDigit));
        unitsBox.setValue(oldUnits.isEmpty() ? "16" : oldUnits);
        priceBox = addRenderableWidget(new EditBox(font, x + 172, y + 102, 52, 12, Component.translatable("realms_economy.market.price_field")));
        priceBox.setMaxLength(9);
        priceBox.setFilter(MarketScreen::validPriceText);
        priceBox.setValue(oldPrice);
        buyButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.market.buy"), b -> send(MarketRequest.BUY))
                .bounds(x + 8, y + 117, 115, 14).build());
        sellButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.market.sell"), b -> send(MarketRequest.SELL))
                .bounds(x + 125, y + 117, 115, 14).build());
        orderBuyButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.market.order_buy"), b -> send(MarketRequest.ORDER_BUY))
                .bounds(x + 8, y + 132, 115, 14).build());
        orderSellButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.market.order_sell"), b -> send(MarketRequest.ORDER_SELL))
                .bounds(x + 125, y + 132, 115, 14).build());

        closeOrders = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.statement_close"), b -> openOrders(false))
                .bounds(x + 186, y + 16, 52, 12).build());
        for (int i = 0; i < ROWS; i++) {
            final int id = MarketMenu.BUTTON_CANCEL + i;
            cancelButtons[i] = addRenderableWidget(Button.builder(Component.translatable("realms_economy.market.cancel"), b -> click(id))
                    .bounds(x + 190, y + ROWS_Y - 1 + i * 11, 48, 11).build());
        }
        openOrders(ordersOpen);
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
        return sign + I18n.get("realms_economy.percent", a / 100, String.format("%02d", a % 100));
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
        long units = units();
        long price = parsePrice(priceBox.getValue());
        if (units > 0) ClientPacketDistributor.sendToServer(new MarketRequest(menu.containerId, action, units, price));
    }

    /** Pre scenár screenshotov: napíše množstvo a cenu. */
    public void setTyped(String units, String price) {
        unitsBox.setValue(units);
        priceBox.setValue(price);
        refreshButtons();
    }

    public void openOrders(boolean open) {
        ordersOpen = open;
        if (open) {
            unitsBox.setFocused(false);
            priceBox.setFocused(false);
        }
        refreshButtons();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (ordersOpen && event.isEscape()) {
            openOrders(false);
            return true;
        }
        for (EditBox box : new EditBox[] {unitsBox, priceBox}) {
            if (box != null && box.isFocused() && (box.keyPressed(event) || box.canConsumeInput()) && !event.isEscape()) return true;
        }
        return super.keyPressed(event);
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
        if (unitsBox == null || closeOrders == null) return;
        MarketSnapshot s = menu.snapshot();
        boolean main = !ordersOpen;
        int goods = s == null ? 0 : s.goods().size();
        for (int i = 0; i < goodButtons.length; i++) goodButtons[i].visible = main && (slotGood(i, goods) >= 0 || isPager(i, goods));
        if (goods > SLOTS) goodButtons[SLOTS - 1].setTooltip(Tooltip.create(
                Component.translatable("realms_economy.board.more", page(goods) + 1, pages(goods))));
        MarketSnapshot.Good g = s == null || s.goods().isEmpty() ? null : s.goods().get(Math.min(s.selected(), s.goods().size() - 1));
        long units = units();
        long price = parsePrice(priceBox.getValue());
        long have = g == null ? 0 : g.stored() + inInventory(g.item());
        for (Button b : new Button[] {collectButton, ordersButton, buyButton, sellButton, orderBuyButton, orderSellButton}) b.visible = main;
        unitsBox.visible = main;
        priceBox.visible = main;
        collectButton.active = g != null && g.stored() > 0;
        int open = s == null ? 0 : s.orders().size();
        ordersButton.setMessage(Component.translatable("realms_economy.market.orders", open));
        ordersButton.active = s != null;
        buyButton.active = g != null && units > 0 && s.balance() > 0;
        sellButton.active = g != null && units > 0 && have >= units;
        boolean canOrder = s != null && open < s.maxOrders() && price > 0 && units > 0;
        orderBuyButton.active = canOrder && s.balance() * 100 >= units * price;
        orderSellButton.active = canOrder && have >= units;
        closeOrders.visible = ordersOpen;
        for (int i = 0; i < cancelButtons.length; i++) cancelButtons[i].visible = ordersOpen && i < open;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.blit(RenderPipelines.GUI_TEXTURED, BG, leftPos, topPos, 0.0F, 0.0F, W, H, 256, 256);
        if (ordersOpen) {
            int x0 = leftPos + 6;
            int y0 = topPos + 14;
            int x1 = leftPos + 242;
            int y1 = topPos + 160;
            graphics.fill(x0, y0, x1, y1, BRASS_DARK);
            graphics.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, BRASS);
            graphics.fill(x0 + 2, y0 + 2, x1 - 2, y1 - 2, PAPER);
            for (int i = 0; i < ROWS; i += 2) {
                int ry = topPos + ROWS_Y - 2 + i * 11;
                graphics.fill(x0 + 3, ry, x1 - 3, ry + 11, PAPER_ROW);
            }
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym) {
        graphics.text(font, title, titleLabelX, titleLabelY, INK, false);
        MarketSnapshot s = menu.snapshot();
        if (s == null || s.goods().isEmpty()) {
            graphics.text(font, Component.translatable("realms_economy.counter.loading"), 12, 30, INK_SOFT, false);
            return;
        }
        if (ordersOpen) {
            ordersPanel(graphics, s);
            return;
        }
        // Mriežka tovarov
        int n = s.goods().size();
        for (int slot = 0; slot < SLOTS; slot++) {
            int gx = GRID_X + (slot % GRID_COLS) * 18 + 1;
            int gy = GRID_Y + (slot / GRID_COLS) * 18 + 1;
            if (isPager(slot, n)) {
                graphics.text(font, "»", gx + 8 - font.width("»") / 2, gy + 4, ACCENT, false);
                continue;
            }
            int i = slotGood(slot, n);
            if (i < 0) continue;
            graphics.item(new ItemStack(MarketService.item(s.goods().get(i).item())), gx, gy);
            if (i == s.selected()) {
                graphics.outline(gx - 1, gy - 1, 18, 18, 0xFFF0D07A);
                graphics.outline(gx - 2, gy - 2, 20, 20, 0xFF7A5A24);
            }
        }
        MarketSnapshot.Good g = s.goods().get(Math.min(s.selected(), s.goods().size() - 1));
        ItemStack stack = new ItemStack(MarketService.item(g.item()));

        // Zostatok v hlavičke vpravo
        String bal = I18n.get("realms_economy.market.balance", CounterScreen.money(s.balance()));
        graphics.text(font, bal, RIGHT - font.width(bal), 6, INK, false);

        // Karta tovaru: ceny mesta a zásoba
        text(graphics, stack.getHoverName(), CARD_X, 17, RIGHT - CARD_X, ACCENT);
        row(graphics, Component.translatable("realms_economy.market.city_sells"),
                g.ask() > 0 ? price(g.ask()) : I18n.get("realms_economy.market.none"), 27, INK);
        row(graphics, Component.translatable("realms_economy.market.city_buys"),
                g.bid() > 0 ? price(g.bid()) : I18n.get("realms_economy.market.none"), 36, INK);
        int[] levelColor = {RED, 0xFF8A5A14, GREEN, 0xFF2F4F7A};
        row(graphics, Component.translatable("realms_economy.market.stock"),
                I18n.get("realms_economy.market.stock_level." + g.stockLevel()), 45, levelColor[Math.max(0, Math.min(3, g.stockLevel()))]);

        // Sklad trhoviska a inventár (vľavo)
        text(graphics, Component.translatable("realms_economy.market.stored", g.stored()), 8, 60, 110, INK);
        text(graphics, Component.translatable("realms_economy.market.carried", inInventory(g.item())), 8, 71, 110, INK_SOFT);

        // Ponuky hráčov (vpravo): najlepšia predajná a kúpna, cena za kus vpravo
        text(graphics, Component.translatable("realms_economy.market.players"), CARD_X, 58, RIGHT - CARD_X, INK_SOFT);
        if (s.sellers().isEmpty()) text(graphics, Component.translatable("realms_economy.market.no_sellers"), CARD_X, 67, RIGHT - CARD_X, INK_SOFT);
        else row(graphics, Component.translatable("realms_economy.market.seller_line", s.sellers().getFirst().qty()), priceShort(s.sellers().getFirst().price()), 67, INK);
        if (s.buyers().isEmpty()) text(graphics, Component.translatable("realms_economy.market.no_buyers"), CARD_X, 76, RIGHT - CARD_X, INK_SOFT);
        else row(graphics, Component.translatable("realms_economy.market.buyer_line", s.buyers().getFirst().qty()), priceShort(s.buyers().getFirst().price()), 76, INK);

        // Obchod
        graphics.text(font, Component.translatable("realms_economy.market.units"), 9, 104, INK_SOFT, false);
        Component priceLabel = Component.translatable("realms_economy.market.price_field");
        graphics.text(font, priceLabel, 168 - font.width(priceLabel), 104, INK_SOFT, false);
        if (!s.messageKey().isEmpty()) {
            text(graphics, Component.translatable(s.messageKey(), CounterScreen.money(s.messageAmount()), s.messageUnits(),
                    s.messageKey().endsWith("order_placed") ? price(s.messageAmount()) : ""), 8, 150, 232, s.messageOk() ? GREEN : RED);
        } else {
            text(graphics, Component.translatable("realms_economy.market.hint"), 8, 150, 232, INK_SOFT);
        }
    }

    private void ordersPanel(GuiGraphicsExtractor graphics, MarketSnapshot s) {
        text(graphics, Component.translatable("realms_economy.market.orders_title", s.orders().size(), s.maxOrders()), 12, 19, 170, INK);
        graphics.text(font, Component.translatable("realms_economy.market.col_good"), 12, 30, INK_SOFT, false);
        Component qtyCol = Component.translatable("realms_economy.market.col_qty");
        graphics.text(font, qtyCol, 134 - font.width(qtyCol), 30, INK_SOFT, false);
        Component priceCol = Component.translatable("realms_economy.market.col_price");
        graphics.text(font, priceCol, 184 - font.width(priceCol), 30, INK_SOFT, false);
        List<MarketSnapshot.MyOrder> orders = s.orders();
        if (orders.isEmpty()) graphics.text(font, Component.translatable("realms_economy.market.orders_empty"), 12, ROWS_Y + 1, INK_SOFT, false);
        for (int i = 0; i < orders.size() && i < ROWS; i++) {
            MarketSnapshot.MyOrder o = orders.get(i);
            int y = ROWS_Y + 1 + i * 11;
            String name = o.good() >= 0 && o.good() < s.goods().size()
                    ? new ItemStack(MarketService.item(s.goods().get(o.good()).item())).getHoverName().getString() : "?";
            Component side = Component.translatable(o.side() == 0 ? "realms_economy.market.side_buy" : "realms_economy.market.side_sell");
            text(graphics, Component.literal(side.getString() + " " + name), 12, y, 96, o.side() == 0 ? GREEN : ACCENT);
            String qty = Long.toString(o.remaining());
            graphics.text(font, qty, 134 - font.width(qty), y, INK, false);
            String p = priceShort(o.price());
            graphics.text(font, p, 184 - font.width(p), y, INK, false);
        }
        text(graphics, Component.translatable("realms_economy.market.fee_line", CounterScreen.percent(s.feeBps())), 12, 140, 226, INK_SOFT);
        text(graphics, Component.translatable("realms_economy.market.orders_hint", MarketService.rules().orderDays()), 12, 150, 226, INK_SOFT);
    }

    private void row(GuiGraphicsExtractor graphics, Component label, String value, int y, int valueColor) {
        int vw = font.width(value);
        text(graphics, label, CARD_X, y, RIGHT - CARD_X - vw - 4, INK_SOFT);
        graphics.text(font, value, RIGHT - vw, y, valueColor, false);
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
