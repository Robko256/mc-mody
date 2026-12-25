package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.PlayerBankMenu;
import sk.realms.economy.net.PlayerBankRequest;
import sk.realms.economy.net.PlayerBankSnapshot;
import sk.realms.economy.npc.BankProducts;

/**
 * Pobočka banky hráča v knihe REALMS. Vlastník: Prehľad, Produkty (konfigurátor so šablónami), Úvery (žiadosti
 * nad hranicou automatu), Peniaze (vklad a výber nad minimum), Pre klientov. Ostatní hráči: Cenník a Môj účet.
 * Všetky čísla prichádzajú zo servera; klient nič nepočíta.
 */
public class PlayerBankScreen extends FramedScreen<PlayerBankMenu> {
    public static final int TAB_OVERVIEW = 0, TAB_PRODUCTS = 1, TAB_LOANS = 2, TAB_MONEY = 3, TAB_CLIENT = 4;

    /** Polia konfigurátora: kľúč, jednotka (0 €, 1 %, 2 týždne). Poradie = {@link BankProducts#field}. */
    private static final String[] FIELD_KEYS = {"current_fee", "savings_rate", "savings_min", "early_withdrawal", "loan_rate",
            "loan_term", "auto_max", "installment", "card_fee", "terminal_fee", "payment_fee", "atm_limit"};
    private static final int[] FIELD_UNIT = {0, 1, 0, 1, 1, 2, 0, 1, 0, 0, 1, 0};
    private static final int ROW_H = 12;

    private int selectedField;
    private int selectedLoan;
    private EditBox valueBox;
    private String valueText = "";
    private UiButton primaryButton;
    private UiButton secondaryButton;

