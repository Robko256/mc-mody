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
        super(menu, inventory, title, Ui.W, Ui.BODY_H + (hasInventoryPanel ? Ui.INVENTORY_H : 0));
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

    /** Ľavý okraj obsahu: za pásom záložiek, alebo pri okne bez záložiek hneď pri ráme. */
    protected int cx0() {
        return tabs().isEmpty() ? 10 : Ui.CX0;
    }

    /** Hlavná akcia záložky (mosadzná), vždy na rovnakom mieste vľavo dole. */
    protected UiButton primary(int w, Component text, Runnable action) {
        return button(cx0(), Ui.ACTION_Y, w, Ui.ACTION_H, text, UiButton.Kind.PRIMARY, action);
    }

    @Override
    protected void init() {
        super.init();
        List<Component> names = tabs();
        for (int i = 0; i < names.size() && i < Ui.MAX_TABS; i++) {
            final int index = i;
            addRenderableWidget(new UiButton(gx(Ui.TAB_X), gy(Ui.TAB_Y + i * Ui.TAB_STEP), Ui.TAB_W, Ui.TAB_H, names.get(i),
                    UiButton.Kind.TAB, b -> selectTab(index)).selected(i == tab));
        }
        if (menu instanceof HideableInventory h) h.setInventoryShown(inventoryVisible());
        initTab(tab);
    }

    protected boolean inventoryVisible() {
        return hasInventoryPanel && showsInventory(tab);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        int x = leftPos;
        int y = topPos;
        int bottom = y + Ui.BODY_H + (inventoryVisible() ? Ui.INVENTORY_H : 0);
        // Rám: tmavé drevo, pergamen, svetlá linka.
        g.fill(x, y, x + Ui.W, bottom, Ui.WOOD);
        g.fill(x + 2, y + 2, x + Ui.W - 2, bottom - 2, Ui.RULE);
        g.fill(x + 3, y + 3, x + Ui.W - 3, bottom - 3, Ui.PAPER);
        // Hlavička.
        g.fill(x + 2, y + 2, x + Ui.W - 2, y + Ui.HEADER_H, Ui.WOOD);
        // Pás záložiek.
        if (!tabs().isEmpty()) g.fill(x + Ui.RAIL_X0 + 1, y + Ui.HEADER_H, x + Ui.RAIL_X1, y + Ui.STATUS_Y - 1, Ui.RAIL);
        // Riadok so správou.
        g.fill(x + 3, y + Ui.STATUS_Y - 1, x + Ui.W - 3, y + Ui.STATUS_Y, Ui.RULE);
        if (inventoryVisible()) {
            g.fill(x + 3, y + Ui.BODY_H - 1, x + Ui.W - 3, y + Ui.BODY_H, Ui.RULE);
        }
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        drawTabBackground(g, tab);
        g.pose().popMatrix();
        for (Slot slot : menu.slots) {
            if (slot.isActive()) Ui.slot(g, x + slot.x, y + slot.y);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
        // Čipy sprava, nadpis zľava do zvyšného miesta.
        int right = Ui.W - 6;
        for (Chip chip : chips()) {
            String s = Ui.fit(font, chip.text().getString(), 110);
            int w = font.width(s) + 8;
            g.fill(right - w, 4, right, 14, Ui.CHIP);
            g.text(font, s, right - w + 4, 5, chip.color(), false);
            right -= w + 4;
        }
        Ui.text(g, font, title, 8, 5, right - 12, Ui.HEADER_TEXT);
        drawTab(g, tab);
        Status st = status();
        if (st != null) Ui.text(g, font, st.text(), 8, Ui.STATUS_Y + 3, Ui.W - 16, st.ok() ? Ui.GREEN : Ui.RED);
    }
}
