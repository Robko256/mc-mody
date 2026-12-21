package sk.realms.economy.client.ui;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import sk.realms.economy.menu.HideableInventory;

/**
 * Jednotný rámec obrazoviek REALMS Economy (schválený návrh UI 21.12.2026):
 * <ol>
 *   <li>hlavička – kde som (miesto · blok) a „čipy“ vpravo (účet, karta),</li>
 *   <li>záložky vľavo – najviac 5, jedna záložka = jedna úloha,</li>
 *   <li>obsah – jedno veľké číslo a málo ďalších, jedna hlavná (mosadzná) akcia dole,</li>
 *   <li>riadok so správou o výsledku – vždy na tom istom mieste,</li>
 *   <li>inventár hráča len v záložkách, ktoré pracujú s predmetmi (panel pod rámom).</li>
 * </ol>
 * Podtrieda dodá záložky ({@link #tabs()}), obsah záložky ({@link #initTab}, {@link #drawTab}) a čipy hlavičky.
 * Okno má pevnú polohu: pri prepnutí záložky neposkakuje.
 */
public abstract class FramedScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    private final boolean hasInventoryPanel;
    private int tab;
    private int mouseX;
    private int mouseY;

    /** Čip v hlavičke: text a farba textu. */
    public record Chip(Component text, int color) {
    }

    protected FramedScreen(T menu, Inventory inventory, Component title, boolean hasInventoryPanel) {
        super(menu, inventory, title, Ui.W, Ui.H);
        this.hasInventoryPanel = hasInventoryPanel;
    }

    /** Názvy záložiek (najviac {@link Ui#MAX_TABS}). */
    protected abstract List<Component> tabs();

    /** Pridá ovládacie prvky aktuálnej záložky (súradnice cez {@link #gx}/{@link #gy}). */
    protected abstract void initTab(int tab);

    /** Nakreslí texty a obsah aktuálnej záložky v súradniciach okna. */
    protected abstract void drawTab(GuiGraphicsExtractor g, int tab);

    /** Podklad záložky (karty, rámiky) – kreslí sa POD tlačidlami, v súradniciach okna. */
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
    }

    /** Čipy v hlavičke sprava doľava. */
    protected List<Chip> chips() {
        return List.of();
    }

    /** Riadok so správou: text a či ide o úspech. Null = nič. */
    protected Status status() {
        return null;
    }

    public record Status(Component text, boolean ok) {
    }

    /** Či má aktuálna záložka inventár hráča. */
    protected boolean showsInventory(int tab) {
        return false;
    }

    /** Volá sa pred prestavaním ovládania pri zmene záložky (napr. uloženie napísaného textu). */
    protected void beforeTabChange(int from, int to) {
    }

    public int tab() {
        return tab;
    }

    /** Prepne záložku (aj pre scenár screenshotov). */
    public void selectTab(int index) {
        int to = Math.max(0, Math.min(tabs().size() - 1, index));
        if (to == tab) return;
        beforeTabChange(tab, to);
        tab = to;
        rebuildWidgets();
    }

    /** Otvorí záložku aj pri zmene sady záložiek (napr. zoznam → detail firmy). */
    protected void reopen(int index) {
        tab = Math.max(0, index);
        rebuildWidgets();
    }

    /** Poloha myši pri poslednom kreslení (napr. zvýraznenie karty pod myšou). */
    protected int mouseX() {
        return mouseX;
    }

    protected int mouseY() {
        return mouseY;
    }

    protected int gx(int x) {
        return leftPos + x;
    }

    protected int gy(int y) {
        return topPos + y;
    }

    protected UiButton button(int x, int y, int w, int h, Component text, UiButton.Kind kind, Runnable action) {
        return addRenderableWidget(new UiButton(gx(x), gy(y), w, h, text, kind, b -> action.run()));
    }

    /** Hlavná akcia (červená pečiatka), vždy na rovnakom mieste: pravá strana dole. */
    protected UiButton primary(int w, Component text, Runnable action) {
        return button(Ui.RX0, Ui.ACTION_Y, w, Ui.ACTION_H, text, UiButton.Kind.PRIMARY, action);
    }

    /** Nadpis ľavej strany: názov záložky, alebo názov okna, ak záložky nie sú. */
    protected Component heading() {
        List<Component> t = tabs();
        return t.isEmpty() ? title : t.get(Math.min(tab, t.size() - 1));
    }

    /** Drobný riadok nad nadpisom ľavej strany (predvolene názov okna, napr. „Mestská banka · Bankomat“). */
    protected Component subtitle() {
        return tabs().isEmpty() ? Component.empty() : title;
    }

    /** Polia na písanie: kreslia sa bez čierneho rámu vanilla, ako riadok v knihe. */
    private final List<int[]> fields = new java.util.ArrayList<>();

    @Override
    protected void init() {
        super.init();
        List<Component> names = tabs();
        int x = 18;
        for (int i = 0; i < names.size() && i < Ui.MAX_TABS; i++) {
            final int index = i;
            int w = Math.min(96, Ui.width(font, names.get(i).getString(), Ui.LABEL) + 20);
            addRenderableWidget(new UiButton(gx(x), gy(0), w, 16, names.get(i), UiButton.Kind.TAB, b -> selectTab(index))
                    .ribbon(Ui.RIBBON[i % Ui.RIBBON.length]).selected(i == tab));
            x += w + 3;
        }
        if (menu instanceof HideableInventory h) h.setInventoryShown(inventoryVisible());
        initTab(tab);
        fields.clear();
        for (var child : children()) {
            if (child instanceof net.minecraft.client.gui.components.EditBox box && box.isBordered()) {
                fields.add(new int[]{box.getX(), box.getY(), box.getWidth(), box.getHeight()});
                box.setBordered(false);
                box.setTextColor(Ui.INK);
                box.setTextColorUneditable(Ui.INK_DISABLED);
                box.setX(box.getX() + 4);
                box.setY(box.getY() + (box.getHeight() - 8) / 2);
                box.setWidth(box.getWidth() - 8);
            }
        }
    }

    protected boolean inventoryVisible() {
        return hasInventoryPanel && showsInventory(tab);
    }

    /** Inventár sa kreslí na pravej strane – podtrieda tam vtedy nekreslí nič iné ako popis nad ním. */
    protected static final int INVENTORY_TOP = Ui.INVENTORY_Y - 12;

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        int x = leftPos;
        int y = topPos + Ui.BOOK_Y;
        int x1 = leftPos + Ui.W;
        int y1 = topPos + Ui.H;
        // Väzba z kože, okraje strán (vrstvy papiera), strany, chrbát.
        g.fill(x, y, x1, y1, Ui.LEATHER_DARK);
        g.fill(x + 1, y + 1, x1 - 1, y1 - 1, Ui.LEATHER);
        g.fill(x + 1, y + 1, x1 - 1, y + 2, Ui.LEATHER_HI);
        g.fill(x + 4, y + 3, x1 - 4, y1 - 2, Ui.PAGE_EDGE);
        g.fill(x + 5, y + 3, x1 - 5, y1 - 4, 0xFFCDB88A);
        g.fill(x + 6, y + 3, x + Ui.SPINE - 1, y1 - 5, Ui.PAGE);
        g.fill(x + Ui.SPINE + 1, y + 3, x1 - 6, y1 - 5, Ui.PAGE);
        int[] shade = {0x30000000, 0x22000000, 0x18000000, 0x10000000, 0x0A000000, 0x05000000};
        for (int i = 0; i < shade.length; i++) {
            g.fill(x + Ui.SPINE - 2 - i * 2, y + 3, x + Ui.SPINE - i * 2, y1 - 5, shade[i]);
            g.fill(x + Ui.SPINE + 1 + i * 2, y + 3, x + Ui.SPINE + 3 + i * 2, y1 - 5, shade[i]);
        }
        g.fill(x + Ui.SPINE - 1, y + 2, x + Ui.SPINE + 1, y1 - 3, Ui.LEATHER_DARK);
        Ui.corner(g, x, y, 1, 1);
        Ui.corner(g, x1, y, -1, 1);
        Ui.corner(g, x, y1, 1, -1);
        Ui.corner(g, x1, y1, -1, -1);
        // Linka pod nadpisom ľavej strany.
        g.fill(leftPos + Ui.LX0, topPos + Ui.RULE_Y, leftPos + Ui.LX1, topPos + Ui.RULE_Y + 1, Ui.RULE);
        for (int[] f : fields) {
            g.fill(f[0], f[1], f[0] + f[2], f[1] + f[3], Ui.PAPER_HI);
            g.fill(f[0], f[1] + f[3] - 1, f[0] + f[2], f[1] + f[3], Ui.INK_SOFT);
        }
        g.pose().pushMatrix();
        g.pose().translate(leftPos, topPos);
        drawTabBackground(g, tab);
        g.pose().popMatrix();
        for (Slot slot : menu.slots) {
            if (slot.isActive()) Ui.slot(g, leftPos + slot.x, topPos + slot.y);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
        // Čipy (účet, karta) vpravo nad knihou na tmavom štítku.
        int right = Ui.W - 4;
        for (Chip chip : chips()) {
            String s = Ui.fit(font, chip.text().getString(), 120, Ui.LABEL);
            int w = Ui.width(font, s, Ui.LABEL) + 8;
            g.fill(right - w, 1, right, 12, Ui.CHIP);
            g.text(font, Ui.in(Ui.LABEL, s), right - w + 4, 3, chip.color(), false);
            right -= w + 3;
        }
        Component sub = subtitle();
        if (!sub.getString().isEmpty()) Ui.text(g, font, sub, Ui.LX0, Ui.SUB_Y, Ui.PAGE_W, Ui.INK_SOFT);
        Ui.title(g, font, heading(), Ui.LX0, sub.getString().isEmpty() ? Ui.HEAD_Y - 4 : Ui.HEAD_Y, Ui.PAGE_W, Ui.INK);
        drawTab(g, tab);
        Status st = status();
        if (st != null) Ui.text(g, font, st.text(), Ui.RX0, Ui.STATUS_Y, Ui.RX1 - Ui.RX0, st.ok() ? Ui.GREEN : Ui.RED);
    }
}
