package sk.realms.economy.client;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.commerce.DirectorBook.Goal;
import sk.realms.economy.commerce.DirectorBook.Wish;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.menu.CommerceMenu;
import sk.realms.economy.net.CommerceRequest;
import sk.realms.economy.net.CommerceSnapshot.Realm;
import sk.realms.economy.net.CommerceSnapshot.View;

/** Všetky podniky na jednom okne: čo za týždeň nechali, kto ich vedie a čo chce. Dole sa zvolenému podniku dá riaditeľ a cieľ. */
public class EmpireScreen extends WideScreen {
    private static final int GOLD = 0xFFFFCB5C, PINK = 0xFFFF8A80, ROWS = 5, FOOT = 50, GAP = 4;
    private static final String[] GOAL_ICONS = {"coins", "star", "swords"};
    private String on = "";
    private int first;

    public EmpireScreen(CommerceMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "empire"); }

    @Override protected int wide() { return 600; }

    /** Zvolí podnik (aj pre snímky). */
    public void choose(int i) { if (i < view().empire.size()) on = view().empire.get(i).id(); }

    public void direct(int goal) { send(CommerceRequest.DIRECT, on, goal, 0, 0); }

    private @Nullable Realm picked(View v) {
        for (Realm r : v.empire) if (r.id().equals(on)) return r;
        return v.empire.isEmpty() ? null : v.empire.getFirst();
    }

    @Override
    protected void wide(View v) {
        if (v.empire.isEmpty()) main = button(x0, top + 30, 140, 18, tr("first"), UiButton.Kind.PRIMARY, () -> HubScreen.send(sk.realms.economy.world.HubService.Target.OPEN, ""));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (loaded() && dy != 0) first = Math.max(0, Math.min(view().empire.size() - ROWS, first - (int) Math.signum(dy)));
        return super.mouseScrolled(x, y, dx, dy);
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        long all = v.empire.stream().mapToLong(Realm::week).sum();
        header(g, tr("title").getString(), tr("week").getString(), v.empire.isEmpty() ? "" : signed(Math.round(all * grown(0, 900))), all < 0 ? PINK : GOLD);
        if (v.empire.isEmpty()) {
            Ui.wrap(g, font, tr("none"), x0, top + 6, x1 - x0, Ui.INK_SOFT, 2);
            return;
        }
        first = Math.max(0, Math.min(first, v.empire.size() - ROWS));
        int n = Math.min(ROWS, v.empire.size()), h = Math.min(44, (bottom - FOOT - 8 - top - (n - 1) * GAP) / n), y = top + 2;
        long max = 1;
        for (Realm r : v.empire) max = Math.max(max, Math.abs(r.week()));
        Realm sel = picked(v);
        for (int i = 0; i < n; i++) {
            row(g, v.empire.get(first + i), i, y, h, max, sel);
            y += h + GAP;
        }
        if (v.empire.size() > ROWS) {
            // Koľko podnikov je mimo okna.
            int track = n * (h + GAP) - GAP, bar = track * ROWS / v.empire.size();
            g.fill(x1 + 4, top + 2, x1 + 6, top + 2 + track, CARD);
            g.fill(x1 + 4, top + 2 + (track - bar) * first / (v.empire.size() - ROWS), x1 + 6, top + 2 + (track - bar) * first / (v.empire.size() - ROWS) + bar, SOFT);
        }
        foot(g, sel);
    }

    private void row(GuiGraphicsExtractor g, Realm r, int i, int y, int h, long max, Realm sel) {
        int w = x1 - x0, slide = (int) ((1 - grown(i * 70, 420)) * 30), x = x0 + slide, pw = h * 11 / 5;
        CompanyType type = CompanyType.valueOf(r.type());
        boolean open = zone(x, y, pw, h, loud(() -> send(CommerceRequest.GO, r.id(), 0, 0, 0)));
        boolean hot = zone(x + pw, y, w - pw - slide, h, loud(() -> on = r.id())), mine = r == sel;
        g.fill(x, y, x1, y + h, mine || hot ? HOT : CARD);
        pic(g, Trades.house(type), x, y, pw, h);
        if (open) {
            g.fill(x, y, x + pw, y + h, 0x90000000);
            Ui.snug(g, font, tr("open").getString(), x + pw / 2, y + h / 2 - 4, pw - 4, Ui.INK, Ui.BOLD);
        }
        if (mine) g.fill(x1 - 2, y, x1, y + h, skin().accent());
        int nx = x + pw + 9, right = x1 - w * 24 / 100, bx = x0 + w * 40 / 100, vx = right - 12, cy = y + h / 2;
        Ui.tight(g, font, r.name(), nx, cy - 4, bx - nx - 8, Ui.INK, Ui.BOLD);
        int tone = r.week() < 0 ? PINK : GOLD, room = vx - 58 - bx;
        g.fill(bx, cy - 6, bx + Math.max(2, (int) (room * Math.abs(r.week()) / max * grown(150 + i * 90, 700))), cy + 6, tone);
        Ui.boldRight(g, font, signed(Math.round(r.week() * grown(150 + i * 90, 700))), vx, cy - 4, r.week() < 0 ? PINK : Ui.INK);
        Ui.tight(g, font, r.director().isEmpty() ? tr("led.you").getString() : tr("led", r.director()).getString(), right, cy - 11, x1 - right - 5, Ui.INK_SOFT, Ui.BODY);
        Ui.tight(g, font, state(r).getString(), right, cy + 1, x1 - right - 5, !r.trouble().isEmpty() ? PINK : r.wish() > 0 ? GOLD : Ui.INK, Ui.BOLD);
    }

    private Component state(Realm r) {
        if (!r.trouble().isEmpty()) return tr("trouble." + r.trouble());
        return r.wish() > 0 ? wish(r) : tr("runs");
    }

    private Component wish(Realm r) { return tr("wish." + Wish.values()[r.wish()].name().toLowerCase(Locale.ROOT)); }

    /** Tri karty pre zvolený podnik: riaditeľ, jeho cieľ a čo potrebuje. */
    private void foot(GuiGraphicsExtractor g, Realm r) {
        int w = (x1 - x0 - 2 * GAP) / 3, y = bottom - FOOT;
        boolean led = !r.director().isEmpty();
        int x = x0;
        boolean hot = card(g, x, y, w, FOOT, !led, () -> send(CommerceRequest.DIRECT, r.id(), led ? 0 : 1, 0, 0));
        int ink = led ? Ui.INK : Ui.OUTLINE, soft = led ? Ui.INK_SOFT : 0xFF4A4D55;
        pic(g, HubPages.icon("people"), x + 7, y + 13, 22, 22);
        Ui.tight(g, font, led ? r.director() : tr("give").getString(), x + 36, y + 12, w - 42, ink, Ui.BOLD);
        Ui.wrap(g, font, tr(led ? hot ? "fire" : "cut" : "give.text"), x + 36, y + 24, w - 42, led && hot ? PINK : soft, 2);
        x += w + GAP;
        int part = (w - 2 * GAP) / 3;
        for (Goal goal : Goal.values()) {
            int gx = x + goal.ordinal() * (part + GAP);
            boolean own = led && r.goal() == goal.ordinal();
            boolean over = card(g, gx, y, part, FOOT, own, own ? null : () -> send(CommerceRequest.DIRECT, r.id(), goal.ordinal() + 1, 0, 0));
            pic(g, HubPages.icon(GOAL_ICONS[goal.ordinal()]), gx + (part - 18) / 2, y + (over ? 6 : 8), 18, 18);
            Ui.snug(g, font, tr("goal." + goal.name().toLowerCase(Locale.ROOT)).getString(), gx + part / 2, y + 34, part - 4, own ? Ui.OUTLINE : Ui.INK, Ui.BOLD);
        }
        x += w + GAP;
        boolean asks = r.wish() > 0;
        card(g, x, y, w, FOOT, false, asks ? () -> send(CommerceRequest.GRANT, r.id(), 0, 0, 0) : null);
        pic(g, HubPages.icon("bell"), x + 7, y + 13, 22, 22);
        Ui.tight(g, font, (asks ? wish(r) : r.trouble().isEmpty() ? tr("calm") : tr("trouble." + r.trouble())).getString(), x + 36, y + 12, w - 42, asks ? GOLD : r.trouble().isEmpty() ? Ui.INK : PINK, Ui.BOLD);
        Component more = asks ? r.cost() > 0 ? tr("allow.cost", money(r.cost())) : tr("allow") : r.trouble().isEmpty() ? tr(led ? "calm.text" : "calm.you") : tr("trouble." + r.trouble() + ".do");
        Ui.wrap(g, font, more, x + 36, y + 24, w - 42, asks ? Ui.INK : Ui.INK_SOFT, 2);
    }
}
