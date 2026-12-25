package sk.realms.economy.client;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.Parts;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.commerce.Advisor;
import sk.realms.economy.world.PowerText;

/** Môj podnik: zisk, z čoho je, kam firma smeruje, a rady. Rovnaké v cisárskej pečati aj v hlavnom menu (docs/economy/53). */
final class DeskPanel {
    private final LedgerScreen<?> screen;
    private final Font font;
    private final int accent;

    DeskPanel(LedgerScreen<?> screen, Font font, int accent) {
        this.screen = screen;
        this.font = font;
        this.accent = accent;
    }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_economy.seal." + key, args); }

    private void line(GuiGraphicsExtractor g, Component a, String b, int x, int w, int y, int ca, int cb) {
        Ui.text(g, font, a, x, y, w - Ui.width(font, b, Ui.BOLD) - 5, ca);
        Ui.boldRight(g, font, b, x + w, y, cb);
    }

    /** {@code title} je nad ziskom; {@code change} dostane predponu čísla („name|“, „company|“), ktoré sa dá zmeniť pečaťou; null = čísla sa len ukážu. */
    void summary(GuiGraphicsExtractor g, Advisor.Report r, Component title, int x, int top, int w, @Nullable Consumer<String> change) {
        boolean shop = r.name() >= 0;
        Ui.text(g, font, title, x, top, w, Ui.INK_SOFT);
        Ui.big(g, font, r.profits().isEmpty() ? "–" : LedgerScreen.signed(r.profit()), x, top + 13, w, Parts.tone(r.profit()));
        if (r.profits().size() > 1) Parts.line(g, r.profits(), x, top + 38, x + w, top + 64, Parts.tone(r.profit()));
        else Ui.text(g, font, tr("desk.first"), x, top + 44, w, Ui.INK_SOFT);
        int y = top + 74;
        line(g, tr(shop ? "desk.revenue" : "desk.revenue.week"), LedgerScreen.money(r.revenue()), x, w, y, Ui.INK, Ui.INK);
        if (shop) line(g, tr("desk.goods"), LedgerScreen.minus(r.goods()), x, w, y += 12, Ui.INK_SOFT, Ui.INK_SOFT);
        line(g, tr("desk.wages"), LedgerScreen.minus(r.wages()), x, w, y += 12, Ui.INK_SOFT, Ui.INK_SOFT);
        line(g, tr("desk.running"), LedgerScreen.minus(r.running()), x, w, y += 12, Ui.INK_SOFT, Ui.INK_SOFT);
        Ui.rule(g, x, x + w, y += 14);
        y += 5;
        if (shop) {
            number(g, tr("desk.name", LedgerScreen.percent(r.rivals() * 100L)), LedgerScreen.percent(r.name() * 100L), x, w, y, "name|", change);
            y += 12;
        }
        number(g, tr("desk.balance"), LedgerScreen.money(r.balance()), x, w, y, "company|", change);
        Ui.rule(g, x, x + w, y += 14);
        // Cesta: kde firma je a čo ešte chýba k ďalšiemu stupňu.
        Ui.bold(g, font, tr("stage", r.stage().ordinal() + 1, tr("stage." + r.stage().name().toLowerCase(Locale.ROOT))), x, y += 5, w, Ui.INK);
        y += 13;
        for (Advisor.Goal goal : r.goals()) {
            String unit = goal.key().endsWith("days") ? "days" : goal.key().equals("places") ? "count" : "percent";
            line(g, tr("goal." + goal.key()), tr("goal.of." + unit, goal.now(), goal.goal()).getString(), x, w, y, Ui.INK_SOFT, goal.done() ? Ui.GREEN : Ui.INK);
            Parts.bar(g, x, x + w, y + 12, goal.goal() == 0 ? 1 : goal.now() / (double) goal.goal(), goal.done() ? Ui.GREEN : Ui.INK);
            y += 19;
        }
    }

    /** Riadok s číslom, ktoré sa dá pečaťou zmeniť; šípka hovorí, že sa naň kliká. */
    private void number(GuiGraphicsExtractor g, Component a, String b, int x, int w, int y, String id, @Nullable Consumer<String> change) {
        if (change == null) {
            line(g, a, b, x, w, y, Ui.INK_SOFT, Ui.INK);
            return;
        }
        line(g, a, b, x, w - 8, y, Ui.INK_SOFT, Ui.INK);
        Ui.textRight(g, font, "›", x + w, y, accent);
        screen.row(g, x - 3, y - 2, w + 6, 13, false, () -> change.accept(id));
    }

    private static Component text(Advisor.Tip t, String part) { return Component.translatable("realms_economy.advice." + t.key() + part, t.args().stream().map(PowerText::word).toArray()); }

    /** Čo spraví tlačidlo pod radami. */
    static Component action(Advisor.Tip t) {
        return t.go() == Advisor.Go.NONE ? tr("desk.self") : Component.translatable("realms_economy.advice." + t.key().split("\\.")[0] + ".do", t.args().stream().map(PowerText::word).toArray());
    }

    /** Rady pod sebou; dôvod majú prvé dve a vybraná. Vráti skutočný posun zoznamu. */
    int tips(GuiGraphicsExtractor g, List<Advisor.Tip> tips, int x, int top, int w, int bottom, int on, int scroll, IntConsumer pick) {
        if (tips.isEmpty()) {
            Ui.wrap(g, font, tr("desk.fine"), x, top, w, Ui.INK, 5);
            return 0;
        }
        int y = top, from = Math.min(scroll, Math.max(0, tips.size() - 3));
        for (int i = from; i < tips.size(); i++) {
            Advisor.Tip t = tips.get(i);
            Component title = text(t, ""), why = text(t, ".why");
            boolean open = i == on || i < from + 2;
            int h = Math.min(2, lines(title, w, Ui.BOLD)) * 11 + (open ? Math.min(3, lines(why, w, Ui.BODY)) * 11 : 0) + (t.gain() > 0 ? 11 : 0);
            if (y + h > bottom) break;
            int at = i;
            screen.row(g, x - 8, y - 4, w + 10, h + 6, false, () -> pick.accept(at));
            if (i == on) g.fill(x - 8, y - 1, x - 6, y - 1 + h, accent);
            y += bold(g, font, title, x, y, w, Ui.INK);
            if (open) y += Ui.wrap(g, font, why, x, y, w, Ui.INK_SOFT, 3);
            if (t.gain() > 0) {
                Ui.text(g, font, tr("desk.gain", LedgerScreen.money(t.gain())), x, y, w, Ui.GREEN);
                y += 11;
            }
            Ui.rule(g, x, x + w, y + 3);
            y += 9;
        }
        return from;
    }

    private int lines(Component c, int w, FontDescription f) { return font.split(Ui.in(f, c), w).size(); }

    /** Nadpis najviac v dvoch riadkoch; vráti výšku. */
    static int bold(GuiGraphicsExtractor g, Font font, Component c, int x, int y, int w, int color) {
        var l = font.split(Ui.in(Ui.BOLD, c), w);
        for (int i = 0; i < Math.min(2, l.size()); i++) g.text(font, l.get(i), x, y + i * 11, color, false);
        return Math.min(2, l.size()) * 11;
    }
}
