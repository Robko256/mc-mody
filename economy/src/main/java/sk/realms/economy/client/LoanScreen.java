package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.finance.CreditBook;
import sk.realms.economy.menu.FinanceMenu;
import sk.realms.economy.net.FinanceRequest;
import sk.realms.economy.net.FinanceSnapshot.Bank;
import sk.realms.economy.net.FinanceSnapshot.Borrower;
import sk.realms.economy.net.FinanceSnapshot.Debtor;
import sk.realms.economy.net.FinanceSnapshot.Loan;
import sk.realms.economy.net.FinanceSnapshot.MyBank;
import sk.realms.economy.net.FinanceSnapshot.Pledge;
import sk.realms.economy.net.FinanceSnapshot.View;

/** Úvery pri prepážke: Nový úver (kto, banka, suma, zástava), Moje úvery (splácanie) a pre majiteľa banky Upomienky. */
public class LoanScreen extends FinanceScreen {
    public static final int TAB_NEW = 0, TAB_MINE = 1, TAB_REMIND = 2;
    private static final int[] WEEKS = {4, 8, 13, 26};
    private int borrower, borrowerPage, bank, bankPage, weeks = 1, pledge = -1, pledgePage, loan, loanPage, myBank, debtor, debtorPage;

    /** Úver aj s tým, kto ho má. */
    private record Mine(Borrower who, Loan loan) {
    }

