package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.finance.TradeBook;
import sk.realms.economy.menu.FinanceMenu;
import sk.realms.economy.net.FinanceRequest;
import sk.realms.economy.net.FinanceSnapshot.Firm;
import sk.realms.economy.net.FinanceSnapshot.Good;
import sk.realms.economy.net.FinanceSnapshot.News;
import sk.realms.economy.net.FinanceSnapshot.Shipment;
import sk.realms.economy.net.FinanceSnapshot.View;

/** Obchodná stanica: Ceny (doma a v dvoch cudzích mestách), Poslať (vývoz alebo dovoz s výpočtom) a Na ceste (mapa). */
public class TradeScreen extends FinanceScreen {
    public static final int TAB_PRICES = 0, TAB_SEND = 1, TAB_ROAD = 2;
    private static final TradeBook.City[] CITY = TradeBook.City.values();
    private int good, city, firm, shipment, shipmentPage;
    private boolean export = true, insured = true, prepaid;

    public TradeScreen(FinanceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, "tradeui");
    }

    private boolean opened;

    /** Nákladný list v ruke otvorí rovno zásielky na ceste. */
    @Override
    public void refreshView() {
        super.refreshView();
        if (!opened && view() != null && view().remote) selectTab(TAB_ROAD);
        opened = true;
    }

    @Override
    protected Skin skin() { return Skin.TRADE; }

    @Override
    protected List<Component> tabs() { return List.of(tr("tab.prices"), tr("tab.send"), tr("tab.road")); }

    public void select(int good, int city) {
        pick(() -> {
            this.good = good;
            this.city = city;
        });
    }

    public void setExport(boolean on) { keep(() -> export = on); }

    private static Component cityName(int i) { return Component.translatable(CITY[i].translationKey()); }

    private static boolean storm(View v, int city) { return v.news.stream().anyMatch(n -> n.city() == city && n.good().isEmpty()); }

    private static int daysTo(View v, int city) { return v.roadDays.get(city) + (storm(v, city) ? 1 : 0); }

    private static long price(Good g, int city) { return TradeBook.unitPrice(g.base(), g.factor().get(city), g.pressure().get(city)); }

    private TradeBook.Quote quote(View v) {
        Good x = at(v.goods, good);
        boolean ins = insured && !(export && prepaid);
        return TradeBook.quote(x.base(), x.factor().get(city), x.pressure().get(city), x.target(), Math.min(amount(), 2_304), export, ins, prepaid, v.freightBps, v.insuranceBps, (export ? v.dutyOut : v.dutyIn).get(city), daysTo(v, city));
    }

    @Override
    protected void widgets(int tab, View v) {
        if (v.goods.isEmpty()) return;
        switch (tab) {
            case TAB_PRICES -> main = primary(PW, tr("send_here"), () -> selectTab(TAB_SEND));
            case TAB_SEND -> {
                if (v.firms.isEmpty() || v.remote) return;
                button(LX0, 52, 86, 16, tr("export"), export ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> setExport(true));
                button(LX0 + 90, 52, 86, 16, tr("import"), export ? UiButton.Kind.SECONDARY : UiButton.Kind.PRIMARY, () -> setExport(false));
                amountBox(LX0, 97, 60, 4);
                int[] quick = {64, 256};
                for (int i = 0; i < 2; i++) {
                    int n = quick[i];
                    button(LX0 + 66 + i * 36, 97, 33, 16, Component.literal(Integer.toString(n)), UiButton.Kind.SECONDARY, () -> type(Integer.toString(n)));
                }
                button(LX0 + 138, 97, 38, 16, tr("all"), UiButton.Kind.SECONDARY, () -> type(Long.toString(Math.min(2_304, at(v.goods, good).stock())))).active = export;
                main = primary(PW, tr("go"), () -> send(FinanceRequest.SEND, at(v.firms, firm).id(), at(v.goods, good).id(), city,
                        (export ? 1 : 0) | (insured ? 2 : 0) | (export && prepaid ? 4 : 0), amount()));
            }
            default -> {
                if (!v.remote) main = primary(PW, tr("next_cart"), () -> selectTab(TAB_SEND));
            }
        }
    }

    @Override
    protected void refresh() {
        View v = view();
        if (tab() != TAB_SEND || main == null) return;
        TradeBook.Quote q = quote(v);
        Firm f = at(v.firms, firm);
        long now = v.tolls.get(city) + q.freight() + q.insurance() + q.duty() + (export ? 0 : q.goods()) - (export && prepaid ? q.goods() : 0);
        long n = amount();
        main.active = !v.closed.get(city) && n > 0 && n <= 2_304 && f.balance() >= now && (!export || at(v.goods, good).stock() >= n);
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        if (v.goods.isEmpty()) return;
        switch (tab) {
            case TAB_PRICES -> drawPrices(g, v);
            case TAB_SEND -> drawSend(g, v);
            default -> drawRoad(g, v);
        }
    }

    private void drawPrices(GuiGraphicsExtractor g, View v) {
        Ui.label(g, font, tr("good"), LX0, Ui.TOP, 60, Ui.INK_SOFT);
        int[] col = {LX0 + 104, LX0 + 146, LX1};
        String[] head = {tr("home").getString(), tr("short.0").getString(), tr("short.1").getString()};
        for (int i = 0; i < 3; i++) Ui.labelRight(g, font, head[i], col[i], Ui.TOP, i - 1 == city ? Ui.STAMP : Ui.INK_SOFT);
        for (int i = 0; i < Math.min(13, v.goods.size()); i++) {
            int at = i, y = 64 + i * 11;
            Good x = v.goods.get(i);
            row(g, LX0 - 2, y, PW + 4, 11, i == good, () -> pick(() -> good = at));
            Ui.text(g, font, item(x.id()), LX0, y, 101 - Ui.width(font, money(x.home())), Ui.INK);
            for (int k = 0; k < 3; k++) {
                long p = k == 0 ? x.home() : price(x, k - 1);
                Ui.boldRight(g, font, money(p), col[k], y, k == 0 || p == x.home() ? Ui.INK : p > x.home() ? Ui.GREEN : Ui.RED);
            }
        }
        Ui.wrap(g, font, tr("colors"), LX0, 208, PW, Ui.INK_SOFT, 1);
        cities(g, v, RX0, 23);
        Ui.wrap(g, font, v.closed.get(city) ? tr("closed") : tr("about." + city), RX0, 54, PW, v.closed.get(city) ? Ui.RED : Ui.INK, 3);
        boolean duty = v.dutyOut.get(city) + v.dutyIn.get(city) > 0;
        int step = duty ? 10 : 12;
        right(g, tr("travel"), days(daysTo(v, city)), 92, Ui.INK);
        right(g, tr("freight"), percent(v.freightBps), 92 + step, Ui.INK);
        right(g, tr("loss"), percent(storm(v, city) ? v.lossBps * 5 / 2 : v.lossBps), 92 + 2 * step, Ui.RED);
        if (duty) right(g, tr("duties"), percent(v.dutyOut.get(city)) + " / " + percent(v.dutyIn.get(city)), 92 + 3 * step, Ui.RED);
        Ui.rule(g, RX0, RX1, 131);
        label(g, tr("news"), RX0, 136);
        if (v.news.isEmpty()) Ui.text(g, font, tr("calm"), RX0, 148, PW, Ui.INK_SOFT);
        int y = 148;
        for (int i = 0; i < Math.min(2, v.news.size()); i++) {
            News n = v.news.get(i);
            Component c = n.good().isEmpty() ? tr("storm", cityName(n.city())) : tr(n.pct() > 100 ? "shortage" : "glut", cityName(n.city()), item(n.good()));
            Ui.wrap(g, font, c, RX0, y, PW, n.city() == city ? Ui.STAMP : Ui.INK_SOFT, 2);
            y += 24;
        }
    }

    private void cities(GuiGraphicsExtractor g, View v, int x, int y) {
        label(g, tr("where"), x, y);
        for (int i = 0; i < CITY.length; i++) {
            int at = i;
            check(g, x + i * 88, y + 13, 86, cityName(i), i == city, () -> keep(() -> city = at));
        }
    }

    private void drawSend(GuiGraphicsExtractor g, View v) {
        if (v.firms.isEmpty() || v.remote) {
            empty(g, tr(v.remote ? "only_here" : "need_firm"));
            return;
        }
        Good x = at(v.goods, good);
        row(g, LX0 - 2, 72, PW + 4, 13, false, () -> selectTab(TAB_PRICES));
        Ui.bold(g, font, Component.literal(item(x.id())), LX0, 74, 80, Ui.INK);
        Ui.textRight(g, font, (export ? tr("in_store", x.stock()) : tr("change_good")).getString(), LX1, 74, export && x.stock() == 0 ? Ui.RED : Ui.INK_SOFT);
        label(g, tr("units"), LX0, 87);
        cities(g, v, LX0, 118);
        Ui.rule(g, LX0, LX1, 146);
        if (export) {
            check(g, LX0, 152, PW, tr("by_bank"), !prepaid, () -> keep(() -> prepaid = false));
            check(g, LX0, 164, PW, tr("prepaid"), prepaid, () -> keep(() -> prepaid = true));
        } else {
            Ui.wrap(g, font, tr("import_hint"), LX0, 151, PW, Ui.INK_SOFT, 2);
        }
        TradeBook.Quote q = quote(v);
        if (!(export && prepaid)) check(g, LX0, 177, PW, tr("insure"), insured, () -> keep(() -> insured = !insured));
        else Ui.text(g, font, tr("no_risk"), LX0, 177, PW, Ui.GREEN);
        Firm f = at(v.firms, firm);
        row(g, LX0 - 2, 192, PW + 4, 12, false, () -> keep(() -> firm = (firm + 1) % v.firms.size()));
        left(g, Component.literal(f.name()), money(f.balance()), 193, Ui.INK);
        if (v.firms.size() > 1) Ui.text(g, font, tr("next_firm"), LX0, 205, PW, Ui.STAMP);
        long n = Math.min(amount(), 2_304);
        // Predané doma by tovar vyniesol domácu cenu; dovezený sa dá doma predať. Porovnáva sa s ňou.
        long home = n * x.home();
        long toll = n > 0 ? v.tolls.get(city) : 0;
        long gain = (export ? q.exportNet() - home : home - q.importCost()) - toll;
        label(g, tr("against_home"), RX0, Ui.RTOP);
        big(g, signed(gain), Component.literal(in(q.days())), 33, tone(gain));
        int extra = (toll > 0 ? 1 : 0) + (q.duty() > 0 ? 1 : 0), step = extra == 0 ? 12 : extra == 1 ? 10 : 9, y = extra == 2 ? 54 : 58;
        right(g, tr(export ? "sale" : "purchase", n, money(price(x, city))), signed(export ? q.goods() : -q.goods()), y, Ui.INK);
        right(g, tr("freight_pct", percent(v.freightBps)), minus(q.freight()), y += step, Ui.INK);
        right(g, tr("bank_fee"), minus(q.bank()), y += step, Ui.INK);
        right(g, tr("cargo"), minus(q.insurance()), y += step, Ui.INK);
        if (q.duty() > 0) right(g, tr("duty", percent((export ? v.dutyOut : v.dutyIn).get(city))), minus(q.duty()), y += step, Ui.RED);
        if (toll > 0) right(g, tr("toll"), minus(toll), y + step, Ui.INK);
        Ui.rule(g, RX0, RX1, 109);
        right(g, tr(export ? "net" : "cost"), money(export ? q.exportNet() - toll : q.importCost() + toll), 114, Ui.INK);
        right(g, tr("at_home"), money(home), 126, Ui.INK);
        Ui.rule(g, RX0, RX1, 141);
        List<Shipment> on = v.shipments.stream().filter(s -> s.status() == TradeBook.TRAVELLING).toList();
        label(g, tr("already"), RX0, 146);
        if (on.isEmpty()) Ui.text(g, font, tr("no_cart"), RX0, 158, PW, Ui.INK_SOFT);
        for (int i = 0; i < Math.min(2, on.size()); i++) {
            Shipment s = on.get(i);
            right(g, Component.literal(item(s.good()) + " " + s.units() + " " + tr("pieces").getString()), in(s.arrives() - v.day), 157 + i * 21, Ui.INK);
            Ui.bar(g, RX0, 168 + i * 21, PW, 7, (v.day - s.departed()) / (double) Math.max(1, s.arrives() - s.departed()), Ui.STAMP);
        }
    }

    private void drawRoad(GuiGraphicsExtractor g, View v) {
        label(g, tr("my_carts"), LX0, Ui.TOP);
        Shipment sel = at(v.shipments, shipment);
        if (sel == null) Ui.wrap(g, font, tr("no_cart_hint"), LX0, 65, PW, Ui.INK_SOFT, 4);
        int p = pager(g, shipmentPage, v.shipments.size(), 3, 143, x -> shipmentPage = x);
        for (int i = 0; i < 3 && p * 3 + i < v.shipments.size(); i++) {
            int at = p * 3 + i;
            Shipment s = v.shipments.get(at);
            String when = s.status() == TradeBook.TRAVELLING ? in(s.arrives() - v.day) : tr("status." + s.status()).getString();
            two(g, 65 + i * 26, item(s.good()) + " " + s.units() + " " + tr("pieces").getString(), tr((s.export() ? "to." : "from.") + s.city()).getString(), when,
                    money(s.money()), s.status() == TradeBook.LOST ? Ui.RED : s.status() == TradeBook.DELIVERED ? Ui.GREEN : Ui.INK, Ui.INK_SOFT, at == shipment, () -> pick(() -> shipment = at));
        }
        if (sel != null) {
            Ui.rule(g, LX0, LX1, 156);
            label(g, tr("selected"), LX0, 161);
            left(g, tr("payment"), tr(!sel.export() ? "pay.import" : sel.prepaid() ? "pay.before" : "pay.bank").getString(), 173, Ui.INK);
            left(g, tr("load"), tr(sel.insured() ? "is_insured" : sel.prepaid() ? "is_paid" : "not_insured").getString(), 185, sel.insured() || sel.prepaid() ? Ui.GREEN : Ui.RED);
            left(g, tr("arrives"), common("on_day", sel.arrives()).getString(), 197, Ui.INK);
        }
        map(g, v, sel, RX0, 23, RX1, 194);
    }

    // ---------------------------------------------------------------- mapa

    /** Mapa ciest: domov v strede, Horné mesto v horách, Prístavné pri mori, vozy na trase podľa dňa. */
    private void map(GuiGraphicsExtractor g, View v, Shipment sel, int x0, int y0, int x1, int y1) {
        g.fill(x0, y0, x1, y1, Ui.INK_SOFT);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, 0xFFDDC996);
        for (int y = y0 + 1; y < y1 - 1; y++) {
            int sea = x1 - 52 + (int) (7 * Math.sin(y / 9.0) + 4 * Math.sin(y / 4.0)) + Math.max(0, 70 - (y - y0)) / 2;
            if (sea < x1 - 1) {
                g.fill(sea, y, x1 - 1, y + 1, 0xFF7FA9B5);
                g.fill(sea, y, Math.min(sea + 2, x1 - 1), y + 1, 0xFF4F7C8C);
            }
        }
        for (int[] w : new int[][]{{150, 100}, {158, 128}, {146, 152}, {160, 80}}) g.fill(x0 + w[0], y0 + w[1], x0 + w[0] + 9, y0 + w[1] + 1, 0xFFB9D4D8);
        for (int[] h : new int[][]{{14, 34, 13}, {34, 26, 17}, {60, 32, 14}, {82, 24, 12}, {20, 58, 9}, {96, 40, 9}}) {
            for (int i = 0; i < h[2]; i++) {
                int y = y0 + h[1] - h[2] + i + 6;
                g.fill(x0 + h[0] - i, y, x0 + h[0] + i + 1, y + 1, i < h[2] / 3 ? 0xFFF4EEDC : 0xFF9A8258);
                g.fill(x0 + h[0], y, x0 + h[0] + i + 1, y + 1, i < h[2] / 3 ? 0xFFD9CFB6 : 0xFF7D6743);
            }
        }
        for (int[] t : new int[][]{{72, 132}, {84, 144}, {14, 152}, {34, 156}, {64, 150}, {96, 128}, {104, 146}, {22, 84}, {90, 80}, {102, 88}}) {
            g.fill(x0 + t[0], y0 + t[1], x0 + t[0] + 7, y0 + t[1] + 6, 0xFF5E7A42);
            g.fill(x0 + t[0] + 1, y0 + t[1] - 2, x0 + t[0] + 6, y0 + t[1], 0xFF7A9656);
            g.fill(x0 + t[0] + 3, y0 + t[1] + 6, x0 + t[0] + 4, y0 + t[1] + 8, 0xFF5E3F1F);
        }
        int hx = x0 + 38, hy = y0 + 126;
        int[][] at = {{x0 + 124, y0 + 92}, {x0 + 50, y0 + 46}};
        for (int i = 0; i < 2; i++) road(g, hx, hy, at[i][0], at[i][1], v.roadDays.get(i) < CITY[i].days);
        town(g, at[1][0], at[1][1], 0xFF46587A, cityName(1).getString() + " · " + days(daysTo(v, 1)), -30);
        town(g, at[0][0], at[0][1], 0xFF2F7A86, cityName(0).getString() + " · " + days(daysTo(v, 0)), -34);
        town(g, hx, hy, 0xFF8C3A2E, tr("my_town").getString(), 4);
        for (Shipment s : v.shipments) {
            if (s.status() != TradeBook.TRAVELLING) continue;
            double f = 0.12 + 0.76 * Math.min(1, (v.day - s.departed()) / (double) Math.max(1, s.arrives() - s.departed()));
            if (!s.export()) f = 1 - f;
            cart(g, hx + (int) ((at[s.city()][0] - hx) * f), hy + (int) ((at[s.city()][1] - hy) * f), s == sel);
        }
        for (int i = 0; i < 2; i++) if (storm(v, i)) Ui.text(g, font, tr("storm_mark"), at[i][0] - 14, at[i][1] + 4, 60, Ui.RED);
    }

    private void road(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, boolean built) {
        if (built) {
            // Postavená cesta alebo most: plná čiara so závorou v polovici.
            for (int i = 0; i <= 120; i++) {
                int x = x0 + (x1 - x0) * i / 120, y = y0 + (y1 - y0) * i / 120;
                g.fill(x - 2, y - 2, x + 3, y + 2, 0xFF8A7A5E);
                g.fill(x - 1, y - 1, x + 2, y + 1, 0xFFF0E4C6);
            }
            int mx = (x0 + x1) / 2, my = (y0 + y1) / 2;
            g.fill(mx - 8, my - 8, mx - 5, my + 4, Ui.OUTLINE);
            for (int i = 0; i < 4; i++) g.fill(mx - 5 + i * 4, my - 6, mx - 1 + i * 4, my - 3, i % 2 == 0 ? 0xFFB8322A : 0xFFFBF2DA);
            return;
        }
        for (int i = 0; i <= 20; i += 2) {
            int x = x0 + (x1 - x0) * i / 20, y = y0 + (y1 - y0) * i / 20;
            g.fill(x - 1, y - 1, x + 2, y + 1, 0xFFB8322A);
        }
    }

    private void town(GuiGraphicsExtractor g, int x, int y, int roof, String name, int labelY) {
        for (int k = 0; k < 3; k++) {
            int hx = x - 13 + k * 9, hy = y - (k == 1 ? 5 : 0), h = k == 1 ? 9 : 6;
            g.fill(hx - 1, hy - h - 1, hx + 9, hy + 1, Ui.OUTLINE);
            g.fill(hx, hy - h, hx + 8, hy, 0xFFF0E4C6);
            for (int i = 0; i < 5; i++) g.fill(hx - 1 + i, hy - h - 1 - i, hx + 9 - i, hy - h - i, roof);
            g.fill(hx + 3, hy - 4, hx + 5, hy, Ui.OUTLINE);
        }
        int w = Ui.width(font, name) + 6, lx = Math.max(RX0 + 3, Math.min(RX1 - 3 - w, x - w / 2));
        g.fill(lx, y + labelY, lx + w, y + labelY + 12, 0xE0121317);
        Ui.text(g, font, name, lx + 3, y + labelY + 1, w, Ui.INK);
    }

    private void cart(GuiGraphicsExtractor g, int x, int y, boolean on) {
        g.fill(x - 7, y - 8, x + 8, y + 1, Ui.OUTLINE);
        g.fill(x - 6, y - 7, x + 7, y - 2, on ? 0xFFF3D36B : 0xFFFBF2DA);
        g.fill(x - 6, y - 2, x + 7, y, 0xFF8B6234);
        g.fill(x - 5, y, x - 1, y + 4, Ui.OUTLINE);
        g.fill(x + 2, y, x + 6, y + 4, Ui.OUTLINE);
        g.fill(x - 2, y - 7, x, y - 2, 0xFFB8322A);
    }
}
