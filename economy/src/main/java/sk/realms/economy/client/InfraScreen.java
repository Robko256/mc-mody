package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.capital.InfraBook;
import sk.realms.economy.capital.InfraBook.Project;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.CapitalMenu;
import sk.realms.economy.net.CapitalRequest;
import sk.realms.economy.net.CapitalSnapshot.Fund;
import sk.realms.economy.net.CapitalSnapshot.Site;
import sk.realms.economy.net.CapitalSnapshot.View;
import sk.realms.economy.world.PowerText;

/** Infraštruktúrny fond pri mýtnej závore: Projekty (zbierka a mýto), Stavba (priebeh a môj podiel) a Mýto (týždne prevádzky). */
public class InfraScreen extends FundScreen {
    public static final int TAB_PROJECTS = 0, TAB_SITE = 1, TAB_TOLL = 2;
    private int project;

    public InfraScreen(CapitalMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override protected List<Component> pages(View v) { return List.of(tr("tab.projects"), tr("tab.site"), tr("tab.toll")); }

    /** Investori nemajú vlastnú záložku: vkladá sa priamo do projektu a podiel je pri stavbe. */
    @Override protected int investors(View v) { return -1; }

    public void pickProject(int i) { pick(() -> project = i); }

    private Site site(View v) { return v.sites.get(project); }

    /** Bežný vklad, alebo menej, keď zbierke chýba už len zvyšok. */
    private static long part(Fund f, Site s) { return Math.min(f.min(), s.cost() - s.raised()); }

    @Override
    protected void pageWidgets(int tab, View v) {
        Site s = site(v);
        if (tab == TAB_PROJECTS && s.project() != Project.PIER.ordinal()) {
            boolean set = v.mine && s.mine() && s.state() < InfraBook.PAID_OFF;
            int on = 0;
            for (int i = 0; i < InfraBook.TOLLS.length; i++) if (InfraBook.TOLLS[i] == s.toll()) on = i;
            if (set) choices(RX0, 137, List.of(money(20), money(40), money(60)), on, i -> send(CapitalRequest.TOLL, "", s.project(), InfraBook.TOLLS[i], 0));
            if (s.state() == InfraBook.IDLE && v.mine) {
                main = primary(PW, tr("start"), () -> send(CapitalRequest.START, "", s.project(), 0, 0));
                main.active = v.sites.stream().noneMatch(x -> x.mine() && x.state() == InfraBook.RAISING);
            } else if (s.state() == InfraBook.RAISING && s.mine()) {
                long n = part(v.fund, s);
                main = primary(PW, tr("invest", money(n)), () -> send(CapitalRequest.INVEST, "", 0, 0, n));
                main.active = n > 0 && v.balance >= n;
            }
        } else if (tab == TAB_SITE && s.state() == InfraBook.RAISING && s.mine()) {
            amountBox(RX0, 176, 92, 9);
            main = primary(86, cap("fund.invest"), () -> send(CapitalRequest.INVEST, "", 0, 0, amount()));
            second = side(86, cap("fund.redeem"), () -> confirmed(() -> send(CapitalRequest.REDEEM, "", 0, 0, 0)));
        }
    }

    @Override
    protected void refresh() {
        super.refresh();
        View v = view();
        if (v.fund == null || tab() != TAB_SITE || main == null) return;
        Site s = site(v);
        main.active = amount() <= v.balance && (amount() >= v.fund.min() || amount() > 0 && amount() == s.cost() - s.raised());
        second.active = v.fund.myValue() > 0 && v.fund.cash() >= v.fund.myValue();
        second.setMessage(cap(confirm ? "fund.redeem.sure" : "fund.redeem"));
    }

    private static Component name(Site s) { return cap("project." + Project.values()[s.project()].key()); }

    private String share(Site s) { return whole(s.raised() / (double) Math.max(1, s.cost())); }

    @Override
    protected void page(GuiGraphicsExtractor g, int tab, View v) {
        switch (tab) {
            case TAB_PROJECTS -> projects(g, v);
            case TAB_SITE -> building(g, v);
            default -> tolls(g, v);
        }
    }

    private void projects(GuiGraphicsExtractor g, View v) {
        label(g, tr("fund"), LX0, Ui.TOP);
        Site on = site(v);
        int y = 65;
        for (int i = 0; i < v.sites.size(); i++) {
            Site s = v.sites.get(i);
            int at = i;
            String b, ra = "", rb = "";
            int color = Ui.INK_SOFT;
            switch (s.state()) {
                case InfraBook.RAISING -> {
                    b = tr("raised", money(s.raised())).getString();
                    ra = s.mine() ? share(s) : tr("other").getString();
                    color = Ui.STAMP;
                }
                case InfraBook.BUILDING -> {
                    b = tr("building").getString();
                    ra = in(s.opens() - v.day);
                    color = Ui.BRASS_DARK;
                }
                case InfraBook.OPEN -> {
                    b = tr("open").getString();
                    long last = s.weeks().isEmpty() ? 0 : s.weeks().getLast().paid();
                    // Týždenná výplata oproti cene stavby; pri výnose sú desatiny potrebné.
                    ra = "+" + percent(Math.round(last * 1_000.0 / s.cost()) * 10);
                    rb = tr("per_week").getString();
                    color = Ui.GREEN;
                }
                case InfraBook.PAID_OFF -> {
                    b = tr("paid_off").getString();
                    ra = tr("done").getString();
                    color = Ui.GREEN;
                }
                default -> {
                    boolean pier = s.project() == Project.PIER.ordinal();
                    b = pier ? tr("pier").getString() : tr("costs_it", money(s.cost())).getString();
                    ra = tr(pier ? "waits" : "free").getString();
                }
            }
            two(g, y, name(s).getString(), b, ra, rb, color, Ui.INK_SOFT, s == on, () -> pick(() -> project = at));
            if (s.state() == InfraBook.RAISING && s.mine()) {
                Ui.bar(g, LX0, y + 27, PW, 9, s.raised() / (double) s.cost(), Ui.BRASS);
                y += 43;
            } else y += 26;
        }
        Ui.rule(g, LX0, LX1, 162);
        wrap(g, tr("deal"), LX0, 168, Ui.INK_SOFT, 5);
        label(g, name(on), RX0, Ui.RTOP);
        if (on.project() == Project.PIER.ordinal()) {
            wrap(g, tr("pier.why"), RX0, 35, Ui.INK, 8);
            return;
        }
        big(g, money(on.cost()), tr("costs." + Project.values()[on.project()].key()), 33, Ui.INK);
        right(g, tr("way." + on.project()), tr("from_to", on.before(), on.after()).getString(), 58, Ui.GREEN);
        right(g, tr("carts"), Integer.toString(on.carts()), 70, Ui.INK);
        right(g, tr("upkeep"), money(on.upkeep()), 82, Ui.INK);
        right(g, tr("around"), tr("gratis").getString(), 94, Ui.INK);
        Ui.rule(g, RX0, RX1, 109);
        boolean set = v.mine && on.mine() && on.state() < InfraBook.PAID_OFF;
        if (set) label(g, tr("toll"), RX0, 124);
        else if (on.state() != InfraBook.IDLE) right(g, tr("toll"), money(on.toll()), 124, Ui.INK);
        wrap(g, tr(on.state() == InfraBook.PAID_OFF ? "note.paid" : on.state() >= InfraBook.OPEN ? "note.open" : "note"), RX0, set ? 160 : 142, Ui.INK_SOFT, 4);
    }

    private void building(GuiGraphicsExtractor g, View v) {
        Site s = site(v);
        label(g, name(s), LX0, Ui.TOP);
        if (s.project() == Project.PIER.ordinal()) {
            wrap(g, tr("pier.why"), LX0, 65, Ui.INK_SOFT, 8);
            return;
        }
        // Štyri kroky stavby pod sebou.
        String[] step = {"raise", "build", "run", "city"};
        double[] part = {s.state() > InfraBook.RAISING ? 1 : s.raised() / (double) s.cost(), s.state() > InfraBook.BUILDING ? 1 : s.state() < InfraBook.BUILDING ? 0 : (v.day - s.started()) / (double) Math.max(1, s.opens() - s.started()),
                s.returned() / (double) s.goal(), s.state() == InfraBook.PAID_OFF ? 1 : 0};
        for (int i = 0; i < 4; i++) {
            int y = 66 + i * 28;
            boolean now = i == Math.max(0, s.state() - 1) && s.state() != InfraBook.IDLE;
            left(g, tr("step." + step[i]), whole(Math.min(1, part[i])), y, now ? Ui.STAMP : part[i] >= 1 ? Ui.GREEN : Ui.INK_SOFT);
            Ui.bar(g, LX0, y + 12, PW, 8, Math.min(1, part[i]), part[i] >= 1 ? Ui.GREEN : Ui.BRASS);
        }
        Ui.rule(g, LX0, LX1, 180);
        var log = v.fund.log();
        for (int i = 0, y = 185; i < Math.min(2, log.size()); i++) y += wrap(g, tr("log", log.get(i).day(), cap("note." + log.get(i).key(), log.get(i).args().stream().map(w -> (Object) PowerText.word(w)).toArray())), LX0, y, Ui.INK_SOFT, 2);

        Fund f = v.fund;
        label(g, cap("fund.mine"), RX0, Ui.RTOP);
        big(g, money(f.myPaid()), cap("fund.mine.paid"), 33, Ui.INK);
        right(g, cap("fund.mine.back"), money(f.myBack()), 58, f.myBack() > 0 ? Ui.GREEN : Ui.INK);
        right(g, tr("goal"), money(f.paid() == 0 ? 0 : Math.round(f.myPaid() * (s.goal() / (double) s.cost()))), 70, Ui.INK);
        right(g, cap("fund.min"), money(f.min()), 82, Ui.INK);
        right(g, cap("fund.manage_fee"), percent(f.manageBps()), 94, Ui.INK);
        Ui.rule(g, RX0, RX1, 109);
        wrap(g, tr(s.state() <= InfraBook.RAISING ? "mine.raise" : "mine.run", percent(f.exitFee())), RX0, 114, Ui.INK_SOFT, 4);
        if (main != null) label(g, cap("fund.amount"), RX0, 165);
    }

    private void tolls(GuiGraphicsExtractor g, View v) {
        Site s = site(v);
        label(g, name(s), LX0, Ui.TOP);
        if (s.weeks().isEmpty()) {
            wrap(g, tr("no_week"), LX0, 65, Ui.INK_SOFT, 5);
        } else {
            Ui.labelRight(g, font, tr("col.used").getString(), LX0 + 84, 65, Ui.INK_SOFT);
            Ui.labelRight(g, font, tr("col.around").getString(), LX0 + 128, 65, Ui.INK_SOFT);
            Ui.labelRight(g, font, tr("col.toll").getString(), LX1, 65, Ui.INK_SOFT);
            label(g, tr("col.week"), LX0, 65);
        }
        for (int i = 0; i < Math.min(9, s.weeks().size()); i++) {
            InfraBook.Week w = s.weeks().get(s.weeks().size() - 1 - i);
            int y = 77 + i * 12;
            Ui.text(g, font, tr("day", w.day()), LX0, y, 56, Ui.INK);
            Ui.textRight(g, font, Integer.toString(w.used()), LX0 + 84, y, Ui.INK);
            Ui.textRight(g, font, Integer.toString(w.around()), LX0 + 128, y, w.around() > w.used() ? Ui.RED : Ui.INK_SOFT);
            Ui.boldRight(g, font, money(w.toll()), LX1, y, Ui.INK);
        }
        Ui.rule(g, LX0, LX1, 188);
        wrap(g, tr("try"), LX0, 193, Ui.INK_SOFT, 2);
        label(g, tr("this_week"), RX0, Ui.RTOP);
        big(g, money(s.income()), tr("so_far"), 33, Ui.INK);
        right(g, tr("used"), Integer.toString(s.used()), 58, Ui.INK);
        right(g, tr("went_around"), Integer.toString(s.around()), 70, s.around() > 0 ? Ui.RED : Ui.INK);
        InfraBook.Week last = s.weeks().isEmpty() ? null : s.weeks().getLast();
        Ui.rule(g, RX0, RX1, 85);
        label(g, tr("last_week"), RX0, 90);
        right(g, tr("col.toll"), money(last == null ? 0 : last.toll()), 102, Ui.INK);
        right(g, tr("upkeep"), minus(last == null ? 0 : last.upkeep()), 114, Ui.INK);
        right(g, tr("to_investors"), money(last == null ? 0 : last.paid()), 126, last != null && last.paid() > 0 ? Ui.GREEN : Ui.INK);
        Ui.rule(g, RX0, RX1, 141);
        right(g, tr("returned"), whole(Math.min(1, s.returned() / (double) Math.max(1, s.goal()))), 146, Ui.INK);
        Ui.bar(g, RX0, 159, PW, 9, Math.min(1, s.returned() / (double) Math.max(1, s.goal())), Ui.GREEN);
        wrap(g, tr("returned.note", money(s.goal())), RX0, 173, Ui.INK_SOFT, 3);
    }
}
