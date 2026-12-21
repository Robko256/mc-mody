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
import sk.realms.economy.content.CoinItem;
import sk.realms.economy.core.TxType;
import sk.realms.economy.menu.BankMenu;
import sk.realms.economy.net.AmountRequest;
import sk.realms.economy.net.BankSnapshot;

/**
 * Obrazovka prepážky (pobočky) a bankomatu Mestskej banky: zostatok a karta, vklad mincí (slot alebo napísaná suma),
 * výber (rýchle tlačidlá alebo napísaná suma), krátky výpis s prepnutím na celý výpis (posúva sa kolieskom) a
 * v pobočke služby (karta, terminál, ohlásený výber). Čísla prichádzajú zo servera ({@link BankSnapshot}).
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

    /** Celý výpis: panel cez hornú časť okna (nad inventárom), riadky po 10 px. */
    private static final int PANEL_X0 = 6;
    private static final int PANEL_Y0 = 14;
    private static final int PANEL_X1 = 242;
    private static final int PANEL_Y1 = 160;
    private static final int ROWS_Y = 44;
    private static final int ROWS = 10;

    private Button depositButton;
    private final Button[] withdrawButtons = new Button[4];
    private EditBox amountBox;
    private Button typedWithdraw;
    private Button typedDeposit;
    private Button typedOrder;
    private Button fullStatementButton;
    private Button cardButton;
    private Button terminalButton;
    private Button collectButton;
    private Button cancelButton;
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
        int x = leftPos;
        int y = topPos;
        depositButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.deposit"), b -> click(BankMenu.BUTTON_DEPOSIT))
                .bounds(x + 150, y + 16, 90, 20).build());

        // Napísaná suma + akcie s ňou.
        String old = amountBox == null ? "" : amountBox.getValue();
        amountBox = addRenderableWidget(AmountInput.create(font, x + 9, y + 70, 60, 12));
        amountBox.setValue(old);
        amountBox.setResponder(s -> refreshButtons());
        typedWithdraw = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.withdraw_typed"),
                b -> typed(AmountRequest.WITHDRAW)).bounds(x + 73, y + 69, 50, 14).build());
        typedDeposit = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.deposit_typed"),
                b -> typed(AmountRequest.DEPOSIT)).bounds(x + 126, y + 69, 50, 14).build());
        if (!atm()) {
            typedOrder = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.order_typed"),
                    b -> typed(AmountRequest.ORDER)).bounds(x + 179, y + 69, 61, 14).build());
        }

        // Rýchly výber.
        long[] amounts = menu.amounts();
        for (int i = 0; i < withdrawButtons.length; i++) {
            final int id = i + 1;
            withdrawButtons[i] = addRenderableWidget(Button.builder(Component.literal(CounterScreen.money(amounts[i])), b -> click(id))
                    .bounds(x + 8 + i * 59, y + 86, 56, 12).build());
        }

        fullStatementButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.statement_full"), b -> openStatement(true))
                .bounds(x + 90, y + 103, 60, 11).build());
        if (!atm()) {
            // Štyri služby pod sebou (11 px, krok 12) – všetky texty sa zmestia celé.
            cardButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.card_button"), b -> click(BankMenu.BUTTON_CARD))
                    .bounds(x + 158, y + 104, 82, 11).build());
            terminalButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.terminal_button"), b -> click(BankMenu.BUTTON_TERMINAL))
                    .bounds(x + 158, y + 116, 82, 11).build());
            collectButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.collect_button"), b -> click(BankMenu.BUTTON_COLLECT))
                    .bounds(x + 158, y + 128, 82, 11).build());
            cancelButton = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.cancel_button"), b -> click(BankMenu.BUTTON_CANCEL))
                    .bounds(x + 158, y + 140, 82, 11).build());
        }

        // Ovládanie celého výpisu.
        closeStatement = addRenderableWidget(Button.builder(Component.translatable("realms_economy.bank.statement_close"), b -> openStatement(false))
                .bounds(x + 186, y + 16, 52, 12).build());
        scrollUp = addRenderableWidget(Button.builder(Component.literal("▲"), b -> scrollBy(-ROWS))
                .bounds(x + 212, y + 145, 13, 12).build());
        scrollDown = addRenderableWidget(Button.builder(Component.literal("▼"), b -> scrollBy(ROWS))
                .bounds(x + 226, y + 145, 13, 12).build());
        openStatement(statementOpen);
    }

    private void click(int buttonId) {
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, buttonId);
    }

    /** Rovnaké ako stlačenie tlačidla pri políčku (aj pre scenár screenshotov). */
    public void typed(int action) {
        AmountInput.send(menu.containerId, action, AmountInput.value(amountBox));
        amountBox.setValue("");
    }

    /** Prepne celý výpis. Kým je otvorený, ostatné ovládanie a slot na mince sú skryté. */
    public void openStatement(boolean open) {
        statementOpen = open;
        menu.setCoinSlotHidden(open);
        if (!open) scroll = 0;
        if (open && amountBox != null) amountBox.setFocused(false);
        refreshButtons();
    }

    /** Pre scenár screenshotov: napíše sumu do políčka. */
    public void setTypedAmount(String value) {
        amountBox.setValue(value);
        amountBox.setFocused(true);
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
            if (stack.getItem() instanceof CoinItem coin) total += coin.value() * stack.getCount();
        }
        return total;
    }

    private void refreshButtons() {
        BankSnapshot s = menu.snapshot();
        if (depositButton == null) return;
        boolean main = !statementOpen;
        boolean cardOk = s != null && s.cardState() == BankSnapshot.CARD_OK;
        long typedAmount = AmountInput.value(amountBox);

        depositButton.visible = main;
        depositButton.active = s != null && s.inputAmount() > 0 && (!atm() || cardOk);
        amountBox.visible = main;
        typedWithdraw.visible = main;
        typedDeposit.visible = main;
        boolean canWithdraw = s != null && typedAmount > 0 && s.balance() >= typedAmount && (!atm() || (cardOk && s.atmRemaining() >= typedAmount));
        typedWithdraw.active = canWithdraw;
        typedDeposit.active = s != null && typedAmount > 0 && coinsInInventory() >= typedAmount && (!atm() || cardOk);
        long[] amounts = menu.amounts();
        for (int i = 0; i < withdrawButtons.length; i++) {
            boolean enough = s != null && s.balance() >= amounts[i];
            withdrawButtons[i].visible = main;
            withdrawButtons[i].active = atm() ? enough && cardOk && s.atmRemaining() >= amounts[i] : enough;
        }
        fullStatementButton.visible = main;
        fullStatementButton.active = s != null && !s.statement().isEmpty();
        if (!atm()) {
            typedOrder.visible = main;
            typedOrder.active = s != null && typedAmount > 0 && s.balance() >= typedAmount;
            cardButton.visible = main;
            terminalButton.visible = main;
            collectButton.visible = main;
            cancelButton.visible = main;
            cardButton.active = s != null && s.balance() >= s.cardFee();
            terminalButton.active = s != null && s.balance() >= s.terminalFee();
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
        // Karta zostatku
        graphics.text(font, Component.translatable("realms_economy.counter.balance"), 12, 19, INK_SOFT, false);
        graphics.text(font, Component.literal(CounterScreen.money(s.balance())), 12, 31, INK, false);
        Component card = switch (s.cardState()) {
            case BankSnapshot.CARD_OK -> Component.translatable("realms_economy.bank.card_ok", s.cardNumber());
            case BankSnapshot.CARD_MISSING -> Component.translatable("realms_economy.bank.card_missing");
            case BankSnapshot.CARD_INVALID -> Component.translatable("realms_economy.bank.card_invalid");
            default -> Component.translatable("realms_economy.bank.card_none");
        };
        text(graphics, card, 12, 44, 98, s.cardState() == BankSnapshot.CARD_OK ? GREEN : (atm() ? RED : INK_SOFT));

        // Vklad mincí cez slot
        Component info = s.inputAmount() > 0
                ? Component.translatable("realms_economy.bank.input_coins", CounterScreen.money(s.inputAmount()))
                : Component.translatable("realms_economy.bank.input_hint");
        text(graphics, info, 128, 42, 112, INK_SOFT);

        // Suma: limity
        if (atm()) {
            text(graphics, Component.translatable("realms_economy.bank.atm_withdraw", CounterScreen.money(s.atmRemaining()), CounterScreen.money(s.atmLimit())),
                    8, 59, 232, ACCENT);
        } else {
            text(graphics, Component.translatable("realms_economy.bank.branch_withdraw", CounterScreen.money(s.instantLimit())), 8, 59, 232, ACCENT);
        }

        // Krátky výpis (ľavý stĺpec)
        graphics.text(font, Component.translatable("realms_economy.bank.statement_short"), 8, 105, ACCENT, false);
        boolean order = !atm() && !s.orders().isEmpty();
        int maxLines = order ? 2 : 3;
        if (s.statement().isEmpty()) {
            graphics.text(font, Component.translatable("realms_economy.counter.statement_empty"), 10, 117, INK_SOFT, false);
        }
        int y = 117;
        int shown = 0;
        for (BankSnapshot.Line line : s.statement()) {
            if (shown++ >= maxLines) break;
            statementLine(graphics, line, 10, 34, 148, y);
            y += 10;
        }
        if (order) {
            BankSnapshot.Order o = s.orders().getFirst();
            Component text = o.readyDay() <= s.day()
                    ? Component.translatable("realms_economy.bank.order_ready", CounterScreen.money(o.amount()))
                    : Component.translatable("realms_economy.bank.order_waiting", CounterScreen.money(o.amount()), o.readyDay());
            text(graphics, text, 8, 139, 142, o.readyDay() <= s.day() ? GREEN : INK_SOFT);
        }

        // Pravý stĺpec bankomatu: informácie
        if (atm()) {
            graphics.text(font, Component.translatable("realms_economy.bank.atm_title"), 158, 105, ACCENT, false);
            for (int i = 0; i < 4; i++) {
                text(graphics, Component.translatable("realms_economy.bank.atm_hint." + i), 158, 116 + i * 10, 82, INK_SOFT);
            }
        }

        // Výsledok poslednej akcie
        if (!s.messageKey().isEmpty()) {
            text(graphics, Component.translatable(s.messageKey(), CounterScreen.money(s.messageAmount())), 8, 150, 142, s.messageOk() ? GREEN : RED);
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
