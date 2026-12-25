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

    /** Pravý okraj poslednej záložky; čipy sa kreslia len napravo od nej. */
    private int ribbonsEnd;

    protected FramedScreen(T menu, Inventory inventory, Component title, boolean hasInventoryPanel) {
        super(menu, inventory, title, Ui.W, Ui.H);
        this.hasInventoryPanel = hasInventoryPanel;
    }

    /** Názvy záložiek (najviac {@link Ui#MAX_TABS}). */
    protected abstract List<Component> tabs();

    /** Obsah záložky cez celú obrazovku bez rámu, záložiek a hlavičky (veľká mapa). Kreslenie ostáva v súradniciach okna. */
    protected boolean fullPage() { return false; }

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
        return addRenderableWidget(new UiButton(gx(x), gy(y), w, h, text, kind, b -> action.run()).skin(skin()));
    }

    /** Hlavná akcia (biele tlačidlo), vždy na rovnakom mieste: pravá strana dole. */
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

    /** Polia na písanie: kreslia sa bez rámu vanilla, ako svetlejší riadok s linkou. */
    private final List<int[]> fields = new java.util.ArrayList<>();
    private final List<net.minecraft.client.gui.components.EditBox> fieldBoxes = new java.util.ArrayList<>();

    @Override
    protected void init() {
        super.init();
        List<Component> names = tabs();
        int x = Ui.LX0;
        for (int i = 0; !fullPage() && i < names.size() && i < Ui.MAX_TABS; i++) {
            final int index = i;
            int w = Math.min(112, Ui.width(font, names.get(i).getString(), Ui.BOLD) + 1);
            addRenderableWidget(new UiButton(gx(x), gy(0), w, 16, names.get(i), UiButton.Kind.TAB, b -> selectTab(index))
                    .skin(skin()).selected(i == tab));
            x += w + 11;
        }
        ribbonsEnd = x;
        if (menu instanceof HideableInventory h) h.setInventoryShown(inventoryVisible());
        initTab(tab);
        fields.clear();
        fieldBoxes.clear();
        for (var child : children()) {
            if (child instanceof net.minecraft.client.gui.components.EditBox box && box.isBordered()) {
                fields.add(new int[]{box.getX(), box.getY(), box.getWidth(), box.getHeight()});
                fieldBoxes.add(box);
                box.setBordered(false);
                box.setTextShadow(false);
                box.addFormatter((text, offset) -> net.minecraft.util.FormattedCharSequence.forward(text,
                        net.minecraft.network.chat.Style.EMPTY.withFont(Ui.BODY)));
                box.setTextColor(Ui.INK);
                box.setTextColorUneditable(Ui.INK_DISABLED);
                box.setX(box.getX() + 4);
                box.setY(box.getY() + (box.getHeight() - 8) / 2);
                box.setWidth(box.getWidth() - 8);
            }
        }
    }

    /** Miesto, ku ktorému okno patrí (farba); obsah a rozloženie sú rovnaké pre všetky. */
    protected Skin skin() {
        return Skin.BOOK;
    }

    /** Hustota stmavenia sveta v strede obrazovky (0–255); okno s veľkou postavou ju zníži. */
    protected int middle() { return Skin.MIDDLE; }

    protected boolean inventoryVisible() {
        return hasInventoryPanel && showsInventory(tab);
    }

    /** Svet stmavuje {@link Skin#frame}, závoj Minecraftu sa nekreslí. */
    @Override
    public void extractTransparentBackground(GuiGraphicsExtractor g) { }

    /** Inventár sa kreslí na pravej strane – podtrieda tam vtedy nekreslí nič iné ako popis nad ním. */
    protected static final int INVENTORY_TOP = Ui.INVENTORY_Y - 12;

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        if (!fullPage()) skin().frame(g, Skin.EDGE, middle());
        for (int i = 0; i < fields.size(); i++) {
            int[] f = fields.get(i);
            if (!fieldBoxes.get(i).visible) continue;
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
        if (fullPage()) {
            drawTab(g, tab);
            return;
        }
        // Čipy (účet, karta) vpravo hore.
        int right = Ui.RX1 + 4;
        for (Chip chip : chips()) {
            String s = Ui.fit(font, chip.text().getString(), 120, Ui.LABEL);
            int w = Ui.width(font, s, Ui.LABEL) + 8;
            // Málo miesta vedľa záložiek: ostane len suma (text za prvým slovom), farba štítku stále hovorí, čie sú peniaze.
            if (right - w < ribbonsEnd + 2 && s.indexOf(' ') > 0 && !Character.isDigit(s.charAt(0))) {
                s = s.substring(s.indexOf(' ') + 1);
                w = Ui.width(font, s, Ui.LABEL) + 8;
            }
            if (right - w < ribbonsEnd + 2) break;
            g.text(font, Ui.in(Ui.LABEL, s), right - w + 4, 3, chip.color(), false);
            right -= w + 3;
        }
        Component sub = subtitle();
        if (!sub.getString().isEmpty()) Ui.text(g, font, sub, Ui.LX0, Ui.SUB_Y - 1, Ui.PAGE_W, skin().inkSoft());
        Ui.title(g, font, heading(), Ui.LX0, sub.getString().isEmpty() ? Ui.HEAD_Y - 4 : Ui.HEAD_Y, Ui.PAGE_W, skin().ink());
        drawTab(g, tab);
        Status st = status();
        if (st != null) Ui.text(g, font, st.text(), Ui.RX0, Ui.STATUS_Y, Ui.RX1 - Ui.RX0, st.ok() ? Ui.GREEN : Ui.RED);
    }
}
