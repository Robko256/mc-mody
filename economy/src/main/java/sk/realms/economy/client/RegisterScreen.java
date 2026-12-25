package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.FinanceMenu;
import sk.realms.economy.net.FinanceRequest;
import sk.realms.economy.net.FinanceSnapshot.Loan;
import sk.realms.economy.net.FinanceSnapshot.Look;
import sk.realms.economy.net.FinanceSnapshot.Person;
import sk.realms.economy.net.FinanceSnapshot.View;

/** Úverový register: Môj záznam (zadarmo) a Overiť (cudzí záznam za poplatok mestu). */
public class RegisterScreen extends FinanceScreen {
    public static final int TAB_ME = 0, TAB_CHECK = 1;
    private static final int ROWS = 9;
    private int person, page;

    public RegisterScreen(FinanceMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "reg"); }

    @Override
    protected Skin skin() { return Skin.REGISTER; }

    @Override
    protected List<Component> tabs() { return List.of(tr("tab.me"), tr("tab.check")); }

    public void selectPerson(int i) { pick(() -> person = i); }

    @Override
    protected void widgets(int tab, View v) {
        Person p = at(v.people, person);
        if (tab == TAB_ME) { // čo je po splatnosti, dá sa zaplatiť rovno pri registri
            v.loans.stream().filter(l -> l.owed() > 0).findFirst().ifPresent(l -> {
                main = button(LX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr("pay_now", money(l.owed())), sk.realms.economy.client.ui.UiButton.Kind.PRIMARY,
                        () -> send(FinanceRequest.REPAY, "", Long.toString(l.id()), 0, 0, l.owed()));
                main.active = v.balance >= l.owed();
            });
        }
        if (tab != TAB_CHECK || p == null || p.grade() >= 0) return;
        main = primary(PW, tr("lookup", money(v.lookupFee)), () -> send(FinanceRequest.LOOKUP, p.key(), "", 0, 0, 0));
        main.active = v.balance >= v.lookupFee;
    }

    /** NPC firma má kľúč prekladu, hráč a jeho firma vlastné meno. */
    /** Firma mesta príde ako „kľúč|zakladateľ“, hráč a jeho firma ako obyčajné meno. */
    private static String name(Person p) {
        int cut = p.npc() ? p.name().indexOf('|') : -1;
        if (cut < 0) return p.name();
        String arg = p.name().substring(cut + 1);
        return cut == 0 ? arg : Component.translatable(p.name().substring(0, cut), arg).getString();
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        if (tab == TAB_ME) drawMe(g, v);
        else drawCheck(g, v);
    }

    private void drawMe(GuiGraphicsExtractor g, View v) {
        label(g, tr("banks_see"), LX0, Ui.TOP);
        if (v.loans.isEmpty()) Ui.wrap(g, font, tr("no_loans"), LX0, 65, PW, Ui.INK_SOFT, 4);
        for (int i = 0; i < Math.min(3, v.loans.size()); i++) {
            Loan l = v.loans.get(i);
            boolean paid = l.status() == sk.realms.economy.finance.Loan.PAID;
            two(g, 65 + i * 26, Component.translatable(l.bank()).getString(), tr("loan_of", money(l.principal()), money(l.left())).getString(),
                    (paid ? tr("paid") : l.owed() > 0 ? tr("late", days(l.late())) : tr("on_time")).getString(), "",
                    paid ? Ui.INK_SOFT : l.owed() > 0 ? Ui.RED : Ui.GREEN, Ui.INK, false, () -> { });
        }
        Ui.rule(g, LX0, LX1, 145);
        label(g, tr("who_looked"), LX0, 150);
        if (v.looks.isEmpty()) Ui.text(g, font, tr("nobody"), LX0, 162, PW, Ui.INK_SOFT);
        int n = v.looks.size();
        for (int i = 0; i < Math.min(3, n); i++) {
            Look l = v.looks.get(n - 1 - i);
            left(g, Component.translatable(l.who()), common("on_day", l.day()).getString(), 162 + i * 12, Ui.INK);
        }
        label(g, tr("my_grade"), RX0, Ui.RTOP);
        Ui.title(g, font, Component.literal(v.name), RX0, 33, PW, Ui.INK);
        entry(g, v.me);
        Ui.rule(g, RX0, RX1, 143);
        label(g, tr("grade_does"), RX0, 148);
        right(g, Component.literal("A, B"), tr("does.ab").getString(), 160, Ui.GREEN);
        right(g, Component.literal("C"), tr("does.c").getString(), 172, Ui.BRASS_DARK);
        right(g, Component.literal("D"), tr("does.d").getString(), 184, 0xFFC9682C);
        right(g, Component.literal("E"), tr("does.e").getString(), 196, Ui.RED);
    }

    private void entry(GuiGraphicsExtractor g, Person p) {
        grades(g, p.grade());
        right(g, tr("open"), Integer.toString(p.open()), 87, Ui.INK);
        right(g, tr("debt"), money(p.debt()), 99, Ui.INK);
        right(g, tr("worst"), days(p.worst()), 111, p.worst() > 0 ? Ui.RED : Ui.INK);
        right(g, tr("thirds"), Integer.toString(p.thirds() + p.defaults()), 123, p.thirds() + p.defaults() > 0 ? Ui.RED : Ui.INK);
    }

    private void drawCheck(GuiGraphicsExtractor g, View v) {
        Person sel = at(v.people, person);
        if (sel == null) {
            empty(g, tr("no_people"));
            return;
        }
        label(g, tr("who"), LX0, Ui.TOP);
        int p = pager(g, page, v.people.size(), ROWS, 65 + ROWS * 12, x -> page = x);
        for (int i = 0; i < ROWS && p * ROWS + i < v.people.size(); i++) {
            int at = p * ROWS + i;
            Person x = v.people.get(at);
            one(g, 65 + i * 12, name(x), x.grade() < 0 ? tr("unchecked").getString() : grade(x.grade()), x.grade() < 0 ? Ui.INK_SOFT : dark(x.grade()), at == person, () -> selectPerson(at));
        }
        Ui.rule(g, LX0, LX1, 187);
        Ui.wrap(g, font, tr("fee_hint"), LX0, 191, PW, Ui.INK_SOFT, 3);
        label(g, tr("record"), RX0, Ui.RTOP);
        Ui.title(g, font, Component.literal(name(sel)), RX0, 33, PW, Ui.INK);
        if (sel.grade() < 0) {
            grades(g, -1);
            Ui.wrap(g, font, tr("lookup_hint"), RX0, 90, PW, Ui.INK_SOFT, 6);
            return;
        }
        entry(g, sel);
        Ui.rule(g, RX0, RX1, 143);
        Ui.wrap(g, font, tr("repair_hint"), RX0, 149, PW, Ui.INK_SOFT, 4);
    }

    /** Známka ako farba textu na papieri (zlatá C je na papieri nečitateľná). */
    static int dark(int grade) { return grade == 2 ? Ui.BRASS_DARK : grade == 1 ? 0xFFA9C46A : GRADE[grade]; }
}
