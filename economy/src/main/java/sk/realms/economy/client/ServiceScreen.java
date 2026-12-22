package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.capital.LenderBook;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.CapitalMenu;
import sk.realms.economy.net.CapitalRequest;
import sk.realms.economy.net.CapitalSnapshot.Good;
import sk.realms.economy.net.CapitalSnapshot.Person;
import sk.realms.economy.net.CapitalSnapshot.Quick;
import sk.realms.economy.net.CapitalSnapshot.View;

/** Čo pri úradnom stole vybaví návštevník: rýchla pôžička (pri stole nebankovky), audit vlastnej firmy a jej stopy. */
public class ServiceScreen extends AuditPages {
    private int pledge = -1, page;
    private int part = 1;

    public ServiceScreen(CapitalMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    private boolean lender() { return view() != null && view().lender; }

    @Override
    protected List<Component> tabs() {
        List<Component> out = new ArrayList<>(pages());
        if (lender()) out.addFirst(tr("tab.loan"));
        return out;
    }

    @Override protected Component subtitle() { return lender() ? super.subtitle() : tr("city"); }

    /** 0 pôžička, 1 audit, 2 stopy. */
    private int what(int tab) { return lender() ? tab : tab + 1; }

    public void pickPledge(int i) { keep(() -> pledge = i); }

    private long units(Good x) { return x == null ? 0 : Math.max(1, x.units() * (part + 1) / 4); }

    private Good good(View v) { return pledge < 0 || pledge >= v.goods.size() ? null : v.goods.get(pledge); }

    @Override
    protected void widgets(int tab, View v) {
        switch (what(tab)) {
            case 1 -> gradeWidgets(v);
            case 2 -> traceWidgets(v);
            default -> {
                if (v.owed != null) {
                    main = primary(PW, tr("pay", money(v.owed.left())), () -> send(CapitalRequest.PAY, "", 0, 0, v.owed.id()));
                    main.active = v.balance >= v.owed.left();
                } else if (v.applied == null) {
                    amountBox(LX0, 65, 92, 6);
                    if (good(v) != null) choices(RX0, 150, List.of("25 %", "50 %", "75 %", "100 %"), part, i -> keep(() -> part = i));
                    main = primary(PW, tr("apply"), () -> send(CapitalRequest.APPLY, good(v) == null ? "" : good(v).id(), (int) units(good(v)), 0, amount()));
                }
            }
        }
    }

    @Override
    protected void refresh() {
        View v = view();
        if (what(tab()) == 0 && main != null && box != null) main.active = amount() >= 50 && amount() <= 50_000;
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        switch (what(tab)) {
            case 1 -> gradePage(g, v);
            case 2 -> tracePage(g, v);
            default -> loan(g, v);
        }
    }

    private void loan(GuiGraphicsExtractor g, View v) {
        if (v.owed != null) {
            owed(g, v, v.owed);
            return;
        }
        if (v.applied != null) {
            Person a = v.applied;
            label(g, tr("asked"), LX0, Ui.TOP);
            left(g, tr("sum"), money(a.amount()), 65, Ui.INK);
            left(g, cap("bailiff.pledge"), LenderScreen.pledge(a).getString().replaceFirst("^[^:]*: ", ""), 77, Ui.INK);
            left(g, tr("answer"), in(a.until() - v.day), 89, Ui.INK);
            wrap(g, tr("asked.note"), RX0, 35, Ui.INK_SOFT, 8);
            return;
        }
        label(g, tr("how_much"), LX0, Ui.TOP);
        label(g, tr("pledge"), LX0, 93);
        check(g, LX0, 105, PW, cap("pledge.none"), good(v) == null, () -> pickPledge(-1));
        int p = pager(g, page, v.goods.size(), 6, 190, n -> page = n);
        for (int i = 0; i < 6 && p * 6 + i < v.goods.size(); i++) {
            Good x = v.goods.get(p * 6 + i);
            int at = p * 6 + i;
            check(g, LX0, 118 + i * 12, PW, tr("goods", item(x.id()), x.units()), at == pledge, () -> pickPledge(at));
        }
        long n = amount(), back = n + n * v.rateBps / 10_000;
        label(g, tr("i_return"), RX0, Ui.RTOP);
        big(g, money(back), tr("in_14"), 33, Ui.INK);
        right(g, tr("interest"), percent(v.rateBps), 58, Ui.INK);
        Good x = good(v);
        right(g, tr("pledge_worth"), money(x == null ? 0 : units(x) * x.price() / 100), 70, x == null ? Ui.RED : Ui.INK);
        Ui.rule(g, RX0, RX1, 85);
        wrap(g, tr("risk", LenderBook.DAYS, v.sealDays), RX0, 90, Ui.INK_SOFT, 4);
        if (x != null) label(g, tr("part"), RX0, 138);
    }

    private void owed(GuiGraphicsExtractor g, View v, Quick l) {
        label(g, tr("i_owe"), LX0, Ui.TOP);
        left(g, tr("sum"), money(l.amount()), 65, Ui.INK);
        left(g, tr("interest"), percent(l.rateBps()), 77, Ui.INK);
        left(g, tr("due"), in(l.due() - v.day), 89, l.status() == LenderBook.ACTIVE ? Ui.INK : Ui.RED);
        left(g, cap("bailiff.pledge"), LenderScreen.pledge(l.who()).getString().replaceFirst("^[^:]*: ", ""), 101, Ui.INK);
        label(g, tr("left"), RX0, Ui.RTOP);
        big(g, money(l.left()), Component.empty(), 33, Ui.INK);
        wrap(g, tr("owed." + Math.min(2, l.status()), v.sealDays), RX0, 60, l.status() == LenderBook.ACTIVE ? Ui.INK_SOFT : Ui.RED, 8);
    }
}
