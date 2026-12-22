package sk.realms.economy.client;

import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.capital.BailiffBook;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.CapitalMenu;
import sk.realms.economy.net.CapitalRequest;
import sk.realms.economy.net.CapitalSnapshot.Case;
import sk.realms.economy.net.CapitalSnapshot.View;

/** Exekútor pri úradnom stole: prijať vec, zapečatiť zástavu a po troch dňoch ju predať hneď alebo v dražbe. */
public class BailiffScreen extends CapitalScreen {
    private int chosen, page;

    public BailiffScreen(CapitalMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override protected List<Component> tabs() { return List.of(cap("bailiff.tab.cases")); }

    @Override protected long balance() { return view().companyBalance; }

    public void pickCase(int i) { pick(() -> chosen = i); }

    @Override
    protected void widgets(int tab, View v) {
        Case x = at(v.cases, chosen);
        if (x == null) return;
        if (x.status() == BailiffBook.ORDERED) {
            main = primary(PW, tr("accept"), () -> send(CapitalRequest.ACCEPT, "", 0, 0, x.id()));
            main.active = v.license;
        } else if (x.status() == BailiffBook.SEALED) {
            main = primary(86, tr("sell"), () -> send(CapitalRequest.SELL, "", 0, 0, x.id()));
            second = side(86, tr("auction"), () -> send(CapitalRequest.AUCTION, "", 0, 0, x.id()));
            main.active = second.active = v.day >= x.sale();
        }
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        list(this, g, v, chosen, i -> pick(() -> chosen = i), page, n -> page = n);
        Case x = at(v.cases, chosen);
        if (x != null) detail(this, g, v, x);
        if (!v.license) Ui.text(g, font, cap("no_license"), RX0, 188, PW, Ui.RED);
    }

    /** Zoznam vecí; rovnaký vidí nebankovka, ktorá ich exekútorovi dala. */
    static void list(CapitalScreen s, GuiGraphicsExtractor g, View v, int on, IntConsumer pick, int page, IntConsumer turn) {
        long open = v.cases.stream().filter(LenderScreen::open).count();
        s.left(g, cap("bailiff.open"), Long.toString(open), Ui.TOP, Ui.INK);
        if (v.cases.isEmpty()) s.wrap(g, cap("bailiff.none"), LX0, 70, Ui.INK_SOFT, 5);
        int p = s.pager(g, page, v.cases.size(), 4, 174, turn);
        for (int i = 0; i < 4 && p * 4 + i < v.cases.size(); i++) {
            Case x = v.cases.get(p * 4 + i);
            int at = p * 4 + i;
            boolean waits = x.status() == BailiffBook.SEALED || x.status() == BailiffBook.AUCTION;
            s.two(g, 68 + i * 26, word(x.who().word()), LenderScreen.pledge(x.who()).getString(), money(x.debt()), waits ? in(x.sale() - v.day) : cap("bailiff.short." + x.status()).getString(),
                    LenderScreen.open(x) ? Ui.RED : Ui.INK_SOFT, Ui.INK_SOFT, at == Math.min(on, v.cases.size() - 1), () -> pick.accept(at));
        }
        Ui.rule(g, LX0, LX1, 188);
        s.wrap(g, cap("bailiff.rule"), LX0, 193, Ui.INK_SOFT, 2);
    }

    static void detail(CapitalScreen s, GuiGraphicsExtractor g, View v, Case x) {
        s.label(g, lit(word(x.who().word())), RX0, Ui.RTOP);
        boolean sold = x.status() == BailiffBook.SOLD;
        s.big(g, money(sold ? x.got() : x.debt()), cap(sold ? "bailiff.sold_for" : "bailiff.owes"), 33, Ui.INK);
        s.right(g, cap("bailiff.creditor"), word(x.creditor()), 58, Ui.INK);
        s.right(g, cap("bailiff.pledge"), LenderScreen.pledge(x.who()).getString().replaceFirst("^[^:]*: ", ""), 70, Ui.INK);
        s.right(g, cap("bailiff.worth"), cap("about", money(x.who().pledgeValue())).getString(), 82, Ui.INK);
        s.right(g, cap("bailiff.fee"), percent(v.bailiffBps), 94, Ui.INK);
        if (x.status() == BailiffBook.SEALED || x.status() == BailiffBook.AUCTION) s.right(g, cap("bailiff.sale"), in(x.sale() - v.day), 106, Ui.STAMP);
        if (sold) s.right(g, cap("bailiff.earned"), money(x.fee()), 106, Ui.GREEN);
        Ui.rule(g, RX0, RX1, 121);
        s.wrap(g, cap("bailiff.why." + x.status(), v.sealDays), RX0, 126, Ui.INK_SOFT, 5);
    }
}
