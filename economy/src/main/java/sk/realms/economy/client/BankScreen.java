package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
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
    private static final int SWATCH_X = Ui.LX0;
    private static final int SWATCH_Y = 154;
    private static final int SWATCH_STEP = 24;
    /** Výpis cez dvojstranu: riadky vľavo pod zostatkom a vpravo od vrchu. */
    private static final int ROWS_LEFT = 9;
    private static final int ROWS_RIGHT = 14;
    private static final int ROWS = ROWS_LEFT + ROWS_RIGHT;
    private static final int LEFT_ROWS_Y = 98;
    private static final int RIGHT_ROWS_Y = 36;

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
        super(menu, inventory, playerBank(title) ? title : Component.translatable(menu.mode() == BankMenu.Mode.ATM
                ? "realms_economy.ui.bank.atm_title" : "realms_economy.ui.bank.branch_title"), menu.mode() == BankMenu.Mode.ATM);
    }

    /** Bankomat a prepážka banky hráča nesú v názve meno banky (inak Mestská banka). */
    private static boolean playerBank(Component title) {
        return title.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                && t.getKey().startsWith("container.realms_economy.player_bank");
    }

    private boolean atm() {
        return menu.mode() == BankMenu.Mode.ATM;
    }

    @Override
    protected Skin skin() {
        return menu.mode() == sk.realms.economy.menu.BankMenu.Mode.ATM ? Skin.ATM : Skin.BANK;
    }

    @Override protected boolean ready() { return menu.snapshot() != null; }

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
        primaryButton = secondaryButton = collectButton = cancelButton = pagePrev = pageNext = drawButton = repayButton = null;
        java.util.Arrays.fill(swatches, null);
        menu.setCoinSlotHidden(!(atm() && tab == TAB_DEPOSIT));
        if (atm()) {
            switch (tab) {
                case TAB_WITHDRAW -> {
                    amountBox = amountBox(Ui.RX0, 76, 84);
                    long[] amounts = menu.amounts();
                    for (int i = 0; i < amounts.length; i++) {
                        long value = amounts[i];
                        button(Ui.RX0 + i * 44, 100, 41, 16, Component.literal(CounterScreen.money(value)), UiButton.Kind.SECONDARY,
                                () -> setTypedAmount(Long.toString(value)));
                    }
                    primaryButton = primary(130, Component.empty(), () -> typed(AmountRequest.WITHDRAW));
                }
                case TAB_DEPOSIT -> {
                    amountBox = amountBox(Ui.LX0, 128, 70);
                    secondaryButton = button(Ui.LX0 + 74, 128, 102, 16, tr("ui.atm.deposit_typed_btn"), UiButton.Kind.SECONDARY,
                            () -> typed(AmountRequest.DEPOSIT));
                    primaryButton = primary(130, Component.empty(), () -> click(BankMenu.BUTTON_DEPOSIT));
                }
                default -> {
                    pagePrev = button(Ui.LX0, Ui.ACTION_Y, 20, Ui.ACTION_H, Component.literal("◀"), UiButton.Kind.SECONDARY, () -> scrollBy(-ROWS));
                    pageNext = button(Ui.LX0 + 64, Ui.ACTION_Y, 20, Ui.ACTION_H, Component.literal("▶"), UiButton.Kind.SECONDARY, () -> scrollBy(ROWS));
                }
            }
        } else {
            switch (tab) {
                case TAB_CARD -> {
                    for (int i = 0; i < swatches.length; i++) {
                        final int id = BankMenu.BUTTON_COLOR + i;
                        swatches[i] = button(SWATCH_X + i * SWATCH_STEP, SWATCH_Y, 20, 20, Component.empty(), UiButton.Kind.SECONDARY, () -> click(id));
                    }
                    amountBox = amountBox(Ui.RX0, CREDIT_Y, 50);
                    drawButton = button(Ui.RX0 + 54, CREDIT_Y - 1, 46, 16, tr("ui.card.draw"), UiButton.Kind.SECONDARY, () -> credit(AmountRequest.CREDIT_DRAW));
                    repayButton = button(Ui.RX0 + 102, CREDIT_Y - 1, 74, 16, Component.empty(), UiButton.Kind.SECONDARY, () -> credit(AmountRequest.CREDIT_REPAY));
                    primaryButton = primary(150, Component.empty(), () -> click(BankMenu.BUTTON_CARD));
                }
                case TAB_TERMINAL -> primaryButton = primary(150, Component.empty(), () -> click(BankMenu.BUTTON_TERMINAL));
                case TAB_LARGE -> {
                    amountBox = amountBox(Ui.LX0, 112, 90);
                    collectButton = button(Ui.RX0, 172, 96, 16, tr("bank.collect_button"), UiButton.Kind.SECONDARY, () -> click(BankMenu.BUTTON_COLLECT));
                    cancelButton = button(Ui.RX0 + 100, 172, 60, 16, tr("ui.large.cancel"), UiButton.Kind.SECONDARY, () -> click(BankMenu.BUTTON_CANCEL));
                    primaryButton = primary(170, Component.empty(), () -> typed(AmountRequest.ORDER));
                }
                case TAB_TERMS -> primary(Ui.PAGE_W, Component.translatable("realms_economy.loan.open"), () -> click(BankMenu.BUTTON_LOANS));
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

    private static final int CREDIT_Y = 128;
    private UiButton drawButton, repayButton;

    /** Čerpanie alebo splátka kreditnej karty; splátka bez napísanej sumy = celý dlh. */
    public void credit(int action) {
        long value = AmountInput.value(amountBox);
        if (value <= 0 && action == AmountRequest.CREDIT_REPAY) value = AmountRequest.MAX;
        if (value <= 0) return;
        AmountInput.send(menu.containerId, action, value);
        amountBox.setValue("");
        amountText = "";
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
                    primaryButton.active = s != null && s.balance() >= fee && s.creditOk();
                    boolean credit = s != null && cardOk(s) && (s.creditTier() > 0 || s.creditUsed() > 0);
                    amountBox.visible = drawButton.visible = repayButton.visible = credit;
                    drawButton.active = credit && s.creditTier() > 0 && typed > 0;
                    repayButton.active = credit && s.creditUsed() > 0 && s.balance() > 0;
                    repayButton.setMessage(tr(typed > 0 ? "ui.card.repay" : "ui.card.repay_all"));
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
        return covered() >= 0 ? null : new Status(tr("ui.atm.status"), true);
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

    private static final int LW = Ui.PAGE_W;
    private static final int RW = Ui.RX1 - Ui.RX0;

    /** Pravá strana hore: zostatok účtu. */
    private void drawBalance(GuiGraphicsExtractor g, BankSnapshot s, int y) {
        Ui.label(g, font, tr("counter.balance"), Ui.RX0, y, RW, Ui.INK_SOFT);
        Ui.big(g, font, CounterScreen.money(s.balance()), Ui.RX0, y + 10, RW, Ui.INK);
    }

    private void drawWithdraw(GuiGraphicsExtractor g, BankSnapshot s) {
        Ui.label(g, font, tr("ui.atm.left"), Ui.LX0, Ui.TOP, LW, Ui.INK_SOFT);
        int w = Ui.big(g, font, CounterScreen.money(s.atmRemaining()), Ui.LX0, Ui.TOP + 10, 120, Ui.INK);
        Ui.text(g, font, tr("ui.atm.of", CounterScreen.money(s.atmLimit())), Ui.LX0 + w + 6, Ui.TOP + 18, LW - w - 6, Ui.INK_SOFT);
        Ui.bar(g, Ui.LX0, Ui.TOP + 36, LW, 7, s.atmLimit() <= 0 ? 0 : (double) s.atmRemaining() / s.atmLimit(), Ui.GREEN);
        if (!cardOk(s)) {
            Ui.text(g, font, tr("ui.atm.need_card"), Ui.LX0, Ui.TOP + 56, LW, Ui.RED);
            Ui.wrap(g, font, tr("ui.atm.need_card2"), Ui.LX0, Ui.TOP + 68, LW, Ui.INK_SOFT, 3);
        }
        drawBalance(g, s, Ui.RTOP);
        Ui.label(g, font, tr("bank.amount_field"), Ui.RX0, 66, RW, Ui.INK_SOFT);
        Ui.wrap(g, font, tr("ui.atm.withdraw_hint"), Ui.RX0, 126, RW, Ui.INK_SOFT, 3);
    }

    private void drawDeposit(GuiGraphicsExtractor g, BankSnapshot s) {
        Ui.text(g, font, tr("ui.atm.put_coins"), Ui.LX0, Ui.TOP, LW, Ui.INK);
        Ui.label(g, font, tr("ui.atm.in_slot"), Ui.LX0 + 26, BankMenu.INPUT_Y - 2, LW - 26, Ui.INK_SOFT);
        Ui.big(g, font, CounterScreen.money(s.inputAmount()), Ui.LX0 + 26, BankMenu.INPUT_Y + 7, LW - 26, Ui.INK);
        Ui.wrap(g, font, tr("ui.atm.or_typed"), Ui.LX0, 104, LW, Ui.INK_SOFT, 2);
        Ui.wrap(g, font, tr("ui.atm.change_hint"), Ui.LX0, 150, LW, Ui.INK_SOFT, 2);
        if (!cardOk(s)) Ui.text(g, font, tr("ui.atm.need_card"), Ui.LX0, 178, LW, Ui.RED);
        drawBalance(g, s, Ui.RTOP);
        Ui.label(g, font, tr("ui.atm.inventory"), Ui.RX0, INVENTORY_TOP, RW, Ui.INK_SOFT);
    }

    private void statementHeader(GuiGraphicsExtractor g, int x0, int y) {
        int x1 = x0 + LW;
        Ui.label(g, font, tr("bank.statement_col_day"), x0, y, 26, Ui.INK_SOFT);
        Ui.label(g, font, tr("bank.statement_col_type"), x0 + 30, y, 60, Ui.INK_SOFT);
        Ui.labelRight(g, font, tr("bank.statement_col_amount").getString(), x1 - 46, y, Ui.INK_SOFT);
        Ui.labelRight(g, font, tr("bank.statement_col_balance").getString(), x1, y, Ui.INK_SOFT);
        Ui.rule(g, x0, x1, y + 9);
    }

    private void drawStatement(GuiGraphicsExtractor g, BankSnapshot s) {
        Ui.label(g, font, tr("counter.balance"), Ui.LX0, Ui.TOP, LW, Ui.INK_SOFT);
        Ui.big(g, font, CounterScreen.money(s.balance()), Ui.LX0, Ui.TOP + 10, LW, Ui.INK);
        statementHeader(g, Ui.LX0, LEFT_ROWS_Y - 12);
        statementHeader(g, Ui.RX0, Ui.RTOP);
        List<BankSnapshot.Line> lines = s.statement();
        if (lines.isEmpty()) Ui.text(g, font, tr("counter.statement_empty"), Ui.LX0, LEFT_ROWS_Y, LW, Ui.INK_SOFT);
        long balance = s.balance();
        for (int i = 0; i < lines.size() && i < scroll + ROWS; i++) {
            BankSnapshot.Line line = lines.get(i);
            if (i >= scroll) {
                int k = i - scroll;
                int x0 = k < ROWS_LEFT ? Ui.LX0 : Ui.RX0;
                int y = k < ROWS_LEFT ? LEFT_ROWS_Y + k * Ui.LINE : RIGHT_ROWS_Y + (k - ROWS_LEFT) * Ui.LINE;
                int x1 = x0 + LW;
                if (k % 2 == 1) g.fill(x0, y - 2, x1, y + 9, Ui.HOVER);
                TxType type = TxType.values()[Math.floorMod(line.type(), TxType.values().length)];
                Ui.text(g, font, tr("counter.statement_day", line.day()), x0, y, 30, Ui.INK_SOFT);
                String amount = (line.net() > 0 ? "+" : "") + CounterScreen.money(line.net());
                Ui.text(g, font, Component.translatable(type.translationKey()), x0 + 30, y, LW - 30 - 46 - Ui.width(font, amount) - 4, Ui.INK);
                Ui.textRight(g, font, amount, x1 - 46, y, line.net() >= 0 ? Ui.GREEN : Ui.RED);
                Ui.textRight(g, font, CounterScreen.money(balance), x1, y, Ui.INK);
            }
            balance -= line.net();
        }
        int pages = Math.max(1, (lines.size() + ROWS - 1) / ROWS);
        int page = Math.min(pages, scroll / ROWS + 1);
        String p = tr("ui.page", page, pages).getString();
        Ui.text(g, font, p, Ui.LX0 + 42 - Ui.width(font, p) / 2, Ui.ACTION_Y + 4, 40, Ui.INK);
        int to = Math.min(lines.size(), scroll + ROWS);
        Ui.text(g, font, tr("bank.statement_range", lines.isEmpty() ? 0 : scroll + 1, to, lines.size()), Ui.LX0 + 92, Ui.ACTION_Y + 4, LW - 92, Ui.INK_SOFT);
    }

    private void drawCard(GuiGraphicsExtractor g, BankSnapshot s) {
        int sel = Math.floorMod(s.cardColor(), SWATCH.length);
        // Obrázok karty vo zvolenej farbe.
        int x0 = Ui.LX0 + 8;
        int y0 = Ui.TOP + 4;
        g.fill(x0, y0, x0 + 140, y0 + 84, Ui.OUTLINE);
        g.fill(x0 + 1, y0 + 1, x0 + 139, y0 + 83, SWATCH[sel]);
        g.fill(x0 + 1, y0 + 1, x0 + 139, y0 + 2, 0x40FFFFFF);
        g.fill(x0 + 1, y0 + 78, x0 + 139, y0 + 83, 0x40000000);
        Ui.label(g, font, tr("ui.card.bank"), x0 + 8, y0 + 8, 124, 0xFFFFFFFF);
        g.fill(x0 + 8, y0 + 24, x0 + 26, y0 + 37, Ui.BRASS_DARK);
        g.fill(x0 + 9, y0 + 25, x0 + 25, y0 + 36, Ui.BRASS);
        Ui.title(g, font, tr("ui.card.word"), x0 + 8, y0 + 46, 124, 0xFFFFFFFF);
        if (cardOk(s)) Ui.label(g, font, Component.literal(s.cardNumber()), x0 + 8, y0 + 66, 124, 0xFFE8E8E8);
        Ui.label(g, font, tr("ui.card.color"), SWATCH_X, SWATCH_Y - 11, 60, Ui.INK_SOFT);
        Ui.text(g, font, Component.translatable(CardColor.byIndex(sel).translationKey()), SWATCH_X + 64, SWATCH_Y - 12, LW - 64, Ui.INK);
        for (int i = 0; i < SWATCH.length; i++) {
            int sx = SWATCH_X + i * SWATCH_STEP + 4;
            g.fill(sx, SWATCH_Y + 4, sx + 12, SWATCH_Y + 16, SWATCH[i]);
        }
        boolean creditSel = s.creditLimit() > 0;
        Ui.wrap(g, font, tr(creditSel ? "ui.card.hint_credit" : cardOk(s) ? "ui.card.hint_has" : "ui.card.hint_new"), Ui.RX0, Ui.RTOP, RW, Ui.INK, 5);
        if (creditSel && !s.creditOk()) {
            Ui.wrap(g, font, tr(sel == CardColor.SILVER.ordinal() ? "ui.card.platinum_no" : "ui.card.gold_no"), Ui.RX0, 78, RW, Ui.RED, 4);
        } else if (creditSel) {
            Ui.label(g, font, tr("ui.card.limit"), Ui.RX0, 78, RW, Ui.INK_SOFT);
            String rate = s.creditRatePct10() / 10 + "," + s.creditRatePct10() % 10;
            Ui.text(g, font, tr("ui.card.limit_line", CounterScreen.money(s.creditLimit()), rate), Ui.RX0, 88, RW, Ui.INK);
        }
        if (cardOk(s) && (s.creditTier() > 0 || s.creditUsed() > 0) && (s.creditOk() || !creditSel)) {
            Ui.label(g, font, tr("ui.card.debt"), Ui.RX0, 102, RW, Ui.INK_SOFT);
            Ui.text(g, font, s.creditUsed() <= 0 ? tr("ui.card.debt_none")
                    : tr("ui.card.debt_line", CounterScreen.money(s.creditUsed()), CounterScreen.money(s.creditDue()), Math.max(0, s.creditDueDay() - s.day())),
                    Ui.RX0, 112, RW, s.creditUsed() > 0 ? Ui.RED : Ui.INK);
        }
        Ui.label(g, font, tr("ui.terms.card"), Ui.RX0, 150, RW, Ui.INK_SOFT);
        Ui.big(g, font, CounterScreen.money(s.cardFee()), Ui.RX0, 160, RW, Ui.INK);
    }

    private void drawTerminal(GuiGraphicsExtractor g, BankSnapshot s) {
        Ui.text(g, font, tr("ui.term.what"), Ui.LX0, Ui.TOP, LW, Ui.INK);
        int y = Ui.TOP + 16;
        y += Ui.wrap(g, font, tr("ui.term.l1"), Ui.LX0, y, LW, Ui.INK_SOFT, 3) + 4;
        y += Ui.wrap(g, font, tr("ui.term.l2"), Ui.LX0, y, LW, Ui.INK_SOFT, 3) + 4;
        Ui.wrap(g, font, tr("ui.term.l3", CounterScreen.percent(s.paymentFeeBps())), Ui.LX0, y, LW, Ui.INK_SOFT, 3);
        drawBalance(g, s, Ui.RTOP);
        Ui.label(g, font, tr("terminal.price"), Ui.RX0, 150, RW, Ui.INK_SOFT);
        Ui.big(g, font, CounterScreen.money(s.terminalFee()), Ui.RX0, 160, RW, Ui.INK);
    }

    private void drawLarge(GuiGraphicsExtractor g, BankSnapshot s) {
        int y = Ui.TOP;
        y += Ui.wrap(g, font, tr("ui.large.hint"), Ui.LX0, y, LW, Ui.INK, 2) + 2;
        Ui.wrap(g, font, tr("ui.large.hint2"), Ui.LX0, y, LW, Ui.INK_SOFT, 3);
        Ui.label(g, font, tr("bank.amount_field"), Ui.LX0, 102, LW, Ui.INK_SOFT);
        Ui.label(g, font, tr("ui.large.list"), Ui.RX0, Ui.RTOP, RW, Ui.INK_SOFT);
        if (s.orders().isEmpty()) {
            Ui.text(g, font, tr("ui.large.none"), Ui.RX0, Ui.RTOP + 14, RW, Ui.INK);
            return;
        }
        for (int i = 0; i < s.orders().size() && i < 5; i++) {
            BankSnapshot.Order o = s.orders().get(i);
            boolean ready = o.readyDay() <= s.day();
            Component t = ready ? tr("ui.large.ready", CounterScreen.money(o.amount()))
                    : tr("ui.large.waiting", CounterScreen.money(o.amount()), o.readyDay());
            Ui.text(g, font, t, Ui.RX0 + 5, Ui.RTOP + 18 + i * 24, RW - 10, ready ? Ui.GREEN : Ui.INK);
        }
    }

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        BankSnapshot s = menu.snapshot();
        if (s == null || atm() || tab != TAB_LARGE) return;
        for (int i = 0; i < s.orders().size() && i < 5; i++) Ui.card(g, Ui.RX0, Ui.RTOP + 12 + i * 24, Ui.RX1, Ui.RTOP + 32 + i * 24);
    }

    private void drawTerms(GuiGraphicsExtractor g, BankSnapshot s) {
        Component[][] rows = {
                {tr("ui.terms.atm"), tr("ui.terms.per_day", CounterScreen.money(s.atmLimit()))},
                {tr("ui.terms.card"), Component.literal(CounterScreen.money(s.cardFee()))},
                {tr("ui.terms.terminal"), Component.literal(CounterScreen.money(s.terminalFee()))},
                {tr("ui.terms.payment"), Component.literal(CounterScreen.percent(s.paymentFeeBps()))},
                {tr("ui.terms.large"), tr("ui.terms.large_v")},
        };
        Ui.text(g, font, tr("ui.terms.title"), Ui.LX0, Ui.TOP, LW, Ui.INK_SOFT);
        for (int i = 0; i < rows.length; i++) {
            int y = Ui.TOP + 18 + i * 18;
            String v = rows[i][1].getString();
            Ui.text(g, font, rows[i][0], Ui.LX0, y, LW - Ui.width(font, v, Ui.BOLD) - 6, Ui.INK);
            Ui.boldRight(g, font, v, Ui.LX1, y, Ui.INK);
            Ui.rule(g, Ui.LX0, Ui.LX1, y + 12);
        }
        drawBalance(g, s, Ui.RTOP);
    }
}
