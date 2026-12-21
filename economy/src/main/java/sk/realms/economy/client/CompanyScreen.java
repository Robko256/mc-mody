package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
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
 * Register firiem v2. Tri úrovne, vždy len jedna vec naraz:
 * <ul>
 *   <li>úvod so záložkami „Moje firmy“ (karty firiem s trendom) a „Register mesta“ (všetky firmy v meste),</li>
 *   <li>založenie firmy v 3 krokoch (typ → forma → meno a imanie) s ukazovateľom kroku,</li>
 *   <li>firma so záložkami Výsledok / Peniaze / Ľudia / Údaje.</li>
 * </ul>
 * Čísla počíta server ({@link CompanySnapshot}), klient len kreslí.
 */
public class CompanyScreen extends AbstractContainerScreen<CompanyMenu> {
    public enum Page { HOME, REGISTER, STEP1, STEP2, STEP3, RESULT, MONEY, STAFF, INFO }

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
    private static final int PAPER_HOVER = 0xFFF6EED8;
    private static final int BRASS = 0xFFB08434;
    private static final int BRASS_DARK = 0xFF7A5A24;
    private static final int WOOD = 0xFF5A3A20;
    private static final int TAB_OFF = 0xFFCDB98C;
    private static final boolean REVIEW = java.nio.file.Files.exists(java.nio.file.Path.of("review-scene.txt"));
    private static final java.util.Set<String> TRIMMED = new java.util.HashSet<>();

    private static final int CARDS = 4;
    private static final int CARD_Y = 40;
    private static final int CARD_H = 30;
    private static final int REG_ROWS = 10;
    private static final int REG_Y = 52;
    private static final int STAFF_ROWS = 4;
    private static final int LINES = 6;

    private Page page = Page.HOME;
    private boolean showLast;
    private boolean confirmClose;
    private int typeIndex;
    private int formIndex;
    private int homePage;
    private int registerPage;

    private Button back;
    private Button foundStart;
    private Button pagePrev;
    private Button pageNext;
    // Založenie
    private Button stepPrev;
    private Button stepNext;
    private EditBox nameBox;
    private EditBox capitalBox;
    private Button foundButton;
    // Výsledok
    private Button periodNow;
    private Button periodLast;
    // Peniaze
    private EditBox amountBox;
    private Button depositButton;
    private Button withdrawButton;
    // Ľudia
    private EditBox workersBox;
    private EditBox wageBox;
    private Button workersButton;
    private EditBox playerBox;
    private EditBox playerWageBox;
    private Button hireButton;
    private final Button[] dismissButtons = new Button[STAFF_ROWS];
    // Údaje
    private Button terminalButton;
    private Button closeButton;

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

    private List<LegalForm> forms() {
        return new ArrayList<>(EnumSet.copyOf(type().allowedForms()));
    }

    private LegalForm form() {
        List<LegalForm> forms = forms();
        return forms.get(Math.floorMod(formIndex, forms.size()));
    }

    private boolean companyPage() {
        return page == Page.RESULT || page == Page.MONEY || page == Page.STAFF || page == Page.INFO;
    }

    private boolean wizard() {
        return page == Page.STEP1 || page == Page.STEP2 || page == Page.STEP3;
    }

    @Override
    protected void init() {
        super.init();
        int x = leftPos;
        int y = topPos;
        back = button(Component.translatable("realms_economy.company.back_list"), b -> show(Page.HOME), x + 176, y + 4, 72, 12);

        // Úvod a register
        foundStart = button(Component.translatable("realms_economy.company.found_open"), b -> startFounding(), x + 8, y + 182, 240, 20);
        pagePrev = button(Component.literal("◀"), b -> turnPage(-1), x + 8, y + 162, 20, 14);
        pageNext = button(Component.literal("▶"), b -> turnPage(1), x + 228, y + 162, 20, 14);

        // Založenie: spoločné tlačidlá krokov
        stepPrev = button(Component.translatable("realms_economy.company.prev"), b -> stepBack(), x + 8, y + 184, 76, 18);
        stepNext = button(Component.translatable("realms_economy.company.next"), b -> stepForward(), x + 172, y + 184, 76, 18);
        nameBox = edit(x + 10, y + 52, 236, 32, Component.translatable("realms_economy.company.name_hint"), false);
        capitalBox = edit(x + 10, y + 90, 90, 9, Component.translatable("realms_economy.bank.amount_hint"), true);
        foundButton = button(Component.empty(), b -> found(), x + 108, y + 184, 140, 18);

        // Firma: Výsledok
        periodNow = button(Component.translatable("realms_economy.company.show_current"), b -> togglePeriod(false), x + 8, y + 58, 100, 13);
        periodLast = button(Component.translatable("realms_economy.company.show_last"), b -> togglePeriod(true), x + 110, y + 58, 100, 13);

        // Firma: Peniaze
        amountBox = edit(x + 10, y + 96, 80, 9, Component.translatable("realms_economy.bank.amount_hint"), true);
        depositButton = button(Component.translatable("realms_economy.company.deposit"), b -> money(CompanyRequest.DEPOSIT), x + 96, y + 95, 74, 14);
        withdrawButton = button(Component.translatable("realms_economy.company.withdraw"), b -> money(CompanyRequest.WITHDRAW), x + 174, y + 95, 74, 14);

        // Firma: Ľudia
        workersBox = edit(x + 10, y + 72, 30, 2, Component.literal("0"), true);
        wageBox = edit(x + 78, y + 72, 44, 6, Component.literal("80"), true);
        workersButton = button(Component.translatable("realms_economy.company.workers_set"), b -> setWorkers(), x + 172, y + 70, 76, 16);
        playerBox = edit(x + 10, y + 108, 92, 16, Component.translatable("realms_economy.company.player_hint"), false);
        playerWageBox = edit(x + 106, y + 108, 30, 6, Component.literal("80"), true);
        hireButton = button(Component.translatable("realms_economy.company.hire"), b -> hirePlayer(), x + 172, y + 106, 76, 16);
        for (int i = 0; i < dismissButtons.length; i++) {
            final int row = i;
            dismissButtons[i] = button(Component.translatable("realms_economy.company.dismiss"), b -> dismiss(row), x + 182, y + 141 + i * 12, 60, 11);
        }

        // Firma: Údaje
        terminalButton = button(Component.empty(), b -> send(CompanyRequest.TERMINAL, "", 0, 0, 0), x + 8, y + 133, 150, 16);
        closeButton = button(Component.empty(), b -> closeCompany(), x + 8, y + 170, 150, 16);
        refresh();
    }

