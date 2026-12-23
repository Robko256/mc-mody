package sk.realms.civilization.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.core.Focus;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.Migration;
import sk.realms.civilization.core.Problem;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Stock;
import sk.realms.civilization.menu.CivMenu;
import sk.realms.civilization.menu.Place;
import sk.realms.civilization.net.CivAction;
import sk.realms.civilization.net.CivSnapshot;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;

/**
 * Správa osady v spoločnom rámci REALMS. Podľa miesta, kde ju hráč otvoril, má iný rám a záložky: radnica a kronika
 * všetko, rysovacia doska stavby a plány, sklad zásoby s inventárom, kniha domácností obyvateľov domu.
 */
public class CivScreen extends FramedScreen<CivMenu> {
    public enum Tab { OVERVIEW, CITIZENS, SITES, CATALOG, STORE, MOVES, HOME }

    private static final int ROWS = 9, ROW_H = 15, COLS = 9, GRID_ROWS = 7, CELL = 19;
    private static final int[] TAKE = {1, 16, 64};

    private boolean built;
    private String typed = "";
    private int scroll;
    private @Nullable UUID citizen, site;
    private @Nullable ItemStackTemplate good;
    private @Nullable Focus viewed;
    private Blueprint.Kind kind = Blueprint.Kind.HOUSE;
    private boolean confirm;
    /** Čo ovplyvňuje tlačidlá; pri zmene sa ovládanie prestavia. */
    private String shape = "";