    public PlayerBankScreen(PlayerBankMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, false);
    }

    /** Prehľad zo servera: otvorená obrazovka si ho vezme, inak sa nič nedeje. */
    public static void accept(PlayerBankSnapshot s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof PlayerBankScreen screen) {
            boolean ownerChanged = screen.menu.snapshot() == null || screen.menu.snapshot().owner() != s.owner();
            screen.menu.setSnapshot(s);
            screen.statusHidden = false;
            if (ownerChanged) screen.reopen(0);
            else screen.refreshButtons();
        }
    }

    private PlayerBankSnapshot snap() {
        return menu.snapshot();
    }

    private boolean owner() {
        PlayerBankSnapshot s = snap();
        return s != null && s.owner();
    }

    /** Ostatní hráči majú len dve záložky: Cenník (0) a Môj účet (1 → TAB_CLIENT). */
    private int logical(int tab) {
        if (owner()) return tab;
        return tab == 0 ? TAB_PRODUCTS : TAB_CLIENT;
    }

    @Override
    protected List<Component> tabs() {
        if (!owner()) return List.of(tr("pbank.tab.prices"), tr("pbank.tab.account"));
        return List.of(tr("pbank.tab.overview"), tr("pbank.tab.products"), tr("pbank.tab.loans"), tr("pbank.tab.money"),
                tr("pbank.tab.client"));
    }

    @Override
    protected sk.realms.economy.client.ui.Skin skin() {
        return sk.realms.economy.client.ui.Skin.BANK;
    }

    @Override
    protected Component subtitle() {
        return tr("pbank.subtitle", title.getString());
    }

    @Override
    protected void beforeTabChange(int from, int to) {
        statusHidden = true;
        if (valueBox != null) valueText = valueBox.getValue();
    }

    @Override
    protected void initTab(int tab) {
        valueBox = null;
        primaryButton = secondaryButton = null;
        switch (logical(tab)) {
            case TAB_OVERVIEW -> primary(Ui.PAGE_W, Component.translatable("realms_economy.loan.open_owner"), () -> send(PlayerBankRequest.OPEN_LOANS, 0, 0, ""));
            case TAB_PRODUCTS -> {
                if (!owner()) primary(Ui.PAGE_W, Component.translatable("realms_economy.loan.open"), () -> send(PlayerBankRequest.OPEN_LOANS, 0, 0, ""));
                if (owner()) {
                    BankProducts.Template[] all = BankProducts.Template.values();
                    for (int i = 0; i < all.length; i++) {
                        final int index = i;
                        button(Ui.LX0 + i * 59, Ui.TOP, 56, 14, tr("pbank.template." + all[i].key()), UiButton.Kind.SECONDARY,
                                () -> send(PlayerBankRequest.TEMPLATE, index, 0, ""));
                    }
                    valueBox = addRenderableWidget(new EditBox(font, gx(Ui.RX0), gy(132), 90, 14, tr("pbank.value_field")));
                    valueBox.setMaxLength(13);
                    valueBox.setFilter(v -> v.matches("[0-9]*([.,][0-9]{0,2})?"));
                    valueBox.setValue(valueText);
                    valueBox.setResponder(v -> {
                        valueText = v;
                        refreshButtons();
                    });
                    primaryButton = primary(150, Component.empty(), this::saveField);
                }
            }
            case TAB_LOANS -> {
                primaryButton = primary(110, tr("pbank.loan.approve"), () -> decide(true));
                secondaryButton = button(Ui.RX0 + 114, Ui.ACTION_Y, 62, Ui.ACTION_H, tr("pbank.loan.reject"), UiButton.Kind.DANGER, () -> decide(false));
            }
            case TAB_MONEY -> {
                valueBox = addRenderableWidget(AmountInput.create(font, gx(Ui.RX0), gy(96), 100, 14));
                valueBox.setValue(valueText.replaceAll("[^0-9]", ""));
                valueBox.setResponder(v -> {
                    valueText = v;
                    refreshButtons();
                });
                primaryButton = primary(110, Component.empty(), () -> money(PlayerBankRequest.WITHDRAW));
                secondaryButton = button(Ui.RX0 + 114, Ui.ACTION_Y, 62, Ui.ACTION_H, tr("pbank.money.deposit_btn"), UiButton.Kind.SECONDARY,
                        () -> money(PlayerBankRequest.DEPOSIT));
            }
            case TAB_CLIENT -> {
                primaryButton = primary(176, Component.empty(), () -> {
                    PlayerBankSnapshot s = snap();
                    if (s != null && s.client()) send(PlayerBankRequest.OPEN_COUNTER, 0, 0, "");
                    else send(PlayerBankRequest.MOVE_ACCOUNT, 0, 0, "");
                });
            }
            default -> {
            }
        }
        refreshButtons();
    }

    private int hoverRow = -1;
    /** Správa o výsledku patrí k záložke, kde vznikla; po prepnutí záložky zmizne. */
    private boolean statusHidden;

    /** Riadok zoznamu (produkty alebo úvery) pod myšou, -1 mimo. Riadky sú kreslené, nie tlačidlá. */
    private int rowAt(double mx, double my) {
        int rx = (int) mx - leftPos, ry = (int) my - topPos;
        if (rx < Ui.LX0 - 2 || rx > Ui.LX1 + 2) return -1;
        int tab = logical(tab());
        if (tab == TAB_PRODUCTS && owner()) {
            int i = Math.floorDiv(ry - rowY(0) + 2, ROW_H);
            return i >= 0 && i < BankProducts.FIELDS ? i : -1;
        }
        if (tab == TAB_LOANS) {
            int i = Math.floorDiv(ry - (Ui.TOP + 12), ROW_H);
            return i >= 0 && i < Math.min(9, loanList().size()) ? i : -1;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            int i = rowAt(event.x(), event.y());
            if (i >= 0) {
                if (logical(tab()) == TAB_PRODUCTS) selectField(i);
                else selectLoan(i);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void mouseMoved(double mx, double my) {
        hoverRow = rowAt(mx, my);
        super.mouseMoved(mx, my);
    }

    private static int rowY(int i) {
        return Ui.TOP + 20 + i * ROW_H;
    }

    private void selectField(int i) {
        selectedField = i;
        valueText = "";
        if (valueBox != null) valueBox.setValue("");
        refreshButtons();
    }

    public void selectLoan(int i) {
        selectedLoan = i;
        refreshButtons();
    }

    private void send(int action, int field, long value, String firm) {
        ClientPacketDistributor.sendToServer(new PlayerBankRequest(menu.pos(), action, field, value, firm));
    }

    /** Uloží napísanú hodnotu vybraného poľa (aj pre scenár screenshotov). */
    public void saveField() {
        long v = parse(valueText, FIELD_UNIT[selectedField] == 1);
        if (v < 0) return;
        send(PlayerBankRequest.SET_PRODUCT, selectedField, v, "");
        valueText = "";
        if (valueBox != null) valueBox.setValue("");
    }

    /** Pre scenár screenshotov: vyber pole a napíš hodnotu. */
    public void typeField(int field, String value) {
        selectField(field);
        valueText = value;
        if (valueBox != null) valueBox.setValue(value);
        refreshButtons();
    }

    private void money(int action) {
        long v = parse(valueText, false);
        if (v <= 0) return;
        send(action, 0, v, "");
        valueText = "";
        if (valueBox != null) valueBox.setValue("");
    }

    /** Pre scenár screenshotov: napíš sumu na záložke Peniaze. */
    public void typeAmount(String value) {
        valueText = value;
        if (valueBox != null) valueBox.setValue(value);
        refreshButtons();
    }

    private void decide(boolean approve) {
        PlayerBankSnapshot.Loan l = loanAt(selectedLoan);
        if (l != null && l.amount() > 0) send(approve ? PlayerBankRequest.APPROVE : PlayerBankRequest.REJECT, 0, 0, l.firmId());
    }

    /** Celé eurá, alebo percentá s najviac dvomi desatinami (→ bázické body). −1 pri chybe. */
    static long parse(String s, boolean percent) {
        if (s == null || s.isEmpty()) return -1;
        String t = s.replace(',', '.');
        try {
            if (!percent) return t.contains(".") ? -1 : Long.parseLong(t);
            return Math.round(Double.parseDouble(t) * 100);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Žiadosti (prvé) a bežiace úvery v jednom zozname. */
    private List<PlayerBankSnapshot.Loan> loanList() {
        PlayerBankSnapshot s = snap();
        List<PlayerBankSnapshot.Loan> out = new ArrayList<>();
        if (s == null) return out;
        out.addAll(s.pending());
        out.addAll(s.loans());
        return out;
    }

    private PlayerBankSnapshot.Loan loanAt(int i) {
        List<PlayerBankSnapshot.Loan> all = loanList();
        return i >= 0 && i < all.size() ? all.get(i) : null;
    }

    private void refreshButtons() {
        PlayerBankSnapshot s = snap();
        int t = logical(tab());
        if (primaryButton == null || s == null) return;
        switch (t) {
            case TAB_PRODUCTS -> {
                long v = parse(valueText, FIELD_UNIT[selectedField] == 1);
                primaryButton.active = v >= 0;
                primaryButton.setMessage(v >= 0 ? tr("pbank.save_value", format(selectedField, v)) : tr("pbank.save"));
            }
            case TAB_LOANS -> {
                PlayerBankSnapshot.Loan l = loanAt(selectedLoan);
                boolean request = l != null && l.amount() > 0;
                primaryButton.active = request;
                primaryButton.setMessage(request ? tr("pbank.loan.approve_amount", CounterScreen.money(l.amount())) : tr("pbank.loan.approve"));
                if (secondaryButton != null) secondaryButton.active = request;
            }
            case TAB_MONEY -> {
                long v = parse(valueText, false);
                primaryButton.active = v > 0 && v <= s.stat(PlayerBankSnapshot.WITHDRAWABLE);
                primaryButton.setMessage(v > 0 ? tr("pbank.money.withdraw_amount", CounterScreen.money(v)) : tr("pbank.money.withdraw"));
                if (secondaryButton != null) secondaryButton.active = v > 0 && v <= s.balance();
            }
            case TAB_CLIENT -> {
                primaryButton.active = s.active();
                primaryButton.setMessage(s.client() ? tr("pbank.client.counter") : tr("pbank.client.move"));
            }
            default -> {
            }
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshButtons();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (valueBox != null && AmountInput.consumesKey(valueBox, event)) return true;
        return super.keyPressed(event);
    }

    // ---------------------------------------------------------------- kreslenie

    @Override
    protected List<Chip> chips() {
        PlayerBankSnapshot s = snap();
        if (s == null) return List.of();
        List<Chip> out = new ArrayList<>();
        if (s.stat(PlayerBankSnapshot.PANIC) > 0) out.add(new Chip(tr("pbank.chip.panic"), Ui.RED_CHIP));
        out.add(new Chip(s.client() ? tr("pbank.chip.client") : tr("pbank.chip.not_client"), s.client() ? Ui.GREEN_CHIP : Ui.HEADER_TEXT));
        out.add(new Chip(tr("ui.chip.account", CounterScreen.money(s.balance())), Ui.HEADER_TEXT));
        return out;
    }

    @Override
    protected Status status() {
        PlayerBankSnapshot s = snap();
        if (s == null) return new Status(tr("pbank.loading"), true);
        if (s.message().isEmpty() || statusHidden) return null;
        return new Status(Component.translatable(s.message(), CounterScreen.money(s.messageAmount())), s.messageOk());
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        PlayerBankSnapshot s = snap();
        if (s == null) return;
        if (s.bankId().isEmpty()) {
            Ui.wrap(g, font, tr("pbank.missing"), Ui.LX0, Ui.TOP, Ui.PAGE_W, Ui.INK_SOFT, 4);
            return;
        }
        switch (logical(tab)) {
            case TAB_OVERVIEW -> drawOverview(g, s);
            case TAB_PRODUCTS -> drawProducts(g, s);
            case TAB_LOANS -> drawLoans(g, s);
            case TAB_MONEY -> drawMoney(g, s);
            default -> drawClient(g, s);
        }
    }

    private void drawOverview(GuiGraphicsExtractor g, PlayerBankSnapshot s) {
        int lw = Ui.PAGE_W;
        Ui.label(g, font, tr("pbank.reserves"), Ui.LX0, Ui.TOP, lw, Ui.INK_SOFT);
        Ui.big(g, font, CounterScreen.money(s.stat(PlayerBankSnapshot.RESERVES)), Ui.LX0, Ui.TOP + 10, lw, Ui.INK);
        long required = s.stat(PlayerBankSnapshot.REQUIRED);
        long reserves = s.stat(PlayerBankSnapshot.RESERVES);
        boolean short_ = reserves < required;
        Ui.text(g, font, tr("pbank.required", CounterScreen.money(required)), Ui.LX0, Ui.TOP + 30, lw, short_ ? Ui.RED : Ui.INK_SOFT);
        Ui.bar(g, Ui.LX0, Ui.TOP + 42, lw, 5, required <= 0 ? 1 : Math.min(1, reserves / (double) Math.max(1, required * 3)),
                short_ ? Ui.RED : Ui.GREEN);
        int y = Ui.TOP + 54;
        row(g, Ui.LX0, y, lw, tr("pbank.deposits"), CounterScreen.money(s.stat(PlayerBankSnapshot.DEPOSITS)));
        row(g, Ui.LX0, y += ROW_H, lw, tr("pbank.share"), CounterScreen.percent((int) s.stat(PlayerBankSnapshot.SHARE)));
        row(g, Ui.LX0, y += ROW_H, lw, tr("pbank.clients"), I18n.get("realms_economy.pbank.clients_value",
                s.stat(PlayerBankSnapshot.HOUSEHOLDS), s.stat(PlayerBankSnapshot.PLAYERS)));
        row(g, Ui.LX0, y += ROW_H, lw, tr("pbank.loans"), CounterScreen.money(s.stat(PlayerBankSnapshot.LOANS)));
        row(g, Ui.LX0, y += ROW_H, lw, tr("pbank.room"), CounterScreen.money(s.stat(PlayerBankSnapshot.ROOM)));
        row(g, Ui.LX0, y += ROW_H, lw, tr("pbank.reputation"), I18n.get("realms_economy.pbank.of_100", s.stat(PlayerBankSnapshot.REPUTATION)));
        row(g, Ui.LX0, y += ROW_H, lw, tr("pbank.network"), I18n.get("realms_economy.pbank.network_value",
                s.stat(PlayerBankSnapshot.BRANCHES), s.stat(PlayerBankSnapshot.ATMS)));

        int rw = Ui.RX1 - Ui.RX0;
        Ui.label(g, font, tr("pbank.result_week"), Ui.RX0, Ui.RTOP, rw, Ui.INK_SOFT);
        long week = s.stat(PlayerBankSnapshot.LAST_WEEK);
        Ui.big(g, font, CounterScreen.money(week), Ui.RX0, Ui.RTOP + 10, rw, week < 0 ? Ui.RED : Ui.INK);
        Ui.text(g, font, tr("pbank.result_now", CounterScreen.money(s.stat(PlayerBankSnapshot.THIS_WEEK))), Ui.RX0, Ui.RTOP + 30, rw, Ui.INK_SOFT);
        int ry = Ui.RTOP + 48;
        row(g, Ui.RX0, ry, rw, tr("pbank.cb_loan"), CounterScreen.money(s.stat(PlayerBankSnapshot.CB_LOAN)));
        row(g, Ui.RX0, ry += ROW_H, rw, tr("pbank.strikes"), Long.toString(s.stat(PlayerBankSnapshot.STRIKES)));
        row(g, Ui.RX0, ry += ROW_H, rw, tr("pbank.pending"), Integer.toString(s.pending().size()));
        Ui.rule(g, Ui.RX0, Ui.RX1, ry + 16);
        Ui.wrap(g, font, verdict(s), Ui.RX0, ry + 22, rw, Ui.INK, 6);
    }

    /** Jedna veta „čo teraz“ podľa najdôležitejšieho problému. */
    private Component verdict(PlayerBankSnapshot s) {
        if (!s.active()) return tr("pbank.why.failed");
        if (s.stat(PlayerBankSnapshot.BRANCHES) + s.stat(PlayerBankSnapshot.ATMS) == 0) return tr("pbank.why.no_network");
        if (s.stat(PlayerBankSnapshot.PANIC) > 0) return tr("pbank.why.panic");
        if (s.stat(PlayerBankSnapshot.RESERVES) < s.stat(PlayerBankSnapshot.REQUIRED)) return tr("pbank.why.reserves");
        if (!s.pending().isEmpty()) return tr("pbank.why.pending", s.pending().size());
        if (s.stat(PlayerBankSnapshot.HOUSEHOLDS) == 0) return tr("pbank.why.no_clients");
        if (s.stat(PlayerBankSnapshot.LAST_WEEK) < 0) return tr("pbank.why.loss");
        return tr("pbank.why.ok");
    }

    private void drawProducts(GuiGraphicsExtractor g, PlayerBankSnapshot s) {
        int lw = Ui.PAGE_W;
        boolean edit = s.owner();
        int top = edit ? 0 : -20;
        for (int i = 0; i < BankProducts.FIELDS; i++) {
            int y = rowY(i) + top;
            boolean sel = edit && i == selectedField;
            if (sel) Ui.selected(g, Ui.LX0 - 2, y - 2, Ui.LX1 + 2, y + ROW_H - 3);
            if (!sel && edit && hoverRow == i) g.fill(Ui.LX0 - 2, y - 2, Ui.LX1 + 2, y + ROW_H - 3, 0x18A07840);
            Ui.text(g, font, tr("pbank.short." + FIELD_KEYS[i]), Ui.LX0, y, lw - 60, Ui.INK);
            Ui.boldRight(g, font, format(i, s.product(i)), Ui.LX1, y, Ui.INK);
        }
        int rw = Ui.RX1 - Ui.RX0;
        int field = edit ? selectedField : -1;
        if (field < 0) {
            Ui.label(g, font, tr("pbank.prices_note_title"), Ui.RX0, Ui.RTOP, rw, Ui.INK_SOFT);
            Ui.wrap(g, font, tr("pbank.prices_note"), Ui.RX0, Ui.RTOP + 12, rw, Ui.INK, 8);
            return;
        }
        Ui.label(g, font, tr("pbank.field." + FIELD_KEYS[field]), Ui.RX0, Ui.RTOP, rw, Ui.INK_SOFT);
        Ui.big(g, font, format(field, s.product(field)), Ui.RX0, Ui.RTOP + 10, rw, Ui.INK);
        Ui.wrap(g, font, tr("pbank.help." + FIELD_KEYS[field]), Ui.RX0, Ui.RTOP + 32, rw, Ui.INK, 7);
        Ui.label(g, font, tr(FIELD_UNIT[field] == 1 ? "pbank.type_percent" : FIELD_UNIT[field] == 2 ? "pbank.type_weeks" : "pbank.type_euro"),
                Ui.RX0, 120, rw, Ui.INK_SOFT);
        boolean over = s.product(field) > BankProducts.usual(field);
        Ui.wrap(g, font, over ? tr(BankProducts.scaresClients(field) ? "pbank.over.clients" : "pbank.over.loss", format(field, BankProducts.usual(field)))
                : tr("pbank.usual", format(field, BankProducts.usual(field))), Ui.RX0, 141, rw, over ? Ui.RED : Ui.STAMP, 2);
        Ui.wrap(g, font, tr("pbank.estimate", s.stat(PlayerBankSnapshot.TARGET), s.stat(PlayerBankSnapshot.HOUSEHOLDS)), Ui.RX0, 163, rw, Ui.INK_SOFT, 3);
    }

    private void drawLoans(GuiGraphicsExtractor g, PlayerBankSnapshot s) {
        int lw = Ui.PAGE_W;
        List<PlayerBankSnapshot.Loan> all = loanList();
        Ui.label(g, font, tr("pbank.loans_list", s.pending().size(), s.loans().size()), Ui.LX0, Ui.TOP, lw, Ui.INK_SOFT);
        if (all.isEmpty()) Ui.wrap(g, font, tr("pbank.loans_empty"), Ui.LX0, Ui.TOP + 14, lw, Ui.INK_SOFT, 4);
        for (int i = 0; i < Math.min(9, all.size()); i++) {
            PlayerBankSnapshot.Loan l = all.get(i);
            int y = Ui.TOP + 14 + i * ROW_H;
            if (i == selectedLoan) Ui.selected(g, Ui.LX0 - 2, y - 2, Ui.LX1 + 2, y + ROW_H - 3);
            else if (hoverRow == i) g.fill(Ui.LX0 - 2, y - 2, Ui.LX1 + 2, y + ROW_H - 3, 0x18A07840);
            boolean request = l.amount() > 0;
            Ui.text(g, font, firmName(l), Ui.LX0, y, lw - 66, request ? Ui.STAMP : Ui.INK);
            Ui.boldRight(g, font, CounterScreen.money(request ? l.amount() : l.debt()), Ui.LX1, y, request ? Ui.STAMP : Ui.INK);
        }
        int rw = Ui.RX1 - Ui.RX0;
        PlayerBankSnapshot.Loan l = loanAt(selectedLoan);
        if (l == null) {
            Ui.wrap(g, font, tr("pbank.loan.how", CounterScreen.money(s.product(6)), CounterScreen.percent((int) s.product(7))),
                    Ui.RX0, Ui.RTOP, rw, Ui.INK, 10);
            return;
        }
        boolean request = l.amount() > 0;
        Ui.label(g, font, request ? tr("pbank.loan.request") : tr("pbank.loan.running"), Ui.RX0, Ui.RTOP, rw, Ui.INK_SOFT);
        Ui.title(g, font, Component.literal(firmName(l)), Ui.RX0, Ui.RTOP + 10, rw, Ui.INK);
        int y = Ui.RTOP + 30;
        if (request) row(g, Ui.RX0, y, rw, tr("pbank.loan.wants"), CounterScreen.money(l.amount()));
        row(g, Ui.RX0, y += request ? ROW_H : 0, rw, tr("pbank.loan.debt"), CounterScreen.money(l.debt()));
        row(g, Ui.RX0, y += ROW_H, rw, tr("pbank.loan.revenue"), CounterScreen.money(l.revenue()));
        row(g, Ui.RX0, y += ROW_H, rw, tr("pbank.loan.installment"), CounterScreen.money(l.installment()));
        int ratio = l.revenue() <= 0 ? 10_000 : (int) Math.min(10_000, l.installment() * 10_000 / l.revenue());
        boolean risky = ratio > s.product(7);
        row(g, Ui.RX0, y += ROW_H, rw, tr("pbank.loan.ratio"), CounterScreen.percent(ratio));
        Ui.wrap(g, font, request ? tr(risky ? "pbank.loan.risky" : "pbank.loan.safe") : tr("pbank.loan.distress." + Math.min(3, l.extra())),
                Ui.RX0, y + 18, rw, risky ? Ui.RED : Ui.INK, 4);
    }

    private void drawMoney(GuiGraphicsExtractor g, PlayerBankSnapshot s) {
        int lw = Ui.PAGE_W;
        Ui.label(g, font, tr("pbank.capital"), Ui.LX0, Ui.TOP, lw, Ui.INK_SOFT);
        Ui.big(g, font, CounterScreen.money(s.stat(PlayerBankSnapshot.RESERVES)), Ui.LX0, Ui.TOP + 10, lw, Ui.INK);
        int y = Ui.TOP + 34;
        row(g, Ui.LX0, y, lw, tr("pbank.floor"), CounterScreen.money(s.stat(PlayerBankSnapshot.FLOOR)));
        row(g, Ui.LX0, y += ROW_H, lw, tr("pbank.withdrawable"), CounterScreen.money(s.stat(PlayerBankSnapshot.WITHDRAWABLE)));
        Ui.wrap(g, font, tr("pbank.money.why"), Ui.LX0, y + 20, lw, Ui.INK_SOFT, 6);
        int rw = Ui.RX1 - Ui.RX0;
        Ui.label(g, font, tr("pbank.money.amount"), Ui.RX0, 84, rw, Ui.INK_SOFT);
        Ui.wrap(g, font, tr("pbank.money.note"), Ui.RX0, 118, rw, Ui.INK_SOFT, 5);
    }

    private void drawClient(GuiGraphicsExtractor g, PlayerBankSnapshot s) {
        int lw = Ui.PAGE_W;
        Ui.label(g, font, tr("pbank.client.balance"), Ui.LX0, Ui.TOP, lw, Ui.INK_SOFT);
        Ui.big(g, font, CounterScreen.money(s.balance()), Ui.LX0, Ui.TOP + 10, lw, Ui.INK);
        Ui.wrap(g, font, s.client() ? tr("pbank.client.is_client") : tr("pbank.client.not_client"), Ui.LX0, Ui.TOP + 34, lw, Ui.INK, 5);
        int y = Ui.TOP + 96;
        row(g, Ui.LX0, y, lw, tr("pbank.field.current_fee"), format(0, s.product(0)));
        row(g, Ui.LX0, y += ROW_H, lw, tr("pbank.field.savings_rate"), format(1, s.product(1)));
        row(g, Ui.LX0, y += ROW_H, lw, tr("pbank.network"), I18n.get("realms_economy.pbank.network_value",
                s.stat(PlayerBankSnapshot.BRANCHES), s.stat(PlayerBankSnapshot.ATMS)));
        int rw = Ui.RX1 - Ui.RX0;
        Ui.label(g, font, tr("pbank.client.what"), Ui.RX0, Ui.RTOP, rw, Ui.INK_SOFT);
        Ui.wrap(g, font, s.client() ? tr("pbank.client.services") : tr("pbank.client.move_help"), Ui.RX0, Ui.RTOP + 12, rw, Ui.INK, 12);
    }

    private void row(GuiGraphicsExtractor g, int x, int y, int w, Component label, String value) {
        int vw = Ui.width(font, value, Ui.BOLD) + 6;
        Ui.text(g, font, label, x, y, w - vw, Ui.INK_SOFT);
        Ui.boldRight(g, font, value, x + w, y, Ui.INK);
    }

    private static String firmName(PlayerBankSnapshot.Loan l) {
        return l.nameArg().isEmpty() ? I18n.get(l.nameKey()) : I18n.get(l.nameKey(), I18n.get("realms_economy.npc.founder." + l.nameArg()));
    }

    /** Hodnota poľa konfigurátora s jednotkou. */
    static String format(int field, long v) {
        if (field >= 8 && v < 0) return I18n.get("realms_economy.pbank.as_city");
        return switch (FIELD_UNIT[field]) {
            case 1 -> CounterScreen.percent((int) v);
            case 2 -> I18n.get("realms_economy.pbank.weeks", v);
            default -> CounterScreen.money(v);
        };
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("realms_economy." + key, args);
    }
}
