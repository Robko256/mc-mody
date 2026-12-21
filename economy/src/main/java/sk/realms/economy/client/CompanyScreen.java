package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.CompanyCategory;
import sk.realms.economy.core.company.CompanyReport;
import sk.realms.economy.core.company.CompanyStatus;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.LicenseKind;
import sk.realms.economy.menu.CompanyMenu;
import sk.realms.economy.net.CompanyRequest;
import sk.realms.economy.net.CompanySnapshot;

/**
 * Register firiem mesta v jednotnom rámci UI (schválený návrh 21.12.2026).
 * <ul>
 *   <li>Zoznam: záložky Moje firmy (karty firiem), Register (všetky firmy mesta), Založiť (sprievodca v 3 krokoch).
 *       Typ aj forma sa vyberajú priamo – všetky voľby sú vidieť naraz (zakladateľ: žiadne preklikávanie šípkami).</li>
 *   <li>Detail firmy: záložky Výsledok, Peniaze, Ľudia, Údaje; v páse vľavo návrat na Moje firmy.</li>
 * </ul>
 * Čísla prichádzajú zo servera ({@link CompanySnapshot}); nevratné zatvorenie firmy sa potvrdzuje druhým stlačením.
 */
public class CompanyScreen extends FramedScreen<CompanyMenu> {
    public enum Page { HOME, REGISTER, STEP1, STEP2, STEP3, RESULT, MONEY, STAFF, INFO }

    private static final int X0 = Ui.CX0;
    private static final int X1 = Ui.CX1;
    private static final int CARDS = 4;
    private static final int CARD_Y = 22;
    private static final int CARD_H = 30;
    private static final int REG_ROWS = 9;
    private static final int REG_Y = 37;
    private static final int PAGER_Y = 144;
    private static final int LIST_Y = 50;
    private static final int LIST_ROW = 14;
    private static final int FORM_Y = 50;
    private static final int FORM_H = 27;
    private static final int STAFF_ROWS = 4;
    private static final int LINES = 6;

    private Page page = Page.HOME;
    private boolean showLast;
    private boolean confirmClose;
    private int typeIndex;
    private int formIndex;
    private int homePage;
    private int registerPage;
    /** Napísané hodnoty políčok (prežijú prestavanie ovládania pri zmene záložky). */
    private final Map<String, String> values = new HashMap<>();

    private EditBox nameBox;
    private EditBox capitalBox;
    private EditBox amountBox;
    private EditBox workersBox;
    private EditBox wageBox;
    private EditBox playerBox;
    private EditBox playerWageBox;
    private UiButton primaryButton;
    private UiButton depositButton;
    private UiButton withdrawButton;
    private UiButton workersButton;
    private UiButton hireButton;
    private UiButton periodNow;
    private UiButton periodLast;
    private UiButton terminalButton;
    private UiButton closeButton;
    private UiButton pagePrev;
    private UiButton pageNext;
    private final List<UiButton> dismissButtons = new ArrayList<>();
    private final List<UiButton> choiceButtons = new ArrayList<>();

