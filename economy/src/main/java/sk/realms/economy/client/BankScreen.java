package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.content.CardColor;
import sk.realms.economy.content.BanknoteItem;
import sk.realms.economy.core.TxType;
import sk.realms.economy.menu.BankMenu;
import sk.realms.economy.net.AmountRequest;
import sk.realms.economy.net.BankSnapshot;

/**
 * Mestská banka v jednotnom rámci UI (schválený návrh 21.12.2026).
 * <ul>
 *   <li><b>Bankomat</b> – záložky Výber, Vklad (s inventárom a slotom na mince), Výpis.</li>
 *   <li><b>Prepážka</b> – služby banky: Karta, Terminál, Veľký výber, Podmienky. Hotovosť je len v bankomate.</li>
 * </ul>
 * Čísla prichádzajú zo servera ({@link BankSnapshot}); klient nič nepočíta autoritatívne.
 */
public class BankScreen extends FramedScreen<BankMenu> {
    public static final int TAB_WITHDRAW = 0;
    public static final int TAB_DEPOSIT = 1;
    public static final int TAB_STATEMENT = 2;
    public static final int TAB_CARD = 0;
    public static final int TAB_TERMINAL = 1;
    public static final int TAB_LARGE = 2;
    public static final int TAB_TERMS = 3;

    /** Farby vzoriek kariet (rovnaké ako textúry predmetu). */
    private static final int[] SWATCH = {0xFF2E5A3A, 0xFF2E3F6E, 0xFF6E2430, 0xFF28282E, 0xFFC4963C, 0xFFA0A4AC};
    private static final int SWATCH_X = 200;
    private static final int SWATCH_Y = 36;
    private static final int SWATCH_STEP = 22;
    private static final int ROWS = 9;
    private static final int ROWS_Y = 68;

    private EditBox amountBox;
    private String amountText = "";
    private UiButton primaryButton;
    private UiButton secondaryButton;
    private UiButton collectButton;
    private UiButton cancelButton;
    private UiButton pagePrev;
    private UiButton pageNext;
    private final UiButton[] swatches = new UiButton[CardColor.values().length];
    private int scroll;

