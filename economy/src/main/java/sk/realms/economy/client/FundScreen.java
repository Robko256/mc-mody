package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.capital.FundBook;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.CapitalMenu;
import sk.realms.economy.net.CapitalRequest;
import sk.realms.economy.net.CapitalSnapshot.Fund;
import sk.realms.economy.net.CapitalSnapshot.Holder;
import sk.realms.economy.net.CapitalSnapshot.View;

/** Spoločné okno troch veľkých fondov: založenie fondu a záložka Investori. Kto fond nespravuje, vidí len to, čo potrebuje investor. */
public abstract class FundScreen extends CapitalScreen {
    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
    private int manage = FundBook.MANAGE[1], perf = FundBook.PERF[1];
    private boolean again;

    protected FundScreen(CapitalMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override protected Skin skin() { return Skin.EXCHANGE; }

    /** Záložky správcu a investora. */
    protected abstract List<Component> pages(View v);

    /** Na ktorej záložke sú Investori. */
    protected abstract int investors(View v);

    protected abstract void page(GuiGraphicsExtractor g, int tab, View v);

    protected abstract void pageWidgets(int tab, View v);

    protected static Component name(Fund f, String kind) { return cap("fund." + kind + ".name", f.no() <= ROMAN.length ? ROMAN[f.no() - 1] : Integer.toString(f.no())); }

    /** Fond ešte nie je, alebo sa skončil a majiteľ otvára ďalší. */
    private boolean opening(View v) { return v.fund == null || again && v.fund.closed(); }

    @Override
    protected List<Component> tabs() {
        View v = view();
        return v == null || opening(v) ? List.of(cap(v != null && v.mine ? "fund.new" : "fund.none")) : pages(v);
    }

    @Override
    public void refreshView() {
        if (view().messageOk) again = false;
        super.refreshView();
    }

    @Override
    protected void widgets(int tab, View v) {
        if (opening(v)) {
            if (!v.mine) return;
            choicesOwn(LX0, 65, List.of("1 %", "2 %", "3 %"), manage % 100 == 0 ? manage / 100 - 1 : -1, i -> pick(() -> manage = FundBook.MANAGE[i]), v2 -> pick(() -> manage = (int) Math.min(v2, FundBook.FEE_HARD)));
            choicesOwn(LX0, 105, List.of("10 %", "20 %", "30 %"), perf % 1_000 == 0 ? perf / 1_000 - 1 : -1, i -> pick(() -> perf = FundBook.PERF[i]), v2 -> pick(() -> perf = (int) Math.min(v2, FundBook.FEE_HARD)));
            main = primary(PW, cap("fund.open", percent(manage), percent(perf)), () -> send(CapitalRequest.OPEN, "", manage, perf, 0));
            return;
        }
        if (tab != investors(v)) {
            pageWidgets(tab, v);
            return;
        }
        Fund f = v.fund;
        if (f.closed()) {
            if (v.mine) main = primary(PW, cap("fund.again"), () -> pick(() -> {
                again = true;
                reopen(0);
            }));
            return;
        }
        amountBox(RX0, 176, 92, 9);
        main = primary(86, cap("fund.invest"), () -> send(CapitalRequest.INVEST, "", 0, 0, amount()));
        second = side(86, cap("fund.redeem"), () -> confirmed(() -> send(CapitalRequest.REDEEM, "", 0, 0, 0)));
        if (v.mine && menu.kind() == CapitalMenu.Kind.EQUITY) choices(LX0, 199, List.of("0 %", "25 %", "50 %"), f.creditPct() / 25, i -> send(CapitalRequest.CREDIT, "", i * 25, 0, 0));
    }

    @Override
    protected void refresh() {
        View v = view();
        if (opening(v) || main == null || v.fund.closed() || tab() != investors(v)) return;
        Fund f = v.fund;
        main.active = f.accepts() && amount() >= f.min() && amount() <= v.balance;
        second.active = f.myValue() > 0 && f.cash() >= f.myValue();
        second.setMessage(cap(confirm ? "fund.redeem.sure" : "fund.redeem"));
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        String kind = menu.kind().key();
        if (opening(v)) {
            if (!v.mine) {
                empty(g, cap(v.company.isEmpty() ? "fund.no_company" : "fund.not_open", v.name));
            } else {
                label(g, cap("fund.manage_fee"), LX0, Ui.TOP);
                label(g, cap("fund.perf_fee"), LX0, 93);
                Ui.rule(g, LX0, LX1, 131);
                wrap(g, cap("fund.fee_note"), LX0, 137, Ui.INK_SOFT, 6);
            }
            label(g, cap("fund.how"), RX0, Ui.RTOP);
            for (int i = 0, y = 35; i < 4; i++) y += wrap(g, tr("how." + i, v.equityDays, v.raiseDays), RX0, y, i == 0 ? Ui.INK : Ui.INK_SOFT, 5) + 6;
            return;
        }
        if (tab == investors(v)) drawInvestors(g, v, kind);
        else page(g, tab, v);
    }

    private void drawInvestors(GuiGraphicsExtractor g, View v, String kind) {
        Fund f = v.fund;
        label(g, name(f, kind), LX0, Ui.TOP);
        left(g, cap("fund.together"), money(f.paid()), 65, Ui.INK);
        if (f.holders().isEmpty()) wrap(g, cap("fund.nobody"), LX0, 82, Ui.INK_SOFT, 3);
        int rows = v.mine && menu.kind() == CapitalMenu.Kind.EQUITY ? 5 : 7;
        for (int i = 0; i < Math.min(rows, f.holders().size()); i++) {
            Holder h = f.holders().get(i);
            Ui.text(g, font, word(h.word()), LX0, 82 + i * 12, PW - Ui.width(font, money(h.paid()), Ui.BOLD) - 5, Ui.INK);
            Ui.boldRight(g, font, money(h.paid()), LX1, 82 + i * 12, Ui.INK);
        }
        int y = 82 + rows * 12 + 3;
        Ui.rule(g, LX0, LX1, y);
        left(g, cap("fund.trust"), whole(f.trustBps() / 10_000.0), y + 5, Ui.INK);
        left(g, cap("fund.manage_fee"), percent(f.manageBps()), y + 17, Ui.INK);
        left(g, cap("fund.perf_fee"), percent(f.perfBps()), y + 29, Ui.INK);
        if (v.mine && menu.kind() == CapitalMenu.Kind.EQUITY) label(g, cap("fund.credit"), LX0, 188);

        label(g, cap("fund.mine"), RX0, Ui.RTOP);
        big(g, money(f.myPaid()), cap("fund.mine.paid"), 33, Ui.INK);
        // Hodnota ráta majetok za nákupnú cenu, preto sa tu výsledok nedá uhádnuť vopred.
        right(g, cap("fund.mine.book"), money(f.myValue()), 58, Ui.INK);
        right(g, cap("fund.mine.back"), money(f.myBack()), 70, f.myBack() > 0 ? Ui.GREEN : Ui.INK);
        right(g, cap("fund.min"), money(f.min()), 82, Ui.INK);
        right(g, cap("fund.exit"), percent(f.exitFee()), 94, f.exitFee() > 0 ? Ui.RED : Ui.GREEN);
        Ui.rule(g, RX0, RX1, 109);
        if (f.closed()) {
            wrap(g, cap("fund.closed"), RX0, 114, Ui.INK, 5);
            return;
        }
        wrap(g, tr(f.accepts() ? "invest.open" : "invest.closed", in(f.raiseEnds() - v.day), in(f.ends() - v.day)), RX0, 114, Ui.INK_SOFT, 4);
        label(g, cap("fund.amount"), RX0, 165);
        if (f.myValue() > 0 && f.cash() < f.myValue()) Ui.textRight(g, font, cap("fund.tied").getString(), RX1, 165, Ui.RED);
    }
}
