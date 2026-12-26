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
import sk.realms.economy.RealmsEconomy;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.core.company.Employment;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.CompanyCategory;
import sk.realms.economy.core.company.CompanyReport;
import sk.realms.economy.core.company.CompanyRegistry;
import sk.realms.economy.core.company.CompanyStatus;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.LicenseKind;
import sk.realms.economy.menu.CompanyMenu;
import sk.realms.economy.net.CompanyRequest;
import sk.realms.economy.net.CompanySnapshot;
import sk.realms.economy.world.VenuePlan;
import sk.realms.economy.world.VenueSite;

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
    public enum Page { HOME, REGISTER, STEP1, STEP2, STEP3, RESULT, MONEY, STAFF, INFO, VENUE }

    /** Ľavá a pravá strana knihy. */
    private static final int X0 = Ui.LX0;
    private static final int X1 = Ui.LX1;
    private static final int R0 = Ui.RX0;
    private static final int R1 = Ui.RX1;
    private static final int CARDS = 3;
    private static final int CARD_Y = Ui.TOP;
    private static final int CARD_H = 42;
    /** Register cez dvojstranu: riadky vľavo a pokračovanie vpravo. */
    private static final int REG_LEFT = 5;
    private static final int REG_RIGHT = 7;
    private static final int REG_ROWS = REG_LEFT + REG_RIGHT;
    private static final int REG_Y = 78;
    private static final int REG_RY = 36;
    /** Riadok registra: meno a pod ním typ firmy. */
    private static final int REG_H = 21;
    private static final int PAGER_Y = 178;
    private static final int LIST_Y = 82;
    private static final int LIST_ROW = 15;
    private static final int FORM_Y = Ui.RTOP;
    private static final int FORM_H = 42;
    private static final int STAFF_ROWS = 5;
    private static final int STAFF_ROW_H = 22;
    private static final int LINES = 14;
    private static final int VENUE_ROW = 14;
    /** Obrázok stavby (textúra 528 × 240) cez celú pravú stranu. */
    private static final int VENUE_PIC_H = 80;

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
    private int staffLevel;
    private EditBox wageBox;
    private final List<UiButton> levelButtons = new ArrayList<>();
    private EditBox playerBox;
    private EditBox playerWageBox;
    private UiButton primaryButton;
    private UiButton depositButton;
    private UiButton withdrawButton;
    private UiButton workersButton;
    private UiButton hireButton;
    private UiButton accountantButton;
    private UiButton periodNow;
    private UiButton periodLast;
    private UiButton terminalButton;
    private UiButton closeButton;
    private UiButton pagePrev;
    private UiButton pageNext;
    /** Zmena formy a zvýšenie imania (záložka Údaje). */
    private EditBox raiseBox;
    private UiButton raiseButton;
    private final List<UiButton> formButtons = new ArrayList<>();
    private LegalForm confirmForm;
    /** Záložka Budova: vybraná stavba a potvrdenie búrania. */
    private int venueIndex;
    private boolean venueCity;
    private UiButton lookOwn, lookCity;
    private boolean confirmRaze;
    private boolean venueTabShown;
    private final List<UiButton> venueButtons = new ArrayList<>();
    private UiButton razeButton;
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
        return page == Page.RESULT || page == Page.MONEY || page == Page.STAFF || page == Page.INFO || page == Page.VENUE;
    }

    private boolean wizard() {
        return page == Page.STEP1 || page == Page.STEP2 || page == Page.STEP3;
    }

    @Override protected boolean ready() { return menu.snapshot() != null && HubScreen.openFirm.isEmpty(); }

    @Override
    protected List<Component> tabs() {
        if (companyPage()) {
            List<Component> tabs = new ArrayList<>(List.of(tr("company.tab.result"), tr("company.tab.money"), tr("company.tab.staff"), tr("company.tab.info")));
            if (page == Page.VENUE || !venues().isEmpty()) tabs.add(tr("company.tab.venue"));
            return tabs;
        }
        return List.of(tr("company.tab.mine"), tr("ui.company.tab.register"), tr("ui.company.tab.found"));
    }

    private static int tabOf(Page p) {
        return switch (p) {
            case HOME, RESULT -> 0;
            case REGISTER, MONEY -> 1;
            case STEP1, STEP2, STEP3, STAFF -> 2;
            case INFO -> 3;
            case VENUE -> 4;
        };
    }

    @Override
    protected void beforeTabChange(int from, int to) {
        saveValues();
        confirmClose = false;
        confirmForm = null;
        confirmRaze = false;
        if (companyPage()) {
            page = new Page[]{Page.RESULT, Page.MONEY, Page.STAFF, Page.INFO, Page.VENUE}[to];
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

    public void setStaff(String workers, String wage) {
        if (workersBox != null) workersBox.setValue(workers);
        if (wageBox != null) wageBox.setValue(wage);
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

    /** Bežná denná mzda stupňa vzdelania v meste (zo servera); kým nie je obraz, východisková. */
    private long usualWage(int level) {
        CompanySnapshot s = menu.snapshot();
        return s == null || s.rules().size() <= 13 + level ? 240 : Math.max(1, s.rules().get(13 + level));
    }

    private long freeWorkers(int level) {
        CompanySnapshot s = menu.snapshot();
        return s == null || s.rules().size() <= 17 + level ? 0 : s.rules().get(17 + level);
    }

    private void chooseLevel(int level) {
        staffLevel = level;
        values.put("wage", Long.toString(usualWage(level)));
        if (wageBox != null) wageBox.setValue(values.get("wage"));
        refresh();
    }

    public void setStaffLevel(int level) { chooseLevel(Math.max(0, Math.min(3, level))); }

    private void setWorkers() {
        saveValues();
        send(CompanyRequest.NPC_WORKERS, "", (int) Math.min(Integer.MAX_VALUE, number(values.get("workers"))), staffLevel, number(values.get("wage")));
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

    public void changeForm(LegalForm next) {
        if (confirmForm != next) {
            confirmForm = next;
            refresh();
            return;
        }
        confirmForm = null;
        send(CompanyRequest.CHANGE_FORM, "", 0, next.ordinal(), 0);
    }

    private void raiseCapital() {
        long amount = number(raiseBox.getValue());
        if (amount <= 0) return;
        send(CompanyRequest.RAISE_CAPITAL, "", 0, 0, amount);
        raiseBox.setValue("");
    }

    /** Formy, na ktoré sa vybraná firma môže zmeniť (rovnaké pravidlo ako server). */
    private List<LegalForm> nextForms() {
        CompanySnapshot s = menu.snapshot();
        CompanySnapshot.Detail d = s == null ? null : s.detail();
        List<LegalForm> out = new ArrayList<>();
        if (d == null || d.status() != CompanyStatus.ACTIVE.ordinal()) return out;
        for (LegalForm f : LegalForm.values()) {
            if (CompanyRegistry.canChange(CompanyType.values()[d.type()], LegalForm.values()[d.form()], f)) out.add(f);
        }
        return out;
    }

    private static long formCost(CompanySnapshot s, CompanySnapshot.Detail d, LegalForm next) {
        return CompanyRegistry.formFee(next) + Math.max(0, minCapital(s, CompanyType.values()[d.type()], next) - d.capital());
    }

    /** Stavby, ktoré si vybraná firma môže dať postaviť (len banka, poisťovňa a investičná spoločnosť). */
    private List<VenuePlan.Info> venues() {
        CompanySnapshot s = menu.snapshot();
        CompanySnapshot.Detail d = s == null ? null : s.detail();
        return d == null || d.status() != CompanyStatus.ACTIVE.ordinal() ? List.of() : VenueSite.offers(CompanyType.values()[d.type()]);
    }

    private VenuePlan.Info venue() {
        List<VenuePlan.Info> all = venues();
        return all.isEmpty() ? null : all.get(Math.floorMod(venueIndex, all.size()));
    }

    public void chooseVenue(int index) {
        venueIndex = index;
        confirmRaze = false;
        refresh();
    }

    /** Pôvodný vzhľad stavby, alebo vzhľad finančného mesta. */
    public void chooseLook(boolean city) {
        venueCity = city;
        refresh();
    }

    private void takePlan() {
        VenuePlan.Info v = venue();
        if (v != null) send(CompanyRequest.VENUE_PLAN, VenuePlan.key(v.id(), venueCity), 0, 0, 0);
    }

    private void razeVenue() {
        if (!confirmRaze) {
            confirmRaze = true;
            refresh();
            return;
        }
        confirmRaze = false;
        send(CompanyRequest.VENUE_RAZE, "", 0, 0, 0);
        refresh();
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
            button(X0, Ui.ACTION_Y, 90, Ui.ACTION_H, tr("ui.company.back"), UiButton.Kind.SECONDARY, () -> show(Page.HOME));
        }
        switch (page) {
            case HOME -> {
                pager(X0, X1, PAGER_Y);
                primaryButton = primary(R1 - R0, tr("company.found_open"), this::startFounding);
            }
            case REGISTER -> pager(R0, R1, Ui.ACTION_Y);
            case STEP1 -> {
                List<CompanyCategory> cats = categories();
                for (int i = 0; i < cats.size(); i++) {
                    CompanyCategory c = cats.get(i);
                    choiceButtons.add(button(X0, LIST_Y + i * LIST_ROW, X1 - X0, LIST_ROW - 2, Component.translatable(c.translationKey()),
                            UiButton.Kind.SECONDARY, () -> chooseType(typesOf(c).getFirst(), Page.STEP1)).selected(c == type().category()));
                }
                List<CompanyType> types = typesOf(type().category());
                for (int i = 0; i < types.size(); i++) {
                    CompanyType t = types.get(i);
                    Component name = t.requiredLicense() == LicenseKind.NONE ? Component.translatable(t.translationKey())
                            : tr("company.type_licensed", Component.translatable(t.translationKey()));
                    choiceButtons.add(button(R0, Ui.RTOP + 13 + i * LIST_ROW, R1 - R0, LIST_ROW - 2, name, UiButton.Kind.SECONDARY,
                            () -> chooseType(t, Page.STEP1)).selected(t == type()));
                }
                primaryButton = primary(110, tr("company.next"), () -> show(Page.STEP2));
            }
            case STEP2 -> {
                primaryButton = primary(110, tr("company.next"), () -> {
                    if (values.getOrDefault("capital", "").isEmpty()) {
                        CompanySnapshot s = menu.snapshot();
                        if (s != null) values.put("capital", Long.toString(minCapital(s, type(), form())));
                    }
                    show(Page.STEP3);
                });
                button(R1 - 62, Ui.ACTION_Y, 62, Ui.ACTION_H, tr("company.prev"), UiButton.Kind.SECONDARY, () -> show(Page.STEP1));
            }
            case STEP3 -> {
                nameBox = edit("name", X0, 92, X1 - X0, 32, tr("company.name_hint"), false);
                capitalBox = edit("capital", X0, 144, 90, 9, tr("bank.amount_hint"), true);
                primaryButton = primary(110, Component.empty(), this::found);
                button(R1 - 62, Ui.ACTION_Y, 62, Ui.ACTION_H, tr("company.prev"), UiButton.Kind.SECONDARY, () -> show(Page.STEP2));
            }
            case RESULT -> {
                periodNow = button(X0, Ui.TOP, 86, 15, tr("company.show_current"), UiButton.Kind.SECONDARY, () -> togglePeriod(false));
                periodLast = button(X0 + 90, Ui.TOP, 86, 15, tr("company.show_last"), UiButton.Kind.SECONDARY, () -> togglePeriod(true));
            }
            case MONEY -> {
                amountBox = edit("amount", X0, 140, X1 - X0, 9, tr("bank.amount_hint"), true);
                depositButton = button(X0, 162, 86, 16, tr("company.deposit"), UiButton.Kind.SECONDARY, () -> money(CompanyRequest.DEPOSIT));
                withdrawButton = button(X0 + 90, 162, 86, 16, tr("company.withdraw"), UiButton.Kind.SECONDARY, () -> money(CompanyRequest.WITHDRAW));
            }
            case STAFF -> {
                // Stupeň vzdelania sa vyberá kliknutím; mzda sa predvyplní bežnou mzdou stupňa v meste.
                levelButtons.clear();
                for (int i = 0; i < 4; i++) {
                    final int level = i;
                    levelButtons.add(button(X0 + (i % 2) * 90, 63 + (i / 2) * 14, 86, 13,
                            Component.translatable("realms_economy.npc.edu." + sk.realms.economy.npc.Education.values()[i].key()),
                            UiButton.Kind.SECONDARY, () -> chooseLevel(level)));
                }
                if (values.getOrDefault("wage", "").isEmpty()) values.put("wage", Long.toString(usualWage(staffLevel)));
                workersBox = edit("workers", X0, 93, 30, 2, Component.literal("0"), true);
                wageBox = edit("wage", X0 + 66, 93, 44, 6, Component.literal(Long.toString(usualWage(staffLevel))), true);
                workersButton = button(X0, 123, 86, 16, tr("company.workers_set"), UiButton.Kind.SECONDARY, this::setWorkers);
                playerBox = edit("player", X0, 154, 92, 16, tr("company.player_hint"), false);
                playerWageBox = edit("playerWage", X0 + 96, 154, 40, 6, Component.literal(Long.toString(usualWage(0))), true);
                hireButton = button(X0, 174, 86, 16, tr("company.hire"), UiButton.Kind.SECONDARY, this::hirePlayer);
                accountantButton = button(X0 + 90, 174, 86, 16, tr("company.accountant_hire"), UiButton.Kind.SECONDARY,
                        () -> send(CompanyRequest.ACCOUNTANT, "", 0, 0, 0));
                for (int i = 0; i < STAFF_ROWS; i++) {
                    final int row = i;
                    dismissButtons.add(button(R1 - 60, REG_RY + 3 + i * STAFF_ROW_H, 60, 13, tr("company.dismiss"), UiButton.Kind.SECONDARY, () -> dismiss(row)));
                }
            }
            case VENUE -> {
                venueButtons.clear();
                List<VenuePlan.Info> all = venues();
                for (int i = 0; i < all.size(); i++) {
                    final int row = i;
                    venueButtons.add(button(X0, Ui.TOP + i * VENUE_ROW, X1 - X0, VENUE_ROW - 1, Component.translatable(all.get(i).nameKey()), UiButton.Kind.SECONDARY, () -> chooseVenue(row)));
                }
                lookOwn = button(R0 + 3, Ui.RTOP + VENUE_PIC_H - 15, 68, 13, tr("venue.look.own"), UiButton.Kind.SECONDARY, () -> chooseLook(false));
                lookCity = button(R0 + 73, Ui.RTOP + VENUE_PIC_H - 15, 100, 13, tr("venue.look.finance"), UiButton.Kind.SECONDARY, () -> chooseLook(true));
                primaryButton = primary(R1 - R0, Component.empty(), this::takePlan);
                razeButton = button(X0 + 94, Ui.ACTION_Y, X1 - X0 - 94, Ui.ACTION_H, Component.empty(), UiButton.Kind.DANGER, this::razeVenue);
            }
            case INFO -> {
                formButtons.clear();
                List<LegalForm> next = nextForms();
                for (int i = 0; i < next.size(); i++) {
                    LegalForm f = next.get(i);
                    formButtons.add(button(X0, 146 + i * 17, X1 - X0, 15, Component.empty(), UiButton.Kind.SECONDARY, () -> changeForm(f)));
                }
                raiseBox = edit("raise", R0, 96, 60, 9, Component.empty(), true);
                raiseButton = button(R0 + 66, 96, R1 - R0 - 66, 16, tr("company.raise_capital"), UiButton.Kind.SECONDARY, this::raiseCapital);
                terminalButton = button(R0, 62, R1 - R0, 16, Component.empty(), UiButton.Kind.SECONDARY,
                        () -> send(CompanyRequest.TERMINAL, "", 0, 0, 0));
                closeButton = button(R0, 168, R1 - R0, 16, Component.empty(), UiButton.Kind.DANGER, this::closeCompany);
            }
        }
        refresh();
    }

    private void pager(int x0, int x1, int y) {
        pagePrev = button(x0, y, 20, 16, Component.literal("◀"), UiButton.Kind.SECONDARY, () -> turnPage(-1));
        pageNext = button(x1 - 20, y, 20, 16, Component.literal("▶"), UiButton.Kind.SECONDARY, () -> turnPage(1));
    }

    private EditBox edit(String key, int x, int y, int w, int maxLength, Component hint, boolean digits) {
        EditBox box = new EditBox(font, gx(x), gy(y), w, 16, hint);
        box.setMaxLength(maxLength);
        if (digits) box.setFilter(v -> v.isEmpty() || v.chars().allMatch(Character::isDigit));
        box.setHint(Ui.hint(hint));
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
        boolean tabNow = companyPage() && !venues().isEmpty();
        if (tabNow != venueTabShown) {
            venueTabShown = tabNow;
            saveValues();
            rebuildWidgets();
        }
        refresh();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        for (EditBox box : new EditBox[]{nameBox, capitalBox, amountBox, workersBox, wageBox, playerBox, playerWageBox, raiseBox}) {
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
        if (rx < R0 || rx >= R1 || ry < FORM_Y) return -1;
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
                boolean fits = amount > 0 && Ui.width(font, dep.getString(), Ui.BOLD) <= 80 && Ui.width(font, wd.getString(), Ui.BOLD) <= 80;
                depositButton.setMessage(fits ? dep : tr("company.deposit"));
                withdrawButton.setMessage(fits ? wd : tr("company.withdraw"));
            }
            case STAFF -> {
                workersBox.visible = wageBox.visible = workersButton.visible = active;
                for (int i = 0; i < levelButtons.size(); i++) {
                    levelButtons.get(i).visible = active;
                    levelButtons.get(i).selected(i == staffLevel);
                }
                playerBox.visible = playerWageBox.visible = hireButton.visible = active;
                workersButton.active = !workersBox.getValue().isEmpty() && (number(workersBox.getValue()) == 0 || number(wageBox.getValue()) > 0);
                hireButton.active = playerBox.getValue().trim().length() >= 3 && number(playerWageBox.getValue()) > 0;
                accountantButton.visible = active;
                accountantButton.setMessage(tr(hasAccountant(d) ? "company.accountant_dismiss" : "company.accountant_hire"));
                int emps = d == null ? 0 : d.employees().size();
                for (int i = 0; i < dismissButtons.size(); i++) dismissButtons.get(i).visible = active && i < emps;
            }
            case VENUE -> {
                List<VenuePlan.Info> all = venues();
                if (all.size() != venueButtons.size()) {
                    rebuildWidgets();
                    return;
                }
                VenuePlan.Info v = venue();
                for (int i = 0; i < venueButtons.size(); i++) venueButtons.get(i).selected(all.get(i) == v);
                primaryButton.visible = v != null;
                // Stavby v štýle Hlavného mesta majú len jeden vzhľad.
                if (v != null && !VenuePlan.hasCity(v.id())) venueCity = false;
                lookOwn.visible = lookCity.visible = v != null && VenuePlan.hasCity(v.id());
                lookOwn.selected(!venueCity);
                lookCity.selected(venueCity);
                if (v != null) {
                    primaryButton.setMessage(tr("venue.take", CounterScreen.money(v.price())));
                    primaryButton.active = d.balance() >= v.price();
                }
                razeButton.visible = d != null && d.buildings() > 0;
                razeButton.setMessage(tr(confirmRaze ? "venue.raze_confirm" : "venue.raze"));
            }
            case INFO -> {
                terminalButton.visible = closeButton.visible = active;
                if (s != null) {
                    terminalButton.setMessage(tr("company.terminal_for", CounterScreen.money(s.terminalFee())));
                    terminalButton.active = d != null && d.balance() >= s.terminalFee();
                }
                List<LegalForm> next = nextForms();
                if (next.size() != formButtons.size()) {
                    // Po zmene formy (nový prehľad zo servera) treba iné tlačidlá.
                    rebuildWidgets();
                    return;
                }
                for (int i = 0; i < formButtons.size(); i++) {
                    LegalForm f = next.get(i);
                    long cost = formCost(s, d, f);
                    formButtons.get(i).setMessage(tr(confirmForm == f ? "company.form_confirm" : "company.form_change",
                            Component.translatable(f.shortKey()), CounterScreen.money(cost)));
                    formButtons.get(i).active = s.playerBalance() >= cost;
                }
                raiseBox.visible = raiseButton.visible = active;
                raiseButton.active = s != null && number(raiseBox.getValue()) > 0 && number(raiseBox.getValue()) <= s.playerBalance();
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
            case FULL -> s.rules().get(switch (type) { case INSURANCE -> 11; case INVESTMENT_COMPANY -> 9; default -> 5; });
        };
        return Math.max(byForm, byLicense);
    }

    private static long licenseFee(CompanySnapshot s, CompanyType type) {
        return switch (type.requiredLicense()) {
            case NONE -> 0;
            case LIGHT -> s.rules().get(7);
            case FULL -> s.rules().get(switch (type) { case INSURANCE -> 12; case INVESTMENT_COMPANY -> 10; default -> 8; });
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
    protected Component heading() {
        CompanySnapshot s = menu.snapshot();
        if (companyPage() && s != null && s.detail() != null) return Component.literal(s.detail().name());
        return super.heading();
    }

    @Override
    protected Component subtitle() {
        CompanySnapshot s = menu.snapshot();
        if (companyPage() && s != null && s.detail() != null) {
            CompanySnapshot.Detail d = s.detail();
            return d.status() == CompanyStatus.ACTIVE.ordinal()
                    ? tr("company.row_sub", Component.translatable(CompanyType.values()[d.type()].translationKey()),
                            Component.translatable(LegalForm.values()[d.form()].translationKey()))
                    : Component.translatable(CompanyStatus.values()[d.status()].translationKey());
        }
        return super.subtitle();
    }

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
                    g.fill(X0, cy, X1, cy + CARD_H - 3, hover == off + i ? Ui.STAMP : Ui.CARD_EDGE);
                    g.fill(X0 + 1, cy + 1, X1 - 1, cy + CARD_H - 4, hover == off + i ? Ui.PAPER_HI : (act ? Ui.PAPER_CARD : Ui.PAPER_DIM));
                    g.fill(X0 + 1, cy + 1, X0 + 3, cy + CARD_H - 4, act ? Ui.GREEN : Ui.INK_SOFT);
                }
            }
            case REGISTER -> {
                int off = registerOffset(s);
                for (int i = 0; i < REG_ROWS && off + i < s.register().size(); i++) {
                    int x0 = i < REG_LEFT ? X0 : R0;
                    int y = i < REG_LEFT ? REG_Y + i * REG_H : REG_RY + (i - REG_LEFT) * REG_H;
                    if (i % 2 == 1) g.fill(x0, y - 2, x0 + Ui.PAGE_W, y + REG_H - 2, Ui.HOVER);
                }
            }
            case STEP1 -> Ui.card(g, R0, 154, R1, 196);
            case STEP2 -> {
                int hf = formAt(rx, ry);
                for (LegalForm f : LegalForm.values()) {
                    int cy = FORM_Y + f.ordinal() * FORM_H;
                    boolean allowed = forms().contains(f);
                    boolean on = allowed && f == form();
                    g.fill(R0, cy, R1, cy + FORM_H - 3, on ? Ui.STAMP : (allowed && hf == f.ordinal() ? Ui.INK_SOFT : Ui.CARD_EDGE));
                    g.fill(R0 + 1, cy + 1, R1 - 1, cy + FORM_H - 4,
                            !allowed ? Ui.PAPER_DIM : (on || hf == f.ordinal() ? Ui.PAPER_HI : Ui.PAPER_CARD));
                }
            }
            case STEP3 -> Ui.card(g, R0, Ui.RTOP, R1, Ui.RTOP + 54);
            case RESULT -> Ui.card(g, R0, 132, R1, 192);
            case VENUE -> {
                VenuePlan.Info v = venue();
                if (v != null) {                         // obrázok patrí na pozadie, voľba vzhľadu leží na ňom
                    Ui.card(g, R0 - 1, Ui.RTOP - 1, R1 + 1, Ui.RTOP + VENUE_PIC_H + 1);
                    g.blit(Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "textures/gui/venue/" + v.id() + (venueCity ? "_" + VenuePlan.CITY : "") + ".png"), R0, Ui.RTOP, R1, Ui.RTOP + VENUE_PIC_H, 0, 1, 0, 1);
                }
            }
            default -> {
            }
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
            case VENUE -> venueLabels(g, s);
        }
    }

    private void pagerLabel(GuiGraphicsExtractor g, int current, int count, int perPage, int x0, int x1, int y) {
        if (count <= perPage) return;
        int pages = (count + perPage - 1) / perPage;
        centered(g, tr("company.page", current + 1, pages), (x0 + x1) / 2, y + 4, x1 - x0 - 50, Ui.INK_SOFT);
    }

    private void homeLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        Ui.label(g, font, tr("counter.balance"), R0, Ui.RTOP, R1 - R0, Ui.INK_SOFT);
        Ui.big(g, font, CounterScreen.money(s.playerBalance()), R0, Ui.RTOP + 10, R1 - R0, Ui.INK);
        Ui.wrap(g, font, tr("company.none"), R0, 70, R1 - R0, Ui.INK_SOFT, 5);
        if (s.companies().isEmpty()) {
            Ui.bold(g, font, tr("company.none_title"), X0, Ui.TOP, X1 - X0, Ui.GREEN);
            return;
        }
        int off = homeOffset(s);
        int right = X1 - 5;
        for (int i = 0; i < CARDS && off + i < s.companies().size(); i++) {
            CompanySnapshot.Row r = s.companies().get(off + i);
            int y = CARD_Y + i * CARD_H;
            boolean act = r.status() == CompanyStatus.ACTIVE.ordinal();
            String money = CounterScreen.money(r.balance());
            int mw = Ui.width(font, money, Ui.BOLD);
            Ui.bold(g, font, Component.literal(r.name()), X0 + 7, y + 4, right - X0 - 7 - mw - 6, act ? Ui.INK : Ui.INK_SOFT);
            Ui.boldRight(g, font, money, right, y + 4, act ? Ui.INK : Ui.INK_SOFT);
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
            Ui.text(g, font, sub, X0 + 7, y + 15, right - X0 - 7, Ui.INK_SOFT);
            Ui.text(g, font, trend, X0 + 7, y + 26, right - X0 - 7, color);
        }
        pagerLabel(g, homePage, s.companies().size(), CARDS, X0, X1, PAGER_Y);
    }

    private void registerHeader(GuiGraphicsExtractor g, int x0, int y) {
        int x1 = x0 + Ui.PAGE_W;
        Ui.label(g, font, Component.literal(tr("company.col_name").getString() + " · " + tr("company.col_type").getString()), x0, y, Ui.PAGE_W, Ui.INK_SOFT);
        Ui.rule(g, x0, x1, y + 9);
    }

    private void registerLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        Ui.text(g, font, tr("company.register_count", s.register().size()), X0, Ui.TOP, X1 - X0, Ui.INK_SOFT);
        registerHeader(g, X0, REG_Y - 12);
        registerHeader(g, R0, Ui.RTOP);
        if (s.register().isEmpty()) Ui.wrap(g, font, tr("company.register_empty"), X0, REG_Y, X1 - X0, Ui.INK_SOFT, 3);
        int off = registerOffset(s);
        for (int i = 0; i < REG_ROWS && off + i < s.register().size(); i++) {
            CompanySnapshot.Entry e = s.register().get(off + i);
            int x0 = i < REG_LEFT ? X0 : R0;
            int x1 = x0 + Ui.PAGE_W;
            int y = i < REG_LEFT ? REG_Y + i * REG_H : REG_RY + (i - REG_LEFT) * REG_H;
            Component name = e.npc() ? tr("company.npc_name", e.name()) : Component.literal(e.name());
            Ui.bold(g, font, name, x0, y, Ui.PAGE_W, e.npc() ? Ui.INK_SOFT : Ui.INK);
            Ui.text(g, font, Component.translatable(CompanyType.values()[e.type()].translationKey()), x0, y + 10, Ui.PAGE_W, Ui.INK_SOFT);
        }
        pagerLabel(g, registerPage, s.register().size(), REG_ROWS, R0, R1, Ui.ACTION_Y);
    }

    private void steps(GuiGraphicsExtractor g) {
        int current = page.ordinal() - Page.STEP1.ordinal();
        String[] keys = {"company.step1", "company.step2", "company.step3"};
        for (int i = 0; i < 3; i++) {
            int x = X0 + i * 59;
            int color = i < current ? Ui.GREEN : (i == current ? Ui.STAMP : Ui.INK_SOFT);
            g.fill(x, Ui.TOP, x + 10, Ui.TOP + 10, color);
            Ui.label(g, font, Component.literal(i < current ? "✔" : Integer.toString(i + 1)), x + 3, Ui.TOP + 1, 8, Ui.PAPER);
            Ui.label(g, font, tr(keys[i]), x + 13, Ui.TOP + 1, 44, i == current ? Ui.INK : Ui.INK_SOFT);
        }
    }

    private void wizardLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        steps(g);
        CompanyType type = type();
        LegalForm form = form();
        LicenseKind license = type.requiredLicense();
        switch (page) {
            case STEP1 -> {
                Ui.wrap(g, font, tr("company.step1_q"), X0, 68, X1 - X0, Ui.INK, 1);
                Ui.label(g, font, tr("company.col_type"), R0, Ui.RTOP, R1 - R0, Ui.INK_SOFT);
                if (type == CompanyType.BANK && !s.banksEnabled()) {
                    Ui.wrap(g, font, tr("company.bank_later"), R0 + 4, 162, R1 - R0 - 8, Ui.RED, 2);
                } else {
                    kvRow(g, "company.terms_license", Component.translatable(license.translationKey()).getString(), R0 + 5, R1 - 5, 159);
                    kvRow(g, "company.terms_fees", CounterScreen.money(fees(s, type)), R0 + 5, R1 - 5, 171);
                    kvRow(g, "company.sum_capital", tr("company.from", CounterScreen.money(minCapital(s, type, forms().getFirst()))).getString(), R0 + 5, R1 - 5, 183);
                }
            }
            case STEP2 -> {
                int y = 70;
                y += Ui.wrap(g, font, tr("company.step2_q_for", Component.translatable(type.translationKey())), X0, y, X1 - X0, Ui.INK, 3) + 8;
                kvRow(g, "company.terms_license", Component.translatable(license.translationKey()).getString(), X0, X1, y);
                kvRow(g, "company.terms_fees", CounterScreen.money(fees(s, type)), X0, X1, y + 12);
                for (LegalForm f : LegalForm.values()) {
                    int fy = FORM_Y + f.ordinal() * FORM_H;
                    boolean allowed = forms().contains(f);
                    String min = allowed ? tr("company.from", CounterScreen.money(minCapital(s, type, f))).getString()
                            : tr("company.form_not_for").getString();
                    Ui.bold(g, font, Component.translatable(f.translationKey()), R0 + 6, fy + 4, R1 - R0 - 12, allowed ? Ui.INK : Ui.INK_SOFT);
                    Ui.text(g, font, tr(f.limitedLiability() ? "company.liability_short_limited" : "company.liability_short_full"),
                            R0 + 6, fy + 15, R1 - R0 - 12, Ui.INK_SOFT);
                    Ui.text(g, font, Component.literal(min), R0 + 6, fy + 26, R1 - R0 - 12, allowed ? Ui.INK : Ui.INK_SOFT);
                }
            }
            case STEP3 -> {
                Ui.label(g, font, tr("company.step3_name"), X0, 80, X1 - X0, Ui.INK_SOFT);
                Ui.wrap(g, font, tr("company.name_rules"), X0, 111, X1 - X0, Ui.INK_SOFT, 2);
                Ui.label(g, font, tr("company.capital_label"), X0, 132, X1 - X0, Ui.INK_SOFT);
                long min = minCapital(s, type, form);
                Ui.text(g, font, tr("company.minimum", CounterScreen.money(min)), X0, 164, X1 - X0, Ui.INK_SOFT);
                long capital = number(values.get("capital"));
                long fees = fees(s, type);
                kvRow(g, "company.sum_type", Component.translatable(type.translationKey()).getString(), R0 + 5, R1 - 5, Ui.RTOP + 5);
                kvRow(g, "company.sum_capital", CounterScreen.money(capital), R0 + 5, R1 - 5, Ui.RTOP + 17);
                kvRow(g, "company.terms_fees", CounterScreen.money(fees), R0 + 5, R1 - 5, Ui.RTOP + 29);
                kvRow(g, "company.terms_total", CounterScreen.money(capital + fees), R0 + 5, R1 - 5, Ui.RTOP + 41);
                Component problem = foundingProblem(s);
                if (problem != null) Ui.wrap(g, font, problem, R0, 86, R1 - R0, Ui.RED, 3);
                else Ui.wrap(g, font, tr("company.after"), R0, 86, R1 - R0, Ui.GREEN, 3);
            }
            default -> {
            }
        }
    }

    /** Riadok „popis …… hodnota“. */
    private void kvRow(GuiGraphicsExtractor g, String key, String value, int x0, int x1, int y) {
        String v = Ui.fit(font, value, (x1 - x0) * 2 / 3, Ui.BOLD);
        Ui.text(g, font, tr(key), x0, y, x1 - x0 - Ui.width(font, v, Ui.BOLD) - 6, Ui.INK_SOFT);
        Ui.boldRight(g, font, v, x1, y, Ui.INK);
    }

    private CompanyReport report(CompanySnapshot.Detail d) {
        return showLast && d.last() != null ? d.last() : d.current();
    }

    private void resultLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        CompanySnapshot.Detail d = s.detail();
        if (d == null) {
            Ui.text(g, font, tr("counter.loading"), X0, Ui.TOP + 20, X1 - X0, Ui.INK_SOFT);
            return;
        }
        CompanyReport r = report(d);
        boolean last = showLast && d.last() != null;
        Ui.text(g, font, tr(last ? "company.period_last" : "company.period_now", r.fromDay(), r.toDay()), X0, 74, X1 - X0, Ui.INK_SOFT);
        row(g, "company.revenue", r.revenue(), 90, Ui.GREEN);
        row(g, "company.wages", -r.wages(), 102, r.wages() > 0 ? Ui.RED : Ui.INK);
        row(g, "company.costs", -r.costs(), 114, r.costs() > 0 ? Ui.RED : Ui.INK);
        g.fill(X0, 126, X1, 127, Ui.INK_SOFT);
        g.fill(X0, 128, X1, 129, Ui.INK_SOFT);
        Ui.text(g, font, tr("company.profit"), X0, 136, 80, Ui.INK);
        String p = (r.profit() > 0 ? "+" : "") + CounterScreen.money(r.profit());
        int pw = Ui.width(font, p, Ui.BIG);
        Ui.big(g, font, p, X1 - Math.min(pw, X1 - X0 - 60), 132, X1 - X0 - 60, r.profit() >= 0 ? Ui.GREEN : Ui.RED);
        row(g, "company.balance", d.balance(), 160, Ui.INK);
        Ui.label(g, font, tr("company.graph_days"), R0, Ui.RTOP, R1 - R0, Ui.INK_SOFT);
        bars(g, r, R0, Ui.RTOP + 12, R1 - R0, 92);
        Ui.bold(g, font, tr("company.explain"), R0 + 5, 136, R1 - R0 - 10, Ui.INK);
        Component verdict = Component.translatable(r.verdict().translationKey(), CounterScreen.money(Math.abs(r.profit())),
                CounterScreen.money(r.unpaidWages()), CounterScreen.money(r.wages()));
        Ui.wrap(g, font, verdict, R0 + 5, 149, R1 - R0 - 10, Ui.INK, 4);
    }

    /** Čiarový graf zisku po dňoch: os na nule, body nad ňou zelené, pod ňou červené. */
    private void bars(GuiGraphicsExtractor g, CompanyReport r, int x, int y, int w, int h) {
        List<Long> daily = r.dailyProfit();
        Ui.lineChart(g, daily.size() > 7 ? daily.subList(0, 7) : daily, x, y, x + w, y + h, Ui.INK_SOFT, true);
    }

    private void row(GuiGraphicsExtractor g, String key, long value, int y, int color) {
        String v = (value > 0 && !key.endsWith("balance") ? "+" : "") + CounterScreen.money(value);
        Ui.text(g, font, tr(key), X0, y, X1 - X0 - Ui.width(font, v) - 6, Ui.INK_SOFT);
        Ui.textRight(g, font, v, X1, y, color);
    }

    private void moneyLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        CompanySnapshot.Detail d = s.detail();
        if (d == null) return;
        Ui.label(g, font, tr("company.balance"), X0, Ui.TOP, X1 - X0, Ui.INK_SOFT);
        Ui.big(g, font, CounterScreen.money(d.balance()), X0, Ui.TOP + 10, X1 - X0, Ui.INK);
        Ui.label(g, font, tr("company.your_balance"), X0, 90, X1 - X0, Ui.INK_SOFT);
        Ui.bold(g, font, Component.literal(CounterScreen.money(s.playerBalance())), X0, 100, X1 - X0, Ui.INK);
        if (d.status() == CompanyStatus.ACTIVE.ordinal()) Ui.wrap(g, font, tr("company.money_hint"), X0, 114, X1 - X0, Ui.INK_SOFT, 2);
        Ui.label(g, font, tr("company.movements"), R0, Ui.RTOP, R1 - R0, Ui.INK_SOFT);
        Ui.rule(g, R0, R1, Ui.RTOP + 9);
        if (d.statement().isEmpty()) Ui.text(g, font, tr("company.movements_none"), R0, REG_RY, R1 - R0, Ui.INK_SOFT);
        for (int i = 0; i < LINES && i < d.statement().size(); i++) {
            CompanySnapshot.Line l = d.statement().get(i);
            int y = REG_RY + i * Ui.LINE;
            String v = (l.net() > 0 ? "+" : "") + CounterScreen.money(l.net());
            Ui.text(g, font, tr("company.day_short", l.day()), R0, y, 40, Ui.INK_SOFT);
            TxType[] types = TxType.values();
            Ui.text(g, font, Component.translatable(types[Math.floorMod(l.type(), types.length)].translationKey()), R0 + 42, y,
                    R1 - R0 - 42 - Ui.width(font, v) - 6, Ui.INK);
            Ui.textRight(g, font, v, R1, y, l.net() >= 0 ? Ui.GREEN : Ui.RED);
        }
    }

    private static boolean hasAccountant(CompanySnapshot.Detail d) {
        return d != null && d.employees().stream().anyMatch(e -> Employment.ACCOUNTANT.equals(e.id()));
    }

    private void staffLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        CompanySnapshot.Detail d = s.detail();
        if (d == null) return;
        Ui.label(g, font, tr("company.npc_workers"), X0, Ui.TOP, X1 - X0, Ui.INK_SOFT);
        Ui.text(g, font, tr("company.count"), X0 + 34, 97, 30, Ui.INK_SOFT);
        Ui.text(g, font, tr("company.per_day"), X0 + 114, 97, 60, Ui.INK_SOFT);
        String free = tr("company.level_free", freeWorkers(staffLevel), sk.realms.economy.world.CompanyService.MAX_NPC_WORKERS).getString();
        Ui.text(g, font, tr("company.level_wage", CounterScreen.money(usualWage(staffLevel))), X0, 112, X1 - X0 - Ui.width(font, free) - 6, Ui.INK_SOFT);
        Ui.textRight(g, font, free, X1, 112, freeWorkers(staffLevel) > 0 ? Ui.INK_SOFT : Ui.RED);
        Ui.label(g, font, tr("company.player_workers"), X0, 144, X1 - X0, Ui.INK_SOFT);
        Ui.text(g, font, tr("company.per_day"), X0 + 140, 158, 36, Ui.INK_SOFT);
        Ui.wrap(g, font, tr("company.staff_hint", CounterScreen.money(sk.realms.economy.core.PriceLevel.of(EconomyConfig.CO_ACCOUNTANT.get()))), R0, REG_RY + STAFF_ROWS * STAFF_ROW_H + 2, R1 - R0, Ui.INK_SOFT, 3);
        long total = 0;
        for (CompanySnapshot.Employee e : d.employees()) total += e.wage() * e.headcount();
        Ui.label(g, font, tr("company.staff_list"), R0, Ui.RTOP, 80, Ui.INK_SOFT);
        Ui.bold(g, font, tr("company.staff_total", CounterScreen.money(total)), R0, 182, R1 - R0, Ui.INK);
        Ui.rule(g, R0, R1, Ui.RTOP + 9);
        if (d.employees().isEmpty()) Ui.text(g, font, tr("company.staff_none"), R0, REG_RY, R1 - R0, Ui.INK_SOFT);
        for (int i = 0; i < Math.min(STAFF_ROWS, d.employees().size()); i++) {
            CompanySnapshot.Employee e = d.employees().get(i);
            int y = REG_RY + i * STAFF_ROW_H;
            Component who = Employment.ACCOUNTANT.equals(e.id()) ? tr("company.accountant")
                    : e.npc() ? tr("company.npc_row_level", e.headcount(), Component.translatable("realms_economy.npc.edu."
                    + sk.realms.economy.npc.Education.values()[Math.max(0, Math.min(3, e.level()))].key())) : Component.literal(e.name());
            Ui.text(g, font, who, R0, y, R1 - 64 - R0, Ui.INK);
            Ui.text(g, font, tr("company.wage_row", CounterScreen.money(e.wage())), R0, y + 10, R1 - 64 - R0, Ui.INK_SOFT);
        }
    }

    private void venueLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        VenuePlan.Info v = venue();
        if (v == null || s.detail() == null) return;
        int y = Ui.RTOP + VENUE_PIC_H + 5;
        y += Ui.wrap(g, font, Component.translatable(v.noteKey()), R0, y, R1 - R0, Ui.INK_SOFT, 4) + 3;
        kvRow(g, "venue.lot", tr("venue.size", v.width(), v.depth(), v.top() + 1).getString(), R0, R1, y);
        StringBuilder parts = new StringBuilder();
        v.parts().forEach((id, n) -> parts.append(parts.isEmpty() ? "" : ", ").append(n > 1 ? n + "× " : "").append(Component.translatable("realms_economy.venue.part." + id).getString()));
        Ui.wrap(g, font, tr("venue.inside", parts.toString()), R0, y + 11, R1 - R0, Ui.INK, 3);
        if (s.detail().buildings() > 0) Ui.text(g, font, tr("venue.standing", s.detail().buildings()), X0, Ui.TOP + venueButtons.size() * VENUE_ROW + 1, X1 - X0, Ui.INK_SOFT);
    }

    private void infoLabels(GuiGraphicsExtractor g, CompanySnapshot s) {
        CompanySnapshot.Detail d = s.detail();
        if (d == null) return;
        int y = Ui.TOP;
        kvRow(g, "company.sum_type", Component.translatable(CompanyType.values()[d.type()].translationKey()).getString(), X0, X1, y);
        kvRow(g, "company.form_label", Component.translatable(LegalForm.values()[d.form()].translationKey()).getString(), X0, X1, y + 14);
        kvRow(g, "company.terms_license", Component.translatable(LicenseKind.values()[d.license()].translationKey()).getString(), X0, X1, y + 28);
        kvRow(g, "company.sum_capital", CounterScreen.money(d.capital()), X0, X1, y + 42);
        kvRow(g, "company.founded", tr("company.day_short", d.foundedDay()).getString(), X0, X1, y + 56);
        kvRow(g, "company.terminals_label", Integer.toString(d.terminals()), X0, X1, y + 70);
        if (d.status() != CompanyStatus.ACTIVE.ordinal()) return;
        Ui.label(g, font, tr(nextForms().isEmpty() ? "company.form_none" : "company.form_title"), X0, 136, X1 - X0, Ui.INK_SOFT);
        Ui.label(g, font, tr("company.raise_title"), R0, 85, R1 - R0, Ui.INK_SOFT);
        Ui.wrap(g, font, tr("company.terminal_hint"), R0, Ui.RTOP, R1 - R0, Ui.INK_SOFT, 3);
        if (confirmClose) Ui.wrap(g, font, tr("company.close_warn", CounterScreen.money(d.balance())), R0, 120, R1 - R0, Ui.RED, 4);
        else Ui.wrap(g, font, tr("company.close_hint"), R0, 120, R1 - R0, Ui.INK_SOFT, 4);
    }

    // ------------------------------------------------------------------ text

    private void centered(GuiGraphicsExtractor g, Component c, int cx, int y, int maxWidth, int color) {
        String s = Ui.fit(font, c.getString(), maxWidth);
        Ui.text(g, font, s, cx - Ui.width(font, s) / 2, y, maxWidth, color);
    }
}
