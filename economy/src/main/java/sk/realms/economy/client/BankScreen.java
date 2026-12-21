package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.content.CardColor;
import sk.realms.economy.content.BanknoteItem;
import sk.realms.economy.core.TxType;
import sk.realms.economy.menu.BankMenu;
import sk.realms.economy.net.AmountRequest;
import sk.realms.economy.net.BankSnapshot;

/**
 * Obrazovka Mestskej banky v dvoch podobách.
 * <ul>
 *   <li><b>Bankomat</b>: hotovosť – vklad mincí (slot alebo napísaná suma), výber (rýchle tlačidlá alebo napísaná suma), krátky výpis.</li>
 *   <li><b>Prepážka</b>: služby banky – platobná karta s výberom farby, terminál, veľký (ohlásený) výber, podmienky banky.
 *       Hotovosť na prepážke nie je (zakladateľ 21.12.).</li>
 * </ul>
 * Obe majú celý výpis cez okno (posúva sa kolieskom). Čísla prichádzajú zo servera ({@link BankSnapshot}).
 */
public class BankScreen extends AbstractContainerScreen<BankMenu> {
    private static final Identifier BRANCH_BG = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "textures/gui/bank_counter.png");
    private static final Identifier ATM_BG = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "textures/gui/atm.png");
    private static final int W = 248;
    private static final int H = 246;
    private static final int INK = 0xFF3A2614;
    private static final int INK_SOFT = 0xFF6B5034;
    private static final int GREEN = 0xFF2E6B2E;
    private static final int RED = 0xFF8B2020;
    private static final int ACCENT = 0xFF2F5A3A;
    private static final int PAPER = 0xFFEEE2C4;
    private static final int PAPER_ROW = 0xFFE4D5B0;
    private static final int BRASS = 0xFFB08434;
    private static final int BRASS_DARK = 0xFF7A5A24;
    private static final int BRASS_HI = 0xFFF0D07A;
    /** Farby vzoriek kariet (rovnaké ako textúry predmetu). */
    private static final int[] SWATCH = {0xFF2E5A3A, 0xFF2E3F6E, 0xFF6E2430, 0xFF28282E, 0xFFC4963C, 0xFFA0A4AC};

    /** Celý výpis: panel cez hornú časť okna (nad inventárom), riadky po 10 px. */
    private static final int PANEL_X0 = 6;
    private static final int PANEL_Y0 = 14;
    private static final int PANEL_X1 = 242;
    private static final int PANEL_Y1 = 160;
    private static final int ROWS_Y = 44;
    private static final int ROWS = 10;
    /** Vzorky farieb na prepážke. */
    private static final int SWATCH_X = 10;
    private static final int SWATCH_Y = 71;
    private static final int SWATCH_STEP = 17;

    // Bankomat
    private Button depositButton;
    private final Button[] withdrawButtons = new Button[4];
    private Button typedWithdraw;
    private Button typedDeposit;
    // Prepážka
    private final Button[] colorButtons = new Button[CardColor.values().length];
    private Button cardButton;
    private Button terminalButton;
    private Button typedOrder;
    private Button collectButton;
    private Button cancelButton;
    // Spoločné
    private EditBox amountBox;
    private Button fullStatementButton;
    private Button closeStatement;
    private Button scrollUp;
    private Button scrollDown;
    private boolean statementOpen;
    private int scroll;

    public BankScreen(BankMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, W, H);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
    }

    private boolean atm() {
        return menu.mode() == BankMenu.Mode.ATM;
    }

    @Override
    protected void init() {
        super.init();
        String old = amountBox == null ? "" : amountBox.getValue();
        if (atm()) initAtm(); else initBranch();
        amountBox.setValue(old);
        amountBox.setResponder(s -> refreshButtons());

        // Ovládanie celého výpisu.
        closeStatement = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.statement_close"), b -> openStatement(false))
                .bounds(leftPos + 186, topPos + 16, 52, 12).build());
        scrollUp = addRenderableWidget(Button.builder(Component.literal("▲"), b -> scrollBy(-ROWS))
                .bounds(leftPos + 212, topPos + 145, 13, 12).build());
        scrollDown = addRenderableWidget(Button.builder(Component.literal("▼"), b -> scrollBy(ROWS))
                .bounds(leftPos + 226, topPos + 145, 13, 12).build());
        openStatement(statementOpen);
    }

    private void initAtm() {
        int x = leftPos;
        int y = topPos;
        depositButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.deposit"), b -> click(BankMenu.BUTTON_DEPOSIT))
                .bounds(x + 150, y + 16, 90, 20).build());
        amountBox = addRenderableWidget(AmountInput.create(font, x + 9, y + 70, 60, 12));
        typedWithdraw = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.withdraw_typed"),
                b -> typed(AmountRequest.WITHDRAW)).bounds(x + 73, y + 69, 50, 14).build());
        typedDeposit = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.deposit_typed"),
                b -> typed(AmountRequest.DEPOSIT)).bounds(x + 126, y + 69, 50, 14).build());
        long[] amounts = menu.amounts();
        for (int i = 0; i < withdrawButtons.length; i++) {
            final int id = i + 1;
            withdrawButtons[i] = addRenderableWidget(Button.builder(Component.literal(CounterScreen.money(amounts[i])), b -> click(id))
                    .bounds(x + 8 + i * 59, y + 86, 56, 12).build());
        }
        fullStatementButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.statement_full"), b -> openStatement(true))
                .bounds(x + 90, y + 103, 60, 11).build());
    }

    private void initBranch() {
        int x = leftPos;
        int y = topPos;
        // Platobná karta: vzorky farieb (prázdne tlačidlá, farbu dokreslí extractLabels) a vydanie.
        for (int i = 0; i < colorButtons.length; i++) {
            final int id = BankMenu.BUTTON_COLOR + i;
            colorButtons[i] = addRenderableWidget(Button.builder(Component.translatable(CardColor.byIndex(i).translationKey()), b -> click(id))
                    .bounds(x + SWATCH_X + i * SWATCH_STEP, y + SWATCH_Y, 15, 15).build());
            colorButtons[i].setMessage(Component.empty());
        }
        cardButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.card_button"), b -> click(BankMenu.BUTTON_CARD))
                .bounds(x + 158, y + 62, 82, 16).build());
        terminalButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.terminal_button"), b -> click(BankMenu.BUTTON_TERMINAL))
                .bounds(x + 158, y + 81, 82, 16).build());
        // Veľký výber: napísaná suma, mince pripravené na ďalší deň.
        amountBox = addRenderableWidget(AmountInput.create(font, x + 9, y + 116, 70, 12));
        typedOrder = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.order_typed"),
                b -> typed(AmountRequest.ORDER)).bounds(x + 83, y + 115, 64, 14).build());
        collectButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.collect_button"), b -> click(BankMenu.BUTTON_COLLECT))
                .bounds(x + 158, y + 104, 82, 14).build());
        cancelButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.cancel_button"), b -> click(BankMenu.BUTTON_CANCEL))
                .bounds(x + 158, y + 121, 82, 14).build());
        fullStatementButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.statement_full"), b -> openStatement(true))
                .bounds(x + 158, y + 142, 82, 14).build());
    }

    private void click(int buttonId) {
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, buttonId);
    }

    /** Rovnaké ako stlačenie tlačidla pri políčku (aj pre scenár screenshotov). */
    public void typed(int action) {
        AmountInput.send(menu.containerId, action, AmountInput.value(amountBox));
        amountBox.setValue("");
    }

    /** Pre scenár screenshotov: napíše sumu do políčka. */
    public void setTypedAmount(String value) {
        amountBox.setValue(value);
        amountBox.setFocused(true);
        refreshButtons();
    }

    /** Prepne celý výpis. Kým je otvorený, ostatné ovládanie a slot na mince sú skryté. */
    public void openStatement(boolean open) {
        statementOpen = open;
        menu.setCoinSlotHidden(open);
        if (!open) scroll = 0;
        if (open && amountBox != null) amountBox.setFocused(false);
        refreshButtons();
    }

    public boolean statementOpen() {
        return statementOpen;
    }

    private void scrollBy(int delta) {
        BankSnapshot s = menu.snapshot();
        int lines = s == null ? 0 : s.statement().size();
        scroll = Math.max(0, Math.min(Math.max(0, lines - ROWS), scroll + delta));
        refreshButtons();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (statementOpen) {
            scrollBy(scrollY > 0 ? -1 : (scrollY < 0 ? 1 : 0));
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (statementOpen && event.isEscape()) {
            openStatement(false);
            return true;
        }
        if (amountBox != null && AmountInput.consumesKey(amountBox, event)) return true;
        return super.keyPressed(event);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshButtons();
    }

    private long coinsInInventory() {
        if (minecraft == null || minecraft.player == null) return 0;
        long total = 0;
        Inventory inv = minecraft.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.getItem() instanceof BanknoteItem coin) total += coin.value() * stack.getCount();
        }
        return total;
    }

    private void refreshButtons() {
        if (amountBox == null || closeStatement == null) return;
        BankSnapshot s = menu.snapshot();
        boolean main = !statementOpen;
        long typedAmount = AmountInput.value(amountBox);
        amountBox.visible = main;
        fullStatementButton.visible = main;
        fullStatementButton.active = s != null && !s.statement().isEmpty();
        if (atm()) {
            boolean cardOk = s != null && s.cardState() == BankSnapshot.CARD_OK;
            depositButton.visible = main;
            depositButton.active = s != null && s.inputAmount() > 0 && cardOk;
            typedWithdraw.visible = main;
            typedDeposit.visible = main;
            typedWithdraw.active = s != null && cardOk && typedAmount > 0 && s.balance() >= typedAmount && s.atmRemaining() >= typedAmount;
            typedDeposit.active = s != null && cardOk && typedAmount > 0 && coinsInInventory() >= typedAmount;
            long[] amounts = menu.amounts();
            for (int i = 0; i < withdrawButtons.length; i++) {
                withdrawButtons[i].visible = main;
                withdrawButtons[i].active = s != null && cardOk && s.balance() >= amounts[i] && s.atmRemaining() >= amounts[i];
            }
        } else {
            for (Button b : colorButtons) b.visible = main;
            cardButton.visible = main;
            terminalButton.visible = main;
            typedOrder.visible = main;
            collectButton.visible = main;
            cancelButton.visible = main;
            cardButton.active = s != null && s.balance() >= s.cardFee();
            terminalButton.active = s != null && s.balance() >= s.terminalFee();
            typedOrder.active = s != null && typedAmount > 0 && s.balance() >= typedAmount;
            boolean anyOrder = s != null && !s.orders().isEmpty();
            collectButton.active = anyOrder && s.orders().stream().anyMatch(o -> o.readyDay() <= s.day());
            cancelButton.active = anyOrder;
        }
        int lines = s == null ? 0 : s.statement().size();
        closeStatement.visible = statementOpen;
        scrollUp.visible = statementOpen;
        scrollDown.visible = statementOpen;
        scrollUp.active = scroll > 0;
        scrollDown.active = scroll + ROWS < lines;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        graphics.blit(RenderPipelines.GUI_TEXTURED, atm() ? ATM_BG : BRANCH_BG, leftPos, topPos, 0.0F, 0.0F, W, H, 256, 256);
        if (statementOpen) {
            int x0 = leftPos + PANEL_X0;
            int y0 = topPos + PANEL_Y0;
            int x1 = leftPos + PANEL_X1;
            int y1 = topPos + PANEL_Y1;
            graphics.fill(x0, y0, x1, y1, BRASS_DARK);
            graphics.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, BRASS);
            graphics.fill(x0 + 2, y0 + 2, x1 - 2, y1 - 2, PAPER);
            for (int i = 0; i < ROWS; i += 2) {
                int ry = topPos + ROWS_Y + i * 10 - 1;
                graphics.fill(x0 + 3, ry, x1 - 3, ry + 10, PAPER_ROW);
            }
            graphics.fill(x0 + 3, topPos + ROWS_Y - 3, x1 - 3, topPos + ROWS_Y - 2, BRASS);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym) {
        graphics.text(font, title, titleLabelX, titleLabelY, INK, false);
        BankSnapshot s = menu.snapshot();
        if (statementOpen && s != null) {
            fullStatement(graphics, s);
            return;
        }
        if (s == null) {
            graphics.text(font, Component.translatable("realms_economy.counter.loading"), 12, 30, INK_SOFT, false);
            return;
        }
        // Karta zostatku (obe podoby)
        graphics.text(font, Component.translatable("realms_economy.counter.balance"), 12, 19, INK_SOFT, false);
        graphics.text(font, Component.literal(CounterScreen.money(s.balance())), 12, 31, INK, false);
        Component card = switch (s.cardState()) {
            case BankSnapshot.CARD_OK -> Component.translatable("realms_economy.bank.card_ok", s.cardNumber());
            case BankSnapshot.CARD_MISSING -> Component.translatable("realms_economy.bank.card_missing");
            case BankSnapshot.CARD_INVALID -> Component.translatable("realms_economy.bank.card_invalid");
            default -> Component.translatable("realms_economy.bank.card_none");
        };
        text(graphics, card, 12, 44, 98, s.cardState() == BankSnapshot.CARD_OK ? GREEN : (atm() ? RED : INK_SOFT));
        if (atm()) atmLabels(graphics, s); else branchLabels(graphics, s);
        if (!s.messageKey().isEmpty()) {
            text(graphics, Component.translatable(s.messageKey(), CounterScreen.money(s.messageAmount())), 8, 150, 142, s.messageOk() ? GREEN : RED);
        }
    }

    private void atmLabels(GuiGraphicsExtractor graphics, BankSnapshot s) {
        Component info = s.inputAmount() > 0
                ? Component.translatable("realms_economy.bank.input_coins", CounterScreen.money(s.inputAmount()))
                : Component.translatable("realms_economy.bank.input_hint");
        text(graphics, info, 128, 42, 112, INK_SOFT);
        text(graphics, Component.translatable("realms_economy.bank.atm_withdraw", CounterScreen.money(s.atmRemaining()), CounterScreen.money(s.atmLimit())),
                8, 59, 232, ACCENT);

        // Krátky výpis (ľavý stĺpec)
        graphics.text(font, Component.translatable("realms_economy.bank.statement_short"), 8, 105, ACCENT, false);
        if (s.statement().isEmpty()) {
            graphics.text(font, Component.translatable("realms_economy.counter.statement_empty"), 10, 117, INK_SOFT, false);
        }
        int y = 117;
        int shown = 0;
        for (BankSnapshot.Line line : s.statement()) {
            if (shown++ >= 3) break;
            statementLine(graphics, line, 10, 34, 148, y);
            y += 10;
        }
        graphics.text(font, Component.translatable("realms_economy.bank.atm_title"), 158, 105, ACCENT, false);
        for (int i = 0; i < 4; i++) {
            text(graphics, Component.translatable("realms_economy.bank.atm_hint." + i), 158, 116 + i * 10, 82, INK_SOFT);
        }
    }

    private void branchLabels(GuiGraphicsExtractor graphics, BankSnapshot s) {
        // Podmienky banky (pravá karta hore) – čísla z pravidiel banky
        graphics.text(font, Component.translatable("realms_economy.bank.rules_title"), 129, 18, ACCENT, false);
        text(graphics, Component.translatable("realms_economy.bank.rules.atm", CounterScreen.money(s.atmLimit())), 129, 28, 110, INK_SOFT);
        text(graphics, Component.translatable("realms_economy.bank.rules.terminal", CounterScreen.money(s.terminalFee())), 129, 37, 110, INK_SOFT);
        text(graphics, Component.translatable("realms_economy.bank.rules.payment", CounterScreen.percent(s.paymentFeeBps())), 129, 46, 110, INK_SOFT);

        // Platobná karta
        text(graphics, Component.translatable("realms_economy.bank.card_section", CounterScreen.money(s.cardFee())), 8, 60, 142, ACCENT);
        CardColor selected = CardColor.byIndex(s.cardColor());
        for (int i = 0; i < SWATCH.length; i++) {
            int x0 = SWATCH_X + i * SWATCH_STEP + 2;
            int y0 = SWATCH_Y + 2;
            graphics.fill(x0, y0, x0 + 11, y0 + 11, SWATCH[i]);
            graphics.fill(x0 + 2, y0 + 3, x0 + 5, y0 + 6, BRASS_HI);
            if (i == selected.ordinal()) {
                graphics.fill(x0 - 2, y0 - 2, x0 + 13, y0 - 1, BRASS_HI);
                graphics.fill(x0 - 2, y0 + 12, x0 + 13, y0 + 13, BRASS_HI);
                graphics.fill(x0 - 2, y0 - 2, x0 - 1, y0 + 13, BRASS_HI);
                graphics.fill(x0 + 12, y0 - 2, x0 + 13, y0 + 13, BRASS_HI);
            }
        }
        text(graphics, Component.translatable("realms_economy.bank.card_color", Component.translatable(selected.translationKey())), 10, 90, 140, INK);

        // Veľký výber
        graphics.text(font, Component.translatable("realms_economy.bank.order_section"), 8, 105, ACCENT, false);
        if (!s.orders().isEmpty()) {
            BankSnapshot.Order o = s.orders().getFirst();
            Component text = o.readyDay() <= s.day()
                    ? Component.translatable("realms_economy.bank.order_ready", CounterScreen.money(o.amount()))
                    : Component.translatable("realms_economy.bank.order_waiting", CounterScreen.money(o.amount()), o.readyDay());
            text(graphics, text, 8, 136, 142, o.readyDay() <= s.day() ? GREEN : INK_SOFT);
        } else {
            text(graphics, Component.translatable("realms_economy.bank.order_hint"), 8, 136, 142, INK_SOFT);
        }
    }

    /** Celý výpis: deň, pohyb, suma a zostatok po pohybe (dopočítaný spätne od aktuálneho zostatku). */
    private void fullStatement(GuiGraphicsExtractor graphics, BankSnapshot s) {
        List<BankSnapshot.Line> lines = s.statement();
        text(graphics, Component.translatable("realms_economy.bank.statement_title", lines.size()), 12, 19, 170, INK);
        graphics.text(font, Component.translatable("realms_economy.bank.statement_col_day"), 12, 33, INK_SOFT, false);
        graphics.text(font, Component.translatable("realms_economy.bank.statement_col_type"), 42, 33, INK_SOFT, false);
        Component amountCol = Component.translatable("realms_economy.bank.statement_col_amount");
        graphics.text(font, amountCol, 170 - font.width(amountCol), 33, INK_SOFT, false);
        Component balanceCol = Component.translatable("realms_economy.bank.statement_col_balance");
        graphics.text(font, balanceCol, 236 - font.width(balanceCol), 33, INK_SOFT, false);

        long balance = s.balance();
        for (int i = 0; i < lines.size() && i < scroll + ROWS; i++) {
            BankSnapshot.Line line = lines.get(i);
            if (i >= scroll) {
                int y = ROWS_Y + (i - scroll) * 10;
                statementLine(graphics, line, 12, 42, 170, y);
                String bal = CounterScreen.money(balance);
                graphics.text(font, bal, 236 - font.width(bal), y, INK, false);
            }
            balance -= line.net();
        }
        if (lines.isEmpty()) {
            graphics.text(font, Component.translatable("realms_economy.counter.statement_empty"), 12, ROWS_Y, INK_SOFT, false);
        }
        int from = lines.isEmpty() ? 0 : scroll + 1;
        int to = Math.min(lines.size(), scroll + ROWS);
        text(graphics, Component.translatable("realms_economy.bank.statement_range", from, to, lines.size()), 12, 148, 196, INK_SOFT);
    }

    private void statementLine(GuiGraphicsExtractor graphics, BankSnapshot.Line line, int dayX, int typeX, int amountRight, int y) {
        TxType type = TxType.values()[Math.floorMod(line.type(), TxType.values().length)];
        graphics.text(font, Component.translatable("realms_economy.counter.statement_day", line.day()), dayX, y, INK_SOFT, false);
        String amount = (line.net() > 0 ? "+" : "") + CounterScreen.money(line.net());
        text(graphics, Component.translatable(type.translationKey()), typeX, y, amountRight - font.width(amount) - typeX - 4, INK);
        graphics.text(font, amount, amountRight - font.width(amount), y, line.net() >= 0 ? GREEN : RED, false);
    }

    private void text(GuiGraphicsExtractor graphics, Component text, int x, int y, int maxWidth, int color) {
        String s = text.getString();
        if (font.width(s) > maxWidth) s = font.plainSubstrByWidth(s, maxWidth - font.width("…")) + "…";
        graphics.text(font, s, x, y, color, false);
    }
}
