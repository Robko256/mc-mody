package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.CapitalMenu;
import sk.realms.economy.net.CapitalRequest;
import sk.realms.economy.net.CapitalSnapshot.Order;
import sk.realms.economy.net.CapitalSnapshot.View;

/** Audítor pri úradnom stole: Zákazky (čísla mestskej firmy a známka, ktorú jej dá), Vydané známky a stopy vlastnej firmy. */
public class AuditScreen extends AuditPages {
    public static final int TAB_ORDERS = 0, TAB_GIVEN = 1, TAB_TRACES = 2;
    private int order, given, page;
    private int mark = 1;
    private boolean bribe;

    public AuditScreen(CapitalMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override protected List<Component> tabs() { return List.of(tr("tab.orders"), tr("tab.given"), cap("tab.traces")); }

    @Override protected long balance() { return view().companyBalance; }

    private static List<Order> list(View v, boolean done) { return v.orders.stream().filter(o -> o.given() >= 0 == done).toList(); }

    public void pickMark(int i) { pick(() -> mark = i); }

    public void setBribe(boolean on) { pick(() -> bribe = on); }

    @Override
    protected void widgets(int tab, View v) {
        if (tab == TAB_TRACES) traceWidgets(v);
        if (tab != TAB_ORDERS) return;
        Order o = at(list(v, false), order);
        if (o == null) return;
        choices(RX0, 164, List.of("A", "B", "C", "D", "E"), mark, i -> pick(() -> mark = i));
        main = primary(PW, tr("give", grade(mark), money(o.fee() + (bribe ? o.bribe() : 0))), () -> send(CapitalRequest.GRADE, "", mark, bribe ? 1 : 0, o.id()));
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        switch (tab) {
            case TAB_ORDERS -> orders(g, v);
            case TAB_GIVEN -> given(g, v);
            default -> tracePage(g, v);
        }
    }

    private void orders(GuiGraphicsExtractor g, View v) {
        List<Order> all = list(v, false);
        left(g, tr("name"), whole(v.nameBps / 10_000.0), Ui.TOP, Ui.INK);
        Ui.bar(g, LX0, 65, PW, 8, v.nameBps / 10_000.0, Ui.GREEN);
        if (all.isEmpty()) wrap(g, tr("no_order"), LX0, 82, Ui.INK_SOFT, 4);
        for (int i = 0; i < Math.min(3, all.size()); i++) {
            Order o = all.get(i);
            int at = i;
            two(g, 82 + i * 26, word(o.word()), tr("until", in(o.until() - v.day)).getString(), money(o.fee()), "", Ui.INK, Ui.INK_SOFT, at == Math.min(order, all.size() - 1), () -> pick(() -> {
                order = at;
                bribe = false;
            }));
        }
        Ui.rule(g, LX0, LX1, 162);
        wrap(g, tr("note"), LX0, 167, Ui.INK_SOFT, 5);
        Order o = at(all, order);
        if (o == null) return;
        label(g, lit(word(o.word())), RX0, Ui.RTOP);
        Ui.title(g, font, tr("found"), RX0, 33, PW, Ui.INK);
        for (int i = 0; i < o.profits().size(); i++) {
            int x = RX0 + i * 45;
            Ui.labelRight(g, font, tr("week", i + 1).getString(), x + 41, 53, Ui.INK_SOFT);
            Ui.boldRight(g, font, signed(o.profits().get(i)).replace(" €", ""), x + 41, 63, tone(o.profits().get(i)));
        }
        right(g, tr("cash"), money(o.cash()), 78, Ui.INK);
        right(g, tr("debt"), money(o.debt()), 90, o.debt() > o.cash() ? Ui.RED : Ui.INK);
        right(g, tr("stock_book"), tr("pieces", o.bookStock()).getString(), 102, Ui.INK);
        right(g, tr("stock_real"), tr("pieces", o.realStock()).getString(), 114, Ui.INK);
        Ui.rule(g, RX0, RX1, 129);
        if (o.bribe() > 0) check(g, RX0, 134, PW, tr("bribe", money(o.bribe())), bribe, () -> pick(() -> bribe = !bribe));
        else Ui.text(g, font, tr("no_bribe"), RX0, 134, PW, Ui.INK_SOFT);
        label(g, tr("mark"), RX0, 151);
        if (bribe) Ui.text(g, font, tr("bribe.trace"), RX0, 184, PW, Ui.STAMP);
    }

    private void given(GuiGraphicsExtractor g, View v) {
        List<Order> all = list(v, true);
        label(g, tr("given"), LX0, Ui.TOP);
        if (all.isEmpty()) wrap(g, tr("none_given"), LX0, 65, Ui.INK_SOFT, 4);
        int p = pager(g, page, all.size(), 5, 198, n -> page = n);
        for (int i = 0; i < 5 && p * 5 + i < all.size(); i++) {
            Order o = all.get(p * 5 + i);
            int at = p * 5 + i;
            two(g, 65 + i * 26, word(o.word()), tr("outcome." + o.outcome()).getString(), grade(o.given()), o.outcome() == 0 ? in(o.checkDay() - v.day) : "", LenderScreen.gradeColor(o.given()), Ui.INK_SOFT,
                    at == Math.min(given, all.size() - 1), () -> pick(() -> given = at));
        }
        Order o = at(all, given);
        if (o == null) return;
        label(g, lit(word(o.word())), RX0, Ui.RTOP);
        big(g, grade(o.given()), tr("my_mark"), 33, LenderScreen.gradeColor(o.given()));
        right(g, tr("cash"), money(o.cash()), 58, Ui.INK);
        right(g, tr("debt"), money(o.debt()), 70, Ui.INK);
        right(g, tr("stock_book"), tr("pieces", o.bookStock()).getString(), 82, Ui.INK);
        right(g, tr("stock_real"), tr("pieces", o.realStock()).getString(), 94, Ui.INK);
        Ui.rule(g, RX0, RX1, 109);
        wrap(g, tr("result." + o.outcome()), RX0, 114, o.outcome() == 1 ? Ui.GREEN : o.outcome() == 0 ? Ui.INK_SOFT : Ui.RED, 7);
        if (o.took()) wrap(g, tr("took"), RX0, 185, Ui.STAMP, 2);
    }
}
