package sk.realms.economy.client.ui;

import com.mojang.blaze3d.platform.Window;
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

    // ---------------------------------------------------------------- príchod z hlavného menu

    /**
     * Kam má okno otvorené z hlavného menu skočiť: {@code go} vyberie stránku, keď sú údaje zo servera, a {@code pages} hovorí, koľko
     * záložiek má v menu vlastnú dlaždicu. Keď všetky, okno záložky hore neukazuje; namiesto nich je cesta späť do menu.
     */
    public record Arrival(java.util.function.Consumer<FramedScreen<?>> go, int pages, long until) { }

    private static @org.jspecify.annotations.Nullable Arrival next;
    /** Otvorí hlavné menu tam, kde ho hráč opustil. */
    public static Runnable home = () -> { };
    private @org.jspecify.annotations.Nullable Arrival arrival;
    private boolean asked, landed;

    public static void arrive(java.util.function.Consumer<FramedScreen<?>> go, int pages) { next = new Arrival(go, pages, net.minecraft.util.Util.getMillis() + 3000); }

    /** Okno s krátkymi názvami smie mať o záložku viac, než je bežné. */
    protected int maxTabs() { return Ui.MAX_TABS; }

    /** Údaje okna už prišli, stránka sa dá vybrať. */
    protected boolean ready() { return true; }

    /** Hlavné menu samo; to sa do menu nevracia. */
    protected boolean isHome() { return false; }

    /** Koľko záložiek má dlaždicu v menu; −1 = okno sa z menu neotvorilo. */
    protected int covered() { return arrival == null ? -1 : arrival.pages; }

    protected void goBack() { home.run(); }

    /** Raz za tik klienta: vyberie stránku, na ktorú hráč v menu klikol. */
    public void land() {
        if (arrival == null || landed || !ready()) return;
        landed = true;
        arrival.go.accept(this);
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

    /**
     * Minecraft zväčší rozhranie aj tak, že na šírku ostane len 320 bodov (napr. 1920 × 1200 dá 384); okno má {@link Ui#W}.
     * Kým je otvorené, mierka je najväčšia, pri ktorej sa zmestí celé.
     */
    private void fit() {
        Window w = minecraft.getWindow();
        int scale = w.calculateScale(minecraft.options.guiScale().get(), minecraft.isEnforceUnicode());
        while (scale > 1 && (w.getWidth() / scale < Ui.W || w.getHeight() / scale < Ui.H)) scale--;
        if (w.getGuiScale() != scale) w.setGuiScale(scale);
        width = w.getGuiScaledWidth();
        height = w.getGuiScaledHeight();
    }

    @Override
    public void removed() {
        super.removed();
        Window w = minecraft.getWindow();
        w.setGuiScale(w.calculateScale(minecraft.options.guiScale().get(), minecraft.isEnforceUnicode()));
    }

    @Override
    protected void init() {
        if (!asked && !isHome()) {
            asked = true;
            if (next != null && next.until > net.minecraft.util.Util.getMillis()) arrival = next;
            next = null;
        }
        fit();
        super.init();
        List<Component> names = tabs();
        int x = Ui.LX0;
        if (covered() >= 0 && !fullPage()) {
            Component back = Component.translatable("realms_economy.hub.back");
            int w = Ui.width(font, back.getString(), Ui.BOLD) + 1;
            addRenderableWidget(new UiButton(gx(x), gy(0), w, 16, back, UiButton.Kind.TAB, b -> goBack()).skin(skin()));
            x += w + 14;
            if (names.size() <= covered()) names = List.of();
        }
        for (int i = 0; !fullPage() && i < names.size() && i < maxTabs(); i++) {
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
                box.setTextColor(print() == Ui.Print.PAPER ? Ui.SHEET_INK : Ui.INK);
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

    /** Na čo sa kreslí obsah okna; noviny vracajú papier. */
    protected Ui.Print print() { return Ui.Print.NONE; }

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
        Ui.print = print();
        if (Ui.print != Ui.Print.NONE) {
            g.pose().pushMatrix();
            g.pose().translate(leftPos, topPos);
            sheet(g);
            g.pose().popMatrix();
        }
        for (int i = 0; i < fields.size(); i++) {
            int[] f = fields.get(i);
            if (!fieldBoxes.get(i).visible) continue;
            g.fill(f[0], f[1], f[0] + f[2], f[1] + f[3], Ui.tone(Ui.PAPER_HI));
            g.fill(f[0], f[1] + f[3] - 1, f[0] + f[2], f[1] + f[3], Ui.tone(Ui.INK_SOFT));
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
        Ui.print = Ui.Print.NONE;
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
        Ui.print = print();
        Component sub = subtitle();
        if (!sub.getString().isEmpty()) Ui.text(g, font, sub, Ui.LX0, Ui.SUB_Y - 1, Ui.PAGE_W, skin().inkSoft());
        Ui.title(g, font, heading(), Ui.LX0, sub.getString().isEmpty() ? Ui.HEAD_Y - 4 : Ui.HEAD_Y, Ui.PAGE_W, skin().ink());
        drawTab(g, tab);
        Status st = status();
        if (st != null) Ui.text(g, font, st.text(), Ui.RX0, Ui.STATUS_Y, Ui.RX1 - Ui.RX0, st.ok() ? okColor() : Ui.RED);
        Ui.print = Ui.Print.NONE;
    }

    protected int okColor() { return Ui.GREEN; }

    /** List novín pod záložkami: papier s tieňom, okrajom ďalšej strany a prehybom, alebo čierna tajná strana. */
    private static void sheet(GuiGraphicsExtractor g) {
        boolean night = Ui.print == Ui.Print.NIGHT;
        int y0 = 18, y1 = Ui.H + 2, paper = night ? 0xFF100D18 : Ui.SHEET, shade = night ? 0x18FFFFFF : 0x12000000;
        g.fill(5, y0 + 5, Ui.W + 5, y1 + 5, 0x70000000);
        g.fill(3, y0 + 3, Ui.W + 3, y1 + 3, night ? 0xFF231C33 : 0xFFB9AE94);
        g.fill(2, y0 + 2, Ui.W + 2, y1 + 2, night ? 0xFF0A0810 : 0xFFD6CBB0);
        g.fill(0, y0, Ui.W, y1, paper);
        // Zašednuté okraje a vodorovný prehyb v polovici listu.
        for (int i = 0; i < 4; i++) {
            g.fill(0, y1 - 4 + i, Ui.W, y1 - 3 + i, shade / 0x1000000 * (i + 1) / 4 << 24 | shade & 0xFFFFFF);
            g.fill(Ui.W - 4 + i, y0, Ui.W - 3 + i, y1, shade / 0x1000000 * (i + 1) / 4 << 24 | shade & 0xFFFFFF);
        }
        int fold = (y0 + y1) / 2;
        if (!night) {
            g.fill(0, fold, Ui.W, fold + 1, shade);
            g.fill(0, fold + 1, Ui.W, fold + 2, 0x30FFFFFF);
        }
        // Vlákna papiera, vždy na tom istom mieste.
        java.util.Random r = new java.util.Random(7);
        for (int i = 0; i < 70; i++) {
            int x = r.nextInt(Ui.W - 3), y = y0 + r.nextInt(y1 - y0 - 1);
            g.fill(x, y, x + 1 + r.nextInt(3), y + 1, night ? 0x08FFFFFF : 0x0C3A2A10);
        }
    }
}
