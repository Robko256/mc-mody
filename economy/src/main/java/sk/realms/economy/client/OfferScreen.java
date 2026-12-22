package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.PowerMenu;
import sk.realms.economy.net.PowerRequest;
import sk.realms.economy.net.PowerSnapshot.Offer;
import sk.realms.economy.net.PowerSnapshot.View;

/** Magnát vystúpil z koča a chce kúpiť firmu mimo burzy. Predať celú, alebo odmietnuť. */
public class OfferScreen extends PowerScreen {
    public OfferScreen(PowerMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "visit"); }

    @Override protected List<Component> tabs() { return List.of(tr("tab")); }

    @Override
    protected void widgets(int tab, View v) {
        if (v.offers.isEmpty()) return;
        String company = v.offers.getFirst().company();
        main = primary(110, tr("sell"), () -> confirmed(() -> send(PowerRequest.ANSWER, company, 1, 0, 0)));
        second = side(62, tr("refuse"), () -> send(PowerRequest.ANSWER, company, 0, 0, 0));
    }

    @Override
    protected void refresh() { if (main != null) main.setMessage(tr(confirm ? "sell_confirm" : "sell")); }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        if (v.offers.isEmpty()) {
            empty(g, tr("gone"));
            return;
        }
        Offer o = v.offers.getFirst();
        label(g, tr("firm"), LX0, Ui.TOP);
        Ui.title(g, font, lit(o.name()), LX0, 63, PW, Ui.INK);
        left(g, tr("account"), money(o.balance()), 84, Ui.INK);
        left(g, tr("debt"), money(o.debt()), 96, o.debt() > 0 ? Ui.RED : Ui.INK);
        left(g, tr("profit"), signed(o.profit()), 108, tone(o.profit()));
        left(g, tr("workers"), Integer.toString(o.workers()), 120, Ui.INK);
        Ui.rule(g, LX0, LX1, 135);
        Ui.wrap(g, font, tr("what"), LX0, 141, PW, Ui.INK_SOFT, 6);
        label(g, power("press." + natureKey(o.magnate(), o.nature()) + ".title"), RX0, Ui.RTOP);
        Ui.title(g, font, power("magnate." + o.magnate()), RX0, 33, PW, Ui.INK);
        Ui.wrap(g, font, tr("says." + o.nature()), RX0, 54, PW, Ui.INK, 4);
        Ui.rule(g, RX0, RX1, 102);
        label(g, tr("price"), RX0, 107);
        big(g, money(o.price()), tr("whole"), 117, Ui.INK);
        right(g, tr("until"), in(o.until() - v.day), 142, Ui.RED);
        Ui.wrap(g, font, tr("refuse_note"), RX0, 158, PW, Ui.INK_SOFT, 3);
    }
}
