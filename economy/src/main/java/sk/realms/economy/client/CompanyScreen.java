package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.core.company.CompanyReport;
import sk.realms.economy.core.company.CompanyStatus;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.LicenseKind;
import sk.realms.economy.menu.CompanyMenu;
import sk.realms.economy.net.CompanyRequest;
import sk.realms.economy.net.CompanySnapshot;

/**
 * Register firiem: zoznam vlastných firiem, založenie (typ, forma, imanie), karta „Výsledok firmy“ (5 čísel, graf
 * po dňoch, veta vysvetlenia) a ľudia (NPC pracovníci, hráči). Čísla počíta server ({@link CompanySnapshot}).
 */
public class CompanyScreen extends AbstractContainerScreen<CompanyMenu> {
    public enum Page { LIST, FOUND, CARD, STAFF }

    private static final int W = 256;
    private static final int H = 226;
    private static final int INK = 0xFF3A2614;
    private static final int INK_SOFT = 0xFF6B5034;
    private static final int GREEN = 0xFF2E6B2E;
    private static final int RED = 0xFF8B2020;
    private static final int ACCENT = 0xFF2F5A3A;
    private static final int PAPER = 0xFFEEE2C4;
    private static final int PAPER_ROW = 0xFFE4D5B0;
    private static final int PAPER_DARK = 0xFFD8C69C;
    private static final int BRASS = 0xFFB08434;
    private static final int BRASS_DARK = 0xFF7A5A24;
    private static final int WOOD = 0xFF5A3A20;
    private static final int LIST_ROWS = 6;

    private Page page = Page.LIST;
    private boolean showLast;
    private boolean confirmClose;
    private int typeIndex;
    private int formIndex;
    private final List<Button> pageButtons = new ArrayList<>();
    // Zoznam
    private Button foundPage;
    // Založenie
    private EditBox nameBox;
    private EditBox capitalBox;
    private Button typePrev;
    private Button typeNext;
    private Button formPrev;
    private Button formNext;
    private Button foundButton;
    // Karta
    private EditBox amountBox;
    private Button depositButton;
    private Button withdrawButton;
    private Button periodToggle;
    private Button staffPage;
    private Button terminalButton;
    private Button closeButton;
    // Ľudia
    private EditBox workersBox;
    private EditBox wageBox;
    private Button workersButton;
    private EditBox playerBox;
    private EditBox playerWageBox;
    private Button hireButton;
    private final Button[] dismissButtons = new Button[5];
    private Button back;

