package sk.realms.civilization.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.core.Migration;
import sk.realms.civilization.core.Problem;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.menu.TownHallMenu;
import sk.realms.civilization.net.RenameRequest;
import sk.realms.civilization.net.TownHallSnapshot;

/**
 * Prehľad osady: tri záložky (Prehľad, Obyvatelia, Sklad). Na prvej záložke sú čísla osady, príchod nových
 * obyvateľov a konkrétne problémy s riešením. Všetky údaje prichádzajú zo servera ({@link TownHallSnapshot}).
 */
public class TownHallScreen extends AbstractContainerScreen<TownHallMenu> {
    private static final Identifier BACKGROUND = Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "textures/gui/town_hall.png");
    public static final int W = 256;
    public static final int H = 214;
    private static final int INK = 0xFF3A2614;
    private static final int INK_SOFT = 0xFF6B5034;
    private static final int GREEN = 0xFF2E6B2E;
    private static final int RED = 0xFF8B2020;
    private static final int BRASS = 0xFF8A6420;
    private static final int ROWS = 6;
    private static final int STOCK_COLS = 12;
    private static final int STOCK_ROWS = 6;

    public enum Tab { OVERVIEW, CITIZENS, STOCK }

    private final Button[] tabs = new Button[3];
    private Button migrationButton;
    private Button renameButton;
    private EditBox nameBox;
    private Tab tab = Tab.OVERVIEW;
    private int scroll;

    public TownHallScreen(TownHallMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, W, H);
    }

    @Override
    protected void init() {
        super.init();
        int x = leftPos;
        int y = topPos;
        for (Tab t : Tab.values()) {
            tabs[t.ordinal()] = addRenderableWidget(Button.builder(Component.translatable("realms_civilization.tab." + t.name().toLowerCase()), b -> setTab(t))
                    .bounds(x + 8 + t.ordinal() * 81, y + 22, 78, 16).build());
        }
        migrationButton = addRenderableWidget(Button.builder(Component.empty(), b -> click(TownHallMenu.BUTTON_TOGGLE_MIGRATION))
                .bounds(x + 168, y + 118, 80, 16).build());
        String old = nameBox == null ? "" : nameBox.getValue();
        nameBox = addRenderableWidget(new EditBox(font, x + 10, y + 191, 150, 14, Component.translatable("realms_civilization.rename.field")));
        nameBox.setMaxLength(Settlement.MAX_NAME);
        nameBox.setHint(Component.translatable("realms_civilization.rename.hint"));
        nameBox.setValue(old);
        renameButton = addRenderableWidget(Button.builder(Component.translatable("realms_civilization.rename.button"), b -> rename())
                .bounds(x + 168, y + 190, 80, 16).build());
        refresh();
    }

    public void setTab(Tab t) {
        tab = t;
        scroll = 0;
        if (nameBox != null) nameBox.setFocused(false);
        refresh();
    }

    public Tab tab() {
        return tab;
    }

    private void click(int id) {
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    /** Odošle napísané meno (tlačidlo Premenovať; aj pre scenár screenshotov). */
    public void rename() {
        String v = nameBox.getValue().strip();
        if (v.isEmpty()) return;
        ClientPacketDistributor.sendToServer(new RenameRequest(menu.containerId, v));
        nameBox.setValue("");
        nameBox.setFocused(false);
    }

    /** Pre scenár screenshotov. */
    public void setTypedName(String value) {
        nameBox.setValue(value);
        nameBox.setFocused(true);
        refresh();
    }

    private void refresh() {
        TownHallSnapshot s = menu.snapshot();
        boolean owner = s != null && s.owner();
        for (Tab t : Tab.values()) tabs[t.ordinal()].active = t != tab;
        boolean overview = tab == Tab.OVERVIEW;
        migrationButton.visible = overview;
        migrationButton.active = owner;
        migrationButton.setMessage(Component.translatable(s != null && s.migrationOpen() ? "realms_civilization.migration.open" : "realms_civilization.migration.closed"));
        nameBox.visible = overview && owner;
        renameButton.visible = overview && owner;
        renameButton.active = !nameBox.getValue().isBlank();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refresh();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (tab == Tab.CITIZENS) {
            TownHallSnapshot s = menu.snapshot();
            int n = s == null ? 0 : s.citizens().size();
            scroll = Math.max(0, Math.min(Math.max(0, n - ROWS), scroll + (sy > 0 ? -1 : 1)));
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (nameBox != null && nameBox.isFocused() && (nameBox.keyPressed(event) || nameBox.canConsumeInput()) && !event.isEscape()) return true;
        return super.keyPressed(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, leftPos, topPos, 0.0F, 0.0F, W, H, 256, 256);
        TownHallSnapshot s = menu.snapshot();
        if (s == null || tab != Tab.STOCK) return;
        List<TownHallSnapshot.StockLine> stock = s.stock();
        for (int i = 0; i < stock.size() && i < STOCK_COLS * STOCK_ROWS; i++) {
            var item = BuiltInRegistries.ITEM.getValue(Identifier.parse(stock.get(i).item()));
            int ix = leftPos + 10 + (i % STOCK_COLS) * 20;
            int iy = topPos + 58 + (i / STOCK_COLS) * 21;
            ItemStack st = new ItemStack(item);
            g.item(st, ix, iy);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
        TownHallSnapshot s = menu.snapshot();
        Component name = s == null ? title : (s.name().isEmpty() ? Component.translatable("realms_civilization.settlement.default", s.ownerName()) : Component.literal(s.name()));
        if (s == null) {
            text(g, title, 8, 8, 180, INK);
            g.text(font, Component.translatable("realms_civilization.loading"), 12, 50, INK_SOFT, false);
            return;
        }
        String day = Component.translatable("realms_civilization.day", s.day()).getString();
        text(g, name, 8, 8, W - 24 - font.width(day), INK);
        g.text(font, day, W - 8 - font.width(day), 8, INK_SOFT, false);
        switch (tab) {
            case OVERVIEW -> overview(g, s);
            case CITIZENS -> citizens(g, s);
            case STOCK -> stock(g, s);
        }
    }

    private void overview(GuiGraphicsExtractor g, TownHallSnapshot s) {
        int lx = 10, rx = 134, y = 46;
        stat(g, lx, y, "realms_civilization.stat.population", Component.literal(Integer.toString(s.population())), INK);
        stat(g, rx, y, "realms_civilization.stat.beds", Component.translatable("realms_civilization.stat.beds_value", s.beds(), Math.max(0, s.beds() - (s.population() - s.homeless()))), INK);
        y += 22;
        stat(g, lx, y, "realms_civilization.stat.homeless", Component.literal(Integer.toString(s.homeless())), s.homeless() > 0 ? RED : INK);
        stat(g, rx, y, "realms_civilization.stat.warehouses", s.warehouses() == 0 ? Component.translatable("realms_civilization.stat.none")
                : Component.translatable("realms_civilization.stat.slots", s.warehouses(), s.slotsUsed(), s.slotsTotal()), s.warehouses() == 0 ? RED : INK);
        y += 22;
        Component food = s.foodDaysTenths() < 0 ? Component.literal("—")
                : Component.translatable("realms_civilization.stat.food_value", s.food(), s.foodDaysTenths() / 10, s.foodDaysTenths() % 10);
        stat(g, lx, y, "realms_civilization.stat.food", food, INK);
        stat(g, rx, y, "realms_civilization.stat.territory", Component.translatable("realms_civilization.stat.territory_value", s.radius() * 2 + 1, s.radius() * 2 + 1), INK);
        y += 26;
        // Príchod nových obyvateľov
        g.text(font, Component.translatable("realms_civilization.migration.title"), lx, y, BRASS, false);
        Migration.Status st = Migration.Status.values()[Math.floorMod(s.migration(), Migration.Status.values().length)];
        boolean good = st == Migration.Status.ARRIVES || st == Migration.Status.ALREADY_TODAY;
        text(g, Component.translatable(st.translationKey()), lx, y + 11, 154, good ? GREEN : INK_SOFT);
        // Problémy
        y += 30;
        g.text(font, Component.translatable("realms_civilization.problems.title"), lx, y, BRASS, false);
        y += 11;
        if (s.problems().isEmpty()) {
            text(g, Component.translatable("realms_civilization.problems.none"), lx, y, 236, GREEN);
        }
        for (int i = 0; i < s.problems().size() && i < 3; i++) {
            TownHallSnapshot.ProblemLine p = s.problems().get(i);
            Problem pr = Problem.values()[Math.floorMod(p.problem(), Problem.values().length)];
            text(g, Component.translatable(pr.translationKey(), p.value()), lx, y + i * 10, 236, RED);
        }
        if (!s.owner()) {
            text(g, Component.translatable("realms_civilization.not_owner", s.ownerName()), lx, 194, 236, INK_SOFT);
        }
    }

    private void stat(GuiGraphicsExtractor g, int x, int y, String label, Component value, int color) {
        text(g, Component.translatable(label), x, y, 114, INK_SOFT);
        text(g, value, x, y + 10, 114, color);
    }

    /** Dvojriadkový zoznam: meno a stav, pod ním postavenie a vek (nič sa neskracuje do nečitateľnosti). */
    private void citizens(GuiGraphicsExtractor g, TownHallSnapshot s) {
        List<TownHallSnapshot.CitizenLine> list = s.citizens();
        g.text(font, Component.translatable("realms_civilization.citizens.title", list.size()), 10, 46, BRASS, false);
        int y = 59;
        for (int i = scroll; i < list.size() && i < scroll + ROWS; i++) {
            TownHallSnapshot.CitizenLine c = list.get(i);
            Role role = Role.values()[Math.floorMod(c.role(), Role.values().length)];
            String state = c.hungry() ? "hungry" : !c.home() ? "homeless" : c.sleeping() ? "sleeping" : "ok";
            Component st = Component.translatable("realms_civilization.state." + state);
            int sw = Math.min(90, font.width(st));
            text(g, st, 246 - sw, y, 90, c.hungry() || !c.home() ? RED : INK_SOFT);
            text(g, Component.literal(c.name()), 10, y, 230 - sw, INK);
            text(g, Component.translatable("realms_civilization.citizen.line", Component.translatable(role.translationKey(c.female())), c.age()), 16, y + 10, 230, INK_SOFT);
            y += 21;
        }
        if (list.size() > ROWS) {
            text(g, Component.translatable("realms_civilization.scroll", scroll + 1, Math.min(list.size(), scroll + ROWS), list.size()), 10, 194, 236, INK_SOFT);
        }
    }

    private void stock(GuiGraphicsExtractor g, TownHallSnapshot s) {
        g.text(font, Component.translatable("realms_civilization.stock.title"), 10, 46, BRASS, false);
        if (s.warehouses() == 0) {
            text(g, Component.translatable("realms_civilization.problem.no_warehouse"), 10, 60, 236, RED);
            return;
        }
        if (s.slotsTotal() == 0) {
            text(g, Component.translatable("realms_civilization.stock.unloaded"), 10, 60, 236, INK_SOFT);
            return;
        }
        if (s.stock().isEmpty()) text(g, Component.translatable("realms_civilization.stock.empty"), 10, 60, 236, INK_SOFT);
        List<TownHallSnapshot.StockLine> stock = s.stock();
        for (int i = 0; i < stock.size() && i < STOCK_COLS * STOCK_ROWS; i++) {
            String n = compact(stock.get(i).count());
            int ix = 10 + (i % STOCK_COLS) * 20;
            int iy = 58 + (i / STOCK_COLS) * 21;
            g.text(font, n, ix + 17 - font.width(n), iy + 9, 0xFFFFFFFF, true);
        }
        text(g, Component.translatable(s.stale() ? "realms_civilization.stock.stale" : "realms_civilization.stock.slots", s.slotsUsed(), s.slotsTotal(), s.warehouses()), 10, 194, 236, INK_SOFT);
    }

    private static String compact(long n) {
        if (n < 1000) return Long.toString(n);
        if (n < 10_000) return (n / 1000) + "," + (n % 1000) / 100 + "k";
        return (n / 1000) + "k";
    }

    /** Text, ktorý sa nikdy nevykreslí mimo svojej oblasti: pri nedostatku miesta sa skráti s „…“. */
    private void text(GuiGraphicsExtractor g, Component text, int x, int y, int maxWidth, int color) {
        String s = text.getString();
        if (font.width(s) > maxWidth) s = font.plainSubstrByWidth(s, maxWidth - font.width("…")) + "…";
        g.text(font, s, x, y, color, false);
    }
}