    public CompanyScreen(CompanyMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, false);
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("realms_economy." + key, args);
    }

    // ------------------------------------------------------------------ stav a záložky

    private boolean companyPage() {
        return page == Page.RESULT || page == Page.MONEY || page == Page.STAFF || page == Page.INFO;
    }

    private boolean wizard() {
        return page == Page.STEP1 || page == Page.STEP2 || page == Page.STEP3;
    }

    @Override
    protected List<Component> tabs() {
        if (companyPage()) {
            return List.of(tr("company.tab.result"), tr("company.tab.money"), tr("company.tab.staff"), tr("company.tab.info"));
        }
        return List.of(tr("company.tab.mine"), tr("ui.company.tab.register"), tr("ui.company.tab.found"));
    }

    private static int tabOf(Page p) {
        return switch (p) {
            case HOME, RESULT -> 0;
            case REGISTER, MONEY -> 1;
            case STEP1, STEP2, STEP3, STAFF -> 2;
            case INFO -> 3;
        };
    }

    @Override
    protected void beforeTabChange(int from, int to) {
        saveValues();
        confirmClose = false;
        if (companyPage()) {
            page = new Page[]{Page.RESULT, Page.MONEY, Page.STAFF, Page.INFO}[to];
        } else if (to == 2) {
            if (!wizard()) resetFounding();
            page = Page.STEP1;
        } else {
            page = to == 0 ? Page.HOME : Page.REGISTER;
        }
    }

    private void resetFounding() {
        typeIndex = 0;
        formIndex = 0;
        values.remove("name");
        values.remove("capital");
        nameBox = capitalBox = null;
    }

    private void saveValues() {
        save("name", nameBox);
        save("capital", capitalBox);
        save("amount", amountBox);
        save("workers", workersBox);
        save("wage", wageBox);
        save("player", playerBox);
        save("playerWage", playerWageBox);
    }

    private void save(String key, EditBox box) {
        if (box != null) values.put(key, box.getValue());
    }

    // ------------------------------------------------------------------ verejné akcie (aj pre scenár screenshotov)

    public void show(Page next) {
        saveValues();
        page = next;
        confirmClose = false;
        reopen(tabOf(next));
    }

    public Page page() {
        return page;
    }

    public void startFounding() {
        resetFounding();
        show(Page.STEP1);
    }

    public void select(int row) {
        CompanySnapshot s = menu.snapshot();
        if (s == null || row >= s.companies().size()) return;
        send(CompanyRequest.SELECT, s.companies().get(row).id(), 0, 0, 0);
        showLast = s.companies().get(row).hasReport();
        show(Page.RESULT);
    }

    /** Pre scenár: vyplní založenie a otvorí krok 3. */
    public void fillFounding(String name, CompanyType type, LegalForm form, long capital) {
        setType(type);
        formIndex = Math.max(0, forms().indexOf(form));
        saveValues();
        values.put("name", name);
        values.put("capital", Long.toString(capital));
        nameBox = capitalBox = null; // show() už nesmie prepísať hodnoty zo starých polí
        show(Page.STEP3);
    }

    /** Pre scenár: zvolí typ a otvorí krok 1 alebo 2. */
    public void chooseType(CompanyType type, Page step) {
        setType(type);
        formIndex = 0;
        show(step);
    }

    private void setType(CompanyType type) {
        CompanyType[] types = foundable();
        for (int i = 0; i < types.length; i++) if (types[i] == type) typeIndex = i;
    }

    public void found() {
        saveValues();
        send(CompanyRequest.FOUND, values.getOrDefault("name", "").trim(), type().ordinal(), form().ordinal(), number(values.get("capital")));
        showLast = false;
        resetFounding();
        show(Page.RESULT);
    }

    public void setAmount(String value) {
        values.put("amount", value);
        if (amountBox != null) amountBox.setValue(value);
    }

    public void money(int action) {
        long amount = amountBox == null ? number(values.get("amount")) : number(amountBox.getValue());
        if (amount > 0) send(action, "", 0, 0, amount);
        setAmount("");
    }

    public void setWorkers(int count, long wage) {
        values.put("workers", Integer.toString(count));
        values.put("wage", Long.toString(wage));
        if (workersBox != null) {
            workersBox.setValue(values.get("workers"));
            wageBox.setValue(values.get("wage"));
        }
        setWorkers();
    }

    private void setWorkers() {
        saveValues();
        send(CompanyRequest.NPC_WORKERS, "", (int) Math.min(Integer.MAX_VALUE, number(values.get("workers"))), 0, number(values.get("wage")));
    }

    private void hirePlayer() {
        saveValues();
        send(CompanyRequest.HIRE_PLAYER, values.getOrDefault("player", "").trim(), 0, 0, number(values.get("playerWage")));
        values.put("player", "");
        if (playerBox != null) playerBox.setValue("");
    }

    private void dismiss(int row) {
        CompanySnapshot s = menu.snapshot();
        if (s == null || s.detail() == null || row >= s.detail().employees().size()) return;
        send(CompanyRequest.DISMISS, s.detail().employees().get(row).id(), 0, 0, 0);
    }

    public void closeCompany() {
        if (!confirmClose) {
            confirmClose = true;
            refresh();
            return;
        }
        confirmClose = false;
        send(CompanyRequest.CLOSE, "", 0, 0, 0);
        refresh();
    }

    public void togglePeriod(boolean last) {
        showLast = last;
        refresh();
    }

    private void send(int action, String text, int a, int b, long amount) {
        ClientPacketDistributor.sendToServer(new CompanyRequest(menu.containerId, action, text, a, b, amount));
    }

    // ------------------------------------------------------------------ typy a formy

    private static CompanyType[] foundable() {
        List<CompanyType> out = new ArrayList<>();
        for (CompanyType t : CompanyType.values()) if (t.phase() == 1) out.add(t);
        return out.toArray(CompanyType[]::new);
    }

    private CompanyType type() {
        CompanyType[] types = foundable();
        return types[Math.floorMod(typeIndex, types.length)];
    }

    private List<LegalForm> forms() {
        return new ArrayList<>(EnumSet.copyOf(type().allowedForms()));
    }

    private LegalForm form() {
        List<LegalForm> forms = forms();
        return forms.get(Math.floorMod(formIndex, forms.size()));
    }

    private static List<CompanyCategory> categories() {
        List<CompanyCategory> out = new ArrayList<>();
        for (CompanyType t : foundable()) if (!out.contains(t.category())) out.add(t.category());
        return out;
    }

    private static List<CompanyType> typesOf(CompanyCategory c) {
        List<CompanyType> out = new ArrayList<>();
        for (CompanyType t : foundable()) if (t.category() == c) out.add(t);
        return out;
    }

    // ------------------------------------------------------------------ ovládanie

    @Override
    protected void initTab(int tab) {
        nameBox = capitalBox = amountBox = workersBox = wageBox = playerBox = playerWageBox = null;
        primaryButton = depositButton = withdrawButton = workersButton = hireButton = null;
        periodNow = periodLast = terminalButton = closeButton = pagePrev = pageNext = null;
        dismissButtons.clear();
        choiceButtons.clear();

        if (companyPage()) {
            button(Ui.TAB_X, 160, Ui.TAB_W, 18, tr("ui.company.back"), UiButton.Kind.SECONDARY, () -> show(Page.HOME));
        }
        switch (page) {
            case HOME -> {
                pager();
                primaryButton = primary(240, tr("company.found_open"), this::startFounding);
            }
            case REGISTER -> pager();
            case STEP1 -> {
                List<CompanyCategory> cats = categories();
                for (int i = 0; i < cats.size(); i++) {
                    CompanyCategory c = cats.get(i);
                    choiceButtons.add(button(X0, LIST_Y + i * LIST_ROW, 100, LIST_ROW - 2, Component.translatable(c.translationKey()),
                            UiButton.Kind.SECONDARY, () -> chooseType(typesOf(c).getFirst(), Page.STEP1)).selected(c == type().category()));
                }
                List<CompanyType> types = typesOf(type().category());
                for (int i = 0; i < types.size(); i++) {
                    CompanyType t = types.get(i);
                    Component name = t.requiredLicense() == LicenseKind.NONE ? Component.translatable(t.translationKey())
                            : tr("company.type_licensed", Component.translatable(t.translationKey()));
                    choiceButtons.add(button(X0 + 104, LIST_Y + i * LIST_ROW, 136, LIST_ROW - 2, name, UiButton.Kind.SECONDARY,
                            () -> chooseType(t, Page.STEP1)).selected(t == type()));
                }
                primaryButton = primary(130, tr("company.next"), () -> show(Page.STEP2));
            }
            case STEP2 -> {
                primaryButton = primary(130, tr("company.next"), () -> {
                    if (values.getOrDefault("capital", "").isEmpty()) {
                        CompanySnapshot s = menu.snapshot();
                        if (s != null) values.put("capital", Long.toString(minCapital(s, type(), form())));
                    }
                    show(Page.STEP3);
                });
                button(X1 - 80, Ui.ACTION_Y, 80, Ui.ACTION_H, tr("company.prev"), UiButton.Kind.SECONDARY, () -> show(Page.STEP1));
            }
            case STEP3 -> {
                nameBox = edit("name", X0, 48, 240, 32, tr("company.name_hint"), false);
                capitalBox = edit("capital", X0, 84, 90, 9, tr("bank.amount_hint"), true);
                primaryButton = primary(150, Component.empty(), this::found);
                button(X1 - 80, Ui.ACTION_Y, 80, Ui.ACTION_H, tr("company.prev"), UiButton.Kind.SECONDARY, () -> show(Page.STEP2));
            }
            case RESULT -> {
                periodNow = button(X0, 34, 116, 13, tr("company.show_current"), UiButton.Kind.SECONDARY, () -> togglePeriod(false));
                periodLast = button(X0 + 120, 34, 116, 13, tr("company.show_last"), UiButton.Kind.SECONDARY, () -> togglePeriod(true));
            }
            case MONEY -> {
                amountBox = edit("amount", X0, 68, 76, 9, tr("bank.amount_hint"), true);
                depositButton = button(X0 + 80, 67, 78, 14, tr("company.deposit"), UiButton.Kind.SECONDARY, () -> money(CompanyRequest.DEPOSIT));
                withdrawButton = button(X0 + 162, 67, 78, 14, tr("company.withdraw"), UiButton.Kind.SECONDARY, () -> money(CompanyRequest.WITHDRAW));
            }
            case STAFF -> {
                workersBox = edit("workers", X0, 44, 30, 2, Component.literal("0"), true);
                wageBox = edit("wage", X0 + 68, 44, 40, 6, Component.literal("80"), true);
                workersButton = button(X1 - 80, 43, 80, 14, tr("company.workers_set"), UiButton.Kind.SECONDARY, this::setWorkers);
                playerBox = edit("player", X0, 74, 92, 16, tr("company.player_hint"), false);
                playerWageBox = edit("playerWage", X0 + 96, 74, 30, 6, Component.literal("80"), true);
                hireButton = button(X1 - 80, 73, 80, 14, tr("company.hire"), UiButton.Kind.SECONDARY, this::hirePlayer);
                for (int i = 0; i < STAFF_ROWS; i++) {
                    final int row = i;
                    dismissButtons.add(button(X1 - 62, 104 + i * 12, 58, 11, tr("company.dismiss"), UiButton.Kind.SECONDARY, () -> dismiss(row)));
                }
            }
            case INFO -> {
                terminalButton = button(X0, 108, 146, 16, Component.empty(), UiButton.Kind.SECONDARY,
                        () -> send(CompanyRequest.TERMINAL, "", 0, 0, 0));
                closeButton = button(X0, 142, 146, 16, Component.empty(), UiButton.Kind.DANGER, this::closeCompany);
            }
        }
        refresh();
    }

    private void pager() {
        pagePrev = button(X0, PAGER_Y, 20, 14, Component.literal("◀"), UiButton.Kind.SECONDARY, () -> turnPage(-1));
        pageNext = button(X1 - 20, PAGER_Y, 20, 14, Component.literal("▶"), UiButton.Kind.SECONDARY, () -> turnPage(1));
    }

    private EditBox edit(String key, int x, int y, int w, int maxLength, Component hint, boolean digits) {
        EditBox box = new EditBox(font, gx(x), gy(y), w, 12, hint);
        box.setMaxLength(maxLength);
        if (digits) box.setFilter(v -> v.isEmpty() || v.chars().allMatch(Character::isDigit));
        box.setHint(hint);
        box.setValue(values.getOrDefault(key, ""));
        box.setResponder(v -> {
            values.put(key, v);
            refresh();
        });
        return addRenderableWidget(box);
    }

    private static long number(String v) {
        try {
            return v == null || v.isEmpty() ? 0 : Long.parseLong(v);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void turnPage(int delta) {
        if (page == Page.REGISTER) registerPage += delta;
        else homePage += delta;
        refresh();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refresh();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        for (EditBox box : new EditBox[]{nameBox, capitalBox, amountBox, workersBox, wageBox, playerBox, playerWageBox}) {
            if (box != null && AmountInput.consumesKey(box, event)) return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            int rx = (int) event.x() - leftPos;
            int ry = (int) event.y() - topPos;
            CompanySnapshot s = menu.snapshot();
            if (page == Page.STEP2) {
                int fi = formAt(rx, ry);
                if (fi >= 0 && forms().contains(LegalForm.values()[fi])) {
                    formIndex = forms().indexOf(LegalForm.values()[fi]);
                    refresh();
                    return true;
                }
            }
            if (page == Page.HOME && s != null) {
                int i = cardAt(rx, ry, s);
                if (i >= 0) {
                    select(i);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Karta právnej formy pod myšou (ordinal {@link LegalForm}), inak -1. */
    private static int formAt(int rx, int ry) {
        if (rx < X0 || rx >= X1 || ry < FORM_Y) return -1;
        int i = (ry - FORM_Y) / FORM_H;
        return i < LegalForm.values().length && (ry - FORM_Y) % FORM_H < FORM_H - 3 ? i : -1;
    }

    private int cardAt(int rx, int ry, CompanySnapshot s) {
        if (rx < X0 || rx >= X1 || ry < CARD_Y) return -1;
        int slot = (ry - CARD_Y) / CARD_H;
        if (slot >= CARDS || (ry - CARD_Y) % CARD_H >= CARD_H - 3) return -1;
        int i = homeOffset(s) + slot;
        return i < s.companies().size() ? i : -1;
    }

    private int homeOffset(CompanySnapshot s) {
        int pages = Math.max(1, (s.companies().size() + CARDS - 1) / CARDS);
        homePage = Math.floorMod(homePage, pages);
        return homePage * CARDS;
    }

    private int registerOffset(CompanySnapshot s) {
        int pages = Math.max(1, (s.register().size() + REG_ROWS - 1) / REG_ROWS);
        registerPage = Math.floorMod(registerPage, pages);
        return registerPage * REG_ROWS;
    }

    private void refresh() {
        CompanySnapshot s = menu.snapshot();
        CompanySnapshot.Detail d = s == null ? null : s.detail();
        boolean active = d != null && d.status() == CompanyStatus.ACTIVE.ordinal();
        if (pagePrev != null) {
            int count = s == null ? 0 : (page == Page.REGISTER ? s.register().size() : s.companies().size());
            boolean paged = count > (page == Page.REGISTER ? REG_ROWS : CARDS);
            pagePrev.visible = paged;
            pageNext.visible = paged;
        }
        switch (page) {
            case STEP1 -> primaryButton.active = s != null && !(type() == CompanyType.BANK && !s.banksEnabled());
            case STEP3 -> {
                if (s != null) {
                    long capital = number(values.get("capital"));
                    primaryButton.setMessage(tr("company.found_for", CounterScreen.money(capital + fees(s, type()))));
                    primaryButton.active = foundingProblem(s) == null;
                } else {
                    primaryButton.active = false;
                }
            }
            case RESULT -> {
                boolean hasLast = d != null && d.last() != null;
                periodNow.visible = periodLast.visible = d != null;
                periodNow.selected(!showLast || !hasLast);
                periodLast.selected(showLast && hasLast);
                periodLast.active = hasLast;
            }
            case MONEY -> {
                long amount = amountBox == null ? 0 : number(amountBox.getValue());
                amountBox.visible = depositButton.visible = withdrawButton.visible = active;
                depositButton.active = s != null && amount > 0 && s.playerBalance() >= amount;
                withdrawButton.active = d != null && amount > 0 && d.balance() >= amount;
                String m = CounterScreen.money(amount);
                // Suma na tlačidle len ak sa zmestí; inak len sloveso (suma je v políčku vedľa).
                Component dep = tr("company.deposit_n", m);
                Component wd = tr("company.withdraw_n", m);
                boolean fits = amount > 0 && font.width(dep) <= 72 && font.width(wd) <= 72;
                depositButton.setMessage(fits ? dep : tr("company.deposit"));
                withdrawButton.setMessage(fits ? wd : tr("company.withdraw"));
            }
            case STAFF -> {
                workersBox.visible = wageBox.visible = workersButton.visible = active;
                playerBox.visible = playerWageBox.visible = hireButton.visible = active;
                workersButton.active = !workersBox.getValue().isEmpty() && (number(workersBox.getValue()) == 0 || number(wageBox.getValue()) > 0);
                hireButton.active = playerBox.getValue().trim().length() >= 3 && number(playerWageBox.getValue()) > 0;
                int emps = d == null ? 0 : d.employees().size();
                for (int i = 0; i < dismissButtons.size(); i++) dismissButtons.get(i).visible = active && i < emps;
            }
            case INFO -> {
                terminalButton.visible = closeButton.visible = active;
                if (s != null) {
                    terminalButton.setMessage(tr("company.terminal_for", CounterScreen.money(s.terminalFee())));
                    terminalButton.active = d != null && d.balance() >= s.terminalFee();
                }
                closeButton.setMessage(tr(confirmClose ? "company.close_confirm" : "company.close"));
            }
            default -> {
            }
        }
    }

    /** Prvý dôvod, prečo sa firma nedá založiť, alebo null. */
    private Component foundingProblem(CompanySnapshot s) {
        if (type() == CompanyType.BANK && !s.banksEnabled()) return tr("company.bank_later");
        String name = values.getOrDefault("name", "").trim();
        if (name.length() < 3) return tr("company.name_rules");
        long capital = number(values.get("capital"));
        long min = minCapital(s, type(), form());
        if (capital < min) return tr("company.capital_short_n", CounterScreen.money(min));
        if (s.playerBalance() < capital + fees(s, type())) return tr("company.money_short");
        return null;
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

    private static long licenseFee(CompanySnapshot s, CompanyType type) {
        return switch (type.requiredLicense()) {
            case NONE -> 0;
            case LIGHT -> s.rules().get(7);
            case FULL -> s.rules().get(8);
        };
    }

    private static long fees(CompanySnapshot s, CompanyType type) {
        return s.rules().get(6) + licenseFee(s, type);
    }

    // ------------------------------------------------------------------ hlavička a správa

    @Override
    protected List<Chip> chips() {
        CompanySnapshot s = menu.snapshot();
        if (s == null) return List.of();
        List<Chip> out = new ArrayList<>();
        out.add(new Chip(tr("ui.chip.account", CounterScreen.money(s.playerBalance())), Ui.HEADER_TEXT));
        if (companyPage() && s.detail() != null) {
            out.add(new Chip(tr("ui.company.chip_firm", CounterScreen.money(s.detail().balance())), Ui.GREEN_CHIP));
        }
        return out;
    }

    @Override
    protected Status status() {
        CompanySnapshot s = menu.snapshot();
        if (s == null) return new Status(tr("counter.loading"), true);
        if (!s.messageKey().isEmpty()) {
            return new Status(Component.translatable(s.messageKey(), CounterScreen.money(s.messageAmount()), s.messageUnits()), s.messageOk());
        }
        return null;
    }

    // ------------------------------------------------------------------ kreslenie

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        CompanySnapshot s = menu.snapshot();
        if (s == null) return;
        int rx = mouseX() - leftPos;
        int ry = mouseY() - topPos;
        switch (page) {
            case HOME -> {
                int off = homeOffset(s);
                int hover = cardAt(rx, ry, s);
                for (int i = 0; i < CARDS && off + i < s.companies().size(); i++) {
                    int cy = CARD_Y + i * CARD_H;
                    boolean act = s.companies().get(off + i).status() == CompanyStatus.ACTIVE.ordinal();
                    g.fill(X0, cy, X1, cy + CARD_H - 3, hover == off + i ? Ui.WOOD : Ui.CARD_EDGE);
                    g.fill(X0 + 1, cy + 1, X1 - 1, cy + CARD_H - 4, hover == off + i ? Ui.PAPER_HI : (act ? Ui.PAPER_CARD : Ui.PAPER_DIM));
                    g.fill(X0 + 1, cy + 1, X0 + 4, cy + CARD_H - 4, act ? Ui.GREEN : Ui.INK_SOFT);
                }
            }
            case REGISTER -> {
                int off = registerOffset(s);
                for (int i = 0; i < REG_ROWS && off + i < s.register().size(); i++) {
                    if (i % 2 == 1) g.fill(X0, REG_Y + i * 11 - 1, X1, REG_Y + i * 11 + 10, Ui.PAPER_DIM);
                }
            }
            case STEP1 -> Ui.card(g, X0, 134, X1, 160);
            case STEP2 -> {
                int hf = formAt(rx, ry);
                for (LegalForm f : LegalForm.values()) {
                    int cy = FORM_Y + f.ordinal() * FORM_H;
                    boolean allowed = forms().contains(f);
                    boolean on = allowed && f == form();
                    g.fill(X0, cy, X1, cy + FORM_H - 3, on ? Ui.INK_DARK : (allowed && hf == f.ordinal() ? Ui.WOOD : Ui.CARD_EDGE));
                    g.fill(X0 + 1, cy + 1, X1 - 1, cy + FORM_H - 4,
                            !allowed ? Ui.PAPER_DIM : (on ? Ui.ROW_SELECTED : (hf == f.ordinal() ? Ui.PAPER_HI : Ui.PAPER_CARD)));
                }
            }
            case STEP3 -> Ui.card(g, X0, 100, X1, 148);
            case RESULT -> {
                Ui.card(g, X0, 60, X0 + 136, 122);
                Ui.card(g, X0 + 140, 60, X1, 122);
                Ui.card(g, X0, 126, X1, 182);
            }
            case MONEY -> {
                Ui.card(g, X0, 34, X0 + 118, 62);
                Ui.card(g, X0 + 122, 34, X1, 62);
                Ui.card(g, X0, 108, X1, 182);
            }
            case STAFF -> Ui.card(g, X0, 90, X1, 156);
            case INFO -> Ui.card(g, X0, 34, X1, 102);
        }
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        CompanySnapshot s = menu.snapshot();
        if (s == null) return;
        switch (page) {
            case HOME -> homeLabels(g, s);
            case REGISTER -> registerLabels(g, s);
            case STEP1, STEP2, STEP3 -> wizardLabels(g, s);
            case RESULT -> resultLabels(g, s);
            case MONEY -> moneyLabels(g, s);
            case STAFF -> staffLabels(g, s);
            case INFO -> infoLabels(g, s);
        }
    }

    private void pagerLabel(GuiGraphicsExtractor g, int current, int count, int perPage) {
        if (count <= perPage) return;
        int pages = (count + perPage - 1) / perPage;
        centered(g, tr("company.page", current + 1, pages), (X0 + X1) / 2, PAGER_Y + 3, 190, Ui.INK_SOFT);
    }

    private void homeLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        if (s.companies().isEmpty()) {
            centered(g, tr("company.none_title"), (X0 + X1) / 2, 40, 230, Ui.GREEN);
            wrapCentered(g, tr("company.none"), (X0 + X1) / 2, 58, 220, Ui.INK_SOFT, 4);
            return;
        }
        int off = homeOffset(s);
        int right = X1 - 6;
        for (int i = 0; i < CARDS && off + i < s.companies().size(); i++) {
            CompanySnapshot.Row r = s.companies().get(off + i);
            int y = CARD_Y + i * CARD_H;
            boolean act = r.status() == CompanyStatus.ACTIVE.ordinal();
            String money = CounterScreen.money(r.balance());
            Ui.text(g, font, Component.literal(r.name()), X0 + 8, y + 4, right - X0 - 8 - font.width(money) - 8, act ? Ui.INK : Ui.INK_SOFT);
            g.text(font, money, right - font.width(money), y + 4, act ? Ui.INK : Ui.INK_SOFT, false);
            Component sub = act ? Component.translatable(CompanyType.values()[r.type()].translationKey())
                    : Component.translatable(CompanyStatus.values()[r.status()].translationKey());
            Component trend;
            int color;
            if (!act) {
                trend = Component.empty();
                color = Ui.INK_SOFT;
            } else if (!r.hasReport()) {
                trend = tr("company.trend_new");
                color = Ui.INK_SOFT;
            } else if (r.lastProfit() >= 0) {
                trend = tr("company.trend_profit", CounterScreen.money(r.lastProfit()));
                color = Ui.GREEN;
            } else {
                trend = tr("company.trend_loss", CounterScreen.money(-r.lastProfit()));
                color = Ui.RED;
            }
            int tw = Math.min(150, font.width(trend.getString()));
            Ui.text(g, font, sub, X0 + 8, y + 15, right - X0 - 8 - tw - 8, Ui.INK_SOFT);
            Ui.text(g, font, trend, right - tw, y + 15, 150, color);
        }
        pagerLabel(g, homePage, s.companies().size(), CARDS);
    }

    private void registerLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        g.text(font, tr("company.col_name"), X0 + 2, 24, Ui.INK_SOFT, false);
        g.text(font, tr("company.col_type"), X0 + 100, 24, Ui.INK_SOFT, false);
        Ui.textRight(g, font, tr("company.col_form").getString(), X1 - 2, 24, Ui.INK_SOFT);
        g.fill(X0, 33, X1, 34, Ui.RULE);
        if (s.register().isEmpty()) wrapCentered(g, tr("company.register_empty"), (X0 + X1) / 2, 60, 220, Ui.INK_SOFT, 3);
        int off = registerOffset(s);
        for (int i = 0; i < REG_ROWS && off + i < s.register().size(); i++) {
            CompanySnapshot.Entry e = s.register().get(off + i);
            int y = REG_Y + i * 11;
            String form = Component.translatable(LegalForm.values()[e.form()].shortKey()).getString();
            Component name = e.npc() ? tr("company.npc_name", e.name()) : Component.literal(e.name());
            Ui.text(g, font, name, X0 + 2, y, 94, e.npc() ? Ui.INK_SOFT : Ui.INK);
            Ui.text(g, font, Component.translatable(CompanyType.values()[e.type()].translationKey()), X0 + 100, y,
                    X1 - 2 - X0 - 100 - font.width(form) - 6, Ui.INK);
            Ui.textRight(g, font, form, X1 - 2, y, Ui.INK_SOFT);
        }
        pagerLabel(g, registerPage, s.register().size(), REG_ROWS);
        centered(g, tr("company.register_count", s.register().size()), (X0 + X1) / 2, 166, 236, Ui.INK_SOFT);
    }

    private void steps(GuiGraphicsExtractor g) {
        int current = page.ordinal() - Page.STEP1.ordinal();
        String[] keys = {"company.step1", "company.step2", "company.step3"};
        for (int i = 0; i < 3; i++) {
            int x = X0 + i * 80;
            int color = i < current ? Ui.GREEN : (i == current ? Ui.BRASS_DARK : Ui.INK_SOFT);
            g.fill(x, 22, x + 11, 33, color);
            g.text(font, i < current ? "✔" : Integer.toString(i + 1), x + 3, 24, Ui.PAPER, false);
            Ui.text(g, font, tr(keys[i]), x + 14, 24, 64, i == current ? Ui.INK : Ui.INK_SOFT);
        }
    }

    private void wizardLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        steps(g);
        CompanyType type = type();
        LegalForm form = form();
        LicenseKind license = type.requiredLicense();
        switch (page) {
            case STEP1 -> {
                Ui.text(g, font, tr("company.step1_q"), X0, 38, 240, Ui.INK);
                if (type == CompanyType.BANK && !s.banksEnabled()) {
                    wrap(g, tr("company.bank_later"), X0 + 4, 137, 232, Ui.RED, 2);
                } else {
                    kvRow(g, "company.terms_license", Component.translatable(license.translationKey()).getString(), 137);
                    kvRow(g, "company.terms_fees", CounterScreen.money(fees(s, type)) + " · "
                            + tr("company.minimum_from", CounterScreen.money(minCapital(s, type, forms().getFirst()))).getString(), 148);
                }
            }
            case STEP2 -> {
                Ui.text(g, font, tr("company.step2_q_for", Component.translatable(type.translationKey())), X0, 38, 240, Ui.INK);
                for (LegalForm f : LegalForm.values()) {
                    int y = FORM_Y + f.ordinal() * FORM_H;
                    boolean allowed = forms().contains(f);
                    String min = allowed ? tr("company.minimum", CounterScreen.money(minCapital(s, type, f))).getString()
                            : tr("company.form_not_for").getString();
                    Ui.text(g, font, Component.translatable(f.translationKey()), X0 + 6, y + 4, 228 - font.width(min) - 10, allowed ? Ui.INK : Ui.INK_SOFT);
                    Ui.textRight(g, font, min, X1 - 6, y + 4, allowed ? Ui.INK : Ui.INK_SOFT);
                    Ui.text(g, font, tr(f.limitedLiability() ? "company.liability_short_limited" : "company.liability_short_full"),
                            X0 + 6, y + 14, 228, Ui.INK_SOFT);
                }
            }
            case STEP3 -> {
                Ui.text(g, font, tr("company.step3_name"), X0, 38, 240, Ui.INK);
                Ui.text(g, font, tr("company.name_rules"), X0, 63, 240, Ui.INK_SOFT);
                Ui.text(g, font, tr("company.capital_label"), X0, 74, 240, Ui.INK);
                long min = minCapital(s, type, form);
                Ui.text(g, font, tr("company.minimum", CounterScreen.money(min)), X0 + 96, 86, 144, Ui.INK_SOFT);
                long capital = number(values.get("capital"));
                long fees = fees(s, type);
                kvRow(g, "company.sum_type", Component.translatable(type.translationKey()).getString()
                        + " · " + Component.translatable(form.shortKey()).getString(), 104);
                kvRow(g, "company.sum_capital", CounterScreen.money(capital), 115);
                kvRow(g, "company.terms_fees", CounterScreen.money(fees), 126);
                kvRow(g, "company.terms_total", CounterScreen.money(capital + fees), 137);
                Component problem = foundingProblem(s);
                if (problem != null) Ui.text(g, font, problem, X0, 151, 240, Ui.RED);
                else Ui.text(g, font, tr("company.after"), X0, 151, 240, Ui.GREEN);
            }
            default -> {
            }
        }
    }

    /** Riadok „popis …… hodnota“ v rámiku cez celú šírku obsahu. */
    private void kvRow(GuiGraphicsExtractor g, String key, String value, int y) {
        String v = Ui.fit(font, value, 170);
        Ui.text(g, font, tr(key), X0 + 5, y, 230 - font.width(v) - 8, Ui.INK_SOFT);
        Ui.textRight(g, font, v, X1 - 5, y, Ui.INK);
    }

    private void companyHeader(GuiGraphicsExtractor g, CompanySnapshot.Detail d) {
        Component sub = d.status() == CompanyStatus.ACTIVE.ordinal()
                ? tr("company.row_sub", Component.translatable(CompanyType.values()[d.type()].translationKey()),
                        Component.translatable(LegalForm.values()[d.form()].translationKey()))
                : Component.translatable(CompanyStatus.values()[d.status()].translationKey());
        Ui.text(g, font, Component.literal(d.name()), X0, 22, 240, Ui.INK);
        // Druhý riadok len ak sa zmestí – inak by zavadzal ovládaniu.
        if (page == Page.INFO || page == Page.STAFF) return;
        Ui.text(g, font, Component.literal("· ").append(sub), X0 + 4 + font.width(Ui.fit(font, d.name(), 120)), 22, 236 - font.width(Ui.fit(font, d.name(), 120)), Ui.INK_SOFT);
    }

    private CompanyReport report(CompanySnapshot.Detail d) {
        return showLast && d.last() != null ? d.last() : d.current();
    }

    private void resultLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        CompanySnapshot.Detail d = s.detail();
        if (d == null) {
            g.text(font, tr("counter.loading"), X0, 40, Ui.INK_SOFT, false);
            return;
        }
        companyHeader(g, d);
        CompanyReport r = report(d);
        boolean last = showLast && d.last() != null;
        Ui.text(g, font, tr(last ? "company.period_last" : "company.period_now", r.fromDay(), r.toDay()), X0, 50, 240, Ui.INK_SOFT);
        row(g, "company.revenue", r.revenue(), 64, Ui.GREEN);
        row(g, "company.wages", -r.wages(), 75, r.wages() > 0 ? Ui.RED : Ui.INK);
        row(g, "company.costs", -r.costs(), 86, r.costs() > 0 ? Ui.RED : Ui.INK);
        g.fill(X0 + 4, 97, X0 + 132, 98, Ui.RULE);
        row(g, "company.profit", r.profit(), 100, r.profit() >= 0 ? Ui.GREEN : Ui.RED);
        row(g, "company.balance", d.balance(), 111, Ui.INK);
        Ui.text(g, font, tr("company.graph_days"), X0 + 144, 64, 92, Ui.INK_SOFT);
        bars(g, r, X0 + 145, 74, 91, 44);
        Ui.text(g, font, tr("company.explain"), X0 + 4, 129, 232, Ui.GREEN);
        Component verdict = Component.translatable(r.verdict().translationKey(), CounterScreen.money(Math.abs(r.profit())),
                CounterScreen.money(r.unpaidWages()), CounterScreen.money(r.wages()));
        wrap(g, verdict, X0 + 4, 140, 232, Ui.INK, 4);
    }

    /** Stĺpcový graf zisku po dňoch: nad čiarou zisk (zelená), pod ňou strata (červená). */
    private void bars(GuiGraphicsExtractor g, CompanyReport r, int x, int y, int w, int h) {
        List<Long> daily = r.dailyProfit();
        long max = 1;
        for (long v : daily) max = Math.max(max, Math.abs(v));
        int mid = y + h / 2;
        g.fill(x, mid, x + w, mid + 1, Ui.WOOD_SOFT);
        int slot = w / 7;
        for (int i = 0; i < daily.size() && i < 7; i++) {
            long v = daily.get(i);
            int len = (int) Math.round((double) Math.abs(v) / max * (h / 2 - 2));
            int bx = x + i * slot + 1;
            if (v > 0) g.fill(bx, mid - len, bx + slot - 2, mid, Ui.GREEN);
            else if (v < 0) g.fill(bx, mid + 1, bx + slot - 2, mid + 1 + len, Ui.RED);
        }
    }

    private void row(GuiGraphicsExtractor g, String key, long value, int y, int color) {
        String v = (value > 0 && !key.endsWith("balance") ? "+" : "") + CounterScreen.money(value);
        Ui.text(g, font, tr(key), X0 + 4, y, 124 - font.width(v), Ui.INK_SOFT);
        Ui.textRight(g, font, v, X0 + 132, y, color);
    }

    private void moneyLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        CompanySnapshot.Detail d = s.detail();
        if (d == null) return;
        companyHeader(g, d);
        Ui.text(g, font, tr("company.balance"), X0 + 4, 37, 110, Ui.INK_SOFT);
        Ui.text(g, font, Component.literal(CounterScreen.money(d.balance())), X0 + 4, 49, 110, Ui.INK);
        Ui.text(g, font, tr("company.your_balance"), X0 + 126, 37, 110, Ui.INK_SOFT);
        Ui.text(g, font, Component.literal(CounterScreen.money(s.playerBalance())), X0 + 126, 49, 110, Ui.INK);
        if (d.status() == CompanyStatus.ACTIVE.ordinal()) wrap(g, tr("company.money_hint"), X0, 86, 240, Ui.INK_SOFT, 2);
        Ui.text(g, font, tr("company.movements"), X0 + 4, 111, 232, Ui.GREEN);
        if (d.statement().isEmpty()) Ui.text(g, font, tr("company.movements_none"), X0 + 4, 123, 232, Ui.INK_SOFT);
        for (int i = 0; i < LINES && i < d.statement().size(); i++) {
            CompanySnapshot.Line l = d.statement().get(i);
            int y = 123 + i * 9;
            String v = (l.net() > 0 ? "+" : "") + CounterScreen.money(l.net());
            g.text(font, tr("company.day_short", l.day()), X0 + 4, y, Ui.INK_SOFT, false);
            TxType[] types = TxType.values();
            Ui.text(g, font, Component.translatable(types[Math.floorMod(l.type(), types.length)].translationKey()), X0 + 52, y,
                    X1 - 4 - X0 - 52 - font.width(v) - 8, Ui.INK);
            Ui.textRight(g, font, v, X1 - 4, y, l.net() >= 0 ? Ui.GREEN : Ui.RED);
        }
    }

    private void staffLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        CompanySnapshot.Detail d = s.detail();
        if (d == null) return;
        companyHeader(g, d);
        Ui.text(g, font, tr("company.npc_workers"), X0, 33, 240, Ui.GREEN);
        Ui.text(g, font, tr("company.count"), X0 + 34, 46, 30, Ui.INK_SOFT);
        Ui.text(g, font, tr("company.per_day"), X0 + 112, 46, 44, Ui.INK_SOFT);
        Ui.text(g, font, tr("company.player_workers"), X0, 63, 240, Ui.GREEN);
        Ui.text(g, font, tr("company.per_day"), X0 + 130, 76, 28, Ui.INK_SOFT);
        long total = 0;
        for (CompanySnapshot.Employee e : d.employees()) total += e.wage() * e.headcount();
        Ui.text(g, font, tr("company.staff_list"), X0 + 4, 93, 110, Ui.GREEN);
        Component sum = tr("company.staff_total", CounterScreen.money(total));
        Ui.text(g, font, sum, X1 - 4 - Math.min(120, font.width(sum.getString())), 93, 120, Ui.INK);
        if (d.employees().isEmpty()) Ui.text(g, font, tr("company.staff_none"), X0 + 4, 106, 230, Ui.INK_SOFT);
        for (int i = 0; i < Math.min(STAFF_ROWS, d.employees().size()); i++) {
            CompanySnapshot.Employee e = d.employees().get(i);
            int y = 106 + i * 12;
            Component who = e.npc() ? tr("company.npc_row", e.headcount()) : Component.literal(e.name());
            String wage = tr("company.wage_row", CounterScreen.money(e.wage())).getString();
            int wr = X1 - 68;
            Ui.text(g, font, who, X0 + 4, y, wr - X0 - 4 - font.width(wage) - 8, Ui.INK);
            Ui.textRight(g, font, wage, wr, y, Ui.INK_SOFT);
        }
        wrap(g, tr("company.staff_hint"), X0, 160, 240, Ui.INK_SOFT, 2);
    }

    private void infoLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        CompanySnapshot.Detail d = s.detail();
        if (d == null) return;
        companyHeader(g, d);
        kvRow(g, "company.sum_type", Component.translatable(CompanyType.values()[d.type()].translationKey()).getString(), 37);
        kvRow(g, "company.form_label", Component.translatable(LegalForm.values()[d.form()].translationKey()).getString(), 48);
        kvRow(g, "company.terms_license", Component.translatable(LicenseKind.values()[d.license()].translationKey()).getString(), 59);
        kvRow(g, "company.sum_capital", CounterScreen.money(d.capital()), 70);
        kvRow(g, "company.founded", tr("company.day_short", d.foundedDay()).getString(), 81);
        kvRow(g, "company.terminals_label", Integer.toString(d.terminals()), 92);
        if (d.status() != CompanyStatus.ACTIVE.ordinal()) return;
        wrap(g, tr("company.terminal_hint"), X0 + 152, 106, 88, Ui.INK_SOFT, 3);
        if (confirmClose) wrap(g, tr("company.close_warn", CounterScreen.money(d.balance())), X0 + 152, 138, 88, Ui.RED, 4);
        else wrap(g, tr("company.close_hint"), X0 + 152, 140, 88, Ui.INK_SOFT, 4);
    }

    // ------------------------------------------------------------------ text

    private void centered(GuiGraphicsExtractor g, Component c, int cx, int y, int maxWidth, int color) {
        String s = Ui.fit(font, c.getString(), maxWidth);
        g.text(font, s, cx - font.width(s) / 2, y, color, false);
    }

    private List<String> lines(String text, int maxWidth) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (font.width(next) > maxWidth && !line.isEmpty()) {
                out.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(next);
            }
        }
        if (!line.isEmpty()) out.add(line.toString());
        return out;
    }

    /** Zalomenie po slovách do {@code maxLines} riadkov (posledný sa prípadne skráti „…“). */
    private void wrap(GuiGraphicsExtractor g, Component c, int x, int y, int maxWidth, int color, int maxLines) {
        List<String> ls = lines(c.getString(), maxWidth);
        for (int i = 0; i < ls.size() && i < maxLines; i++) {
            String line = ls.get(i);
            if (i == maxLines - 1 && ls.size() > maxLines) line = String.join(" ", ls.subList(i, ls.size()));
            g.text(font, Ui.fit(font, line, maxWidth), x, y + i * 10, color, false);
        }
    }

    private void wrapCentered(GuiGraphicsExtractor g, Component c, int cx, int y, int maxWidth, int color, int maxLines) {
        List<String> ls = lines(c.getString(), maxWidth);
        for (int i = 0; i < ls.size() && i < maxLines; i++) {
            String line = ls.get(i);
            if (i == maxLines - 1 && ls.size() > maxLines) line = String.join(" ", ls.subList(i, ls.size()));
            centered(g, Component.literal(line), cx, y + i * 10, maxWidth, color);
        }
    }
}
