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
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.net.AmountRequest;

/**
 * Spoločný základ okien so zoznamom (poisťovňa, holding, úvery, obchod, predajňa, trhovisko, zmluvy): zoznam vľavo, vybraná vec a hlavné
 * tlačidlo vpravo. Podtrieda dodá záložky a obsah; výber, políčko so sumou, správy a odosielanie rieši táto trieda.
 */
public abstract class LedgerScreen<M extends AbstractContainerMenu> extends FramedScreen<M> {
    protected static final int LX0 = Ui.LX0, LX1 = Ui.LX1, RX0 = Ui.RX0, RX1 = Ui.RX1, PW = Ui.PAGE_W;
    /** Známky A–E v registri. */
    protected static final int[] GRADE = {0xFF6FB36C, 0xFFA3C25A, 0xFFE0B84A, 0xFFE08A4E, 0xFFE0685E};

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

    protected LedgerScreen(M menu, Inventory inventory, Component title, String prefix) {
        super(menu, inventory, title, false);
        this.prefix = prefix;
    }

    /** Prehľad zo servera už prišiel. */
    protected abstract boolean loaded();

    @Override protected boolean ready() { return loaded(); }

    protected abstract long balance();

    /** Posledná správa servera; {@code null} = žiadna. */
    protected abstract Status message();

    /** Obsah záložky; volá sa len s prehľadom zo servera. */
    protected abstract void drawLoaded(GuiGraphicsExtractor g, int tab);

    protected abstract void widgets(int tab);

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
        return loaded() ? List.of(new Chip(Component.literal(money(balance())), Ui.HEADER_TEXT)) : List.of();
    }

    @Override
    protected Status status() {
        if (!loaded()) return new Status(Component.translatable("realms_economy.counter.loading"), true);
        return statusHidden ? null : message();
    }

    @Override
    protected void initTab(int tab) {
        box = null;
        main = second = null;
        if (!loaded()) return;
        widgets(tab);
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

    /**
     * Malé pole „vlastné %“ vedľa prepínačov (56 bodov): hráč napíše ľubovoľné percento a potvrdí. Hodnota ide ďalej v bázických bodoch.
     * Hra ju neoreže na „rozumnú“; následky zlej ceny nesie simulácia (docs/economy/51).
     */
    protected void ownPercent(int x, int y, java.util.function.LongConsumer set) {
        net.minecraft.client.gui.components.EditBox own = addRenderableWidget(new net.minecraft.client.gui.components.EditBox(font, gx(x), gy(y), 34, 16, common("own")));
        own.setMaxLength(6);
        own.setFilter(v -> v.matches("[0-9]*([.,][0-9]{0,2})?"));
        own.setHint(Ui.hint(common("own")));
        button(x + 36, y, 20, 16, Component.literal("OK"), UiButton.Kind.SECONDARY, () -> {
            long v = PlayerBankScreen.parse(own.getValue(), true);
            if (v >= 0) set.accept(v);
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
        if (loaded()) drawLoaded(g, tab);
    }

    // ---------------------------------------------------------------- kreslenie

    /** Miesto, na ktoré sa dá kliknúť, bez kreslenia; vráti, či je nad ním myš. */
    protected boolean zone(int x, int y, int w, int h, Runnable action) {
        Zone z = new Zone(x, y, w, h, action);
        zones.add(z);
        return z.has(mouseX() - leftPos, mouseY() - topPos);
    }

    protected void row(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean selected, Runnable action) {
        Zone z = new Zone(x, y, w, h, action);
        zones.add(z);
        if (selected) Ui.selected(g, x, y, x + w, y + h);
        else if (z.has(mouseX() - leftPos, mouseY() - topPos)) g.fill(x, y, x + w, y + h, Ui.tone(Ui.HOVER));
    }

    protected void label(GuiGraphicsExtractor g, Component text, int x, int y) { Ui.label(g, font, text, x, y, PW, Ui.INK_SOFT); }

    protected void check(GuiGraphicsExtractor g, int x, int y, int w, Component text, boolean on, Runnable action) {
        row(g, x, y - 1, w, 12, false, action);
        g.fill(x + 1, y + 1, x + 8, y + 8, Ui.tone(Ui.INK_SOFT));
        g.fill(x + 2, y + 2, x + 7, y + 7, Ui.tone(Ui.PAPER_HI));
        if (on) g.fill(x + 3, y + 3, x + 6, y + 6, Ui.tone(Ui.STAMP));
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
                        g.fill(x + 1, 57 - up, x + 31, 75 + up, i == on ? GRADE[i] : (GRADE[i] & 0xFFFFFF) | 0x70000000);
            Ui.big(g, font, grade(i), x + 11, 59, 20, i == on && i > 1 && i < 4 ? Ui.INK : 0xFFF4E7C7);
        }
    }

    protected static String grade(int i) { return i < 0 ? "?" : "ABCDE".substring(i, i + 1); }
}
