package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.capital.BailiffBook;
import sk.realms.economy.capital.LenderBook;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.CapitalMenu;
import sk.realms.economy.net.CapitalRequest;
import sk.realms.economy.net.CapitalSnapshot.Case;
import sk.realms.economy.net.CapitalSnapshot.Person;
import sk.realms.economy.net.CapitalSnapshot.Quick;
import sk.realms.economy.net.CapitalSnapshot.View;

/** Nebankovka pri úradnom stole: Žiadosti (komu požičať), Dlžníci (splátky a omeškanie) a Exekúcie (čo robí exekútor). */
public class LenderScreen extends CapitalScreen {
    public static final int TAB_ASKS = 0, TAB_DEBTORS = 1, TAB_CASES = 2;
    private int person, loan, item, page;

    public LenderScreen(CapitalMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override protected List<Component> tabs() { return List.of(tr("tab.asks"), tr("tab.debtors"), tr("tab.cases")); }

    @Override protected long balance() { return view().companyBalance; }

    public void pickLoan(int i) { pick(() -> loan = i); }

    /** Popis zástavy: vec, alebo tovar hráča. */
    static Component pledge(Person p) {
        if (p.units() > 0) return cap("pledge.goods", item(p.good()), p.units());
        return p.pledge().isEmpty() ? cap("pledge.none") : cap("pledge", Component.translatable("realms_economy." + p.pledge()));
    }

    static int gradeColor(int g) { return g >= 4 ? Ui.RED : g == 3 ? Ui.BRASS_DARK : g >= 0 ? Ui.GREEN : Ui.INK_SOFT; }

    @Override
    protected void widgets(int tab, View v) {
        if (tab == TAB_ASKS) {
            choicesOwn(LX0, 199, List.of("10 %", "20 %", "30 %"), v.rateBps % 1_000 == 0 ? v.rateBps / 1_000 - 1 : -1, i -> send(CapitalRequest.RATE, "", LenderBook.RATES[i], 0, 0),
                    bps -> send(CapitalRequest.RATE, "", (int) Math.min(bps, LenderBook.RATE_HARD), 0, 0));
            Person p = at(v.people, person);
            if (p == null) return;
            main = primary(PW, tr("lend", money(p.amount())), () -> send(CapitalRequest.LEND, "", 0, 0, p.id()));
            main.active = v.license && v.companyBalance >= p.amount();
        } else if (tab == TAB_DEBTORS) {
            Quick l = at(v.loans, loan);
            if (l == null || l.status() != LenderBook.LATE) return;
            main = primary(86, tr("bailiff"), () -> send(CapitalRequest.TO_BAILIFF, "", 0, 0, l.id()));
            second = side(86, tr("wait"), () -> send(CapitalRequest.WAIT, "", 0, 0, l.id()));
            second.active = l.until() <= v.day;
        }
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        switch (tab) {
            case TAB_ASKS -> asks(g, v);
            case TAB_DEBTORS -> debtors(g, v);
            default -> cases(g, v);
        }
    }

    private void asks(GuiGraphicsExtractor g, View v) {
        label(g, tr("refused"), LX0, Ui.TOP);
        int p = pager(g, page, v.people.size(), 3, 142, n -> page = n);
        for (int i = 0; i < 3 && p * 3 + i < v.people.size(); i++) {
            Person a = v.people.get(p * 3 + i);
            int at = p * 3 + i;
            two(g, 64 + i * 26, word(a.word()), pledge(a).getString(), money(a.amount()), tr("grade", grade(a.grade())).getString(), Ui.INK, gradeColor(a.grade()), at == Math.min(person, v.people.size() - 1), () -> pick(() -> person = at));
        }
        if (v.people.isEmpty()) wrap(g, tr("nobody"), LX0, 64, Ui.INK_SOFT, 4);
        Ui.rule(g, LX0, LX1, 155);
        wrap(g, tr("own_money"), LX0, 160, Ui.INK_SOFT, 2);
        label(g, tr("my_rate"), LX0, 187);
        Person a = at(v.people, person);
        if (a == null) return;
        label(g, lit(word(a.word())), RX0, Ui.RTOP);
        big(g, "+" + money(a.amount() * v.rateBps / 10_000), tr("for_14"), 33, Ui.GREEN);
        right(g, tr("rate"), percent(v.rateBps), 58, Ui.INK);
        if (a.earns() > 0) {
            right(g, tr("earns"), money(a.earns()), 70, Ui.INK);
            right(g, tr("owes"), money(a.owes()), 82, Ui.INK);
        } else right(g, tr("player"), tr("yes").getString(), 70, Ui.INK);
        right(g, tr("pledge_worth"), money(a.pledgeValue()), 94, a.pledgeValue() < a.amount() ? Ui.RED : Ui.INK);
        Ui.rule(g, RX0, RX1, 109);
        label(g, tr("if_not"), RX0, 114);
        wrap(g, a.pledgeValue() > 0 ? tr("if_not.pledge", v.sealDays, percent(v.bailiffBps)) : tr("if_not.none"), RX0, 126, Ui.INK_SOFT, 5);
        if (!v.license) Ui.text(g, font, cap("no_license"), RX0, 188, PW, Ui.RED);
    }

    private void debtors(GuiGraphicsExtractor g, View v) {
        long out = v.loans.stream().filter(l -> l.status() < LenderBook.PAID).mapToLong(Quick::left).sum();
        left(g, tr("lent_out"), money(out), Ui.TOP, Ui.INK);
        if (v.loans.isEmpty()) wrap(g, tr("no_loan"), LX0, 70, Ui.INK_SOFT, 4);
        int p = pager(g, page, v.loans.size(), 5, 200, n -> page = n);
        for (int i = 0; i < 5 && p * 5 + i < v.loans.size(); i++) {
            Quick l = v.loans.get(p * 5 + i);
            int at = p * 5 + i, c = switch (l.status()) { case LenderBook.PAID -> Ui.GREEN; case LenderBook.ACTIVE -> Ui.INK_SOFT; default -> Ui.RED; };
            two(g, 68 + i * 26, word(l.who().word()), tr("status." + l.status()).getString(), money(l.status() == LenderBook.PAID ? l.got() : l.left()), l.status() == LenderBook.ACTIVE ? in(l.due() - v.day) : "", c, Ui.INK_SOFT,
                    at == Math.min(loan, v.loans.size() - 1), () -> pick(() -> loan = at));
        }
        Quick l = at(v.loans, loan);
        if (l == null) return;
        label(g, lit(word(l.who().word())), RX0, Ui.RTOP);
        boolean over = l.status() >= LenderBook.PAID;
        long result = l.got() - l.amount();
        big(g, over ? signed(result) : money(l.left()), tr(over ? "result" : "still"), 33, over ? tone(result) : Ui.INK);
        right(g, tr("lent"), money(l.amount()), 58, Ui.INK);
        right(g, tr("rate"), percent(l.rateBps()), 70, Ui.INK);
        right(g, tr("got"), money(l.got()), 82, l.got() > 0 ? Ui.GREEN : Ui.INK);
        right(g, tr("due"), tr("day", l.due()).getString(), 94, l.status() == LenderBook.LATE ? Ui.RED : Ui.INK);
        right(g, tr("pledge_worth"), money(l.who().pledgeValue()), 106, Ui.INK);
        Ui.rule(g, RX0, RX1, 121);
        wrap(g, l.status() == LenderBook.LATE && l.until() > v.day ? tr("why.waiting", in(l.until() - v.day)) : tr("why." + l.status()), RX0, 126, l.status() == LenderBook.LATE ? Ui.INK : Ui.INK_SOFT, 6);
    }

    private void cases(GuiGraphicsExtractor g, View v) {
        BailiffScreen.list(this, g, v, item, i -> pick(() -> item = i), page, n -> page = n);
        Case x = at(v.cases, item);
        if (x != null) BailiffScreen.detail(this, g, v, x);
    }

    static boolean open(Case x) { return x.status() < BailiffBook.SOLD; }
}