    private Button button(Component text, Button.OnPress press, int x, int y, int w, int h) {
        return addRenderableWidget(Button.builder(text, press).bounds(x, y, w, h).build());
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

    public void startFounding() {
        typeIndex = 0;
        formIndex = 0;
        if (nameBox != null) {
            nameBox.setValue("");
            capitalBox.setValue("");
        }
        show(Page.STEP1);
    }

    private void stepBack() {
        show(switch (page) {
            case STEP3 -> Page.STEP2;
            case STEP2 -> Page.STEP1;
            default -> Page.HOME;
        });
    }

    private void stepForward() {
        if (page == Page.STEP1) {
            show(Page.STEP2);
        } else if (page == Page.STEP2) {
            if (capitalBox.getValue().isEmpty()) {
                CompanySnapshot s = menu.snapshot();
                if (s != null) capitalBox.setValue(Long.toString(minCapital(s, type(), form())));
            }
            show(Page.STEP3);
        }
    }

    private void turnPage(int delta) {
        if (page == Page.REGISTER) registerPage += delta;
        else homePage += delta;
        refresh();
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
        CompanyType[] types = foundable();
        for (int i = 0; i < types.length; i++) if (types[i] == type) typeIndex = i;
        formIndex = Math.max(0, new ArrayList<>(EnumSet.copyOf(type.allowedForms())).indexOf(form));
        nameBox.setValue(name);
        capitalBox.setValue(Long.toString(capital));
        show(Page.STEP3);
    }

    /** Pre scenár: zvolí typ a otvorí krok 1 alebo 2. */
    public void chooseType(CompanyType type, Page step) {
        CompanyType[] types = foundable();
        for (int i = 0; i < types.length; i++) if (types[i] == type) typeIndex = i;
        formIndex = 0;
        show(step);
    }

    public void found() {
        send(CompanyRequest.FOUND, nameBox.getValue().trim(), type().ordinal(), form().ordinal(), number(capitalBox));
        showLast = false;
        show(Page.RESULT);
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

    public void closeCompany() {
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

    // ------------------------------------------------------------------ záložky a klikanie

    private record Tab(Page page, String key, int x, int w) {
    }

    private List<Tab> tabs() {
        List<Tab> out = new ArrayList<>();
        if (page == Page.HOME || page == Page.REGISTER) {
            out.add(new Tab(Page.HOME, "realms_economy.company.tab.mine", 8, 118));
            out.add(new Tab(Page.REGISTER, "realms_economy.company.tab.register", 130, 118));
        } else if (companyPage()) {
            out.add(new Tab(Page.RESULT, "realms_economy.company.tab.result", 8, 58));
            out.add(new Tab(Page.MONEY, "realms_economy.company.tab.money", 68, 58));
            out.add(new Tab(Page.STAFF, "realms_economy.company.tab.staff", 128, 58));
            out.add(new Tab(Page.INFO, "realms_economy.company.tab.info", 188, 60));
        }
        return out;
    }

    private int tabY() {
        return companyPage() ? 40 : 20;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refresh();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            int rx = (int) event.x() - leftPos;
            int ry = (int) event.y() - topPos;
            int ty = tabY();
            for (Tab t : tabs()) {
                if (rx >= t.x && rx < t.x + t.w && ry >= ty && ry < ty + 14) {
                    show(t.page);
                    return true;
                }
            }
            CompanySnapshot s = menu.snapshot();
            if (page == Page.STEP1) {
                List<CompanyCategory> cats = categories();
                int ci = listRow(rx, ry, 8, 112, cats.size());
                if (ci >= 0) {
                    chooseType(typesOf(cats.get(ci)).getFirst(), Page.STEP1);
                    return true;
                }
                List<CompanyType> types = typesOf(type().category());
                int ti = listRow(rx, ry, 116, 248, types.size());
                if (ti >= 0) {
                    chooseType(types.get(ti), Page.STEP1);
                    return true;
                }
            }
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

    private static final int LIST_Y = 54;
    private static final int LIST_ROW = 14;
    private static final int FORM_Y = 54;
    private static final int FORM_H = 29;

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

    /** Riadok zoznamu (kategórie alebo typy) pod myšou, inak -1. */
    private static int listRow(int rx, int ry, int x1, int x2, int count) {
        if (rx < x1 || rx >= x2 || ry < LIST_Y) return -1;
        int i = (ry - LIST_Y) / LIST_ROW;
        return i < count && (ry - LIST_Y) % LIST_ROW < LIST_ROW - 2 ? i : -1;
    }

    /** Karta právnej formy pod myšou (ordinal {@link LegalForm}), inak -1. */
    private static int formAt(int rx, int ry) {
        if (rx < 8 || rx >= 248 || ry < FORM_Y) return -1;
        int i = (ry - FORM_Y) / FORM_H;
        return i < LegalForm.values().length && (ry - FORM_Y) % FORM_H < FORM_H - 3 ? i : -1;
    }

    private int cardAt(int rx, int ry, CompanySnapshot s) {
        if (rx < 8 || rx >= 248 || ry < CARD_Y) return -1;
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
        CompanySnapshot.Detail d = s == null ? null : s.detail();
        boolean active = d != null && d.status() == CompanyStatus.ACTIVE.ordinal();

        back.visible = companyPage() || wizard();
        back.setMessage(Component.translatable(wizard() ? "realms_economy.company.cancel" : "realms_economy.company.back_list"));
        foundStart.visible = page == Page.HOME;
        int count = s == null ? 0 : (page == Page.REGISTER ? s.register().size() : s.companies().size());
        int perPage = page == Page.REGISTER ? REG_ROWS : CARDS;
        boolean paged = (page == Page.HOME || page == Page.REGISTER) && count > perPage;
        pagePrev.visible = paged;
        pageNext.visible = paged;

        // Založenie
        stepPrev.visible = wizard();
        stepNext.visible = page == Page.STEP1 || page == Page.STEP2;
        stepNext.active = s != null && !(type() == CompanyType.BANK && !s.banksEnabled());
        nameBox.visible = page == Page.STEP3;
        capitalBox.visible = page == Page.STEP3;
        foundButton.visible = page == Page.STEP3;
        if (s != null) {
            long capital = number(capitalBox);
            long fees = fees(s, type());
            foundButton.setMessage(Component.translatable("realms_economy.company.found_for", CounterScreen.money(capital + fees)));
            foundButton.active = foundingProblem(s) == null;
        }

        // Výsledok
        boolean result = page == Page.RESULT && d != null;
        periodNow.visible = result;
        periodLast.visible = result;
        boolean hasLast = d != null && d.last() != null;
        periodNow.active = showLast && hasLast;
        periodLast.active = !showLast && hasLast;

        // Peniaze
        boolean moneyP = page == Page.MONEY && active;
        amountBox.visible = moneyP;
        depositButton.visible = moneyP;
        withdrawButton.visible = moneyP;
        long amount = number(amountBox);
        depositButton.active = s != null && amount > 0 && s.playerBalance() >= amount;
        withdrawButton.active = d != null && amount > 0 && d.balance() >= amount;
        if (s != null && amount > 0) {
            // Suma na tlačidle len ak sa zmestí; inak len sloveso (suma je v políčku vedľa).
            Component dep = Component.translatable("realms_economy.company.deposit_n", CounterScreen.money(amount));
            Component wd = Component.translatable("realms_economy.company.withdraw_n", CounterScreen.money(amount));
            boolean fits = font.width(dep) <= 68 && font.width(wd) <= 68;
            depositButton.setMessage(fits ? dep : Component.translatable("realms_economy.company.deposit"));
            withdrawButton.setMessage(fits ? wd : Component.translatable("realms_economy.company.withdraw"));
        } else {
            depositButton.setMessage(Component.translatable("realms_economy.company.deposit"));
            withdrawButton.setMessage(Component.translatable("realms_economy.company.withdraw"));
        }

        // Ľudia
        boolean staff = page == Page.STAFF && active;
        workersBox.visible = staff;
        wageBox.visible = staff;
        workersButton.visible = staff;
        playerBox.visible = staff;
        playerWageBox.visible = staff;
        hireButton.visible = staff;
        workersButton.active = !workersBox.getValue().isEmpty() && (number(workersBox) == 0 || number(wageBox) > 0);
        hireButton.active = playerBox.getValue().trim().length() >= 3 && number(playerWageBox) > 0;
        int emps = d == null ? 0 : d.employees().size();
        for (int i = 0; i < dismissButtons.length; i++) dismissButtons[i].visible = staff && i < emps;

        // Údaje
        boolean info = page == Page.INFO && active;
        terminalButton.visible = info;
        closeButton.visible = info;
        if (s != null) {
            terminalButton.setMessage(Component.translatable("realms_economy.company.terminal_for", CounterScreen.money(s.terminalFee())));
            terminalButton.active = d != null && d.balance() >= s.terminalFee();
        }
        closeButton.setMessage(Component.translatable(confirmClose ? "realms_economy.company.close_confirm" : "realms_economy.company.close"));
    }

    /** Prvý dôvod, prečo sa firma nedá založiť, alebo null. */
    private Component foundingProblem(CompanySnapshot s) {
        if (type() == CompanyType.BANK && !s.banksEnabled()) return Component.translatable("realms_economy.company.bank_later");
        String name = nameBox.getValue().trim();
        if (name.length() < 3) return Component.translatable("realms_economy.company.name_rules");
        long capital = number(capitalBox);
        long min = minCapital(s, type(), form());
        if (capital < min) return Component.translatable("realms_economy.company.capital_short_n", CounterScreen.money(min));
        if (s.playerBalance() < capital + fees(s, type())) return Component.translatable("realms_economy.company.money_short");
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

    // ------------------------------------------------------------------ kreslenie pozadia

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

        // Záložky: aktívna splýva s papierom, ostatné tmavšie.
        int ty = y0 + tabY();
        List<Tab> tabs = tabs();
        if (!tabs.isEmpty()) {
            for (Tab t : tabs) {
                boolean on = t.page == page;
                g.fill(x0 + t.x, ty, x0 + t.x + t.w, ty + 14, BRASS_DARK);
                g.fill(x0 + t.x + 1, ty + 1, x0 + t.x + t.w - 1, ty + (on ? 14 : 13), on ? PAPER : TAB_OFF);
            }
            g.fill(x0 + 6, ty + 13, x0 + W - 6, ty + 14, BRASS_DARK);
            for (Tab t : tabs) if (t.page == page) g.fill(x0 + t.x + 1, ty + 13, x0 + t.x + t.w - 1, ty + 14, PAPER);
        }
        if (s == null) return;
        int rx = mouseX - x0;
        int ry = mouseY - y0;

        switch (page) {
            case HOME -> {
                int off = homeOffset(s);
                int hover = cardAt(rx, ry, s);
                for (int i = 0; i < CARDS && off + i < s.companies().size(); i++) {
                    int cy = y0 + CARD_Y + i * CARD_H;
                    boolean on = hover == off + i;
                    boolean act = s.companies().get(off + i).status() == CompanyStatus.ACTIVE.ordinal();
                    g.fill(x0 + 8, cy, x0 + 248, cy + CARD_H - 3, on ? BRASS : BRASS_DARK);
                    g.fill(x0 + 9, cy + 1, x0 + 247, cy + CARD_H - 4, on ? PAPER_HOVER : (act ? PAPER_ROW : PAPER_DARK));
                    g.fill(x0 + 9, cy + 1, x0 + 12, cy + CARD_H - 4, act ? ACCENT : INK_SOFT);
                }
            }
            case REGISTER -> {
                g.fill(x0 + 8, y0 + 40, x0 + 248, y0 + 51, PAPER_DARK);
                int off = registerOffset(s);
                for (int i = 0; i < REG_ROWS && off + i < s.register().size(); i++) {
                    if (i % 2 == 0) g.fill(x0 + 8, y0 + REG_Y + i * 11 - 1, x0 + 248, y0 + REG_Y + i * 11 + 10, PAPER_ROW);
                }
            }
            case STEP1 -> {
                List<CompanyCategory> cats = categories();
                int hc = listRow(rx, ry, 8, 112, cats.size());
                for (int i = 0; i < cats.size(); i++) {
                    boolean on = cats.get(i) == type().category();
                    listCell(g, x0 + 8, y0 + LIST_Y + i * LIST_ROW, 104, on, hc == i);
                }
                List<CompanyType> types = typesOf(type().category());
                int ht = listRow(rx, ry, 116, 248, types.size());
                for (int i = 0; i < types.size(); i++) {
                    listCell(g, x0 + 116, y0 + LIST_Y + i * LIST_ROW, 132, types.get(i) == type(), ht == i);
                }
                box(g, x0 + 8, y0 + 142, x0 + 248, y0 + 180);
            }
            case STEP2 -> {
                int hf = formAt(rx, ry);
                for (LegalForm f : LegalForm.values()) {
                    int cy = y0 + FORM_Y + f.ordinal() * FORM_H;
                    boolean allowed = forms().contains(f);
                    boolean on = allowed && f == form();
                    g.fill(x0 + 8, cy, x0 + 248, cy + FORM_H - 3, on ? ACCENT : (allowed && hf == f.ordinal() ? BRASS : BRASS_DARK));
                    g.fill(x0 + 9, cy + 1, x0 + 247, cy + FORM_H - 4,
                            !allowed ? PAPER_DARK : (on ? PAPER_HOVER : (hf == f.ordinal() ? PAPER_HOVER : PAPER_ROW)));
                    if (on) g.fill(x0 + 9, cy + 1, x0 + 12, cy + FORM_H - 4, ACCENT);
                }
            }
            case STEP3 -> box(g, x0 + 8, y0 + 108, x0 + 248, y0 + 172);
            case RESULT -> {
                box(g, x0 + 8, y0 + 84, x0 + 142, y0 + 150);
                box(g, x0 + 146, y0 + 84, x0 + 248, y0 + 150);
                box(g, x0 + 8, y0 + 154, x0 + 248, y0 + 204);
            }
            case MONEY -> {
                box(g, x0 + 8, y0 + 58, x0 + 126, y0 + 88);
                box(g, x0 + 130, y0 + 58, x0 + 248, y0 + 88);
                box(g, x0 + 8, y0 + 132, x0 + 248, y0 + 204);
            }
            case STAFF -> box(g, x0 + 8, y0 + 126, x0 + 248, y0 + 192);
            case INFO -> box(g, x0 + 8, y0 + 58, x0 + 248, y0 + 128);
            default -> { }
        }
    }

    /** Bunka zoznamu na výber: zvolená má zelený okraj a pásik, pod myšou svetlejšia. */
    private static void listCell(GuiGraphicsExtractor g, int x, int y, int w, boolean selected, boolean hover) {
        g.fill(x, y, x + w, y + LIST_ROW - 2, selected ? ACCENT : (hover ? BRASS : BRASS_DARK));
        g.fill(x + 1, y + 1, x + w - 1, y + LIST_ROW - 3, selected || hover ? PAPER_HOVER : PAPER_ROW);
        if (selected) g.fill(x + 1, y + 1, x + 4, y + LIST_ROW - 3, ACCENT);
    }

    private static void box(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2) {
        g.fill(x1, y1, x2, y2, BRASS);
        g.fill(x1 + 1, y1 + 1, x2 - 1, y2 - 1, PAPER_ROW);
    }

    // ------------------------------------------------------------------ texty

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
        CompanySnapshot s = menu.snapshot();
        if (wizard()) {
            g.text(font, Component.translatable("realms_economy.company.wizard_title"), titleLabelX, titleLabelY, INK, false);
        } else if (!companyPage()) {
            g.text(font, title, titleLabelX, titleLabelY, INK, false);
            if (s != null) {
                Component bal = Component.translatable("realms_economy.company.your_account", CounterScreen.money(s.playerBalance()));
                text(g, bal, 248 - Math.min(140, font.width(bal.getString())), titleLabelY, 140, INK_SOFT);
            }
        }
        if (s == null) {
            g.text(font, Component.translatable("realms_economy.counter.loading"), 12, 40, INK_SOFT, false);
            return;
        }
        for (Tab t : tabs()) {
            centered(g, Component.translatable(t.key), t.x + t.w / 2, tabY() + 3, t.w - 4, t.page == page ? INK : INK_SOFT);
        }
        switch (page) {
            case HOME -> homeLabels(g, s);
            case REGISTER -> registerLabels(g, s);
            case STEP1, STEP2, STEP3 -> wizardLabels(g, s);
            case RESULT -> resultLabels(g, s);
            case MONEY -> moneyLabels(g, s);
            case STAFF -> staffLabels(g, s);
            case INFO -> infoLabels(g, s);
        }
        if (!s.messageKey().isEmpty()) {
            Component msg = Component.translatable(s.messageKey(), CounterScreen.money(s.messageAmount()), s.messageUnits());
            text(g, msg, 8, H - 13, 240, s.messageOk() ? GREEN : RED);
        }
    }

    private void pager(GuiGraphicsExtractor g, int page, int count, int perPage) {
        if (count <= perPage) return;
        int pages = (count + perPage - 1) / perPage;
        centered(g, Component.translatable("realms_economy.company.page", page + 1, pages), 128, 165, 190, INK_SOFT);
    }

    private void homeLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        if (s.companies().isEmpty()) {
            centered(g, Component.translatable("realms_economy.company.none_title"), 128, 60, 230, ACCENT);
            wrapCentered(g, Component.translatable("realms_economy.company.none"), 128, 76, 220, INK_SOFT, 4);
            return;
        }
        int off = homeOffset(s);
        for (int i = 0; i < CARDS && off + i < s.companies().size(); i++) {
            CompanySnapshot.Row r = s.companies().get(off + i);
            int y = CARD_Y + i * CARD_H;
            boolean act = r.status() == CompanyStatus.ACTIVE.ordinal();
            String money = CounterScreen.money(r.balance());
            int right = 242;
            text(g, Component.literal(r.name()), 16, y + 4, right - 16 - font.width(money) - 8, act ? INK : INK_SOFT);
            g.text(font, money, right - font.width(money), y + 4, act ? INK : INK_SOFT, false);
            Component sub = act
                    ? Component.translatable(CompanyType.values()[r.type()].translationKey())
                    : Component.translatable(CompanyStatus.values()[r.status()].translationKey());
            Component trend;
            int color;
            if (!act) {
                trend = Component.empty();
                color = INK_SOFT;
            } else if (!r.hasReport()) {
                trend = Component.translatable("realms_economy.company.trend_new");
                color = INK_SOFT;
            } else if (r.lastProfit() >= 0) {
                trend = Component.translatable("realms_economy.company.trend_profit", CounterScreen.money(r.lastProfit()));
                color = GREEN;
            } else {
                trend = Component.translatable("realms_economy.company.trend_loss", CounterScreen.money(-r.lastProfit()));
                color = RED;
            }
            int tw = Math.min(150, font.width(trend.getString()));
            text(g, sub, 16, y + 15, right - 16 - tw - 8, INK_SOFT);
            text(g, trend, right - tw, y + 15, 150, color);
        }
        pager(g, homePage, s.companies().size(), CARDS);
    }

    private void registerLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        g.text(font, Component.translatable("realms_economy.company.col_name"), 12, 42, INK_SOFT, false);
        g.text(font, Component.translatable("realms_economy.company.col_type"), 110, 42, INK_SOFT, false);
        Component colForm = Component.translatable("realms_economy.company.col_form");
        g.text(font, colForm, 244 - font.width(colForm), 42, INK_SOFT, false);
        if (s.register().isEmpty()) {
            wrapCentered(g, Component.translatable("realms_economy.company.register_empty"), 128, 70, 220, INK_SOFT, 3);
        }
        int off = registerOffset(s);
        for (int i = 0; i < REG_ROWS && off + i < s.register().size(); i++) {
            CompanySnapshot.Entry e = s.register().get(off + i);
            int y = REG_Y + i * 11;
            String form = Component.translatable(LegalForm.values()[e.form()].shortKey()).getString();
            Component name = e.npc() ? Component.translatable("realms_economy.company.npc_name", e.name()) : Component.literal(e.name());
            text(g, name, 12, y, 94, e.npc() ? INK_SOFT : INK);
            text(g, Component.translatable(CompanyType.values()[e.type()].translationKey()), 110, y, 244 - 110 - font.width(form) - 6, INK);
            g.text(font, form, 244 - font.width(form), y, INK_SOFT, false);
        }
        pager(g, registerPage, s.register().size(), REG_ROWS);
        centered(g, Component.translatable("realms_economy.company.register_count", s.register().size()), 128, 190, 236, INK_SOFT);
    }

    private void steps(GuiGraphicsExtractor g) {
        int current = page.ordinal() - Page.STEP1.ordinal();
        String[] keys = {"realms_economy.company.step1", "realms_economy.company.step2", "realms_economy.company.step3"};
        for (int i = 0; i < 3; i++) {
            int x = 8 + i * 80;
            int color = i < current ? GREEN : (i == current ? ACCENT : INK_SOFT);
            g.fill(x, 21, x + 11, 32, color);
            g.text(font, i < current ? "✔" : Integer.toString(i + 1), x + 3, 23, PAPER, false);
            text(g, Component.translatable(keys[i]), x + 14, 23, 64, i == current ? INK : INK_SOFT);
        }
    }

    private void wizardLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        steps(g);
        CompanyType type = type();
        LegalForm form = form();
        LicenseKind license = type.requiredLicense();
        switch (page) {
            case STEP1 -> {
                g.text(font, Component.translatable("realms_economy.company.step1_q"), 10, 41, ACCENT, false);
                List<CompanyCategory> cats = categories();
                for (int i = 0; i < cats.size(); i++) {
                    boolean on = cats.get(i) == type.category();
                    text(g, Component.translatable(cats.get(i).translationKey()), 14, LIST_Y + i * LIST_ROW + 2, 96, on ? INK : INK_SOFT);
                }
                List<CompanyType> types = typesOf(type.category());
                for (int i = 0; i < types.size(); i++) {
                    CompanyType t = types.get(i);
                    Component name = t.requiredLicense() == LicenseKind.NONE ? Component.translatable(t.translationKey())
                            : Component.translatable("realms_economy.company.type_licensed", Component.translatable(t.translationKey()));
                    text(g, name, 122, LIST_Y + i * LIST_ROW + 2, 124, t == type ? INK : INK_SOFT);
                }
                if (type == CompanyType.BANK && !s.banksEnabled()) {
                    wrap(g, Component.translatable("realms_economy.company.bank_later"), 14, 147, 228, RED, 3);
                } else {
                    kvRow(g, "realms_economy.company.terms_license", Component.translatable(license.translationKey()).getString(), 146);
                    kvRow(g, "realms_economy.company.minimum_from", CounterScreen.money(minCapital(s, type, forms().getFirst())), 157);
                    kvRow(g, "realms_economy.company.terms_fees", CounterScreen.money(fees(s, type)), 168);
                }
            }
            case STEP2 -> {
                Component q = Component.translatable("realms_economy.company.step2_q_for", Component.translatable(type.translationKey()));
                text(g, q, 10, 41, 236, ACCENT);
                for (LegalForm f : LegalForm.values()) {
                    int y = FORM_Y + f.ordinal() * FORM_H;
                    boolean allowed = forms().contains(f);
                    String min = allowed ? Component.translatable("realms_economy.company.minimum", CounterScreen.money(minCapital(s, type, f))).getString()
                            : Component.translatable("realms_economy.company.form_not_for").getString();
                    text(g, Component.translatable(f.translationKey()), 16, y + 4, 228 - font.width(min) - 16, allowed ? INK : INK_SOFT);
                    g.text(font, min, 242 - font.width(min), y + 4, allowed ? INK : INK_SOFT, false);
                    text(g, Component.translatable(f.limitedLiability() ? "realms_economy.company.liability_short_limited"
                            : "realms_economy.company.liability_short_full"), 16, y + 15, 226, INK_SOFT);
                }
            }
            case STEP3 -> {
                g.text(font, Component.translatable("realms_economy.company.step3_name"), 10, 42, ACCENT, false);
                text(g, Component.translatable("realms_economy.company.name_rules"), 10, 67, 236, INK_SOFT);
                g.text(font, Component.translatable("realms_economy.company.capital_label"), 10, 80, ACCENT, false);
                long min = minCapital(s, type, form);
                text(g, Component.translatable("realms_economy.company.minimum", CounterScreen.money(min)), 108, 92, 140, INK_SOFT);
                long capital = number(capitalBox);
                long fees = fees(s, type);
                g.text(font, Component.translatable("realms_economy.company.summary"), 14, 112, ACCENT, false);
                kvRow(g, "realms_economy.company.sum_type", Component.translatable(type.translationKey()).getString()
                        + " · " + Component.translatable(form.shortKey()).getString(), 124);
                kvRow(g, "realms_economy.company.sum_capital", CounterScreen.money(capital), 135);
                kvRow(g, "realms_economy.company.terms_fees", CounterScreen.money(fees), 146);
                kvRow(g, "realms_economy.company.terms_total", CounterScreen.money(capital + fees), 157);
                Component problem = foundingProblem(s);
                if (problem != null) wrap(g, problem, 10, 175, 236, RED, 1);
                else text(g, Component.translatable("realms_economy.company.after"), 10, 175, 236, GREEN);
            }
            default -> { }
        }
    }

