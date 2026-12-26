package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.casino.Blackjack;
import sk.realms.economy.casino.CasinoState;
import sk.realms.economy.casino.Plain;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.CasinoMenu;
import sk.realms.economy.net.CasinoRequest;
import sk.realms.economy.net.CasinoSnapshot.View;

/** Blackjack: karty krupiéra a hráča, vpravo súčet a čo znamená ďalšia karta. */
final class BlackjackScreen extends CasinoScreen.Table {
    BlackjackScreen(CasinoMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override
    void gameWidgets(View v) {
        if (v.phase >= 0 && !v.over) {
            main = primary(86, tr("hit"), () -> send(CasinoRequest.HIT, "", 0, 0));
            second = button(RX0 + 90, Ui.ACTION_Y, 86, Ui.ACTION_H, tr("stand"), UiButton.Kind.SECONDARY, () -> send(CasinoRequest.STAND, "", 0, 0));
        } else if (!shut()) {
            stakes(v, 111);
            main = primary(PW, Component.empty(), () -> send(CasinoRequest.DEAL, "", 0, stake()));
        }
    }

    @Override
    protected void refresh() { if (main != null && second == null) main.setMessage(tr("deal", money(stake()))); }

    @Override
    void game(GuiGraphicsExtractor g, View v) {
        boolean cards = v.phase >= 0;
        kv(g, tr("dealer"), cards ? Integer.toString(Blackjack.total(v.table)) : "", LX0, LX1, 53, Ui.INK_SOFT);
        hand(g, cards ? v.table : List.of(), 2, LX0, 65);
        kv(g, tr("you"), cards ? Integer.toString(Blackjack.total(v.mine)) : "", LX0, LX1, 124, Ui.INK_SOFT);
        hand(g, cards ? v.mine : List.of(), 2, LX0, 136);
        if (cards && !v.over) {
            label(g, tr("have"), RX0, Ui.RTOP);
            Ui.big(g, font, Integer.toString(Blackjack.total(v.mine)), RX0, 34, PW, Ui.INK);
            Ui.text(g, font, tr("dealer.draws"), RX0, 56, PW, Ui.INK_SOFT);
            kv(g, tr("stake"), money(v.stake), RX0, RX1, 74, Ui.INK);
            kv(g, tr("win.gets"), money(v.stake * 2), RX0, RX1, 87, Ui.INK);
            kv(g, tr("busts"), Plain.num(Math.round(v.busts * 10) / 10.0) + " %", RX0, RX1, 100, v.busts > 50 ? Ui.RED : Ui.INK);
            kv(g, tr("stands"), Plain.num(Math.round(v.chance * 10) / 10.0) + " %", RX0, RX1, 113, Ui.INK);
            say(g, Plain.draw(v.busts, v.chance), RX0, 132, PW);
            return;
        }
        if (cards) {
            result(g, tr("phase." + Blackjack.Phase.values()[v.phase].name().toLowerCase(java.util.Locale.ROOT)), v.won, v.stake, Ui.RTOP);
        } else {
            label(g, tr("tab.rules"), RX0, Ui.RTOP);
            Ui.wrap(g, font, tr("blackjack.short"), RX0, 34, PW, Ui.INK, 4);
        }
        if (shut()) {
            closed(g, v, 80);
            return;
        }
        label(g, tr("stake"), RX0, 101);
        kv(g, tr("win.gets"), money(stake() * 2), RX0, RX1, 131, Ui.INK);
        kv(g, tr("win.natural"), money(stake() * 2 + stake() / 2), RX0, RX1, 144, Ui.INK);
        say(g, Plain.cost(v.back, v.plain), RX0, 160, PW);
    }

    @Override
    String played(CasinoState.Played p) {
        String[] n = p.note().split(":");
        return n.length < 2 ? p.note() : tr("mine.blackjack", n[0], n[1]).getString();
    }
}