    public BankScreen(BankMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, Component.translatable(menu.mode() == BankMenu.Mode.ATM
                ? "realms_economy.ui.bank.atm_title" : "realms_economy.ui.bank.branch_title"), menu.mode() == BankMenu.Mode.ATM);
    }

    private boolean atm() {
        return menu.mode() == BankMenu.Mode.ATM;
    }

    @Override
    protected List<Component> tabs() {
        if (atm()) return List.of(tr("ui.tab.withdraw"), tr("ui.tab.deposit"), tr("ui.tab.statement"));
        return List.of(tr("ui.tab.card"), tr("ui.tab.terminal"), tr("ui.tab.large"), tr("ui.tab.terms"));
    }

    @Override
    protected boolean showsInventory(int tab) {
        return atm() && tab == TAB_DEPOSIT;
    }

    @Override
    protected void beforeTabChange(int from, int to) {
        if (amountBox != null) amountText = amountBox.getValue();
        scroll = 0;
    }

    @Override
    protected void initTab(int tab) {
        amountBox = null;
        primaryButton = secondaryButton = collectButton = cancelButton = pagePrev = pageNext = null;
        java.util.Arrays.fill(swatches, null);
        menu.setCoinSlotHidden(!(atm() && tab == TAB_DEPOSIT));
        if (atm()) {
            switch (tab) {
                case TAB_WITHDRAW -> {
                    amountBox = amountBox(72, 82, 64);
                    long[] amounts = menu.amounts();
                    for (int i = 0; i < amounts.length; i++) {
                        long value = amounts[i];
                        button(140 + i * 43, 82, 40, 14, Component.literal(CounterScreen.money(value)), UiButton.Kind.SECONDARY,
                                () -> setTypedAmount(Long.toString(value)));
                    }
                    primaryButton = primary(130, Component.empty(), () -> typed(AmountRequest.WITHDRAW));
                }
                case TAB_DEPOSIT -> {
                    amountBox = amountBox(72, 106, 64);
                    secondaryButton = button(140, 106, 100, 14, tr("ui.atm.deposit_typed_btn"), UiButton.Kind.SECONDARY,
                            () -> typed(AmountRequest.DEPOSIT));
                    primaryButton = primary(130, Component.empty(), () -> click(BankMenu.BUTTON_DEPOSIT));
                }
                default -> {
                    pagePrev = button(72, Ui.ACTION_Y, 20, Ui.ACTION_H, Component.literal("◀"), UiButton.Kind.SECONDARY, () -> scrollBy(-ROWS));
                    pageNext = button(140, Ui.ACTION_Y, 20, Ui.ACTION_H, Component.literal("▶"), UiButton.Kind.SECONDARY, () -> scrollBy(ROWS));
                }
            }
        } else {
            switch (tab) {
                case TAB_CARD -> {
                    for (int i = 0; i < swatches.length; i++) {
                        final int id = BankMenu.BUTTON_COLOR + i;
                        swatches[i] = button(SWATCH_X + (i % 3) * SWATCH_STEP, SWATCH_Y + (i / 3) * SWATCH_STEP, 19, 19,
                                Component.empty(), UiButton.Kind.SECONDARY, () -> click(id));
                    }
                    primaryButton = primary(150, Component.empty(), () -> click(BankMenu.BUTTON_CARD));
                }
                case TAB_TERMINAL -> primaryButton = primary(150, Component.empty(), () -> click(BankMenu.BUTTON_TERMINAL));
                case TAB_LARGE -> {
                    amountBox = amountBox(72, 52, 80);
                    collectButton = button(196, 92, 64, 16, tr("bank.collect_button"), UiButton.Kind.SECONDARY, () -> click(BankMenu.BUTTON_COLLECT));
                    cancelButton = button(264, 92, 44, 16, tr("ui.large.cancel"), UiButton.Kind.SECONDARY, () -> click(BankMenu.BUTTON_CANCEL));
                    primaryButton = primary(170, Component.empty(), () -> typed(AmountRequest.ORDER));
                }
                default -> {
                }
            }
        }
        refreshButtons();
    }

    private EditBox amountBox(int x, int y, int w) {
        EditBox box = addRenderableWidget(AmountInput.create(font, gx(x), gy(y), w, 14));
        box.setValue(amountText);
        box.setResponder(v -> {
            amountText = v;
            refreshButtons();
        });
        return box;
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("realms_economy." + key, args);
    }

    private void click(int buttonId) {
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, buttonId);
    }

    /** Odošle napísanú sumu (aj pre scenár screenshotov). */
    public void typed(int action) {
        long value = AmountInput.value(amountBox);
        AmountInput.send(menu.containerId, action, value);
        if (amountBox != null) amountBox.setValue("");
        amountText = "";
    }

    /** Napíše sumu do políčka aktuálnej záložky (aj pre scenár screenshotov). */
    public void setTypedAmount(String value) {
        amountText = value;
        if (amountBox != null) {
            amountBox.setValue(value);
            amountBox.setFocused(true);
            setFocused(amountBox);
        }
        refreshButtons();
    }

    /** Bankomat: otvorí záložku Výpis (true) alebo Výber (false). Ponechané pre scenár screenshotov. */
    public void openStatement(boolean open) {
        if (atm()) selectTab(open ? TAB_STATEMENT : TAB_WITHDRAW);
    }

    public boolean statementOpen() {
        return atm() && tab() == TAB_STATEMENT;
    }

    private void scrollBy(int delta) {
        BankSnapshot s = menu.snapshot();
        int lines = s == null ? 0 : s.statement().size();
        scroll = Math.max(0, Math.min(Math.max(0, lines - ROWS), scroll + delta));
        refreshButtons();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (statementOpen()) {
            scrollBy(scrollY > 0 ? -1 : (scrollY < 0 ? 1 : 0));
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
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

    private boolean cardOk(BankSnapshot s) {
        return s != null && s.cardState() == BankSnapshot.CARD_OK;
    }

    private void refreshButtons() {
        BankSnapshot s = menu.snapshot();
        long typed = amountBox == null ? 0 : AmountInput.value(amountBox);
        String money = typed > 0 ? CounterScreen.money(typed) : "";
        if (atm()) {
            switch (tab()) {
                case TAB_WITHDRAW -> {
                    primaryButton.setMessage(tr("ui.atm.withdraw_btn", money).copy());
                    primaryButton.active = cardOk(s) && typed > 0 && s.balance() >= typed && s.atmRemaining() >= typed;
                    amountBox.setEditable(cardOk(s));
                }
                case TAB_DEPOSIT -> {
                    long in = s == null ? 0 : s.inputAmount();
                    primaryButton.setMessage(tr("ui.atm.deposit_btn", in > 0 ? CounterScreen.money(in) : ""));
                    primaryButton.active = cardOk(s) && in > 0;
                    secondaryButton.active = cardOk(s) && typed > 0 && coinsInInventory() >= typed;
                }
                default -> {
                    int lines = s == null ? 0 : s.statement().size();
                    pagePrev.active = scroll > 0;
                    pageNext.active = scroll + ROWS < lines;
                }
            }
        } else {
            switch (tab()) {
                case TAB_CARD -> {
                    long fee = s == null ? 0 : s.cardFee();
                    primaryButton.setMessage(tr(cardOk(s) ? "ui.card.reissue" : "ui.card.issue", CounterScreen.money(fee)));
                    primaryButton.active = s != null && s.balance() >= fee;
                    int sel = s == null ? 0 : s.cardColor();
                    for (int i = 0; i < swatches.length; i++) swatches[i].selected(i == sel);
                }
                case TAB_TERMINAL -> {
                    long fee = s == null ? 0 : s.terminalFee();
                    primaryButton.setMessage(tr("ui.term.buy", CounterScreen.money(fee)));
                    primaryButton.active = s != null && s.balance() >= fee;
                }
                case TAB_LARGE -> {
                    primaryButton.setMessage(typed > 0
                            ? Component.literal(tr("ui.large.order").getString() + " · " + money) : tr("ui.large.order"));
                    primaryButton.active = s != null && typed > 0 && s.balance() >= typed;
                    boolean anyOrder = s != null && !s.orders().isEmpty();
                    collectButton.visible = anyOrder;
                    cancelButton.visible = anyOrder;
                    collectButton.active = anyOrder && s.orders().stream().anyMatch(o -> o.readyDay() <= s.day());
                    cancelButton.active = anyOrder;
                }
                default -> {
                }
            }
        }
    }

    @Override
    protected List<Chip> chips() {
        BankSnapshot s = menu.snapshot();
        if (s == null) return List.of();
        Component card = switch (s.cardState()) {
            case BankSnapshot.CARD_OK -> tr("bank.card_ok", s.cardNumber());
            case BankSnapshot.CARD_MISSING -> tr("bank.card_missing");
            case BankSnapshot.CARD_INVALID -> tr("bank.card_invalid");
            default -> tr("bank.card_none");
        };
        return List.of(new Chip(card, cardOk(s) ? Ui.GREEN_CHIP : Ui.RED_CHIP),
                new Chip(tr("ui.chip.account", CounterScreen.money(s.balance())), Ui.HEADER_TEXT));
    }

    @Override
    protected Status status() {
        BankSnapshot s = menu.snapshot();
        if (s == null) return new Status(tr("counter.loading"), true);
        if (!s.messageKey().isEmpty()) {
            return new Status(Component.translatable(s.messageKey(), CounterScreen.money(s.messageAmount())), s.messageOk());
        }
        return new Status(tr("ui.atm.status"), true);
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        BankSnapshot s = menu.snapshot();
        if (s == null) return;
        if (atm()) {
            switch (tab) {
                case TAB_WITHDRAW -> drawWithdraw(g, s);
                case TAB_DEPOSIT -> drawDeposit(g, s);
                default -> drawStatement(g, s);
            }
        } else {
            switch (tab) {
                case TAB_CARD -> drawCard(g, s);
                case TAB_TERMINAL -> drawTerminal(g, s);
                case TAB_LARGE -> drawLarge(g, s);
                default -> drawTerms(g, s);
            }
        }
    }

    private void drawWithdraw(GuiGraphicsExtractor g, BankSnapshot s) {
        Ui.text(g, font, tr("ui.atm.left"), 72, 24, 236, Ui.INK_SOFT);
        int w = Ui.big(g, font, CounterScreen.money(s.atmRemaining()), 72, 36, 150, Ui.INK);
        Ui.text(g, font, tr("ui.atm.of", CounterScreen.money(s.atmLimit())), 72 + w + 6, 44, 236 - w - 6, Ui.INK_SOFT);
        Ui.bar(g, 72, 57, 160, 6, s.atmLimit() <= 0 ? 0 : (double) s.atmRemaining() / s.atmLimit(), Ui.GREEN);
        if (!cardOk(s)) {
            Ui.text(g, font, tr("ui.atm.need_card"), 72, 104, 236, Ui.RED);
            Ui.text(g, font, tr("ui.atm.need_card2"), 72, 116, 236, Ui.INK_SOFT);
        }
        Ui.text(g, font, tr("bank.amount_field"), 72, 71, 236, Ui.INK_SOFT);
        Ui.text(g, font, tr("ui.atm.withdraw_hint"), 72, 148, 236, Ui.INK_SOFT);
    }

    private void drawDeposit(GuiGraphicsExtractor g, BankSnapshot s) {
        Ui.text(g, font, tr("ui.atm.put_coins"), 72, 24, 236, Ui.INK_SOFT);
        Ui.text(g, font, tr("ui.atm.in_slot"), 102, 38, 200, Ui.INK_SOFT);
        Ui.big(g, font, CounterScreen.money(s.inputAmount()), 102, 50, 200, Ui.INK);
        Ui.text(g, font, tr("ui.atm.or_typed"), 72, 94, 236, Ui.INK_SOFT);
        Ui.text(g, font, tr("ui.atm.change_hint"), 72, 126, 236, Ui.INK_SOFT);
        if (!cardOk(s)) Ui.text(g, font, tr("ui.atm.need_card"), 72, 148, 236, Ui.RED);
    }

    private void drawStatement(GuiGraphicsExtractor g, BankSnapshot s) {
        Ui.text(g, font, tr("counter.balance"), 72, 24, 236, Ui.INK_SOFT);
        Ui.big(g, font, CounterScreen.money(s.balance()), 72, 35, 236, Ui.INK);
        g.text(font, tr("bank.statement_col_day"), 72, 56, Ui.INK_SOFT, false);
        g.text(font, tr("bank.statement_col_type"), 98, 56, Ui.INK_SOFT, false);
        Ui.textRight(g, font, tr("bank.statement_col_amount").getString(), 252, 56, Ui.INK_SOFT);
        Ui.textRight(g, font, tr("bank.statement_col_balance").getString(), 310, 56, Ui.INK_SOFT);
        g.fill(72, 65, 312, 66, Ui.RULE);
        List<BankSnapshot.Line> lines = s.statement();
        if (lines.isEmpty()) g.text(font, tr("counter.statement_empty"), 72, ROWS_Y, Ui.INK_SOFT, false);
        long balance = s.balance();
        for (int i = 0; i < lines.size() && i < scroll + ROWS; i++) {
            BankSnapshot.Line line = lines.get(i);
            if (i >= scroll) {
                int y = ROWS_Y + (i - scroll) * 10;
                if ((i - scroll) % 2 == 1) g.fill(72, y - 1, 312, y + 9, Ui.PAPER_DIM);
                TxType type = TxType.values()[Math.floorMod(line.type(), TxType.values().length)];
                g.text(font, tr("counter.statement_day", line.day()), 72, y, Ui.INK_SOFT, false);
                String amount = (line.net() > 0 ? "+" : "") + CounterScreen.money(line.net());
                Ui.text(g, font, Component.translatable(type.translationKey()), 98, y, 252 - font.width(amount) - 104, Ui.INK);
                Ui.textRight(g, font, amount, 252, y, line.net() >= 0 ? Ui.GREEN : Ui.RED);
                Ui.textRight(g, font, CounterScreen.money(balance), 310, y, Ui.INK);
            }
            balance -= line.net();
        }
        int pages = Math.max(1, (lines.size() + ROWS - 1) / ROWS);
        int page = Math.min(pages, scroll / ROWS + 1);
        String p = tr("ui.page", page, pages).getString();
        g.text(font, p, 116 - font.width(p) / 2, Ui.ACTION_Y + 5, Ui.INK, false);
        int to = Math.min(lines.size(), scroll + ROWS);
        Ui.text(g, font, tr("bank.statement_range", lines.isEmpty() ? 0 : scroll + 1, to, lines.size()), 166, Ui.ACTION_Y + 5, 146, Ui.INK_SOFT);
    }

    private void drawCard(GuiGraphicsExtractor g, BankSnapshot s) {
        int sel = Math.floorMod(s.cardColor(), SWATCH.length);
        // Obrázok karty vo zvolenej farbe.
        g.fill(72, 24, 186, 92, Ui.INK_DARK);
        g.fill(73, 25, 185, 91, SWATCH[sel]);
        g.fill(73, 87, 185, 91, 0x40000000);
        g.text(font, tr("ui.card.bank"), 79, 30, 0xFFFFFFFF, false);
        g.fill(79, 44, 95, 55, Ui.BRASS_DARK);
        g.fill(80, 45, 94, 54, Ui.BRASS);
        g.text(font, tr("ui.card.word"), 79, 66, 0xFFFFFFFF, false);
        if (cardOk(s)) Ui.text(g, font, Component.literal(s.cardNumber()), 79, 77, 100, 0xFFE8E8E8);
        Ui.text(g, font, tr("ui.card.color"), SWATCH_X, 25, 100, Ui.INK_SOFT);
        for (int i = 0; i < SWATCH.length; i++) {
            int x0 = SWATCH_X + (i % 3) * SWATCH_STEP + 3;
            int y0 = SWATCH_Y + (i / 3) * SWATCH_STEP + 3;
            g.fill(x0, y0, x0 + 13, y0 + 13, SWATCH[i]);
        }
        Ui.text(g, font, Component.translatable(CardColor.byIndex(sel).translationKey()), SWATCH_X, 82, 110, Ui.INK);
        g.textWithWordWrap(font, tr(cardOk(s) ? "ui.card.hint_has" : "ui.card.hint_new"), 72, 104, 236, Ui.INK_SOFT, false);
    }

    private void drawTerminal(GuiGraphicsExtractor g, BankSnapshot s) {
        Ui.text(g, font, tr("ui.term.what"), 72, 24, 236, Ui.INK);
        Ui.card(g, 72, 36, 312, 76);
        Ui.text(g, font, tr("ui.term.l1"), 77, 41, 230, Ui.INK);
        Ui.text(g, font, tr("ui.term.l2"), 77, 52, 230, Ui.INK);
        Ui.text(g, font, tr("ui.term.l3", CounterScreen.percent(s.paymentFeeBps())), 77, 63, 230, Ui.INK);
        Ui.text(g, font, tr("terminal.price"), 72, 86, 236, Ui.INK_SOFT);
        Ui.big(g, font, CounterScreen.money(s.terminalFee()), 72, 97, 236, Ui.INK);
    }

    private void drawLarge(GuiGraphicsExtractor g, BankSnapshot s) {
        Ui.text(g, font, tr("ui.large.hint"), 72, 24, 236, Ui.INK_SOFT);
        Ui.text(g, font, tr("ui.large.hint2"), 72, 35, 236, Ui.INK_SOFT);
        Ui.text(g, font, tr("ui.large.list"), 72, 78, 236, Ui.INK_SOFT);
        if (s.orders().isEmpty()) {
            Ui.text(g, font, tr("ui.large.none"), 72, 96, 236, Ui.INK);
            return;
        }
        int y = 90;
        for (int i = 0; i < s.orders().size() && i < 4; i++) {
            BankSnapshot.Order o = s.orders().get(i);
            boolean ready = o.readyDay() <= s.day();
            Component t = ready ? tr("ui.large.ready", CounterScreen.money(o.amount()))
                    : tr("ui.large.waiting", CounterScreen.money(o.amount()), o.readyDay());
            Ui.text(g, font, t, 77, y + 6, i == 0 ? 116 : 230, ready ? Ui.GREEN : Ui.INK);
            y += 22;
        }
    }

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        BankSnapshot s = menu.snapshot();
        if (s == null || atm() || tab != TAB_LARGE) return;
        for (int i = 0; i < s.orders().size() && i < 4; i++) Ui.card(g, 72, 90 + i * 22, 312, 110 + i * 22);
    }

    private void drawTerms(GuiGraphicsExtractor g, BankSnapshot s) {
        Ui.text(g, font, tr("ui.terms.title"), 72, 24, 236, Ui.INK);
        Component[][] cells = {
                {tr("ui.terms.atm"), tr("ui.terms.per_day", CounterScreen.money(s.atmLimit()))},
                {tr("ui.terms.card"), Component.literal(CounterScreen.money(s.cardFee()))},
                {tr("ui.terms.terminal"), Component.literal(CounterScreen.money(s.terminalFee()))},
                {tr("ui.terms.payment"), Component.literal(CounterScreen.percent(s.paymentFeeBps()))},
                {tr("ui.terms.large"), tr("ui.terms.large_v")},
        };
        for (int i = 0; i < cells.length; i++) {
            int x = 72 + (i % 2) * 122;
            int y = 38 + (i / 2) * 36;
            Ui.card(g, x, y, x + 118, y + 32);
            Ui.text(g, font, cells[i][0], x + 5, y + 5, 108, Ui.INK_SOFT);
            Ui.text(g, font, cells[i][1], x + 5, y + 18, 108, Ui.INK);
        }
    }
}