    /** Riadok „popis …… hodnota“ v rámiku širokom 240 px. */
    private void kvRow(GuiGraphicsExtractor g, String key, String value, int y) {
        String v = fit(value, 170);
        text(g, Component.translatable(key), 14, y, 228 - font.width(v) - 8, INK_SOFT);
        g.text(font, v, 242 - font.width(v), y, INK, false);
    }

    private void companyHeader(GuiGraphicsExtractor g, CompanySnapshot.Detail d) {
        text(g, Component.literal(d.name()), 8, 6, 164, INK);
        Component sub = d.status() == CompanyStatus.ACTIVE.ordinal()
                ? Component.translatable("realms_economy.company.row_sub", Component.translatable(CompanyType.values()[d.type()].translationKey()),
                        Component.translatable(LegalForm.values()[d.form()].translationKey()))
                : Component.translatable(CompanyStatus.values()[d.status()].translationKey());
        text(g, sub, 8, 24, 240, INK_SOFT);
    }

    private CompanyReport report(CompanySnapshot.Detail d) {
        return showLast && d.last() != null ? d.last() : d.current();
    }

    private void resultLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        CompanySnapshot.Detail d = s.detail();
        if (d == null) {
            g.text(font, Component.translatable("realms_economy.counter.loading"), 12, 60, INK_SOFT, false);
            return;
        }
        companyHeader(g, d);
        CompanyReport r = report(d);
        boolean last = showLast && d.last() != null;
        Component days = Component.translatable(last ? "realms_economy.company.period_last" : "realms_economy.company.period_now",
                r.fromDay(), r.toDay());
        text(g, days, 10, 74, 236, INK_SOFT);
        row(g, "realms_economy.company.revenue", r.revenue(), 89, GREEN);
        row(g, "realms_economy.company.wages", -r.wages(), 101, r.wages() > 0 ? RED : INK);
        row(g, "realms_economy.company.costs", -r.costs(), 113, r.costs() > 0 ? RED : INK);
        g.fill(12, 124, 138, 125, BRASS);
        row(g, "realms_economy.company.profit", r.profit(), 128, r.profit() >= 0 ? GREEN : RED);
        row(g, "realms_economy.company.balance", d.balance(), 139, INK);

