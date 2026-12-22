package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.FinanceMenu;
import sk.realms.economy.net.AmountRequest;
import sk.realms.economy.net.FinanceRequest;
import sk.realms.economy.net.FinanceSnapshot;

/**
 * Spoločný základ okien poisťovne, holdingu, registra, úverov a obchodnej stanice: zoznam vľavo, vybraná vec a hlavné
 * tlačidlo vpravo. Podtrieda dodá záložky a obsah; výber, políčko so sumou, správy a odosielanie rieši táto trieda.
 */
public abstract class FinanceScreen extends FramedScreen<FinanceMenu> {
    protected static final int LX0 = Ui.LX0, LX1 = Ui.LX1, RX0 = Ui.RX0, RX1 = Ui.RX1, PW = Ui.PAGE_W;
    /** Známky A–E v registri. */
    protected static final int[] GRADE = {0xFF2F6B2E, 0xFF7C9A35, 0xFFD9A92B, 0xFFC9682C, 0xFF9B2C1F};

    private record Zone(int x, int y, int w, int h, Runnable action) {
        boolean has(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private final List<Zone> zones = new ArrayList<>();
    private final String prefix;
    private boolean statusHidden;
    protected boolean confirm;
    protected String typed = "";
    protected EditBox box;
    protected UiButton main;
    protected UiButton second;

    protected FinanceScreen(FinanceMenu menu, Inventory inventory, Component title, String prefix) {
        super(menu, inventory, title, false);
        this.prefix = prefix;
    }

    public static FinanceScreen create(FinanceMenu menu, Inventory inventory, Component title) {
        return switch (menu.kind()) {
            case INSURANCE -> new InsuranceScreen(menu, inventory, title);
            case HOLDING, PORTRAIT -> new HoldingScreen(menu, inventory, title);
            case REGISTER -> new RegisterScreen(menu, inventory, title);
            case LOANS -> new LoanScreen(menu, inventory, title);
            case TRADE -> new TradeScreen(menu, inventory, title);
        };
    }

    /** Obsah záložky; volá sa len s prehľadom zo servera. */
    protected abstract void draw(GuiGraphicsExtractor g, int tab, FinanceSnapshot.View v);

    protected abstract void widgets(int tab, FinanceSnapshot.View v);

    /** Prepočíta tlačidlá po zmene sumy. */
    protected void refresh() {
    }

    protected Component tr(String key, Object... args) { return Component.translatable("realms_economy." + prefix + "." + key, args); }

    protected static Component common(String key, Object... args) { return Component.translatable("realms_economy.finance." + key, args); }

    protected static String money(long v) { return CounterScreen.money(v); }

    /** Náklad so znamienkom mínus; nula bez neho. */
    protected static String minus(long v) { return (v > 0 ? "−" : "") + money(v); }

    protected static String signed(long v) { return v < 0 ? minus(-v) : (v > 0 ? "+" : "") + money(v); }

    protected static String percent(long bps) { return CounterScreen.percent((int) bps); }

    protected static int tone(long v) { return v > 0 ? Ui.GREEN : v < 0 ? Ui.RED : Ui.INK_SOFT; }

    protected static String item(String id) { return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id))).getHoverName().getString(); }

    protected static String days(long n) { return common(n == 1 ? "day" : n > 1 && n < 5 ? "days_few" : "days", n).getString(); }

    /** „dnes“, „zajtra“, „o 3 dni“. */
    protected static String in(long n) { return n <= 0 ? common("today").getString() : n == 1 ? common("tomorrow").getString() : common("in", days(n)).getString(); }

    protected FinanceSnapshot.View view() { return menu.view(); }

    public void refreshView() {
        statusHidden = false;
        confirm = false;
        if (tab() >= tabs().size()) reopen(0);
        else rebuildWidgets();
    }

    /** Vykoná výber a prekreslí okno. */
    protected void pick(Runnable change) {
        change.run();
        changed();
    }

    protected void changed() {
        typed = "";
        confirm = false;
        statusHidden = true;
        rebuildWidgets();
    }

    /** Prepínač, ktorý nemá zmazať napísanú sumu. */
    protected void keep(Runnable change) {
        change.run();
        confirm = false;
        statusHidden = true;
        rebuildWidgets();
    }

    public void type(String value) {
        typed = value;
        if (box != null) box.setValue(value);
        refresh();
    }

    protected void send(int action, String id, String target, int a, int b, long amount) {
        ClientPacketDistributor.sendToServer(new FinanceRequest(menu.containerId, action, id, target, a, b, amount));
        typed = "";
    }

    protected long amount() {
        if (box == null || box.getValue().isEmpty()) return 0;
        long v = PlayerBankScreen.parse(box.getValue(), false);
        return v < 0 ? 0 : Math.min(v, AmountRequest.MAX);
    }

    protected static <X> X at(List<X> all, int i) { return all.isEmpty() ? null : all.get(Math.max(0, Math.min(all.size() - 1, i))); }

    @Override
    protected void beforeTabChange(int from, int to) {
        typed = "";
        confirm = false;
        statusHidden = true;
        zones.clear();
    }

    @Override
    protected List<Chip> chips() {
        FinanceSnapshot.View v = view();
        return v == null ? List.of() : List.of(new Chip(Component.literal(money(v.balance)), Ui.HEADER_TEXT));
    }

    @Override
    protected Status status() {
        FinanceSnapshot.View v = view();
        if (v == null) return new Status(Component.translatable("realms_economy.counter.loading"), true);
        if (statusHidden || v.message.isEmpty()) return null;
        return new Status(Component.translatable(v.message, money(v.messageAmount)), v.messageOk);
    }

    @Override
    protected void initTab(int tab) {
        box = null;
        main = second = null;
        if (view() == null) return;
        widgets(tab, view());
        refresh();
    }

    protected void amountBox(int x, int y, int w, int max) {
        box = addRenderableWidget(AmountInput.create(font, gx(x), gy(y), w, 16));
        box.setHint(Component.empty());
        box.setMaxLength(max);
        box.setValue(typed);
        box.setResponder(s -> {
            typed = s;
            confirm = false;
            refresh();
        });
    }

    /** Vedľajšie tlačidlo v spodnom riadku pravej strany. */
    protected UiButton side(int w, Component text, Runnable action) {
        return button(RX1 - w, Ui.ACTION_Y, w, Ui.ACTION_H, text, UiButton.Kind.SECONDARY, action);
    }

    /** Krok, ktorý sa potvrdzuje druhým kliknutím. */
    protected void confirmed(Runnable action) {
        if (confirm) {
            action.run();
            return;
        }
        confirm = true;
        refresh();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (box != null && AmountInput.consumesKey(box, event)) return true;
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            for (Zone z : List.copyOf(zones)) {
                if (z.has(event.x() - leftPos, event.y() - topPos)) {
                    z.action.run();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        zones.clear();
        if (view() != null) draw(g, tab, view());
    }

    // ---------------------------------------------------------------- kreslenie

    protected void row(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean selected, Runnable action) {
        Zone z = new Zone(x, y, w, h, action);
        zones.add(z);
        if (selected) g.fill(x, y, x + w, y + h, Ui.ROW_SELECTED);
        else if (z.has(mouseX() - leftPos, mouseY() - topPos)) g.fill(x, y, x + w, y + h, 0x20704020);
    }

    protected void label(GuiGraphicsExtractor g, Component text, int x, int y) { Ui.label(g, font, text, x, y, PW, Ui.INK_SOFT); }

    protected void check(GuiGraphicsExtractor g, int x, int y, int w, Component text, boolean on, Runnable action) {
        row(g, x, y - 1, w, 12, false, action);
        g.fill(x + 1, y + 1, x + 8, y + 8, Ui.INK_SOFT);
        g.fill(x + 2, y + 2, x + 7, y + 7, Ui.PAPER_HI);
        if (on) g.fill(x + 3, y + 3, x + 6, y + 6, Ui.STAMP);
        Ui.text(g, font, text, x + 12, y, w - 12, on ? Ui.INK : Ui.INK_SOFT);
    }

    protected void kv(GuiGraphicsExtractor g, Component label, String value, int x0, int x1, int y, int color) {
        Ui.text(g, font, label, x0, y, x1 - x0 - Ui.width(font, value, Ui.BOLD) - 5, Ui.INK_SOFT);
        Ui.boldRight(g, font, value, x1, y, color);
    }

    protected void left(GuiGraphicsExtractor g, Component label, String value, int y, int color) { kv(g, label, value, LX0, LX1, y, color); }

    protected void right(GuiGraphicsExtractor g, Component label, String value, int y, int color) { kv(g, label, value, RX0, RX1, y, color); }

    /** Dvojriadkový záznam v ľavom zozname (24 px). */
    protected void two(GuiGraphicsExtractor g, int y, String a, String b, String ra, String rb, int ca, int cb, boolean on, Runnable action) {
        row(g, LX0 - 2, y - 1, PW + 4, 24, on, action);
        Ui.bold(g, font, Component.literal(a), LX0, y, PW - Ui.width(font, ra, Ui.BOLD) - 5, Ui.INK);
        Ui.boldRight(g, font, ra, LX1, y, ca);
        Ui.text(g, font, b, LX0, y + 11, PW - Ui.width(font, rb) - 5, Ui.INK_SOFT);
        Ui.textRight(g, font, rb, LX1, y + 11, cb);
    }

    /** Jednoriadkový záznam zoznamu (12 px). */
    protected void one(GuiGraphicsExtractor g, int y, String a, String r, int color, boolean on, Runnable action) {
        row(g, LX0 - 2, y - 1, PW + 4, 12, on, action);
        Ui.text(g, font, a, LX0, y, PW - Ui.width(font, r, Ui.BOLD) - 5, Ui.INK);
        Ui.boldRight(g, font, r, LX1, y, color);
    }

    protected int pager(GuiGraphicsExtractor g, int page, int count, int rows, int y, IntConsumer turn) {
        int pages = Math.max(1, (count + rows - 1) / rows);
        int p = Math.floorMod(page, pages);
        if (pages > 1) {
            row(g, LX0 - 2, y - 1, PW + 4, 12, false, () -> turn.accept((p + 1) % pages));
            Ui.text(g, font, Component.translatable("realms_economy.exchange.more", p + 1, pages), LX0, y, PW, Ui.STAMP);
        }
        return p;
    }

    /** Veľké číslo a malý popis za ním. */
    protected void big(GuiGraphicsExtractor g, String value, Component after, int y, int color) {
        int w = Ui.big(g, font, value, RX0, y, PW, color);
        Ui.text(g, font, after, RX0 + w + 7, y + 6, PW - w - 7, Ui.INK_SOFT);
    }

    protected void empty(GuiGraphicsExtractor g, Component text) { Ui.wrap(g, font, text, LX0, Ui.TOP, PW, Ui.INK_SOFT, 12); }

    /** Známka A–E v pravej strane, vlastná je väčšia; −1 = neoverená. */
    protected void grades(GuiGraphicsExtractor g, int on) {
        for (int i = 0; i < 5; i++) {
            int x = RX0 + i * 36, up = i == on ? 5 : 0;
            g.fill(x, 56 - up, x + 32, 76 + up, Ui.INK);
            g.fill(x + 1, 57 - up, x + 31, 75 + up, i == on ? GRADE[i] : (GRADE[i] & 0xFFFFFF) | 0x70000000);
            Ui.big(g, font, grade(i), x + 11, 59, 20, i == on && i > 1 && i < 4 ? Ui.INK : 0xFFF4E7C7);
        }
    }

    protected static String grade(int i) { return i < 0 ? "?" : "ABCDE".substring(i, i + 1); }
}
