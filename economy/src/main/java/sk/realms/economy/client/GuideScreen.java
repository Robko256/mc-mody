package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.guide.Guide;
import sk.realms.economy.menu.GuideMenu;
import sk.realms.economy.net.GuideSnapshot;

/** Sprievodca REALMS: vľavo kroky kapitoly s odškrtnutím, vpravo ako na to. Záložka = kapitola, kapitoly pridávajú aj ďalšie mody. */
public class GuideScreen extends LedgerScreen<GuideMenu> {
    private static final int ROW = 15;
    /** Zvolený krok v každej kapitole; −1 = prvý nesplnený. */
    private final int[] picked = new int[Ui.MAX_TABS];
    private boolean opened;
    /** Kapitola, na ktorej sa má kniha otvoriť (nastaví zápisník); prázdne = prvá s nesplneným krokom. */
    static String openAt = "";

    public GuideScreen(GuideMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, "guide");
        java.util.Arrays.fill(picked, -1);
    }

    @Override protected Skin skin() { return Skin.REGISTER; }
    @Override protected boolean loaded() { return menu.view() != null; }
    @Override protected long balance() { return menu.view() == null ? 0 : menu.view().balance(); }
    @Override protected Status message() { return null; }
    @Override protected void widgets(int tab) { }
    @Override protected Component subtitle() { return tr("title"); }

    @Override
    protected Component heading() {
        GuideSnapshot v = menu.view();
        return v == null || tab() >= v.chapters().size() ? tr("title") : Component.translatable(v.chapters().get(tab()).key());
    }

    @Override
    protected List<Component> tabs() {
        GuideSnapshot v = menu.view();
        if (v == null || v.chapters().isEmpty()) return List.of(tr("title"));
        List<Component> out = new ArrayList<>();
        for (GuideSnapshot.Chapter c : v.chapters().subList(0, Math.min(Ui.MAX_TABS, v.chapters().size()))) out.add(Component.translatable(c.key() + ".tab"));
        return out;
    }

    /** Kniha sa otvorí na kapitole, kde hráč práve je: prvá s nesplneným krokom. */
    @Override
    protected void containerTick() {
        super.containerTick();
        GuideSnapshot v = menu.view();
        if (opened || v == null) return;
        opened = true;
        int at = 0;
        String want = openAt;
        openAt = "";
        for (int i = 0; i < Math.min(Ui.MAX_TABS, v.chapters().size()); i++) {
            if (want.isEmpty() ? v.chapters().get(i).steps().stream().anyMatch(s -> s.state() == Guide.TODO) : v.chapters().get(i).key().equals(want)) {
                at = i;
                break;
            }
        }
        reopen(at);
    }

    private static int first(GuideSnapshot.Chapter c) {
        for (int i = 0; i < c.steps().size(); i++) if (c.steps().get(i).state() == Guide.TODO) return i;
        return 0;
    }

    @Override
    protected void drawLoaded(GuiGraphicsExtractor g, int tab) {
        GuideSnapshot v = menu.view();
        if (tab >= v.chapters().size()) return;
        GuideSnapshot.Chapter c = v.chapters().get(tab);
        int on = picked[tab] < 0 || picked[tab] >= c.steps().size() ? first(c) : picked[tab];
        long done = c.steps().stream().filter(s -> s.state() == Guide.DONE).count(), all = c.steps().stream().filter(s -> s.state() != Guide.INFO).count();
        if (all > 0) Ui.textRight(g, font, tr("progress", done, all).getString(), LX1, Ui.SUB_Y, done == all ? Ui.GREEN : Ui.INK_SOFT);
        for (int i = 0; i < c.steps().size() && i < 10; i++) {
            GuideSnapshot.Step s = c.steps().get(i);
            int y = Ui.TOP + 2 + i * ROW, at = i;
            row(g, LX0 - 2, y - 3, PW + 4, ROW - 1, i == on, () -> pick(() -> picked[tab] = at));
            mark(g, LX0 + 4, y, s.state());
            Ui.text(g, font, Component.translatable(c.key() + "." + s.key()), LX0 + 18, y, PW - 20, s.state() == Guide.DONE ? Ui.INK_SOFT : Ui.INK);
        }
        GuideSnapshot.Step s = c.steps().get(on);
        String key = c.key() + "." + s.key();
        label(g, tr(s.state() == Guide.DONE ? "state.done" : s.state() == Guide.TODO ? "state.todo" : "state.info"), RX0, Ui.RTOP);
        Ui.title(g, font, Component.translatable(key), RX0, 33, PW, Ui.INK);
        int y = 54 + Ui.wrap(g, font, Component.translatable(key + ".text"), RX0, 54, PW, Ui.INK, 12) + 6;
        if (I18n.exists(key + ".where")) {
            Ui.rule(g, RX0, RX1, y);
            Ui.wrap(g, font, Component.translatable(key + ".where"), RX0, y + 5, PW, Ui.STAMP, 3);
        }
        Ui.text(g, font, tr("hint"), LX0, 212, PW, Ui.INK_SOFT);
    }

    /** Štvorček kroku: prázdny, odškrtnutý, alebo bodka pri rade bez úlohy. */
    private static void mark(GuiGraphicsExtractor g, int x, int y, int state) {
        if (state == Guide.INFO) {
            g.fill(x + 2, y + 2, x + 6, y + 6, Ui.INK_SOFT);
            return;
        }
        g.fill(x, y - 1, x + 9, y + 8, state == Guide.DONE ? Ui.GREEN : Ui.INK_SOFT);
        g.fill(x + 1, y, x + 8, y + 7, state == Guide.DONE ? Ui.GREEN_CHIP : Ui.PAPER_HI);
        if (state == Guide.DONE) {
            g.fill(x + 2, y + 3, x + 4, y + 5, Ui.GREEN);
            g.fill(x + 3, y + 4, x + 5, y + 6, Ui.GREEN);
            g.fill(x + 4, y + 2, x + 6, y + 5, Ui.GREEN);
            g.fill(x + 5, y + 1, x + 7, y + 3, Ui.GREEN);
        }
    }
}
