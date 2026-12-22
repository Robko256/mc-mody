package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.capital.HedgeBook;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.CapitalMenu;
import sk.realms.economy.net.CapitalRequest;
import sk.realms.economy.net.CapitalSnapshot.Offer;
import sk.realms.economy.net.CapitalSnapshot.Trip;
import sk.realms.economy.net.CapitalSnapshot.View;

/** Hedge fond pri váhach: Príležitosti (rozdiely cien miest podľa správ), Fond (náklady na ceste a výsledky) a Investori. */
public class HedgeScreen extends FundScreen {
    public static final int TAB_OFFERS = 0, TAB_FUND = 1, TAB_INVESTORS = 2;
    private String good = "";
    private int share = -1, trip, page, tripPage;

    public HedgeScreen(CapitalMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override
    protected List<Component> pages(View v) { return v.mine ? List.of(tr("tab.offers"), tr("tab.fund"), cap("tab.investors")) : List.of(cap("tab.investors")); }

    @Override protected int investors(View v) { return v.mine ? TAB_INVESTORS : 0; }

    public void pickGood(String id) { pick(() -> good = id); }

    private int share(View v) {
        if (share >= 0) return share;
        for (int i = 0; i < HedgeBook.SHARES.length; i++) if (HedgeBook.SHARES[i] == v.tradePct) return i;
        return 1;
    }

    private Offer chosen(View v) {
        for (Offer o : v.trades) if (o.good().equals(good)) return o;
        return v.trades.isEmpty() ? null : v.trades.getFirst();
    }

    @Override
    protected void pageWidgets(int tab, View v) {
        if (tab != TAB_OFFERS || v.fund.closed() || chosen(v) == null) return;
        choices(RX0, 150, List.of("10 %", "25 %", "50 %"), share(v), i -> pick(() -> share = i));
        main = primary(PW, tr("send"), () -> send(CapitalRequest.TRADE, chosen(view()).good(), HedgeBook.SHARES[share(view())], 0, 0));
        main.active = chosen(v).units().get(share(v)) > 0;
    }

    private static Component city(int i) { return cap("city." + i); }

    private static String age(int days) { return days == 0 ? common("today").getString() : days(days); }

    @Override
    protected void page(GuiGraphicsExtractor g, int tab, View v) {
        if (tab == TAB_OFFERS) offers(g, v);
        else trips(g, v);
    }

    private void offers(GuiGraphicsExtractor g, View v) {
        Ui.label(g, font, tr("good"), LX0, Ui.TOP, 50, Ui.INK_SOFT);
        Ui.labelRight(g, font, tr("buy").getString(), LX0 + 94, Ui.TOP, Ui.INK_SOFT);
        Ui.labelRight(g, font, tr("sell").getString(), LX0 + 134, Ui.TOP, Ui.INK_SOFT);
        Ui.labelRight(g, font, tr("news").getString(), LX1, Ui.TOP, Ui.INK_SOFT);
        Offer on = chosen(v);
        if (on == null) wrap(g, tr("no_news"), LX0, 66, Ui.INK_SOFT, 4);
        int p = pager(g, page, v.trades.size(), 5, 180, n -> page = n);
        for (int i = 0; i < 5 && p * 5 + i < v.trades.size(); i++) {
            Offer o = v.trades.get(p * 5 + i);
            int y = 66 + i * 23;
            row(g, LX0 - 2, y - 1, PW + 4, 23, o == on, () -> pick(() -> good = o.good()));
            // Dlhé meno tovaru ide obyčajným písmom, aby sa neskrátilo.
            int room = 95 - Ui.width(font, money(o.buy()), Ui.BOLD);
            if (Ui.width(font, item(o.good()), Ui.BOLD) <= room) Ui.bold(g, font, lit(item(o.good())), LX0, y, room, Ui.INK);
            else Ui.text(g, font, lit(item(o.good())), LX0, y, room + 4, Ui.INK);
            Ui.text(g, font, city(o.from()).getString() + ", " + city(o.to()).getString(), LX0, y + 10, PW, Ui.INK_SOFT);
            Ui.boldRight(g, font, money(o.buy()), LX0 + 98, y, Ui.INK);
            Ui.boldRight(g, font, money(o.sell()), LX0 + 134, y, Ui.INK);
            Ui.textRight(g, font, age(o.age()), LX1, y, Ui.INK_SOFT);
        }
        wrap(g, tr("age_note"), LX0, 193, Ui.INK_SOFT, 2);
        if (on == null) return;
        int s = share(v);
        label(g, tr("pieces", item(on.good()), on.units().get(s)), RX0, Ui.RTOP);
        big(g, money(on.cost().get(s)), tr("costs"), 33, Ui.INK);
        right(g, on.age() == 0 ? tr("paid_today") : tr("paid_before", tr(on.age() == 1 ? "day_ago" : "days_ago", on.age())), money(on.sell()), 58, Ui.INK);
        right(g, tr("depth"), tr("about", on.depth()).getString(), 70, Ui.INK);
        right(g, tr("road"), days(HedgeBook.ROAD_DAYS), 82, Ui.INK);
        right(g, tr("carrier"), tr("of_sale", percent(v.tradeFeeBps)).getString(), 94, Ui.INK);
        Ui.rule(g, RX0, RX1, 109);
        wrap(g, tr("count"), RX0, 114, Ui.STAMP, 2);
        if (!v.fund.closed()) label(g, tr("share"), RX0, 138);
    }

    private void trips(GuiGraphicsExtractor g, View v) {
        long road = 0, result = 0;
        for (Trip t : v.trips) if (t.got() < 0) road += t.paid(); else result += t.got() - t.paid();
        left(g, tr("cash"), money(v.fund.cash()), Ui.TOP, Ui.INK);
        left(g, tr("on_road"), money(road), 65, Ui.INK);
        left(g, tr("results"), signed(result), 77, tone(result));
        Ui.rule(g, LX0, LX1, 92);
        if (v.trips.isEmpty()) wrap(g, tr("no_trip"), LX0, 98, Ui.INK_SOFT, 4);
        int p = pager(g, tripPage, v.trips.size(), 4, 204, n -> tripPage = n);
        for (int i = 0; i < 4 && p * 4 + i < v.trips.size(); i++) {
            Trip t = v.trips.get(p * 4 + i);
            int at = p * 4 + i;
            boolean on = t.got() < 0;
            two(g, 98 + i * 26, tr("pieces", item(t.good()), t.units()).getString(), city(t.from()).getString() + ", " + city(t.to()).getString(), on ? in(t.arrives() - v.day) : signed(t.got() - t.paid()), "",
                    on ? Ui.INK_SOFT : tone(t.got() - t.paid()), Ui.INK_SOFT, at == trip, () -> pick(() -> trip = at));
        }
        Trip t = at(v.trips, trip);
        if (t == null) return;
        boolean on = t.got() < 0;
        label(g, tr("pieces", item(t.good()), t.units()), RX0, Ui.RTOP);
        big(g, on ? money(t.paid()) : signed(t.got() - t.paid()), tr(on ? "costs" : "result"), 33, on ? Ui.INK : tone(t.got() - t.paid()));
        right(g, tr("left_city", city(t.from())), tr("day", t.departed()).getString(), 58, Ui.INK);
        right(g, tr("in_city", city(t.to())), tr("day", t.arrives()).getString(), 70, Ui.INK);
        right(g, tr("bought_for"), money(Math.round(t.paid() / (double) Math.max(1, t.units()))), 82, Ui.INK);
        right(g, tr("hoped"), money(t.hoped()), 94, Ui.INK);
        if (on) {
            Ui.rule(g, RX0, RX1, 109);
            wrap(g, tr("trip.on"), RX0, 114, Ui.INK_SOFT, 5);
            return;
        }
        right(g, tr("really"), money(t.price()), 106, t.price() < t.hoped() ? Ui.RED : Ui.GREEN);
        right(g, tr("after_fees"), money(t.got()), 118, Ui.INK);
        Ui.rule(g, RX0, RX1, 133);
        wrap(g, tr(t.price() * 10 < t.hoped() * 9 ? "trip.fell" : t.got() < t.paid() ? "trip.thin" : "trip.good"), RX0, 138, Ui.INK_SOFT, 6);
    }
}