        text(g, Component.translatable("realms_economy.company.graph_days"), 150, 88, 94, INK_SOFT);
        bars(g, r, 151, 100, 92, 46);

        g.text(font, Component.translatable("realms_economy.company.explain"), 12, 158, ACCENT, false);
        Component verdict = Component.translatable(r.verdict().translationKey(), CounterScreen.money(Math.abs(r.profit())),
                CounterScreen.money(r.unpaidWages()), CounterScreen.money(r.wages()));
        wrap(g, verdict, 12, 170, 232, INK, 3);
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
        text(g, Component.translatable(key), 12, y, 124 - font.width(v), INK_SOFT);
        g.text(font, v, 138 - font.width(v), y, color, false);
    }

    private void moneyLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        CompanySnapshot.Detail d = s.detail();
        if (d == null) return;
        companyHeader(g, d);
        text(g, Component.translatable("realms_economy.company.balance"), 12, 62, 110, INK_SOFT);
        g.text(font, fit(CounterScreen.money(d.balance()), 110), 12, 74, INK, false);
        text(g, Component.translatable("realms_economy.company.your_balance"), 134, 62, 110, INK_SOFT);
        g.text(font, fit(CounterScreen.money(s.playerBalance()), 110), 134, 74, INK, false);
        if (d.status() == CompanyStatus.ACTIVE.ordinal()) {
            wrap(g, Component.translatable("realms_economy.company.money_hint"), 10, 112, 236, INK_SOFT, 2);
        }
        g.text(font, Component.translatable("realms_economy.company.movements"), 12, 136, ACCENT, false);
        if (d.statement().isEmpty()) {
            text(g, Component.translatable("realms_economy.company.movements_none"), 12, 148, 232, INK_SOFT);
        }
        for (int i = 0; i < LINES && i < d.statement().size(); i++) {
            CompanySnapshot.Line l = d.statement().get(i);
            int y = 148 + i * 9;
            String v = (l.net() > 0 ? "+" : "") + CounterScreen.money(l.net());
            String day = Component.translatable("realms_economy.company.day_short", l.day()).getString();
            g.text(font, day, 12, y, INK_SOFT, false);
            TxType[] types = TxType.values();
            Component what = Component.translatable(types[Math.floorMod(l.type(), types.length)].translationKey());
            text(g, what, 60, y, 240 - 60 - font.width(v) - 8, INK);
            g.text(font, v, 244 - font.width(v), y, l.net() >= 0 ? GREEN : RED, false);
        }
    }

    private void staffLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        CompanySnapshot.Detail d = s.detail();
        if (d == null) return;
        companyHeader(g, d);
        g.text(font, Component.translatable("realms_economy.company.npc_workers"), 10, 60, ACCENT, false);
        text(g, Component.translatable("realms_economy.company.count"), 44, 74, 30, INK_SOFT);
        text(g, Component.translatable("realms_economy.company.per_day"), 126, 74, 44, INK_SOFT);
        text(g, Component.translatable("realms_economy.company.player_workers"), 10, 96, 236, ACCENT);
        text(g, Component.translatable("realms_economy.company.per_day"), 140, 110, 30, INK_SOFT);

        long total = 0;
        for (CompanySnapshot.Employee e : d.employees()) total += e.wage() * e.headcount();
        g.text(font, Component.translatable("realms_economy.company.staff_list"), 12, 130, ACCENT, false);
        Component sum = Component.translatable("realms_economy.company.staff_total", CounterScreen.money(total));
        text(g, sum, 244 - Math.min(140, font.width(sum.getString())), 130, 140, INK);
        if (d.employees().isEmpty()) {
            text(g, Component.translatable("realms_economy.company.staff_none"), 12, 143, 230, INK_SOFT);
        }
        for (int i = 0; i < Math.min(STAFF_ROWS, d.employees().size()); i++) {
            CompanySnapshot.Employee e = d.employees().get(i);
            int y = 143 + i * 12;
            Component who = e.npc() ? Component.translatable("realms_economy.company.npc_row", e.headcount()) : Component.literal(e.name());
            String wage = Component.translatable("realms_economy.company.wage_row", CounterScreen.money(e.wage())).getString();
            text(g, who, 12, y, 176 - font.width(wage) - 20, INK);
            g.text(font, wage, 176 - font.width(wage), y, INK_SOFT, false);
        }
        wrap(g, Component.translatable("realms_economy.company.staff_hint"), 10, 195, 236, INK_SOFT, 1);
    }

    private void infoLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        CompanySnapshot.Detail d = s.detail();
        if (d == null) return;
        companyHeader(g, d);
        kvRow(g, "realms_economy.company.sum_type", Component.translatable(CompanyType.values()[d.type()].translationKey()).getString(), 62);
        kvRow(g, "realms_economy.company.form_label", Component.translatable(LegalForm.values()[d.form()].translationKey()).getString(), 73);
        kvRow(g, "realms_economy.company.terms_license", Component.translatable(LicenseKind.values()[d.license()].translationKey()).getString(), 84);
        kvRow(g, "realms_economy.company.sum_capital", CounterScreen.money(d.capital()), 95);
        kvRow(g, "realms_economy.company.founded", Component.translatable("realms_economy.company.day_short", d.foundedDay()).getString(), 106);
        kvRow(g, "realms_economy.company.terminals_label", Integer.toString(d.terminals()), 117);
        if (d.status() != CompanyStatus.ACTIVE.ordinal()) return;
        wrap(g, Component.translatable("realms_economy.company.terminal_hint"), 164, 133, 84, INK_SOFT, 3);
        if (confirmClose) {
            wrap(g, Component.translatable("realms_economy.company.close_warn", CounterScreen.money(d.balance())), 164, 166, 84, RED, 4);
        } else {
            wrap(g, Component.translatable("realms_economy.company.close_hint"), 164, 170, 84, INK_SOFT, 3);
        }
    }

    // ------------------------------------------------------------------ text

    private void centered(GuiGraphicsExtractor g, Component c, int cx, int y, int maxWidth, int color) {
        String s = fit(c.getString(), maxWidth);
        g.text(font, s, cx - font.width(s) / 2, y, color, false);
    }

    private String fit(String s, int maxWidth) {
        if (font.width(s) > maxWidth) {
            // Prehľad skrátených textov pre kontrolu snímok (grep „[review] skrátený text“).
            if (REVIEW && TRIMMED.add(s)) sk.realms.economy.RealmsEconomy.LOGGER.info("[review] skrátený text: {}", s);
            s = font.plainSubstrByWidth(s, maxWidth - font.width("…")) + "…";
        }
        return s;
    }

    private void text(GuiGraphicsExtractor g, Component c, int x, int y, int maxWidth, int color) {
        g.text(font, fit(c.getString(), maxWidth), x, y, color, false);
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
            g.text(font, fit(line, maxWidth), x, y + i * 10, color, false);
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