    public CompanyScreen(CompanyMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, W, H);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelY = 10_000;
    }

    private static CompanyType[] foundable() {
        List<CompanyType> out = new ArrayList<>();
        for (CompanyType t : CompanyType.values()) if (t.phase() == 1) out.add(t);
        return out.toArray(CompanyType[]::new);
    }

    private CompanyType type() {
        CompanyType[] types = foundable();
        return types[Math.floorMod(typeIndex, types.length)];
    }

    private LegalForm form() {
        List<LegalForm> forms = new ArrayList<>(EnumSet.copyOf(type().allowedForms()));
        return forms.get(Math.floorMod(formIndex, forms.size()));
    }

    @Override
    protected void init() {
        super.init();
        pageButtons.clear();
        int x = leftPos;
        int y = topPos;
        back = button(Component.translatable("realms_economy.company.back"), b -> show(page == Page.STAFF ? Page.CARD : Page.LIST), x + 196, y + 4, 52, 12);

        // Zoznam firiem
        foundPage = button(Component.translatable("realms_economy.company.found_open"), b -> show(Page.FOUND), x + 8, y + 172, 120, 18);

        // Založenie
        nameBox = edit(x + 10, y + 30, 160, 32, Component.translatable("realms_economy.company.name_hint"), false);
        typePrev = button(Component.literal("◀"), b -> { typeIndex--; formIndex = 0; refresh(); }, x + 8, y + 56, 14, 14);
        typeNext = button(Component.literal("▶"), b -> { typeIndex++; formIndex = 0; refresh(); }, x + 154, y + 56, 14, 14);
        formPrev = button(Component.literal("◀"), b -> { formIndex--; refresh(); }, x + 8, y + 94, 14, 14);
        formNext = button(Component.literal("▶"), b -> { formIndex++; refresh(); }, x + 154, y + 94, 14, 14);
        capitalBox = edit(x + 10, y + 124, 80, 9, Component.translatable("realms_economy.bank.amount_hint"), true);
        foundButton = button(Component.translatable("realms_economy.company.found"), b -> found(), x + 8, y + 176, 130, 18);

        // Karta firmy
        periodToggle = button(Component.empty(), b -> { showLast = !showLast; refresh(); }, x + 8, y + 40, 150, 12);
        amountBox = edit(x + 170, y + 40, 76, 9, Component.translatable("realms_economy.bank.amount_hint"), true);
        depositButton = button(Component.translatable("realms_economy.company.deposit"), b -> money(CompanyRequest.DEPOSIT), x + 168, y + 56, 39, 14);
        withdrawButton = button(Component.translatable("realms_economy.company.withdraw"), b -> money(CompanyRequest.WITHDRAW), x + 209, y + 56, 39, 14);
        // (šírky tlačidiel: texty v SK aj EN musia byť kratšie ako 35 px)
        staffPage = button(Component.translatable("realms_economy.company.staff_open"), b -> show(Page.STAFF), x + 168, y + 78, 80, 16);
        terminalButton = button(Component.translatable("realms_economy.company.terminal"), b -> send(CompanyRequest.TERMINAL, "", 0, 0, 0), x + 168, y + 98, 80, 16);
        closeButton = button(Component.translatable("realms_economy.company.close"), b -> closeCompany(), x + 168, y + 118, 80, 16);

        // Ľudia
        workersBox = edit(x + 10, y + 46, 30, 2, Component.literal("0"), true);
        wageBox = edit(x + 72, y + 46, 46, 6, Component.literal("10"), true);
        workersButton = button(Component.translatable("realms_economy.company.workers_set"), b -> setWorkers(), x + 170, y + 44, 76, 16);
        playerBox = edit(x + 10, y + 84, 90, 16, Component.translatable("realms_economy.company.player_hint"), false);
        playerWageBox = edit(x + 106, y + 84, 30, 6, Component.literal("10"), true);
        hireButton = button(Component.translatable("realms_economy.company.hire"), b -> hirePlayer(), x + 170, y + 82, 76, 16);
        for (int i = 0; i < dismissButtons.length; i++) {
            final int row = i;
            dismissButtons[i] = button(Component.translatable("realms_economy.company.dismiss"), b -> dismiss(row), x + 186, y + 120 + i * 14, 60, 12);
        }
        refresh();
    }

    private Button button(Component text, Button.OnPress press, int x, int y, int w, int h) {
        Button b = addRenderableWidget(Button.builder(text, press).bounds(x, y, w, h).build());
        pageButtons.add(b);
        return b;
    }

    private EditBox edit(int x, int y, int w, int maxLength, Component hint, boolean digits) {
        EditBox box = new EditBox(font, x, y, w, 12, hint);
        box.setMaxLength(maxLength);
        if (digits) box.setFilter(s -> s.isEmpty() || s.chars().allMatch(Character::isDigit));
        box.setHint(hint);
        box.setResponder(s -> refresh());
        return addRenderableWidget(box);
    }

    private static long number(EditBox box) {
        try {
            return box.getValue().isEmpty() ? 0 : Long.parseLong(box.getValue());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void send(int action, String text, int a, int b, long amount) {
        ClientPacketDistributor.sendToServer(new CompanyRequest(menu.containerId, action, text, a, b, amount));
    }

    // ------------------------------------------------------------------ akcie (verejné aj pre scenár screenshotov)

    public void show(Page next) {
        page = next;
        confirmClose = false;
        refresh();
    }

    public Page page() { return page; }

    public void select(int row) {
        CompanySnapshot s = menu.snapshot();
        if (s == null || row >= s.companies().size()) return;
        send(CompanyRequest.SELECT, s.companies().get(row).id(), 0, 0, 0);
        showLast = false;
        show(Page.CARD);
    }

    /** Pre scenár: vyplní formulár založenia. */
    public void fillFounding(String name, CompanyType type, LegalForm form, long capital) {
        CompanyType[] types = foundable();
        for (int i = 0; i < types.length; i++) if (types[i] == type) typeIndex = i;
        List<LegalForm> forms = new ArrayList<>(EnumSet.copyOf(type.allowedForms()));
        formIndex = Math.max(0, forms.indexOf(form));
        nameBox.setValue(name);
        capitalBox.setValue(Long.toString(capital));
        refresh();
    }

    public void found() {
        send(CompanyRequest.FOUND, nameBox.getValue().trim(), type().ordinal(), form().ordinal(), number(capitalBox));
        page = Page.CARD;
        showLast = false;
        refresh();
    }

    public void setAmount(String value) {
        amountBox.setValue(value);
    }

    public void money(int action) {
        long amount = number(amountBox);
        if (amount > 0) send(action, "", 0, 0, amount);
        amountBox.setValue("");
    }

    public void setWorkers(int count, long wage) {
        workersBox.setValue(Integer.toString(count));
        wageBox.setValue(Long.toString(wage));
        setWorkers();
    }

    private void setWorkers() {
        send(CompanyRequest.NPC_WORKERS, "", (int) Math.min(Integer.MAX_VALUE, number(workersBox)), 0, number(wageBox));
    }

    private void hirePlayer() {
        send(CompanyRequest.HIRE_PLAYER, playerBox.getValue().trim(), 0, 0, number(playerWageBox));
        playerBox.setValue("");
    }

    private void dismiss(int row) {
        CompanySnapshot s = menu.snapshot();
        if (s == null || s.detail() == null || row >= s.detail().employees().size()) return;
        send(CompanyRequest.DISMISS, s.detail().employees().get(row).id(), 0, 0, 0);
    }

    private void closeCompany() {
        if (!confirmClose) {
            confirmClose = true;
            refresh();
            return;
        }
        confirmClose = false;
        send(CompanyRequest.CLOSE, "", 0, 0, 0);
    }

    public void togglePeriod(boolean last) {
        showLast = last;
        refresh();
    }

    // ------------------------------------------------------------------ stav ovládania

    @Override
    protected void containerTick() {
        super.containerTick();
        refresh();
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        CompanySnapshot s = menu.snapshot();
        if (page == Page.LIST && s != null && event.button() == 0) {
            int rx = (int) event.x() - leftPos;
            int ry = (int) event.y() - topPos;
            int row = (ry - 44) / 20;
            if (rx >= 8 && rx < 248 && ry >= 44 && row < Math.min(LIST_ROWS, s.companies().size())) {
                select(row);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        for (EditBox box : new EditBox[]{nameBox, capitalBox, amountBox, workersBox, wageBox, playerBox, playerWageBox}) {
            if (box != null && box.visible && AmountInput.consumesKey(box, event)) return true;
        }
        return super.keyPressed(event);
    }

    private void refresh() {
        if (back == null) return;
        CompanySnapshot s = menu.snapshot();
        boolean list = page == Page.LIST;
        boolean foundP = page == Page.FOUND;
        boolean card = page == Page.CARD;
        boolean staff = page == Page.STAFF;
        back.visible = !list;
        foundPage.visible = list;
        for (Button b : new Button[]{typePrev, typeNext, formPrev, formNext, foundButton}) b.visible = foundP;
        nameBox.visible = foundP;
        capitalBox.visible = foundP;
        int forms = type().allowedForms().size();
        formPrev.active = forms > 1;
        formNext.active = forms > 1;
        long capital = number(capitalBox);
        long need = s == null ? 0 : minCapital(s, type(), form());
        foundButton.active = s != null && nameBox.getValue().trim().length() >= 3 && capital >= need
                && s.playerBalance() >= capital + fees(s, type()) && !(type() == CompanyType.BANK && !s.banksEnabled());

        CompanySnapshot.Detail d = s == null ? null : s.detail();
        boolean active = d != null && d.status() == CompanyStatus.ACTIVE.ordinal();
        boolean cardReady = card && d != null;
        periodToggle.visible = cardReady;
        periodToggle.active = d != null && d.last() != null;
        periodToggle.setMessage(Component.translatable(showLast && d != null && d.last() != null
                ? "realms_economy.company.period_last" : "realms_economy.company.period_current"));
        amountBox.visible = cardReady && active;
        long amount = number(amountBox);
        depositButton.visible = cardReady && active;
        withdrawButton.visible = cardReady && active;
        depositButton.active = amount > 0 && s.playerBalance() >= amount;
        withdrawButton.active = amount > 0 && d != null && d.balance() >= amount;
        staffPage.visible = cardReady && active;
        terminalButton.visible = cardReady && active;
        closeButton.visible = cardReady && active;
        closeButton.setMessage(Component.translatable(confirmClose ? "realms_economy.company.close_confirm" : "realms_economy.company.close"));

        boolean staffReady = staff && d != null && active;
        workersBox.visible = staffReady;
        wageBox.visible = staffReady;
        workersButton.visible = staffReady;
        playerBox.visible = staffReady;
        playerWageBox.visible = staffReady;
        hireButton.visible = staffReady;
        workersButton.active = !workersBox.getValue().isEmpty() && (number(workersBox) == 0 || number(wageBox) > 0);
        hireButton.active = playerBox.getValue().trim().length() >= 3 && number(playerWageBox) > 0;
        int emps = d == null ? 0 : d.employees().size();
        for (int i = 0; i < dismissButtons.length; i++) dismissButtons[i].visible = staffReady && i < emps;
    }

    private static long minCapital(CompanySnapshot s, CompanyType type, LegalForm form) {
        long byForm = s.rules().get(form.ordinal());
        long byLicense = switch (type.requiredLicense()) {
            case NONE -> 0;
            case LIGHT -> s.rules().get(4);
            case FULL -> s.rules().get(5);
        };
        return Math.max(byForm, byLicense);
    }

    private static long fees(CompanySnapshot s, CompanyType type) {
        long license = switch (type.requiredLicense()) {
            case NONE -> 0;
            case LIGHT -> s.rules().get(7);
            case FULL -> s.rules().get(8);
        };
        return s.rules().get(6) + license;
    }

    // ------------------------------------------------------------------ kreslenie

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        int x0 = leftPos;
        int y0 = topPos;
        g.fill(x0, y0, x0 + W, y0 + H, WOOD);
        g.fill(x0 + 1, y0 + 1, x0 + W - 1, y0 + H - 1, BRASS_DARK);
        g.fill(x0 + 2, y0 + 2, x0 + W - 2, y0 + H - 2, BRASS);
        g.fill(x0 + 3, y0 + 3, x0 + W - 3, y0 + H - 3, PAPER);
        g.fill(x0 + 6, y0 + 17, x0 + W - 6, y0 + 18, BRASS);
        CompanySnapshot s = menu.snapshot();
        if (page == Page.LIST && s != null) {
            for (int i = 0; i < Math.min(LIST_ROWS, s.companies().size()); i++) {
                g.fill(x0 + 8, y0 + 44 + i * 20, x0 + 248, y0 + 62 + i * 20, i % 2 == 0 ? PAPER_ROW : PAPER_DARK);
            }
        }
        if (page == Page.FOUND) {
            g.fill(x0 + 174, y0 + 22, x0 + 250, y0 + 200, PAPER_ROW);
        }
        if (page == Page.CARD && s != null && s.detail() != null) {
            // Rámik čísel a grafu.
            g.fill(x0 + 7, y0 + 55, x0 + 161, y0 + 141, BRASS);
            g.fill(x0 + 8, y0 + 56, x0 + 160, y0 + 140, PAPER_ROW);
            g.fill(x0 + 7, y0 + 145, x0 + 249, y0 + 205, BRASS);
            g.fill(x0 + 8, y0 + 146, x0 + 248, y0 + 204, PAPER_ROW);
        }
        if (page == Page.STAFF) {
            g.fill(x0 + 7, y0 + 106, x0 + 249, y0 + 190, PAPER_ROW);
        }
    }

    private CompanyReport report(CompanySnapshot.Detail d) {
        return showLast && d.last() != null ? d.last() : d.current();
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
        g.text(font, title, titleLabelX, titleLabelY, INK, false);
        CompanySnapshot s = menu.snapshot();
        if (s == null) {
            g.text(font, Component.translatable("realms_economy.counter.loading"), 12, 30, INK_SOFT, false);
            return;
        }
        switch (page) {
            case LIST -> listLabels(g, s);
            case FOUND -> foundLabels(g, s);
            case CARD -> cardLabels(g, s);
            case STAFF -> staffLabels(g, s);
        }
        if (!s.messageKey().isEmpty()) {
            Component msg = Component.translatable(s.messageKey(), CounterScreen.money(s.messageAmount()), s.messageUnits());
            text(g, msg, 8, H - 12, 240, s.messageOk() ? GREEN : RED);
        }
    }

    private void listLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        g.text(font, Component.translatable("realms_economy.company.my_companies"), 8, 22, ACCENT, false);
        String bal = CounterScreen.money(s.playerBalance());
        Component on = Component.translatable("realms_economy.company.your_account", bal);
        text(g, on, 248 - Math.min(110, font.width(on.getString())), 22, 110, INK_SOFT);
        g.text(font, Component.translatable("realms_economy.company.col_name"), 12, 34, INK_SOFT, false);
        Component colBal = Component.translatable("realms_economy.company.col_balance");
        g.text(font, colBal, 244 - font.width(colBal), 34, INK_SOFT, false);
        if (s.companies().isEmpty()) {
            wrap(g, Component.translatable("realms_economy.company.none"), 12, 50, 230, INK_SOFT, 3);
        }
        for (int i = 0; i < Math.min(LIST_ROWS, s.companies().size()); i++) {
            CompanySnapshot.Row r = s.companies().get(i);
            int y = 44 + i * 20;
            String money = CounterScreen.money(r.balance());
            boolean active = r.status() == CompanyStatus.ACTIVE.ordinal();
            text(g, Component.literal(r.name()), 12, y + 2, 228 - font.width(money) - 12, active ? INK : INK_SOFT);
            Component sub = Component.translatable(active ? "realms_economy.company.row_sub" : "realms_economy.company.row_sub_closed",
                    Component.translatable(CompanyType.values()[r.type()].translationKey()),
                    Component.translatable(LegalForm.values()[r.form()].translationKey()),
                    Component.translatable(CompanyStatus.values()[r.status()].translationKey()));
            text(g, sub, 12, y + 10, 228 - font.width(money) - 12, INK_SOFT);
            g.text(font, money, 244 - font.width(money), y + 5, active ? INK : INK_SOFT, false);
        }
        if (s.companies().size() > LIST_ROWS) {
            text(g, Component.translatable("realms_economy.company.more", s.companies().size() - LIST_ROWS), 136, 177, 112, INK_SOFT);
        }
        wrap(g, Component.translatable("realms_economy.company.list_hint"), 136, 172, 112, INK_SOFT, 3);
    }

    private void foundLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        g.text(font, Component.translatable("realms_economy.company.found_title"), 8, 20, ACCENT, false);
        CompanyType type = type();
        LegalForm form = form();
        text(g, Component.translatable("realms_economy.company.type_label"), 10, 46, 158, INK_SOFT);
        centered(g, Component.translatable(type.translationKey()), 88, 59, 126, INK);
        centered(g, Component.translatable(type.category().translationKey()), 88, 72, 158, INK_SOFT);
        text(g, Component.translatable("realms_economy.company.form_label"), 10, 84, 158, INK_SOFT);
        centered(g, Component.translatable(form.translationKey()), 88, 97, 126, INK);
        text(g, Component.translatable("realms_economy.company.capital_label"), 10, 113, 158, INK_SOFT);
        Component limited = Component.translatable(form.limitedLiability() ? "realms_economy.company.liability_limited" : "realms_economy.company.liability_full");
        wrap(g, limited, 10, 142, 158, INK_SOFT, 3);

        // Pravý stĺpec: podmienky registra pre zvolený typ a formu.
        int x = 178;
        int w = 68;
        long min = minCapital(s, type, form);
        long fees = fees(s, type);
        LicenseKind license = type.requiredLicense();
        g.text(font, Component.translatable("realms_economy.company.terms"), x, 27, ACCENT, false);
        kv(g, "realms_economy.company.terms_min", CounterScreen.money(min), x, 40, w);
        kv(g, "realms_economy.company.terms_fees", CounterScreen.money(fees), x, 63, w);
        kv(g, "realms_economy.company.terms_license", Component.translatable(license.translationKey()).getString(), x, 86, w);
        long total = number(capitalBox) + fees;
        kv(g, "realms_economy.company.terms_total", CounterScreen.money(total), x, 109, w);
        kv(g, "realms_economy.company.terms_balance", CounterScreen.money(s.playerBalance()), x, 132, w);
        if (type == CompanyType.BANK && !s.banksEnabled()) {
            wrap(g, Component.translatable("realms_economy.company.bank_later"), x, 156, w, RED, 4);
        } else if (number(capitalBox) < min) {
            wrap(g, Component.translatable("realms_economy.company.capital_short"), x, 156, w, RED, 4);
        } else if (s.playerBalance() < total) {
            wrap(g, Component.translatable("realms_economy.company.money_short"), x, 156, w, RED, 4);
        }
    }

    private void kv(GuiGraphicsExtractor g, String key, String value, int x, int y, int w) {
        text(g, Component.translatable(key), x, y, w, INK_SOFT);
        text(g, Component.literal(value), x, y + 10, w, INK);
    }

    private void cardLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        CompanySnapshot.Detail d = s.detail();
        if (d == null) {
            g.text(font, Component.translatable("realms_economy.counter.loading"), 12, 30, INK_SOFT, false);
            return;
        }
        text(g, Component.literal(d.name()), 8, 21, 186, INK);
        Component sub = Component.translatable("realms_economy.company.card_sub",
                Component.translatable(CompanyType.values()[d.type()].translationKey()),
                Component.translatable(LegalForm.values()[d.form()].translationKey()),
                Component.translatable(LicenseKind.values()[d.license()].translationKey()));
        text(g, d.status() == CompanyStatus.ACTIVE.ordinal() ? sub
                : Component.translatable(CompanyStatus.values()[d.status()].translationKey()), 8, 30, 240, INK_SOFT);

        CompanyReport r = report(d);
        // Päť čísel výsledku.
        Component days = Component.translatable("realms_economy.company.period_days", r.fromDay(), r.toDay());
        text(g, days, 12, 59, 144, INK_SOFT);
        row(g, "realms_economy.company.revenue", r.revenue(), 71, GREEN);
        row(g, "realms_economy.company.wages", -r.wages(), 83, r.wages() > 0 ? RED : INK);
        row(g, "realms_economy.company.costs", -r.costs(), 95, r.costs() > 0 ? RED : INK);
        g.fill(12, 106, 156, 107, BRASS);
        row(g, "realms_economy.company.profit", r.profit(), 110, r.profit() >= 0 ? GREEN : RED);
        row(g, "realms_economy.company.balance", d.balance(), 125, INK);

        // Veta vysvetlenia + graf v spodnom rámiku.
        g.text(font, Component.translatable("realms_economy.company.explain"), 12, 149, ACCENT, false);
        Component verdict = Component.translatable(r.verdict().translationKey(), CounterScreen.money(Math.abs(r.profit())),
                CounterScreen.money(r.unpaidWages()), CounterScreen.money(r.wages()));
        wrap(g, verdict, 12, 160, 150, INK, 4);
        Component graph = Component.translatable("realms_economy.company.graph_days");
        text(g, graph, 168, 149, 78, INK_SOFT);
        bars(g, r, 170, 161, 72, 38);
        if (d.terminals() > 0) {
            text(g, Component.translatable("realms_economy.company.terminals", d.terminals()), 168, 137, 80, INK_SOFT);
        }
    }

    /** Stĺpcový graf zisku po dňoch: nad čiarou zisk (zelená), pod ňou strata (červená). */
    private void bars(GuiGraphicsExtractor g, CompanyReport r, int x, int y, int w, int h) {
        List<Long> daily = r.dailyProfit();
        long max = 1;
        for (long v : daily) max = Math.max(max, Math.abs(v));
        int mid = y + h / 2;
        g.fill(x, mid, x + w, mid + 1, BRASS_DARK);
        int slot = w / 7;
        for (int i = 0; i < daily.size() && i < 7; i++) {
            long v = daily.get(i);
            int len = (int) Math.round((double) Math.abs(v) / max * (h / 2 - 2));
            int bx = x + i * slot + 1;
            if (v > 0) g.fill(bx, mid - len, bx + slot - 2, mid, GREEN);
            else if (v < 0) g.fill(bx, mid + 1, bx + slot - 2, mid + 1 + len, RED);
        }
    }

    private void row(GuiGraphicsExtractor g, String key, long value, int y, int color) {
        String v = (value > 0 && !key.endsWith("balance") ? "+" : "") + CounterScreen.money(value);
        text(g, Component.translatable(key), 12, y, 140 - font.width(v), INK_SOFT);
        g.text(font, v, 156 - font.width(v), y, color, false);
    }

    private void staffLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        CompanySnapshot.Detail d = s.detail();
        if (d == null) return;
        text(g, Component.translatable("realms_economy.company.staff_title", d.name()), 8, 21, 186, INK);
        g.text(font, Component.translatable("realms_economy.company.npc_workers"), 10, 34, ACCENT, false);
        text(g, Component.translatable("realms_economy.company.count"), 44, 48, 26, INK_SOFT);
        text(g, Component.translatable("realms_economy.company.per_day"), 122, 48, 46, INK_SOFT);
        text(g, Component.translatable("realms_economy.company.player_workers"), 10, 72, 236, ACCENT);
        text(g, Component.translatable("realms_economy.company.per_day"), 140, 86, 28, INK_SOFT);

        long total = 0;
        for (CompanySnapshot.Employee e : d.employees()) total += e.wage() * e.headcount();
        g.text(font, Component.translatable("realms_economy.company.staff_list"), 10, 109, ACCENT, false);
        Component sum = Component.translatable("realms_economy.company.staff_total", CounterScreen.money(total));
        text(g, sum, 246 - Math.min(130, font.width(sum.getString())), 109, 130, INK);
        if (d.employees().isEmpty()) {
            text(g, Component.translatable("realms_economy.company.staff_none"), 10, 122, 230, INK_SOFT);
        }
        for (int i = 0; i < Math.min(dismissButtons.length, d.employees().size()); i++) {
            CompanySnapshot.Employee e = d.employees().get(i);
            int y = 122 + i * 14;
            Component who = e.npc() ? Component.translatable("realms_economy.company.npc_row", e.headcount()) : Component.literal(e.name());
            String wage = Component.translatable("realms_economy.company.wage_row", CounterScreen.money(e.wage())).getString();
            text(g, who, 10, y, 170 - font.width(wage) - 14, INK);
            g.text(font, wage, 180 - font.width(wage), y, INK_SOFT, false);
        }
        wrap(g, Component.translatable("realms_economy.company.staff_hint"), 10, 193, 236, INK_SOFT, 2);
    }

    // ------------------------------------------------------------------ text

    private void centered(GuiGraphicsExtractor g, Component c, int cx, int y, int maxWidth, int color) {
        String s = fit(c.getString(), maxWidth);
        g.text(font, s, cx - font.width(s) / 2, y, color, false);
    }

    private String fit(String s, int maxWidth) {
        if (font.width(s) > maxWidth) s = font.plainSubstrByWidth(s, maxWidth - font.width("…")) + "…";
        return s;
    }

    private void text(GuiGraphicsExtractor g, Component c, int x, int y, int maxWidth, int color) {
        g.text(font, fit(c.getString(), maxWidth), x, y, color, false);
    }

    /** Zalomenie po slovách do {@code maxLines} riadkov (posledný sa prípadne skráti „…“). */
    private void wrap(GuiGraphicsExtractor g, Component c, int x, int y, int maxWidth, int color, int maxLines) {
        String[] words = c.getString().split(" ");
        StringBuilder line = new StringBuilder();
        int lines = 0;
        for (int i = 0; i < words.length; i++) {
            String next = line.isEmpty() ? words[i] : line + " " + words[i];
            if (font.width(next) > maxWidth && !line.isEmpty()) {
                if (lines == maxLines - 1) {
                    StringBuilder rest = new StringBuilder(line);
                    for (int j = i; j < words.length; j++) rest.append(' ').append(words[j]);
                    g.text(font, fit(rest.toString(), maxWidth), x, y + lines * 10, color, false);
                    return;
                }
                g.text(font, line.toString(), x, y + lines * 10, color, false);
                lines++;
                line = new StringBuilder(words[i]);
            } else {
                line = new StringBuilder(next);
            }
        }
        if (!line.isEmpty()) g.text(font, fit(line.toString(), maxWidth), x, y + lines * 10, color, false);
    }
}