    public CivScreen(CivMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, true);
    }

    // ------------------------------------------------------------------ rám a záložky

    private Place place() {
        CivSnapshot s = menu.snapshot();
        return s == null ? Place.CHRONICLE : Place.values()[Math.floorMod(s.place(), Place.values().length)];
    }

    private List<Tab> tabList() {
        return switch (place()) {
            case BUILDER -> List.of(Tab.SITES, Tab.CATALOG);
            case STORE -> List.of(Tab.STORE, Tab.MOVES);
            case HOME -> List.of(Tab.HOME);
            default -> List.of(Tab.OVERVIEW, Tab.CITIZENS, Tab.SITES, Tab.CATALOG, Tab.STORE);
        };
    }

    public Tab current() { return tabList().get(Math.min(tab(), tabList().size() - 1)); }

    /** Otvorí záložku podľa mena (aj pre scenár snímok). */
    public void open(Tab t) {
        int i = tabList().indexOf(t);
        if (i >= 0) selectTab(i);
    }

    @Override
    protected List<Component> tabs() {
        if (menu.snapshot() == null) return List.of();
        return tabList().stream().map(t -> (Component) Component.translatable("realms_civilization.tab." + t.name().toLowerCase(java.util.Locale.ROOT))).toList();
    }

    @Override
    protected Skin skin() {
        return switch (place()) {
            case HALL -> Skin.CITY;
            case BUILDER -> Skin.BOARD;
            case STORE -> Skin.TRADE;
            default -> Skin.BOOK;
        };
    }

    @Override
    protected Component subtitle() {
        CivSnapshot s = menu.snapshot();
        return s == null ? title : s.name().isEmpty() ? Component.translatable("realms_civilization.settlement.default", s.ownerName()) : Component.literal(s.name());
    }

    @Override
    protected List<Chip> chips() {
        CivSnapshot s = menu.snapshot();
        return s == null ? List.of() : List.of(new Chip(Component.translatable("realms_civilization.day", s.day()), Ui.HEADER_TEXT));
    }

    @Override
    protected Status status() {
        CivSnapshot s = menu.snapshot();
        return s == null || s.owner() ? null : new Status(Component.translatable("realms_civilization.not_owner", s.ownerName()), false);
    }

    @Override
    protected boolean showsInventory(int tab) { return place() == Place.STORE && current() == Tab.STORE; }

    @Override
    protected void beforeTabChange(int from, int to) {
        scroll = 0;
        confirm = false;
    }

    private void send(CivAction.Kind action, @Nullable UUID target, int amount, String text) {
        ClientPacketDistributor.sendToServer(CivAction.of(menu.containerId, action, target, amount, text));
    }

    // ------------------------------------------------------------------ výbery

    private CivSnapshot.@Nullable CitizenLine citizen(CivSnapshot s) {
        for (CivSnapshot.CitizenLine c : s.citizens()) if (c.id().equals(citizen)) return c;
        return s.citizens().isEmpty() ? null : s.citizens().getFirst();
    }

    private CivSnapshot.@Nullable SiteLine site(CivSnapshot s) {
        for (CivSnapshot.SiteLine x : s.sites()) if (x.id().equals(site)) return x;
        return s.sites().isEmpty() ? null : s.sites().getFirst();
    }

    private CivSnapshot.@Nullable StockLine good(CivSnapshot s) {
        for (CivSnapshot.StockLine l : s.stock()) if (l.item().equals(good)) return l;
        return null;
    }

    private Focus viewed(CivSnapshot s) { return viewed == null ? Focus.values()[s.focus()] : viewed; }

    private String shape(CivSnapshot s) {
        CivSnapshot.CitizenLine c = citizen(s);
        CivSnapshot.SiteLine x = site(s);
        CivSnapshot.StockLine g = good(s);
        return s.place() + "|" + s.owner() + s.migrationOpen() + s.focus() + s.focusLocked() + "|" + (c == null ? "" : c.id().toString() + c.job())
                + "|" + (x == null ? "" : x.id().toString() + x.state() + s.sites().indexOf(x)) + s.sites().size() + "|" + (g == null ? "" : g.item() + ":" + Math.min(64, g.count()));
    }

    /** Pre scenár snímok: vyberie stavbu, obyvateľa či plán bez klikania. */
    public void show(@Nullable Focus focus, Blueprint.Kind kind, int row) {
        CivSnapshot s = menu.snapshot();
        viewed = focus;
        this.kind = kind;
        if (row < s.sites().size()) site = s.sites().get(row).id();
        if (row < s.citizens().size()) citizen = s.citizens().get(row).id();
        if (row < s.stock().size()) good = s.stock().get(row).item();
        rebuildWidgets();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        CivSnapshot s = menu.snapshot();
        if (s == null) return;
        String now = shape(s);
        if (!built || !now.equals(shape)) {
            built = true;
            shape = now;
            rebuildWidgets();
        }
    }

    // ------------------------------------------------------------------ ovládanie

    @Override
    protected void initTab(int tab) {
        CivSnapshot s = menu.snapshot();
        if (s == null) return;
        boolean own = s.owner();
        switch (current()) {
            case OVERVIEW -> {
                if (!own) return;
                button(Ui.RX0, 64, 112, 15, Component.translatable(s.migrationOpen() ? "realms_civilization.migration.do_close" : "realms_civilization.migration.do_open"),
                        UiButton.Kind.SECONDARY, () -> send(CivAction.Kind.MIGRATION, null, 0, ""));
                EditBox box = addRenderableWidget(new EditBox(font, gx(Ui.RX0), gy(Ui.ACTION_Y), 94, Ui.ACTION_H, Component.translatable("realms_civilization.rename.field")));
                box.setMaxLength(Settlement.MAX_NAME);
                box.setHint(Component.translatable("realms_civilization.rename.hint").withStyle(st -> st.withColor(SOFT & 0xFFFFFF).withoutShadow()));
                box.setValue(typed);
                box.setResponder(v -> typed = v);
                button(Ui.RX0 + 98, Ui.ACTION_Y, 78, Ui.ACTION_H, Component.translatable("realms_civilization.rename.button"), UiButton.Kind.PRIMARY, this::rename);
            }
            case CITIZENS -> {
                CivSnapshot.CitizenLine c = citizen(s);
                if (!own || c == null) return;
                for (Job j : Job.values()) {
                    button(Ui.RX0 + j.ordinal() * 89, Ui.ACTION_Y, 86, Ui.ACTION_H, Component.translatable(j == Job.NONE ? "realms_civilization.job.free" : "realms_civilization.job.make_builder"),
                            UiButton.Kind.SECONDARY, () -> send(CivAction.Kind.JOB, c.id(), j.ordinal(), "")).selected(c.job() == j.ordinal());
                }
            }
            case SITES -> {
                CivSnapshot.SiteLine x = site(s);
                if (!own || x == null) return;
                boolean active = x.state() != Site.State.DONE.ordinal();
                long queue = s.sites().stream().filter(o -> o.state() != Site.State.DONE.ordinal()).count();
                if (active && queue > 1) {
                    int at = s.sites().indexOf(x);
                    button(Ui.RX0, Ui.ACTION_Y - 19, 86, 15, Component.translatable("realms_civilization.site.earlier"), UiButton.Kind.SECONDARY, () -> send(CivAction.Kind.MOVE_SITE, x.id(), -1, "")).active = at > 0;
                    button(Ui.RX0 + 90, Ui.ACTION_Y - 19, 86, 15, Component.translatable("realms_civilization.site.later"), UiButton.Kind.SECONDARY, () -> send(CivAction.Kind.MOVE_SITE, x.id(), 1, "")).active = at < queue - 1;
                }
                if (x.state() != Site.State.RAZING.ordinal()) {
                    button(Ui.RX0, Ui.ACTION_Y, 176, Ui.ACTION_H, Component.translatable(confirm ? "realms_civilization.site.raze_sure" : active ? "realms_civilization.site.cancel" : "realms_civilization.site.raze"),
                            UiButton.Kind.DANGER, () -> {
                                if (confirm) send(CivAction.Kind.RAZE, x.id(), 0, "");
                                confirm = !confirm;
                                rebuildWidgets();
                            });
                }
            }
            case CATALOG -> {
                Focus now = viewed(s);
                for (Focus f : Focus.values()) {
                    button(Ui.LX0 + f.ordinal() % 2 * 89, Ui.TOP + f.ordinal() / 2 * 17, 87, 15, Component.translatable(f.translationKey()), UiButton.Kind.SECONDARY, () -> {
                        viewed = f;
                        rebuildWidgets();
                    }).selected(f == now);
                }
                for (Blueprint.Kind k : Blueprint.Kind.values()) {
                    button(Ui.LX0, 116 + k.ordinal() * 17, 176, 15, Component.translatable(k.translationKey()), UiButton.Kind.SECONDARY, () -> {
                        kind = k;
                        rebuildWidgets();
                    }).selected(k == kind);
                }
                if (!own) return;
                if (now.ordinal() == s.focus()) primary(176, Component.translatable("realms_civilization.catalog.take"), () -> {
                    send(CivAction.Kind.TAKE_PLAN, null, 0, Blueprint.of(now, kind).id());
                    onClose();
                });
                else if (!s.focusLocked()) primary(176, Component.translatable("realms_civilization.catalog.choose"), () -> send(CivAction.Kind.FOCUS, null, now.ordinal(), ""));
            }
            case STORE -> {
                if (!own || place() != Place.STORE) return;
                CivSnapshot.StockLine g = good(s);
                for (int i = 0; i < TAKE.length; i++) {
                    int n = TAKE[i];
                    button(Ui.RX0 + i * 38, 64, 35, 15, Component.literal(Integer.toString(n)), UiButton.Kind.SECONDARY, () -> take(n)).active = g != null && (i == 0 || g.count() > TAKE[i - 1]);
                }
                button(Ui.RX0, 86, 176, 15, Component.translatable("realms_civilization.stock.put_all"), UiButton.Kind.SECONDARY, () -> send(CivAction.Kind.PUT_ALL, null, 0, ""));
            }
            default -> { }
        }
    }

    private void take(int n) {
        if (good != null) ClientPacketDistributor.sendToServer(new CivAction(menu.containerId, CivAction.Kind.TAKE.ordinal(), CivSnapshot.NONE, n, "", Optional.of(good)));
    }

    /** Odošle napísané meno (aj pre scenár snímok). */
    public void rename() {
        if (typed.isBlank()) return;
        send(CivAction.Kind.RENAME, null, 0, typed.strip());
        typed = "";
        rebuildWidgets();
    }

    private int listSize(CivSnapshot s) {
        return switch (current()) {
            case CITIZENS -> s.citizens().size();
            case HOME -> residents(s).size();
            case SITES -> s.sites().size();
            case STORE -> (s.stock().size() + COLS - 1) / COLS;
            case MOVES -> s.moves().size();
            default -> 0;
        };
    }

    private int page() { return current() == Tab.STORE ? GRID_ROWS : current() == Tab.MOVES ? 24 : ROWS; }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        CivSnapshot s = menu.snapshot();
        if (s != null && listSize(s) > page()) {
            scroll = Math.max(0, Math.min(listSize(s) - page(), scroll + (sy > 0 ? -1 : 1)));
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        CivSnapshot s = menu.snapshot();
        int x = (int) event.x() - leftPos, y = (int) event.y() - topPos - Ui.TOP;
        if (s != null && x >= Ui.LX0 && x < Ui.LX1 && y >= 0) {
            if (current() == Tab.STORE && y < GRID_ROWS * CELL) {
                if (!menu.getCarried().isEmpty()) {
                    send(CivAction.Kind.PUT_HELD, null, 0, "");
                    return true;
                }
                int i = (scroll + y / CELL) * COLS + (x - Ui.LX0) / CELL;
                if (i < s.stock().size() && (x - Ui.LX0) / CELL < COLS) {
                    good = s.stock().get(i).item();
                    if (event.hasShiftDown()) take(64);
                    rebuildWidgets();
                    return true;
                }
            }
            int row = scroll + y / ROW_H;
            if (y < ROWS * ROW_H && row < listSize(s)) {
                if (current() == Tab.CITIZENS) citizen = s.citizens().get(row).id();
                else if (current() == Tab.SITES) site = s.sites().get(row).id();
                else return super.mouseClicked(event, doubleClick);
                confirm = false;
                rebuildWidgets();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (getFocused() instanceof EditBox box && box.isFocused() && !event.isEscape()) {
            if (event.isConfirmation()) rename();
            else box.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    // ------------------------------------------------------------------ kreslenie

    private static String tr(String key, Object... args) { return I18n.get(key, args); }

    private static final int SOFT = Ui.INK_SOFT;

    private void row(GuiGraphicsExtractor g, String label, String value, int x0, int x1, int y, int color) {
        String v = Ui.fit(font, value, (x1 - x0) * 2 / 3);
        Ui.textRight(g, font, v, x1, y, color);
        Ui.text(g, font, tr(label), x0, y, x1 - x0 - Ui.width(font, v) - 6, SOFT);
    }

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        CivSnapshot s = menu.snapshot();
        if (s == null) return;
        Tab t = current();
        if (t == Tab.CITIZENS || t == Tab.SITES || t == Tab.HOME) {
            int n = listSize(s);
            for (int i = 0; i < ROWS && scroll + i < n; i++) {
                int y = Ui.TOP - 2 + i * ROW_H;
                boolean on = t == Tab.CITIZENS && s.citizens().get(scroll + i) == citizen(s) || t == Tab.SITES && s.sites().get(scroll + i) == site(s);
                if (on) g.fill(Ui.LX0 - 2, y, Ui.LX1 + 2, y + ROW_H, Ui.ROW_SELECTED);
                else if (i % 2 == 0) g.fill(Ui.LX0 - 2, y, Ui.LX1 + 2, y + ROW_H, 0x14704020);
            }
        }
        if (t == Tab.STORE) grid(g, s);
        if (t == Tab.CATALOG) picture(g, viewed(s), kind);
        if (t == Tab.SITES && site(s) != null) {
            CivSnapshot.SiteLine x = site(s);
            Blueprint b = Blueprint.get(x.plan());
            if (b != null) picture(g, b.focus(), b.kind());
        }
        if (t == Tab.HOME) for (CivSnapshot.SiteLine x : s.sites()) {
            Blueprint b = Blueprint.get(x.plan());
            if (x.id().equals(s.here()) && b != null) picture(g, b.focus(), b.kind());
        }
    }

    /** Skutočná snímka stavby z hry (textures/gui/stavby). */
    private void picture(GuiGraphicsExtractor g, Focus f, Blueprint.Kind k) {
        Identifier id = Identifier.fromNamespaceAndPath(RealmsCivilization.MODID, "textures/gui/stavby/" + f.key() + "_" + k.key() + ".png");
        g.fill(Ui.RX0 - 1, Ui.RTOP - 1, Ui.RX1 + 1, Ui.RTOP + 85, Ui.CARD_EDGE);
        g.blit(RenderPipelines.GUI_TEXTURED, id, Ui.RX0, Ui.RTOP, 0, 0, 176, 84, 352, 168, 352, 168);
    }

    private void grid(GuiGraphicsExtractor g, CivSnapshot s) {
        int over = -1;
        for (int i = 0; i < COLS * GRID_ROWS; i++) {
            int x = Ui.LX0 + 1 + i % COLS * CELL, y = Ui.TOP + i / COLS * CELL, at = scroll * COLS + i;
            Ui.slot(g, x, y);
            if (at >= s.stock().size()) continue;
            CivSnapshot.StockLine l = s.stock().get(at);
            if (l.item().equals(good)) g.fill(x, y, x + 16, y + 16, 0x80D9A92B);
            g.item(l.item().create(), x, y);
            if (mouseX() >= leftPos + x && mouseX() < leftPos + x + 16 && mouseY() >= topPos + y && mouseY() < topPos + y + 16) over = at;
        }
        hovered = over < 0 ? null : s.stock().get(over);
    }

    private CivSnapshot.@Nullable StockLine hovered;

    static String compact(long n) {
        return n < 1000 ? Long.toString(n) : n < 10_000 ? n / 1000 + "," + n % 1000 / 100 + "k" : n / 1000 + "k";
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        CivSnapshot s = menu.snapshot();
        if (s == null) {
            Ui.text(g, font, Component.translatable("realms_civilization.loading"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT);
            return;
        }
        switch (current()) {
            case OVERVIEW -> overview(g, s);
            case CITIZENS -> citizens(g, s);
            case SITES -> sites(g, s);
            case CATALOG -> catalog(g, s);
            case STORE -> store(g, s);
            case MOVES -> moves(g, s);
            case HOME -> home(g, s);
        }
        int n = listSize(s);
        if (n > page() && current() != Tab.STORE) {
            Ui.label(g, font, Component.translatable("realms_civilization.scroll", scroll + 1, Math.min(n, scroll + page()), n), Ui.LX0, 212, Ui.PAGE_W, SOFT);
        }
    }

    private void overview(GuiGraphicsExtractor g, CivSnapshot s) {
        CivSnapshot.Numbers n = s.numbers();
        int y = Ui.TOP, x0 = Ui.LX0, x1 = Ui.LX1, step = 14;
        row(g, "realms_civilization.stat.population", Integer.toString(n.population()), x0, x1, y, Ui.INK);
        row(g, "realms_civilization.stat.beds", tr("realms_civilization.stat.beds_value", n.beds(), Math.max(0, n.beds() - (n.population() - n.homeless()))), x0, x1, y += step, Ui.INK);
        row(g, "realms_civilization.stat.homeless", Integer.toString(n.homeless()), x0, x1, y += step, n.homeless() > 0 ? Ui.RED : Ui.INK);
        row(g, "realms_civilization.stat.food", n.foodDaysTenths() < 0 ? "0" : tr("realms_civilization.stat.food_value", n.foodDaysTenths() / 10, n.foodDaysTenths() % 10), x0, x1, y += step, n.foodDaysTenths() < 20 ? Ui.RED : Ui.INK);
        row(g, "realms_civilization.stat.warehouses", n.warehouses() == 0 ? tr("realms_civilization.stat.none") : tr("realms_civilization.stat.slots", percent(n.slotsUsed(), n.slotsTotal())), x0, x1, y += step, n.warehouses() == 0 ? Ui.RED : Ui.INK);
        row(g, "realms_civilization.stat.builders", Long.toString(s.citizens().stream().filter(c -> c.job() == Job.BUILDER.ordinal()).count()), x0, x1, y += step, Ui.INK);
        long done = s.sites().stream().filter(x -> x.state() == Site.State.DONE.ordinal()).count();
        row(g, "realms_civilization.stat.buildings", tr("realms_civilization.stat.buildings_value", done, s.sites().size() - done), x0, x1, y += step, Ui.INK);
        row(g, "realms_civilization.stat.focus", tr(Focus.values()[s.focus()].translationKey()), x0, x1, y += step, Ui.INK);
        row(g, "realms_civilization.stat.territory", tr("realms_civilization.stat.territory_value", s.radius() * 2 + 1, s.radius() * 2 + 1), x0, x1, y += step, Ui.INK);

        Ui.bold(g, font, Component.translatable("realms_civilization.migration.title"), Ui.RX0, Ui.RTOP, 176, Ui.INK);
        Migration.Status st = Migration.Status.values()[Math.floorMod(s.migration(), Migration.Status.values().length)];
        boolean good = st == Migration.Status.ARRIVES || st == Migration.Status.ALREADY_TODAY;
        Ui.wrap(g, font, Component.translatable(st.translationKey()), Ui.RX0, Ui.RTOP + 14, 176, good ? Ui.GREEN : Ui.RED, 2);
        Ui.bold(g, font, Component.translatable("realms_civilization.problems.title"), Ui.RX0, 90, 176, Ui.INK);
        int py = 104;
        if (s.problems().isEmpty()) Ui.text(g, font, Component.translatable("realms_civilization.problems.none"), Ui.RX0, py, 176, Ui.GREEN);
        for (CivSnapshot.ProblemLine p : s.problems()) {
            if (py > 176) break;
            Problem pr = Problem.values()[Math.floorMod(p.problem(), Problem.values().length)];
            py += Ui.wrap(g, font, Component.translatable(pr.translationKey(), p.value()), Ui.RX0, py, 176, Ui.INK, 2) + 3;
        }
    }

    private static String percent(long part, long whole) { return whole <= 0 ? "0 %" : Math.min(100, (part * 100 + whole - 1) / whole) + " %"; }

    private String state(CivSnapshot.CitizenLine c) {
        return tr("realms_civilization.state." + (c.hungry() ? "hungry" : c.sleeping() ? "sleeping" : !c.site().equals(CivSnapshot.NONE) ? "building" : c.home().isEmpty() ? "homeless" : "ok"));
    }

    private void people(GuiGraphicsExtractor g, List<CivSnapshot.CitizenLine> list) {
        for (int i = 0; i < ROWS && scroll + i < list.size(); i++) {
            CivSnapshot.CitizenLine c = list.get(scroll + i);
            String st = state(c);
            int y = Ui.TOP + 1 + i * ROW_H;
            Ui.textRight(g, font, st, Ui.LX1, y, c.hungry() || c.home().isEmpty() ? Ui.RED : SOFT);
            Ui.text(g, font, c.name(), Ui.LX0, y, Ui.PAGE_W - Ui.width(font, st) - 6, Ui.INK);
        }
    }

    private void citizens(GuiGraphicsExtractor g, CivSnapshot s) {
        people(g, s.citizens());
        CivSnapshot.CitizenLine c = citizen(s);
        if (c == null) return;
        Ui.title(g, font, Component.literal(c.name()), Ui.RX0, Ui.RTOP, 176, Ui.INK);
        int y = Ui.RTOP + 22, x0 = Ui.RX0, x1 = Ui.RX1;
        row(g, "realms_civilization.citizen.age", tr("realms_civilization.citizen.years", c.age()), x0, x1, y, Ui.INK);
        row(g, "realms_civilization.citizen.role", tr(Role.values()[c.role()].translationKey(c.female())), x0, x1, y += 14, Ui.INK);
        row(g, "realms_civilization.citizen.job", tr(Job.values()[c.job()].translationKey(c.female())), x0, x1, y += 14, Ui.INK);
        row(g, "realms_civilization.citizen.lives", c.home().isEmpty() ? tr("realms_civilization.citizen.no_home") : c.home().equals("own") ? tr("realms_civilization.citizen.own_home") : tr("realms_civilization.building." + c.home()),
                x0, x1, y += 14, c.home().isEmpty() ? Ui.RED : Ui.INK);
        row(g, "realms_civilization.citizen.state", state(c), x0, x1, y += 14, c.hungry() ? Ui.RED : Ui.INK);
        for (CivSnapshot.SiteLine x : s.sites()) if (x.id().equals(c.site())) row(g, "realms_civilization.citizen.works_on", planName(x), x0, x1, y += 14, Ui.INK);
        if (s.owner()) Ui.label(g, font, Component.translatable("realms_civilization.citizen.assign"), x0, Ui.ACTION_Y - 12, 176, SOFT);
    }

    private static String planName(CivSnapshot.SiteLine x) {
        Blueprint b = Blueprint.get(x.plan());
        return b == null ? x.plan() : tr(b.kind().translationKey());
    }

    private void sites(GuiGraphicsExtractor g, CivSnapshot s) {
        if (s.sites().isEmpty()) {
            Ui.wrap(g, font, Component.translatable("realms_civilization.sites.empty"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT, 5);
            return;
        }
        for (int i = 0; i < ROWS && scroll + i < s.sites().size(); i++) {
            CivSnapshot.SiteLine x = s.sites().get(scroll + i);
            boolean done = x.state() == Site.State.DONE.ordinal();
            String v = done ? tr("realms_civilization.site.done") : x.percent() + " %";
            int y = Ui.TOP + 1 + i * ROW_H;
            Ui.textRight(g, font, v, Ui.LX1, y, done ? Ui.GREEN : Ui.INK);
            Ui.text(g, font, planName(x), Ui.LX0, y, Ui.PAGE_W - Ui.width(font, v) - 6, Ui.INK);
        }
        CivSnapshot.SiteLine x = site(s);
        int y = Ui.RTOP + 90;
        Ui.bold(g, font, Component.literal(planName(x)), Ui.RX0, y, 120, Ui.INK);
        Ui.textRight(g, font, x.at().getX() + ", " + x.at().getZ(), Ui.RX1, y, SOFT);
        if (x.state() == Site.State.DONE.ordinal()) {
            Blueprint b = Blueprint.get(x.plan());
            long live = s.citizens().stream().filter(c -> c.homeSite().equals(x.id())).count();
            if (b != null && b.beds() > 0) row(g, "realms_civilization.stat.population", tr("realms_civilization.site.lives", live, b.beds()), Ui.RX0, Ui.RX1, y + 14, Ui.INK);
            return;
        }
        boolean razing = x.state() == Site.State.RAZING.ordinal();
        Site.Status st = Site.Status.values()[x.status()];
        String text = razing && st == Site.Status.WORKING ? tr("realms_civilization.site.razing") : tr(st.translationKey());
        boolean stuck = st == Site.Status.WAITING_MATERIAL || st == Site.Status.NO_BUILDER || st == Site.Status.BLOCKED;
        Ui.text(g, font, text + (x.crew() > 0 ? " · " + tr("realms_civilization.site.crew", x.crew()) : ""), Ui.RX0, y + 12, 176, stuck ? Ui.RED : Ui.GREEN);
        Ui.bar(g, Ui.RX0, y + 25, 176, 7, x.percent() / 100.0, Ui.GREEN);
        materials(g, x.need(), s.materials(), y + 36);
    }

    /** Suroviny v dvoch stĺpcoch: koľko treba a koľko je v sklade. */
    private void materials(GuiGraphicsExtractor g, List<Integer> need, List<Integer> have, int y) {
        int n = 0;
        for (Material m : Material.values()) {
            int want = need.get(m.ordinal()), got = have.get(m.ordinal());
            if (want <= 0) continue;
            int x = Ui.RX0 + n % 2 * 90, at = y + n / 2 * 12;
            g.pose().pushMatrix();
            g.pose().translate(x, at - 2);
            g.pose().scale(0.7F, 0.7F);
            g.item(new ItemStack(m.item()), 0, 0);
            g.pose().popMatrix();
            Ui.textRight(g, font, compact(want), x + 84, at, got >= want ? Ui.GREEN : Ui.RED);
            Ui.text(g, font, tr(m.translationKey()), x + 14, at, 44, Ui.INK);
            n++;
        }
    }

    private void catalog(GuiGraphicsExtractor g, CivSnapshot s) {
        Focus f = viewed(s);
        Blueprint b = Blueprint.of(f, kind);
        int y = Ui.RTOP + 89;
        String size = tr("realms_civilization.catalog.size", b.width(), b.depth()) + (b.beds() > 0 ? " · " + tr("realms_civilization.catalog.beds", b.beds()) : "");
        Ui.text(g, font, size, Ui.RX0, y, 176, SOFT);
        Ui.wrap(g, font, Component.translatable("realms_civilization.about." + kind.key()), Ui.RX0, y + 12, 176, Ui.INK, 2);
        List<Integer> need = new ArrayList<>();
        for (Material m : Material.values()) need.add(Material.pieces(b.materials().getOrDefault(m, 0)));
        materials(g, need, s.materials(), y + 36);
        if (f.ordinal() != s.focus() && s.focusLocked()) {
            Ui.wrap(g, font, Component.translatable("realms_civilization.catalog.locked", tr(Focus.values()[s.focus()].translationKey())), Ui.RX0, Ui.ACTION_Y - 4, 176, SOFT, 2);
        }
    }

    private void store(GuiGraphicsExtractor g, CivSnapshot s) {
        CivSnapshot.Numbers n = s.numbers();
        for (int i = 0; i < COLS * GRID_ROWS; i++) {
            int at = scroll * COLS + i;
            if (at >= s.stock().size()) break;
            long many = s.stock().get(at).count();
            String c = many < 1000 ? Long.toString(many) : many / 1000 + "k";
            Ui.labelRight(g, font, c, Ui.LX0 + 18 + i % COLS * CELL + 1, Ui.TOP + 10 + i / COLS * CELL, 0xFF000000);
            Ui.labelRight(g, font, c, Ui.LX0 + 18 + i % COLS * CELL, Ui.TOP + 9 + i / COLS * CELL, 0xFFFFFFFF);
        }
        int y = Ui.TOP + GRID_ROWS * CELL + 3;
        if (n.warehouses() == 0) Ui.wrap(g, font, Component.translatable("realms_civilization.problem.no_warehouse"), Ui.LX0, y, Ui.PAGE_W, Ui.RED, 2);
        else {
            Ui.text(g, font, tr("realms_civilization.stock.space", percent(n.slotsUsed(), n.slotsTotal()), n.slotsUsed(), n.slotsTotal()), Ui.LX0, y, Ui.PAGE_W, n.slotsUsed() >= n.slotsTotal() ? Ui.RED : SOFT);
            Ui.bar(g, Ui.LX0, y + 13, Ui.PAGE_W, 6, n.slotsTotal() == 0 ? 0 : (double) n.slotsUsed() / n.slotsTotal(), n.slotsUsed() >= n.slotsTotal() ? Ui.RED : Ui.GREEN);
        }
        if (place() == Place.STORE) {
            CivSnapshot.StockLine l = good(s);
            if (l == null) Ui.wrap(g, font, Component.translatable("realms_civilization.stock.help"), Ui.RX0, Ui.RTOP, 176, SOFT, 3);
            else {
                g.item(l.item().create(), Ui.RX0, Ui.RTOP);
                Ui.bold(g, font, l.item().create().getHoverName(), Ui.RX0 + 21, Ui.RTOP - 1, 155, Ui.INK);
                Ui.text(g, font, tr("realms_civilization.stock.count", l.count()), Ui.RX0 + 21, Ui.RTOP + 10, 155, SOFT);
                Ui.label(g, font, Component.translatable("realms_civilization.stock.take"), Ui.RX0, 53, 176, SOFT);
            }
        } else {
            Ui.bold(g, font, Component.translatable("realms_civilization.stock.moves"), Ui.RX0, Ui.RTOP, 176, Ui.INK);
            for (int i = 0; i < Math.min(14, s.moves().size()); i++) move(g, s.moves().get(i), Ui.RX0, Ui.RX1, Ui.RTOP + 15 + i * 13);
        }
        if (hovered != null && menu.getCarried().isEmpty()) g.setTooltipForNextFrame(font, hovered.item().create(), mouseX(), mouseY());
    }

    private void move(GuiGraphicsExtractor g, CivSnapshot.MoveLine m, int x0, int x1, int y) {
        String v = (m.count() > 0 ? "+" : "−") + compact(Math.abs(m.count()));
        String why = tr(Stock.Reason.values()[m.reason()].translationKey());
        Ui.textRight(g, font, v, x1, y, m.count() > 0 ? Ui.GREEN : Ui.RED);
        Ui.text(g, font, tr("realms_civilization.stock.move", m.day(), m.item().create().getHoverName().getString(), why), x0, y, x1 - x0 - Ui.width(font, v) - 5, Ui.INK);
    }

    private void moves(GuiGraphicsExtractor g, CivSnapshot s) {
        if (s.moves().isEmpty()) Ui.text(g, font, Component.translatable("realms_civilization.stock.no_moves"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT);
        for (int i = 0; i < 24 && scroll + i < s.moves().size(); i++) {
            boolean left = i < 11;
            move(g, s.moves().get(scroll + i), left ? Ui.LX0 : Ui.RX0, left ? Ui.LX1 : Ui.RX1, left ? Ui.TOP + i * 14 : Ui.RTOP + (i - 11) * 14);
        }
    }

    private List<CivSnapshot.CitizenLine> residents(CivSnapshot s) {
        return s.here().equals(CivSnapshot.NONE) ? List.of() : s.citizens().stream().filter(c -> c.homeSite().equals(s.here())).toList();
    }

    private void home(GuiGraphicsExtractor g, CivSnapshot s) {
        List<CivSnapshot.CitizenLine> live = residents(s);
        people(g, live);
        CivSnapshot.SiteLine here = s.sites().stream().filter(x -> x.id().equals(s.here())).findFirst().orElse(null);
        if (here == null) {
            Ui.wrap(g, font, Component.translatable("realms_civilization.home.no_building"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT, 5);
            return;
        }
        if (live.isEmpty()) Ui.wrap(g, font, Component.translatable("realms_civilization.home.empty"), Ui.LX0, Ui.TOP, Ui.PAGE_W, SOFT, 4);
        Blueprint b = Blueprint.get(here.plan());
        if (b == null) return;
        int y = Ui.RTOP + 90;
        Ui.title(g, font, Component.translatable(b.kind().translationKey()), Ui.RX0, y, 176, Ui.INK);
        row(g, "realms_civilization.stat.beds", tr("realms_civilization.site.lives", live.size(), b.beds()), Ui.RX0, Ui.RX1, y + 20, Ui.INK);
        row(g, "realms_civilization.stat.focus", tr(b.focus().translationKey()), Ui.RX0, Ui.RX1, y + 34, Ui.INK);
    }
}