    public LoanScreen(FinanceMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "loan"); }

    @Override
    protected Skin skin() { return Skin.BANK; }

    @Override
    protected List<Component> tabs() {
        return view() == null || view().myBanks.isEmpty() ? List.of(tr("tab.new"), tr("tab.mine")) : List.of(tr("tab.new"), tr("tab.mine"), tr("tab.remind"));
    }

    private List<Mine> mine(View v) {
        List<Mine> out = new ArrayList<>();
        for (Borrower b : v.borrowers) for (Loan l : b.loans()) out.add(new Mine(b, l));
        out.sort(java.util.Comparator.comparing((Mine m) -> m.loan.status() == sk.realms.economy.finance.Loan.PAID).thenComparing(m -> -m.loan.owed()));
        return out;
    }

    /** Zástavy vybraného žiadateľa: tovar zo skladu hráča a akcie na jeho účte. */
    private List<Pledge> pledges(View v) {
        String who = at(v.borrowers, borrower).account();
        return v.pledges.stream().filter(p -> p.unit() > 0 && (p.kind() == sk.realms.economy.finance.Loan.GOODS || p.account().equals(who))).toList();
    }

    private Pledge pledge(View v) {
        List<Pledge> all = pledges(v);
        return pledge < 0 || pledge >= all.size() ? null : all.get(pledge);
    }

    /** Koľko kusov treba založiť, aby zástava pokryla sumu. */
    private static long units(Pledge p, long amount) { return Math.min(p.units(), Math.max(1, (amount * 100 + p.unit() - 1) / p.unit() + (amount > 0 ? 1 : 0))); }

    private boolean opened;

    /** Prvý výber: najlacnejšia banka, ktorá má čo požičať. */
    @Override
    public void refreshView() {
        View v = view();
        if (!opened && v != null) {
            opened = true;
            for (int i = 0; i < v.banks.size(); i++) if (full(v.banks.get(bank)) || !full(v.banks.get(i)) && v.banks.get(i).rates().getFirst() < v.banks.get(bank).rates().getFirst()) bank = i;
        }
        super.refreshView();
    }

    private static boolean full(Bank b) { return b.room() < CreditBook.MIN_LOAN; }

    public void selectBorrower(int i) { keep(() -> { borrower = i; pledge = -1; }); }
    public void selectBank(int i) { keep(() -> bank = i); }
    public void selectPledge(int i) { keep(() -> pledge = i); }

    @Override
    protected void widgets(int tab, View v) {
        switch (tab) {
            case TAB_NEW -> {
                if (v.remote || v.banks.isEmpty()) return;
                amountBox(RX0, 34, 86, 8);
                for (int i = 0; i < WEEKS.length; i++) {
                    int n = i;
                    button(LX0 + i * 44, 177, 42, 16, Component.literal(Integer.toString(WEEKS[i])), weeks == i ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> keep(() -> weeks = n));
                }
                main = primary(PW, Component.empty(), () -> {
                    Pledge p = pledge(v);
                    send(FinanceRequest.TAKE_LOAN, at(v.borrowers, borrower).account(), at(v.banks, bank).id() + "|" + (p == null ? "" : p.id()), WEEKS[weeks],
                            p == null ? 0 : p.kind() | (int) units(p, amount()) << 2, amount());
                });
            }
            case TAB_MINE -> {
                Mine m = at(mine(v), loan);
                if (m == null || m.loan.status() == sk.realms.economy.finance.Loan.PAID) return;
                String who = m.who.account(), id = Long.toString(m.loan.id());
                amountBox(RX0, 176, 86, 9);
                main = primary(86, Component.empty(), () -> send(FinanceRequest.REPAY, who, id, 0, 0, amount() > 0 ? amount() : m.loan.owed() > 0 ? m.loan.owed() : m.loan.installment()));
                second = side(86, tr("repay_all"), () -> send(FinanceRequest.REPAY, who, id, 0, 0, 0));
            }
            default -> {
                MyBank b = at(v.myBanks, myBank);
                if (b == null) return;
                if (typed.isEmpty()) typed = Long.toString(b.fee());
                amountBox(LX0, 180, 60, 3);
                button(LX0 + 66, 180, 110, 16, tr("save_fee"), UiButton.Kind.PRIMARY, () -> send(FinanceRequest.REMINDER_FEE, b.id(), "", 0, 0, amount())).active = !v.remote;
                Debtor d = at(b.debtors(), debtor);
                if (d == null) return;
                main = primary(d.npc() ? PW : 110, d.npc() ? tr("remind_firm") : d.reminders() >= 3 ? tr("remind_done") : tr("remind", d.reminders() + 1),
                        () -> send(FinanceRequest.REMIND, b.id(), d.id(), 0, 0, 0));
                main.active = !v.remote && d.reminders() < 3;
                if (!d.npc()) second = side(62, Component.empty(), () -> confirmed(() -> send(FinanceRequest.FORGIVE, b.id(), d.id(), 0, 0, 0)));
            }
        }
    }

    private long limit(View v) {
        Pledge p = pledge(v);
        return p == null ? at(v.borrowers, borrower).limit() : p.unit() * p.units() / 100;
    }

    @Override
    protected void refresh() {
        View v = view();
        long n = amount();
        switch (tab()) {
            case TAB_NEW -> {
                if (main == null) return;
                Bank b = at(v.banks, bank);
                main.setMessage(n > 0 ? tr("take", money(n)) : tr("take_none"));
                main.active = n >= CreditBook.MIN_LOAN && n <= limit(v) && n <= b.room() && (b.auto() < 0 || n <= b.auto()) && at(v.borrowers, borrower).grade() < CreditBook.WORST;
            }
            case TAB_MINE -> {
                if (main == null) return;
                Mine m = at(mine(v), loan);
                long pay = n > 0 ? n : m.loan.owed() > 0 ? m.loan.owed() : m.loan.installment();
                main.setMessage(tr("repay", money(pay)));
                main.active = m.who.balance() >= Math.min(pay, m.loan.left() + m.loan.owed());
                second.active = m.who.balance() >= m.loan.left();
            }
            default -> {
                if (second != null) second.setMessage(tr(confirm ? "forgive_sure" : "forgive"));
            }
        }
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        switch (tab) {
            case TAB_NEW -> drawNew(g, v);
            case TAB_MINE -> drawMine(g, v);
            default -> drawRemind(g, v);
        }
    }

    private void drawNew(GuiGraphicsExtractor g, View v) {
        if (v.remote || v.banks.isEmpty()) {
            empty(g, tr("only_bank"));
            return;
        }
        label(g, tr("who"), LX0, Ui.TOP);
        int p = pager(g, borrowerPage, v.borrowers.size(), 3, 101, x -> borrowerPage = x);
        for (int i = 0; i < 3 && p * 3 + i < v.borrowers.size(); i++) {
            int at = p * 3 + i;
            Borrower b = v.borrowers.get(at);
            one(g, 65 + i * 12, b.name(), grade(b.grade()), RegisterScreen.dark(b.grade()), at == borrower, () -> selectBorrower(at));
        }
        label(g, tr("bank"), LX0, 117);
        int rows = v.banks.size() > 3 ? 2 : 3; // stránkovanie zaberie tretí riadok
        int q = pager(g, bankPage, v.banks.size(), rows, 153, x -> bankPage = x);
        for (int i = 0; i < rows && (rows == 3 ? i : q * 2 + i) < v.banks.size(); i++) {
            int at = rows == 3 ? i : q * 2 + i;
            Bank b = v.banks.get(at);
            one(g, 129 + i * 12, Component.translatable(b.name()).getString(), full(b) ? tr("bank_full").getString() : CounterScreen.yearly(b.rates().get(Math.min(borrower, b.rates().size() - 1))), full(b) ? Ui.RED : Ui.INK, at == bank, () -> selectBank(at));
        }
        label(g, tr("weeks"), LX0, 167);
        Borrower who = at(v.borrowers, borrower);
        Bank b = at(v.banks, bank);
        label(g, tr("how_much"), RX0, Ui.RTOP);
        label(g, tr("security"), RX0, 58);
        List<Pledge> all = pledges(v);
        row(g, RX0 - 2, 68, PW + 4, 12, pledge < 0, () -> selectPledge(-1));
        right(g, tr("no_security"), tr("to_limit", money(who.limit())).getString(), 69, Ui.INK);
        int pages = Math.max(1, (all.size() + 3) / 4), from = Math.floorMod(pledgePage, pages) * 4;
        for (int i = 0; i < 4 && from + i < all.size(); i++) {
            int at = from + i;
            Pledge x = all.get(at);
            row(g, RX0 - 2, 80 + i * 12, PW + 4, 12, at == pledge, () -> selectPledge(at));
            right(g, Component.literal((x.kind() == 1 ? item(x.id()) : Component.translatable(x.name()).getString()) + " " + x.units() + " " + tr("pieces").getString()),
                    tr("to_limit", money(x.unit() * x.units() / 100)).getString(), 81 + i * 12, Ui.INK);
        }
        if (pages > 1) {
            row(g, RX0 - 2, 128, PW + 4, 12, false, () -> pledgePage++);
            Ui.text(g, font, common("more"), RX0, 129, PW, Ui.STAMP);
        }
        Ui.rule(g, RX0, RX1, 142);
        long n = amount();
        int rate = b.rates().get(Math.min(borrower, b.rates().size() - 1));
        long interest = n <= 0 ? 0 : Math.max(1, n * rate / 10_000), part = (n + WEEKS[weeks] - 1) / WEEKS[weeks];
        right(g, tr("first"), money(part + interest), 147, Ui.INK);
        right(g, tr("interest_total"), money(interest * (WEEKS[weeks] + 1) / 2), 159, Ui.INK);
        Pledge x = pledge(v);
        if (x != null) right(g, tr("pledged"), units(x, n) + " " + tr("pieces").getString(), 171, Ui.STAMP);
        Component why = who.grade() >= CreditBook.WORST ? tr("why.grade") : n > limit(v) ? tr("why.limit") : n > b.room() ? tr("why.room", money(b.room()))
                : b.auto() >= 0 && n > b.auto() ? tr("why.auto", money(b.auto())) : null;
        if (why != null) Ui.text(g, font, why, RX0, 185, PW, Ui.RED);
        else Ui.text(g, font, tr(x == null ? "grade_hint" : "pledge_hint"), RX0, 185, PW, Ui.INK_SOFT);
    }

    private void drawMine(GuiGraphicsExtractor g, View v) {
        List<Mine> all = mine(v);
        if (all.isEmpty()) {
            empty(g, tr("none"));
            return;
        }
        label(g, tr("my_loans"), LX0, Ui.TOP);
        int p = pager(g, loanPage, all.size(), 5, 196, x -> loanPage = x);
        for (int i = 0; i < 5 && p * 5 + i < all.size(); i++) {
            int at = p * 5 + i;
            Mine m = all.get(at);
            two(g, 65 + i * 26, m.who.name(), Component.translatable(m.loan.bank()).getString(), money(m.loan.left()), state(m.loan).getString(), Ui.INK,
                    m.loan.owed() > 0 ? Ui.RED : m.loan.status() == 1 ? Ui.INK_SOFT : Ui.GREEN, at == loan, () -> pick(() -> loan = at));
        }
        Loan l = at(all, loan).loan;
        label(g, tr("left"), RX0, Ui.RTOP);
        big(g, money(l.left()), tr("of", money(l.principal())), 34, Ui.INK);
        Ui.bar(g, RX0, 56, PW, 9, 1 - l.left() / (double) Math.max(1, l.principal()), Ui.GREEN);
        right(g, tr("installment"), money(l.installment()), 72, Ui.INK);
        if (l.status() == 0) right(g, tr("due"), in(l.due() - v.day), 84, Ui.INK);
        right(g, tr("collateral"), tr("kind." + l.collateral()).getString(), 96, Ui.INK);
        if (l.owed() > 0) {
            Ui.rule(g, RX0, RX1, 111);
            right(g, tr("overdue"), money(l.owed()), 117, Ui.RED);
            right(g, tr("late"), days(l.late()), 129, Ui.RED);
            right(g, tr("reminders"), Integer.toString(l.reminders()), 141, Ui.RED);
        } else {
            Ui.wrap(g, font, tr(l.status() == 1 ? "paid_hint" : "auto_hint"), RX0, 114, PW, Ui.INK_SOFT, 4);
        }
        if (l.status() != 1) label(g, tr("amount_hint"), RX0, 165);
    }

    private Component state(Loan l) { return l.status() == 1 ? tr("state.paid") : l.status() == 2 ? tr("state.recovery") : l.owed() > 0 ? tr("state.late", days(l.late())) : tr("state.ok"); }

    private void drawRemind(GuiGraphicsExtractor g, View v) {
        MyBank b = at(v.myBanks, myBank);
        if (b == null) return;
        label(g, tr("late_list"), LX0, Ui.TOP);
        if (b.debtors().isEmpty()) Ui.wrap(g, font, tr("nobody_late"), LX0, 65, PW, Ui.INK_SOFT, 3);
        int p = pager(g, debtorPage, b.debtors().size(), 3, 143, x -> debtorPage = x);
        for (int i = 0; i < 3 && p * 3 + i < b.debtors().size(); i++) {
            int at = p * 3 + i;
            Debtor d = b.debtors().get(at);
            two(g, 65 + i * 26, Component.translatable(d.name()).getString(), tr(d.npc() ? "firm_late" : "sent." + d.reminders()).getString(), money(d.owed()), days(d.late()), Ui.INK, Ui.RED,
                    at == debtor, () -> pick(() -> debtor = at));
        }
        check(g, LX0, 157, PW, tr("auto"), b.auto(), () -> send(FinanceRequest.AUTO_REMIND, b.id(), "", b.auto() ? 0 : 1, 0, 0));
        label(g, tr("fee", money(b.fee())), LX0, 170);
        if (v.myBanks.size() > 1) {
            row(g, LX0 - 2, 202, PW + 4, 12, false, () -> pick(() -> {
                myBank = (myBank + 1) % v.myBanks.size();
                debtor = 0;
            }));
            Ui.text(g, font, tr("next_bank", b.name()), LX0, 203, PW, Ui.STAMP);
        } else {
            Ui.text(g, font, tr("fee_hint"), LX0, 203, PW, Ui.INK_SOFT);
        }
        label(g, tr("steps"), RX0, Ui.RTOP);
        Debtor d = at(b.debtors(), debtor);
        Ui.title(g, font, d == null ? Component.literal(b.name()) : Component.translatable(d.name()), RX0, 33, PW, Ui.INK);
        if (d != null && d.npc()) {
            right(g, tr("left"), money(d.left()), 58, Ui.INK);
            right(g, tr("overdue"), money(d.owed()), 70, Ui.RED);
            Ui.wrap(g, font, tr("firm_hint"), RX0, 90, PW, Ui.INK_SOFT, 7);
            return;
        }
        int sent = d == null ? 0 : d.reminders();
        g.fill(RX0 + 6, 62, RX0 + 8, 162, Ui.RULE);
        for (int i = 0; i < 4; i++) {
            int y = 55 + i * 34;
            g.fill(RX0 + 1, y, RX0 + 13, y + 12, Ui.INK_SOFT);
            g.fill(RX0 + 2, y + 1, RX0 + 12, y + 11, i < sent ? Ui.GREEN : i == sent && d != null ? Ui.STAMP : Ui.PAPER_HI);
            Ui.bold(g, font, tr("step." + i), RX0 + 20, y - 1, PW - 20, i == sent && d != null ? Ui.STAMP : Ui.INK);
            Ui.text(g, font, tr("step_when." + i), RX0 + 20, y + 11, PW - 20, Ui.INK_SOFT);
        }
    }
}
