package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.casino.CasinoState;
import sk.realms.economy.casino.Plain;
import sk.realms.economy.casino.Poker;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.CasinoMenu;
import sk.realms.economy.net.CasinoRequest;
import sk.realms.economy.net.CasinoSnapshot.Seat;
import sk.realms.economy.net.CasinoSnapshot.View;

/** Poker proti ľuďom z mesta: karty na stole, tvoje dve karty, čo spravili ostatní a aká je šanca. */
final class PokerScreen extends CasinoScreen.Table {
    PokerScreen(CasinoMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override
    void gameWidgets(View v) {
        if (v.phase >= 0 && !v.over) {
            button(RX0, Ui.ACTION_Y - 20, PW, Ui.ACTION_H, tr("fold"), UiButton.Kind.DANGER, () -> send(CasinoRequest.MOVE, "", 0, 0));
            main = primary(v.raise > 0 ? 86 : PW, v.call > 0 ? tr("call", money(v.call)) : tr("check"), () -> send(CasinoRequest.MOVE, "", 1, 0));
            if (v.raise > 0) second = button(RX0 + 90, Ui.ACTION_Y, 86, Ui.ACTION_H, tr("raise", money(v.raise)), UiButton.Kind.SECONDARY, () -> send(CasinoRequest.MOVE, "", 2, 0));
        } else if (!shut()) {
            stakes(v, 119);
            main = primary(PW, tr("sit"), () -> send(CasinoRequest.SIT, "", 0, stake()));
        }
    }

    @Override
    void game(GuiGraphicsExtractor g, View v) {
        boolean cards = v.phase >= 0;
        label(g, tr("board"), LX0, 53);
        hand(g, v.table, 5, LX0, 64);
        label(g, tr("yours"), LX0, 118);
        hand(g, v.mine, 2, LX0, 129);
        if (cards) Ui.title(g, font, tr("kind." + v.kind), LX0, 182, PW, GOLD);
        if (cards && !v.over) {
            label(g, tr("bank"), RX0, Ui.RTOP);
            Ui.big(g, font, money(v.inPot), RX0, 34, PW, Ui.INK);
            others(g, v, 58);
            kv(g, tr("chance.best"), Math.round(v.chance) + " %", RX0, RX1, 100, GOLD);
            say(g, Plain.poker(v.chance, v.call, v.inPot), RX0, 116, PW);
            return;
        }
        if (cards) {
            Seat me = v.seats.getFirst();
            String first = v.seats.stream().filter(Seat::won).map(s -> who(s.name())).findFirst().orElse("");
            label(g, me.won() ? tr("poker.won") : tr("poker.lost", first), RX0, Ui.RTOP);
            Ui.big(g, font, me.won() ? "+" + money(v.won) : minus(me.in()), RX0, 34, PW, me.won() ? GOLD : Ui.RED);
            others(g, v, 58);
        } else {
            label(g, tr("tab.rules"), RX0, Ui.RTOP);
            Ui.wrap(g, font, tr("poker.short"), RX0, 34, PW, Ui.INK, 6);
        }
        if (shut()) {
            closed(g, v, 110);
            return;
        }
        label(g, tr("stake.unit"), RX0, 109);
        kv(g, tr("poker.cap"), money(stake() * Poker.CAP), RX0, RX1, 140, Ui.INK);
        say(g, new Plain.Say("rake_guest", List.of(Plain.num(v.back / 100.0)), "rake_like", List.of(), false), RX0, 156, PW);
    }

    private void others(GuiGraphicsExtractor g, View v, int y) {
        for (int i = 1; i < v.seats.size(); i++) {
            Seat s = v.seats.get(i);
            String did = v.over && s.cards().size() == 2 ? rank(s.cards().get(0)) + " " + rank(s.cards().get(1)) : s.did().isEmpty() ? "" : tr("did_poker." + s.did(), money(s.sum())).getString();
            kv(g, Component.literal(who(s.name())), did, RX0, RX1, y + (i - 1) * 13, s.won() ? GOLD : s.folded() ? Ui.INK_DISABLED : Ui.INK);
        }
    }

    @Override String played(CasinoState.Played p) { return tr("mine.poker", money(p.stake())).getString(); }
}
