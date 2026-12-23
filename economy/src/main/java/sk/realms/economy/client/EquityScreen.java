package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.capital.EquityBook;
import sk.realms.economy.capital.EquityBook.Step;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.CapitalMenu;
import sk.realms.economy.net.CapitalRequest;
import sk.realms.economy.net.CapitalSnapshot.Firm;
import sk.realms.economy.net.CapitalSnapshot.View;

/** Private equity pri presýpacích hodinách: Firmy fondu (stopy a rozhodnutie), Preveriť (firmy na predaj) a Investori. */
public class EquityScreen extends FundScreen {
    public static final int TAB_FIRMS = 0, TAB_PROBE = 1, TAB_INVESTORS = 2;
    private long firm, offer;
    private int step = -1, probe, page;
    private boolean reports;

    public EquityScreen(CapitalMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override
    protected List<Component> pages(View v) { return v.mine ? List.of(tr("tab.firms"), tr("tab.probe"), cap("tab.investors")) : List.of(cap("tab.investors")); }

    @Override protected int investors(View v) { return v.mine ? TAB_INVESTORS : 0; }

    public void pickFirm(int i) { pick(() -> firm = owned(view()).get(i).id()); }

    public void pickOffer(int i) { pick(() -> offer = probed(view()).get(i).id()); }

    public void pickStep(int s) { pick(() -> step = s); }

    public void pickProbe(int i) { pick(() -> probe = i); }

    public void showReports(boolean on) { pick(() -> reports = on); }

    /** Najprv firmy, ktoré čakajú na rozhodnutie, na konci predané. */
    private static List<Firm> owned(View v) {
        List<Firm> out = new ArrayList<>(v.firms);
        out.sort(java.util.Comparator.comparingInt(f -> !f.owned() ? 2 : f.waiting() ? 1 : 0));
        return out;
    }

    private static List<Firm> probed(View v) {
        List<Firm> out = new ArrayList<>(v.offers);
        for (Firm f : v.firms) if (f.owned()) out.add(f);
        return out;
    }

    private static Firm find(List<Firm> all, long id) {
        for (Firm f : all) if (f.id() == id) return f;
        return all.isEmpty() ? null : all.getFirst();
    }

    private static Component stepName(Firm f, int s) {
        String key = Step.values()[s].key();
        return cap("step." + key + (s == Step.TOOLS.ordinal() || s == Step.CHEAPER.ordinal() ? "." + f.trade() : ""));
    }

    private int step(Firm f) { return f.options().contains(step) ? step : f.options().isEmpty() ? -1 : f.options().getFirst(); }

    @Override
    protected void pageWidgets(int tab, View v) {
        if (tab == TAB_FIRMS) {
            Firm f = find(owned(v), firm);
            if (f == null || !f.owned() || reports) return;
            Runnable decide = () -> send(CapitalRequest.DECIDE, "", step(f), 0, f.id());
            // Predaj sa nedá vrátiť, preto sa potvrdzuje.
            main = primary(PW, Component.empty(), step(f) == Step.SELL.ordinal() ? () -> confirmed(decide) : decide);
            return;
        }
        Firm f = find(probed(v), offer);
        if (f == null) return;
        main = primary(f.owned() ? PW : 86, Component.empty(), () -> send(CapitalRequest.PROBE, "", probe, 0, f.id()));
        if (!f.owned()) second = side(86, Component.empty(), () -> confirmed(() -> send(CapitalRequest.BUY, "", 0, 0, f.id())));
    }

    @Override
    protected void refresh() {
        super.refresh();
        View v = view();
        if (v.fund == null || main == null || v.fund.closed() || !v.mine) return;
        if (tab() == TAB_FIRMS) {
            Firm f = find(owned(v), firm);
            int s = step(f);
            boolean sell = s == Step.SELL.ordinal();
            long cost = s < 0 ? 0 : f.stepCost().get(s);
            main.setMessage(f.waiting() ? tr("wait_report") : sell ? tr(confirm ? "sell.sure" : "sell") : cost > 0 ? tr("decide", stepName(f, s), money(cost)) : stepName(f, s));
            main.active = !f.waiting() && s >= 0 && cost <= v.fund.cash();
        } else if (tab() == TAB_PROBE) {
            Firm f = find(probed(v), offer);
            boolean known = (f.probes() >> probe & 1) == 1;
            main.setMessage(known ? tr("known") : tr("probe", money(f.probeCost().get(probe))));
            main.active = !known && f.probeCost().get(probe) <= v.fund.cash();
            if (second != null) {
                second.setMessage(confirm ? tr("buy.sure") : tr("buy", money(f.price())));
                second.active = f.price() <= v.fund.cash() && v.firms.stream().filter(Firm::owned).count() < EquityBook.MAX_FIRMS && v.fund.ends() - v.day >= 14;
            }
        }
    }

    @Override
    protected void page(GuiGraphicsExtractor g, int tab, View v) {
        if (tab == TAB_FIRMS) firms(g, v);
        else probe(g, v);
    }

    // ---------------------------------------------------------------- firmy fondu

    private void firms(GuiGraphicsExtractor g, View v) {
        double gone = v.fund.closed() ? 1 : (v.day - v.fund.opened()) / (double) Math.max(1, v.fund.ends() - v.fund.opened());
        label(g, name(v.fund, "equity"), LX0, Ui.TOP);
        left(g, v.fund.closed() ? tr("ended") : tr("ends", in(v.fund.ends() - v.day)), whole(gone), 65, Ui.INK);
        Ui.bar(g, LX0, 78, PW, 9, gone, Ui.BRASS);
        List<Firm> all = owned(v);
        Firm on = find(all, firm);
        int rows = all.size() > 2 ? 3 : 2, p = pager(g, page, all.size(), rows, 172, n -> page = n);
        for (int i = 0; i < rows && p * rows + i < all.size(); i++) {
            Firm f = all.get(p * rows + i);
            String a, b;
            int color;
            if (!f.owned()) {
                long result = f.soldFor() + f.earned() - f.spent() - f.paid();
                a = signed(result);
                b = tr("sold").getString();
                color = tone(result);
            } else {
                a = tr(f.waiting() ? "state.waits" : "state.decide").getString();
                boolean today = !f.reports().isEmpty() && f.reports().getLast().day() == v.day;
                b = tr("report", today && !f.waiting() ? in(0) : in(f.nextReport() - v.day)).getString();
                color = f.waiting() ? Ui.INK_SOFT : Ui.STAMP;
            }
            two(g, 95 + i * 26, word(f.word()), tr("bought", money(f.paid())).getString(), a, b, color, Ui.INK_SOFT, f == on, () -> pick(() -> firm = f.id()));
        }
        if (all.isEmpty()) wrap(g, tr("no_firm"), LX0, 95, Ui.INK_SOFT, 4);
        if (rows == 3) {
            Ui.rule(g, LX0, LX1, 186);
            left(g, tr("cash"), money(v.fund.cash()), 191, Ui.INK);
        } else {
            Ui.rule(g, LX0, LX1, 149);
            left(g, tr("cash"), money(v.fund.cash()), 155, Ui.INK);
            wrap(g, tr("nobody_knows"), LX0, 173, Ui.INK_SOFT, 4);
        }
        if (on == null) return;
        label(g, lit(word(on.word())), RX0, Ui.RTOP);
        if (!on.owned()) {
            verdict(g, on);
            return;
        }
        Ui.title(g, font, tr(reports ? "reports" : "know"), RX0, 33, PW - 60, Ui.INK);
        more(g, tr(reports ? "know.link" : "reports.link").getString(), RX1, 37, () -> pick(() -> reports = !reports));
        if (reports) {
            reports(g, on);
            return;
        }
        right(g, tr("revenue"), change(on.trend() / 100.0), 54, Ui.INK);
        right(g, cap("stock." + on.trade()), tr("for_days", days(on.stockDays())).getString(), 66, Ui.INK);
        right(g, cap("left." + on.trade()), whole(on.left() / 100.0), 78, Ui.INK);
        if (on.clues().isEmpty()) wrap(g, tr("no_clue"), RX0, 91, Ui.INK_SOFT, 2);
        else quote(g, on, on.clues().get((int) (net.minecraft.util.Util.getMillis() / 5_000 % on.clues().size())), 91);
        Ui.rule(g, RX0, RX1, 117);
        label(g, tr("what"), RX0, 121);
        for (int i = 0; i < on.options().size(); i++) {
            int s = on.options().get(i);
            check(g, RX0, 132 + i * 12, PW, stepName(on, s), s == step(on), () -> pick(() -> step = s));
        }
        wrap(g, tr("later"), RX0, 182, Ui.INK_SOFT, 1);
    }

    private void quote(GuiGraphicsExtractor g, Firm f, int clue, int y) {
        wrap(g, tr("quote", cap("who." + f.trade() + "." + clue % EquityBook.PROBES), cap("clue." + clue)), RX0, y, Ui.STAMP, 2);
    }

    /** Výkazy po týždňoch: graf tržieb a posledné výsledky. */
    private void reports(GuiGraphicsExtractor g, Firm f) {
        label(g, tr("chart"), RX0, 54);
        Ui.lineChart(g, f.revenue(), RX0, 65, RX1, 102, 0xFF2B3F5C, false);
        List<EquityBook.Report> r = f.reports();
        if (r.isEmpty()) wrap(g, tr("no_report"), RX0, 112, Ui.INK_SOFT, 4);
        else {
            label(g, tr("col.day"), RX0, 110);
            Ui.labelRight(g, font, tr("col.revenue").getString(), RX0 + 110, 110, Ui.INK_SOFT);
            Ui.labelRight(g, font, tr("col.profit").getString(), RX1, 110, Ui.INK_SOFT);
        }
        for (int i = 0; i < Math.min(5, r.size()); i++) {
            EquityBook.Report x = r.get(r.size() - 1 - i);
            int y = 122 + i * 12;
            Ui.text(g, font, tr("day", x.day()), RX0, y, 60, Ui.INK);
            Ui.textRight(g, font, money(x.revenue()), RX0 + 110, y, Ui.INK);
            Ui.boldRight(g, font, signed(x.profit()), RX1, y, tone(x.profit()));
        }
        Ui.rule(g, RX0, RX1, 184);
        right(g, tr("spent"), minus(f.spent()), 189, Ui.INK);
        right(g, tr("earned"), signed(f.earned()), 201, tone(f.earned()));
    }

    /** Po predaji hra povie, v čom bol problém a čo rozhodnutie spôsobilo. */
    private void verdict(GuiGraphicsExtractor g, Firm f) {
        long result = f.soldFor() + f.earned() - f.spent() - f.paid();
        Ui.title(g, font, tr("ended_how"), RX0, 33, PW, Ui.INK);
        right(g, tr("sum.paid"), minus(f.paid()), 54, Ui.INK);
        right(g, tr("spent"), minus(f.spent()), 66, Ui.INK);
        right(g, tr("earned"), signed(f.earned()), 78, tone(f.earned()));
        right(g, tr("sum.sold"), "+" + money(f.soldFor()), 90, Ui.INK);
        right(g, tr("sum.result"), signed(result), 102, tone(result));
        Ui.rule(g, RX0, RX1, 117);
        label(g, tr("true"), RX0, 121);
        int y = 132 + wrap(g, cap("problem." + f.problem()), RX0, 132, Ui.INK, 4);
        wrap(g, tr("verdict." + f.verdict()), RX0, y + 4, f.verdict() == 2 ? Ui.GREEN : Ui.STAMP, 4);
    }

    // ---------------------------------------------------------------- preveriť

    private void probe(GuiGraphicsExtractor g, View v) {
        label(g, tr("for_sale"), LX0, Ui.TOP);
        List<Firm> all = probed(v);
        Firm on = find(all, offer);
        int p = pager(g, page, all.size(), 4, 170, n -> page = n);
        for (int i = 0; i < 4 && p * 4 + i < all.size(); i++) {
            Firm f = all.get(p * 4 + i);
            two(g, 65 + i * 26, word(f.word()), f.owned() ? tr("bought", money(f.paid())).getString() : tr("wants", money(f.price())).getString(),
                    tr("clues." + Integer.bitCount(f.probes())).getString(), f.owned() ? tr("in_fund").getString() : tr("until", in(f.until() - v.day)).getString(),
                    f.probes() == 0 ? Ui.INK_SOFT : Ui.GREEN, Ui.INK_SOFT, f == on, () -> pick(() -> offer = f.id()));
        }
        Ui.rule(g, LX0, LX1, 184);
        left(g, tr("cash"), money(v.fund.cash()), 189, Ui.INK);
        wrap(g, tr("probe.note"), LX0, 203, Ui.INK_SOFT, 2);
        if (on == null) return;
        label(g, lit(word(on.word())), RX0, Ui.RTOP);
        Ui.title(g, font, tr("find_out"), RX0, 33, PW, Ui.INK);
        right(g, tr("revenue"), change(on.trend() / 100.0), 54, Ui.INK);
        for (int i = 0; i < EquityBook.PROBES; i++) {
            int at = i, y = 70 + i * 38;
            boolean known = (on.probes() >> i & 1) == 1;
            check(g, RX0, y, PW, cap("probe." + i), i == probe, () -> pick(() -> probe = at));
            String fact = !known ? money(on.probeCost().get(i)) : i == 0 ? tr("fact.left", whole(on.left() / 100.0)).getString() : i == 1 ? tr("fact.stock", days(on.stockDays())).getString() : tr("fact.books").getString();
            Ui.boldRight(g, font, fact, RX1, y, known ? Ui.GREEN : Ui.INK);
            if (known) quote(g, on, on.clues().stream().filter(c -> c % EquityBook.PROBES == at).findFirst().orElse(at), y + 12);
            else wrap(g, cap("probe." + i + ".what"), RX0, y + 12, Ui.INK_SOFT, 2);
        }
    }
}
