package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.casino.CasinoState.Pledge;
import sk.realms.economy.casino.Plain;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.CasinoMenu;
import sk.realms.economy.net.CasinoRequest;
import sk.realms.economy.net.CasinoSnapshot.Thing;
import sk.realms.economy.net.CasinoSnapshot.View;

/** Recepcia: žetóny za peniaze alebo za majetok, vrátenie žetónov, pôžička a členstvo. */
final class CasinoDeskScreen extends CasinoScreen {
    private int row;

    CasinoDeskScreen(CasinoMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override
    protected List<Component> tabs() { return List.of(tr("tab.buy"), tr("tab.swap"), tr("tab.cash"), tr("tab.member")); }

    @Override
    protected List<Chip> chips() {
        return loaded() ? List.of(new Chip(tr("chips", money(view().chips)), Ui.HEADER_TEXT)) : List.of();
    }

    @Override protected Component subtitle() { return tr("desk.name"); }

    private Thing thing(View v) { return row < v.things.size() ? v.things.get(row) : null; }

    private Pledge pledge(View v) { return row >= v.things.size() && row - v.things.size() < v.pledges.size() ? v.pledges.get(row - v.things.size()) : null; }

    @Override
    protected void widgets(int tab, View v) {
        if (!v.shut.isEmpty()) return;
        switch (tab) {
            case 0 -> {
                quick(new long[] {50, 200, 1_000}, 36);
                main = primary(PW, tr("buy"), () -> send(CasinoRequest.BUY, "", 0, amount()));
            }
            case 1 -> {
                Thing t = thing(v);
                Pledge p = pledge(v);
                if (t != null && v.takes) {
                    if (t.count() > 1) {
                        amountBox(RX0, 128, 60, 9);
                        box.setHint(Ui.hint(tr("pieces")));
                        button(RX0 + 64, 128, 50, 16, tr("all"), UiButton.Kind.SECONDARY, () -> type(Long.toString(t.count())));
                    }
                    main = primary(PW, tr("swap"), () -> confirmed(() -> send(CasinoRequest.PLEDGE, t.id(), t.kind(), count(t))));
                } else if (p != null) main = primary(PW, tr("redeem", money(p.paid)), () -> send(CasinoRequest.REDEEM, Long.toString(p.id), 0, 0));
            }
            case 2 -> {
                quick(new long[] {50, 200}, 36);
                button(RX0 + 88, 36, 40, 16, tr("all"), UiButton.Kind.SECONDARY, () -> type(Long.toString(v.chips)));
                main = primary(PW, tr("cash"), () -> send(CasinoRequest.CASH, "", 0, amount()));
            }
            default -> {
                if (v.joins) button(LX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr("join", money(v.membership)), UiButton.Kind.SECONDARY, () -> send(CasinoRequest.JOIN, "", 0, 0));
                if (v.debt > 0) {
                    amountBox(RX0, 64, 70, 9);
                    button(RX0 + 74, 64, 50, 16, tr("all"), UiButton.Kind.SECONDARY, () -> type(Long.toString(v.debt)));
                    main = primary(PW, tr("repay"), () -> send(CasinoRequest.REPAY, "", 0, amount()));
                } else if (v.lends) {
                    amountBox(RX0, 64, 70, 9);
                    box.setHint(Ui.hint(Component.literal(money(v.loanMax))));
                    main = primary(PW, tr("borrow"), () -> send(CasinoRequest.BORROW, "", 0, amount()));
                }
            }
        }
    }

    private void quick(long[] some, int y) {
        for (int i = 0; i < some.length; i++) {
            long s = some[i];
            button(RX0 + i * 44, y, 40, 16, Component.literal(money(s)), UiButton.Kind.SECONDARY, () -> type(Long.toString(s)));
        }
        amountBox(RX0 + 132, y, 44, 9);
    }

    private long count(Thing t) { return t.count() == 1 ? 1 : Math.min(t.count(), amount()); }

    @Override
    protected void refresh() {
        if (main == null) return;
        Thing t = tab() == 1 ? thing(view()) : null;
        if (tab() != 1) main.active = amount() > 0;
        else if (t != null) {
            main.active = count(t) > 0;
            main.setMessage(confirm ? tr("swap.sure") : tr("swap"));
        }
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        if (!v.shut.isEmpty()) {
            Ui.wrap(g, font, Component.translatable(v.shut, ""), LX0, Ui.TOP, PW, Ui.INK, 4);
            return;
        }
        switch (tab) {
            case 1 -> swap(g, v);
            case 3 -> member(g, v);
            default -> {
                left(g, tr("yours.account"), money(v.balance), Ui.TOP, Ui.INK);
                left(g, tr("yours.chips"), money(v.chips), Ui.TOP + 13, GOLD);
                Ui.wrap(g, font, tr(tab == 0 ? "buy.text" : "cash.text"), LX0, 92, PW, Ui.INK_SOFT, 6);
                label(g, tr(tab == 0 ? "buy.how" : "cash.how"), RX0, Ui.RTOP);
                label(g, tr(tab == 0 ? "buy.gets" : "cash.gets"), RX0, 70);
                Ui.big(g, font, money(amount()), RX0, 81, PW, amount() > 0 ? GOLD : Ui.INK_SOFT);
                Ui.wrap(g, font, tr("chips.text"), RX0, 106, PW, Ui.INK_SOFT, 4);
            }
        }
    }

    private void swap(GuiGraphicsExtractor g, View v) {
        if (!v.takes && v.pledges.isEmpty()) {
            empty(g, tr("swap.off"));
            return;
        }
        if (v.things.isEmpty() && v.pledges.isEmpty()) {
            empty(g, tr("swap.none"));
            return;
        }
        for (int i = 0; i < Math.min(6, v.things.size() + v.pledges.size()); i++) {
            int at = i;
            boolean own = i < v.things.size();
            Runnable go = () -> pick(() -> row = at);
            if (own) {
                Thing t = v.things.get(i);
                two(g, Ui.TOP + i * 25, t.name(), money((long) (t.value() * t.count())), tr("thing." + t.kind(), t.count()).getString(), tr("worth").getString(), Ui.INK, Ui.INK_SOFT, i == row, go);
            } else {
                Pledge p = v.pledges.get(i - v.things.size());
                two(g, Ui.TOP + i * 25, p.name, money(p.paid), tr("held").getString(), in(p.until - v.day), GOLD, p.until - v.day <= 1 ? Ui.RED : Ui.INK_SOFT, i == row, go);
            }
        }
        Thing t = thing(v);
        Pledge p = pledge(v);
        if (t != null) {
            long n = count(t), value = (long) (t.value() * n) * v.pledgeBps / 10_000;
            label(g, tr("swap.gets"), RX0, Ui.RTOP);
            Ui.big(g, font, money(value), RX0, 34, PW, GOLD);
            say(g, Plain.pledge(v.pledgeBps), RX0, 58, PW);
            if (t.count() > 1) label(g, tr("swap.count", t.count()), RX0, 116);
            kv(g, tr("swap.back"), money(value), RX0, RX1, 150, Ui.INK);
            kv(g, tr("swap.days"), days(v.pledgeDays), RX0, RX1, 162, Ui.INK);
            Ui.wrap(g, font, tr("swap.lose"), RX0, 175, PW, GOLD, 2);
        } else if (p != null) {
            label(g, tr("redeem.for"), RX0, Ui.RTOP);
            Ui.big(g, font, money(p.paid), RX0, 34, PW, Ui.INK);
            kv(g, tr("redeem.until"), in(p.until - v.day), RX0, RX1, 62, p.until - v.day <= 1 ? Ui.RED : Ui.INK);
            kv(g, tr("worth"), money(p.value), RX0, RX1, 75, Ui.INK);
            Ui.wrap(g, font, tr("swap.lose"), RX0, 94, PW, GOLD, 3);
        }
    }

    private void member(GuiGraphicsExtractor g, View v) {
        if (v.joins) {
            left(g, tr("member.price"), money(v.membership), Ui.TOP, Ui.INK);
            boolean in = v.memberUntil >= v.day;
            left(g, tr("member.state"), in ? days(v.memberUntil - v.day + 1) : tr("member.no").getString(), Ui.TOP + 13, in ? GOLD : Ui.INK_SOFT);
            Ui.wrap(g, font, tr("member.text"), LX0, 88, PW, Ui.INK_SOFT, 6);
        } else empty(g, tr("member.off"));
        label(g, tr("loan"), RX0, Ui.RTOP);
        if (v.debt > 0) {
            Ui.big(g, font, money(v.debt), RX0, 34, PW, Ui.RED);
            Ui.wrap(g, font, tr("debt.text"), RX0, 90, PW, Ui.INK_SOFT, 5);
        } else if (v.lends) {
            long sum = Math.max(amount(), 0);
            Ui.big(g, font, money(sum), RX0, 34, PW, Ui.INK);
            say(g, Plain.borrow(v.loanBps, sum > 0 ? sum : v.loanMax), RX0, 90, PW);
        } else Ui.wrap(g, font, tr("loan.off"), RX0, 38, PW, Ui.INK_SOFT, 3);
    }
}
