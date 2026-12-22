package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.CapitalMenu;
import sk.realms.economy.net.CapitalRequest;
import sk.realms.economy.net.CapitalSnapshot.Mine;
import sk.realms.economy.net.CapitalSnapshot.View;

/** Stránky o mojich firmách, ktoré má služba auditu aj audítor: známka firmy a stopy po podvodoch. */
abstract class AuditPages extends CapitalScreen {
    private int firm, page;
    /** Ktorý krok čaká na potvrdenie: 0 zakryť, 1 priznať, 2 skrášliť. */
    private int sure = -1;

    AuditPages(CapitalMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    public void pickFirm(int i) { pick(() -> firm = i); }

    private void ask(int what, Runnable action) {
        if (confirm && sure == what) {
            action.run();
            return;
        }
        confirm = true;
        sure = what;
        rebuildWidgets();
    }

    /** Prvé kliknutie na „Skrášliť výkazy“ ukáže, čo tým hráč riskuje. */
    private boolean asked(int what) { return confirm && sure == what; }

    private void firms(GuiGraphicsExtractor g, View v) {
        label(g, cap("audit.firms"), LX0, Ui.TOP);
        if (v.companies.isEmpty()) wrap(g, cap("audit.no_firm"), LX0, 65, Ui.INK_SOFT, 4);
        int p = pager(g, page, v.companies.size(), 4, 170, n -> page = n);
        for (int i = 0; i < 4 && p * 4 + i < v.companies.size(); i++) {
            Mine m = v.companies.get(p * 4 + i);
            int at = p * 4 + i;
            two(g, 65 + i * 26, m.name(), m.grade() < 0 ? cap("audit.unknown").getString() : cap("audit.until", in(m.until() - v.day)).getString(), m.grade() < 0 ? "?" : grade(m.grade()), "",
                    LenderScreen.gradeColor(m.grade()), Ui.INK_SOFT, at == Math.min(firm, v.companies.size() - 1), () -> pick(() -> firm = at));
        }
        Ui.rule(g, LX0, LX1, 184);
    }

    // ---------------------------------------------------------------- známka

    protected void gradeWidgets(View v) {
        Mine m = at(v.companies, firm);
        if (m == null) return;
        boolean soon = m.grade() >= 0 && m.until() - v.day > v.auditDays - 7;
        main = primary(86, cap("audit.order", money(v.auditFee)), () -> send(CapitalRequest.AUDIT, m.id(), 0, 0, 0));
        second = side(86, cap(asked(2) ? "audit.cook.sure" : "audit.cook"), () -> ask(2, () -> send(CapitalRequest.COOK, m.id(), 0, 0, 0)));
        main.active = second.active = m.balance() >= v.auditFee && !soon;
    }

    protected void gradePage(GuiGraphicsExtractor g, View v) {
        firms(g, v);
        wrap(g, cap("audit.what"), LX0, 189, Ui.INK_SOFT, 3);
        Mine m = at(v.companies, firm);
        if (m == null) return;
        label(g, cap("audit.grade_of", m.name()), RX0, Ui.RTOP);
        Ui.text(g, font, m.grade() < 0 ? cap("audit.unknown") : cap("audit.by", word(m.by())), RX0, 36, PW, Ui.INK_SOFT);
        grades(g, m.grade());
        right(g, cap("audit.account"), money(m.balance()), 90, Ui.INK);
        Ui.rule(g, RX0, RX1, 105);
        if (asked(2)) wrap(g, cap("audit.cook.risk"), RX0, 110, Ui.STAMP, 7);
        else wrap(g, m.grade() < 0 ? cap("audit.none") : cap("audit.means." + m.grade()), RX0, 110, Ui.INK, 7);
    }

    // ---------------------------------------------------------------- stopy

    protected void traceWidgets(View v) {
        Mine m = at(v.companies, firm);
        if (m == null || m.gain() <= 0) return;
        main = primary(PW, cap(asked(1) ? "trace.confess.sure" : "trace.confess", money(m.confessCost())), () -> ask(1, () -> send(CapitalRequest.CONFESS, m.id(), 0, 0, 0)));
        main.active = m.balance() >= m.confessCost();
        var hide = button(RX0, 180, PW, 16, cap(asked(0) ? "trace.hide.sure" : "trace.hide", money(m.hideCost())), sk.realms.economy.client.ui.UiButton.Kind.SECONDARY, () -> ask(0, () -> send(CapitalRequest.HIDE, m.id(), 0, 0, 0)));
        hide.active = !m.hidden() && m.balance() >= m.hideCost();
    }

    protected void tracePage(GuiGraphicsExtractor g, View v) {
        firms(g, v);
        wrap(g, cap("trace.what"), LX0, 189, Ui.INK_SOFT, 3);
        Mine m = at(v.companies, firm);
        if (m == null) return;
        label(g, lit(m.name()), RX0, Ui.RTOP);
        if (m.gain() <= 0) {
            Ui.title(g, font, cap("trace.clean"), RX0, 33, PW, Ui.GREEN);
            wrap(g, cap("trace.clean.why"), RX0, 54, Ui.INK_SOFT, 8);
            return;
        }
        Ui.title(g, font, cap("trace.exist"), RX0, 33, PW, Ui.STAMP);
        right(g, cap("trace.gain"), money(m.gain()), 54, Ui.INK);
        right(g, cap("trace.state"), cap(m.hidden() ? "trace.covered" : "trace.visible").getString(), 66, m.hidden() ? Ui.INK : Ui.RED);
        int y = 82 + (m.warned() ? wrap(g, cap("trace.warned"), RX0, 82, Ui.RED, 3) + 3 : 0);
        wrap(g, cap("trace.why"), RX0, y, Ui.INK, 7);
    }

    protected static List<Component> pages() { return List.of(cap("tab.audit"), cap("tab.traces")); }
}
