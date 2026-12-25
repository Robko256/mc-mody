package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.CommerceMenu;
import sk.realms.economy.net.CommerceRequest;
import sk.realms.economy.net.CommerceSnapshot.Books;
import sk.realms.economy.net.CommerceSnapshot.Goods;
import sk.realms.economy.net.CommerceSnapshot.Line;
import sk.realms.economy.net.CommerceSnapshot.View;
import sk.realms.economy.npc.HouseholdClass;

/**
 * Predajňa. Majiteľ: Pult (tovar, cena, dnešný zisk), Zákazníci (prečo chodia a kto kúpil), Sklad, Kvalita. Ostatní vidia
 * ponuku a kupujú. Obrazovka ukazuje fakty, neradí, akú cenu dať.
 */
public class ShopScreen extends CommerceScreen {
    public static final int TAB_COUNTER = 0, TAB_CUSTOMERS = 1, TAB_STOCK = 2, TAB_QUALITY = 3;
    private static final int ROWS = 4;
    private static final String[] TRAIT = {"quality", "name", "stock", "near", "advert"};
    private String selected = "";
    private int page;

    public ShopScreen(CommerceMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "shop"); }

    @Override
    protected Skin skin() { return Skin.SHOP; }

    @Override
    protected List<Component> tabs() {
        View v = view();
        if (v == null || !v.mine) return List.of(tr(v != null && v.name.isEmpty() ? "tab.new" : "tab.offer"));
        return List.of(tr("tab.counter"), tr("tab.customers"), tr("tab.stock"), tr("tab.quality"));
    }

    @Override
    protected Component subtitle() { return view() == null || view().name.isEmpty() ? super.subtitle() : Component.literal(view().name); }

    public void select(String item) { pick(() -> selected = item); }

    private Line line(View v) {
        for (Line l : v.lines) if (l.item().equals(selected)) return l;
        return v.lines.isEmpty() ? null : v.lines.getFirst();
    }

    /** Tovar na pulte a tovar v inventári, ktorý sa sem dá dať. */
    private List<Goods> stock(View v) {
        List<Goods> out = new ArrayList<>();
        for (Line l : v.lines) out.add(new Goods(l.item(), carried(v, l.item())));
        for (Goods x : v.inventory) if (v.lines.stream().noneMatch(l -> l.item().equals(x.item()))) out.add(x);
        return out;
    }

    private static int carried(View v, String item) {
        for (Goods x : v.inventory) if (x.item().equals(item)) return x.count();
        return 0;
    }

    private Goods goods(View v) {
        List<Goods> all = stock(v);
        for (Goods x : all) if (x.item().equals(selected)) return x;
        return all.isEmpty() ? null : all.getFirst();
    }

    private static Line onCounter(View v, String item) {
        for (Line l : v.lines) if (l.item().equals(item)) return l;
        return null;
    }

    // ---------------------------------------------------------------- tlačidlá

    @Override
    protected void widgets(int tab, View v) {
        if (v.name.isEmpty()) {
            openWidgets(v, CommerceRequest.OPEN_SHOP);
            return;
        }
        if (!v.mine) {
            Line l = line(v);
            if (l == null) return;
            amountBox(RX0, 176, 60, 4);
            main = primary(PW, Component.empty(), () -> send(CommerceRequest.BUY, line(view()).item(), 0, 0, amount()));
            return;
        }
        switch (tab) {
            case TAB_COUNTER -> {
                if (line(v) == null) {
                    main = primary(PW, tr("to_stock"), () -> selectTab(TAB_STOCK));
                    return;
                }
                amountBox(LX0, 176, 80, 9);
                main = primary(PW, Component.empty(), () -> send(CommerceRequest.PRICE, line(view()).item(), 0, 0, amount()));
            }
            case TAB_CUSTOMERS -> main = primary(PW, tr("to_quality"), () -> selectTab(TAB_QUALITY));
            case TAB_STOCK -> {
                Goods x = goods(v);
                if (x == null) return;
                Line l = onCounter(v, x.item());
                amountBox(RX0, 104, 60, 4);
                button(RX0 + 66, 104, 110, 16, tr("all"), UiButton.Kind.SECONDARY, () -> type(Integer.toString(Math.max(1, carried(view(), x.item())))));
                second = button(RX0, 126, 86, 16, tr("take"), UiButton.Kind.SECONDARY, () -> send(CommerceRequest.TAKE, x.item(), 0, 0, amount()));
                if (l != null && l.onMarket()) {
                    boolean off = l.refill() > 0;
                    button(RX0 + 90, 126, 86, 16, tr(off ? "refill_stop" : "refill"), UiButton.Kind.SECONDARY,
                            () -> send(CommerceRequest.REFILL, x.item(), 0, 0, off ? 0 : amount()));
                } else if (l != null && l.stock() == 0) {
                    button(RX0 + 90, 126, 86, 16, tr("remove"), UiButton.Kind.SECONDARY, () -> send(CommerceRequest.REMOVE_LINE, x.item(), 0, 0, 0));
                }
                main = primary(PW, tr("put"), () -> send(CommerceRequest.PUT, x.item(), 0, 0, amount()));
            }
            default -> {
                Books b = v.books;
                for (int i = 0; i < v.materialsBps.size(); i++) {
                    int at = i;
                    button(LX0 + i * 60, 64, 56, 16, tr("materials." + i), i == b.level() ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY,
                            () -> send(CommerceRequest.MATERIALS, "", at, 0, 0));
                }
                for (int i = 0; i < v.advertCost.size(); i++) {
                    int at = i;
                    button(LX0 + i * 45, 127, 41, 16, i == 0 ? tr("none") : Component.literal(money(v.advertCost.get(i))),
                            i == b.advert() ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> send(CommerceRequest.ADVERT, "", at, 0, 0));
                }
                if (b.nextEquipment() > 0) {
                    main = primary(PW, tr("upgrade", money(b.nextEquipment())), () -> send(CommerceRequest.UPGRADE, "", 0, 0, 0));
                    main.active = b.balance() >= b.nextEquipment();
                }
            }
        }
    }

    @Override
    protected void refresh() {
        View v = view();
        if (v.name.isEmpty() || main == null) return;
        long n = amount();
        if (!v.mine) {
            Line l = line(v);
            main.active = n > 0 && n <= l.stock() && n * l.price() <= v.balance;
            main.setMessage(n > 0 ? tr("buy_for", money(n * l.price())) : tr("buy"));
        } else if (tab() == TAB_COUNTER && line(v) != null) {
            main.active = n > 0 && n != line(v).price();
            main.setMessage(n > 0 ? tr("save_price", money(n)) : tr("save_price_empty"));
        } else if (tab() == TAB_STOCK && goods(v) != null) {
            Line l = onCounter(v, goods(v).item());
            main.active = n > 0 && n <= goods(v).count();
            second.active = l != null && l.stock() > 0 && n > 0;
        }
    }

    // ---------------------------------------------------------------- obsah

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        if (v.name.isEmpty()) drawOpen(g, v);
        else if (!v.mine) drawOffer(g, v);
        else switch (tab) {
            case TAB_COUNTER -> drawCounter(g, v);
            case TAB_CUSTOMERS -> drawCustomers(g, v);
            case TAB_STOCK -> drawStock(g, v);
            default -> drawQuality(g, v);
        }
    }

    private void lines(GuiGraphicsExtractor g, View v, int rows) {
        page = pager(g, page, v.lines.size(), rows, Ui.TOP + rows * 25, p -> page = p);
        for (int i = 0; i < rows && page * rows + i < v.lines.size(); i++) {
            Line l = v.lines.get(page * rows + i);
            boolean out = l.stock() == 0;
            two(g, Ui.TOP + i * 25, item(l.item()), out ? tr("sold_out").getString() : tr("on_counter", l.stock()).getString(), money(l.price()),
                    tr("elsewhere", money(l.usual())).getString(), Ui.INK, Ui.INK_SOFT, l == line(v), () -> select(l.item()));
        }
    }

    private void drawOffer(GuiGraphicsExtractor g, View v) {
        Line l = line(v);
        if (l == null) {
            empty(g, tr("empty_offer"));
            return;
        }
        lines(g, v, 5);
        label(g, Component.literal(item(l.item())), RX0, Ui.RTOP);
        big(g, money(l.price()), tr("per_piece"), 33, Ui.INK);
        right(g, tr("stock_here"), pieces(l.stock()), 60, l.stock() == 0 ? Ui.RED : Ui.INK);
        right(g, tr("usual"), money(l.usual()), 72, Ui.INK);
        label(g, tr("how_many"), RX0, 165);
    }

    private void drawCounter(GuiGraphicsExtractor g, View v) {
        Books b = v.books;
        Line l = line(v);
        if (l == null) {
            empty(g, tr("empty_counter"));
        } else {
            lines(g, v, ROWS);
            label(g, tr("price_of", item(l.item())), LX0, 166);
        }
        label(g, tr("earned"), RX0, Ui.RTOP);
        if (b.day() < 0) {
            Ui.wrap(g, font, tr("no_day"), RX0, 36, PW, Ui.INK, 5);
            right(g, tr("serves"), tr("per_day", b.serves()).getString(), 183, Ui.INK);
            return;
        }
        big(g, signed(b.profit()), tr(b.profit() < 0 ? "loss" : "profit"), 33, tone(b.profit()));
        int y = 58;
        right(g, tr("sales", b.sold()), money(b.revenue()), y, Ui.INK);
        if (b.materials() > 0) right(g, tr("materials"), minus(b.materials()), y += 12, Ui.INK);
        if (b.refill() > 0) right(g, tr("refilled"), minus(b.refill()), y += 12, Ui.INK);
        right(g, tr("wages"), minus(b.wages()), y += 12, Ui.INK);
        right(g, tr("running"), minus(b.running()), y += 12, Ui.INK);
        Ui.rule(g, RX0, RX1, y += 15);
        right(g, tr("came"), Integer.toString(b.visitors()), y += 6, Ui.INK);
        right(g, tr("left"), Integer.toString(b.left()), y += 12, b.left() > 0 ? Ui.RED : Ui.INK);
        if (b.left() > 0) Ui.wrap(g, font, reason(b), RX0, y + 14, PW, Ui.INK, 3);
        right(g, tr("serves"), tr("per_day", b.serves()).getString(), 183, Ui.INK);
    }

    /** Prečo odišli, v percentách; bez rady, čo s tým. */
    private Component reason(Books b) {
        int out = Math.max(1, b.leftPrice() + b.leftStock());
        int price = Math.round(b.leftPrice() * 100F / out);
        return tr("reason", price, 100 - price);
    }

    /** Porovnanie s ostatnými firmami: výplň som ja, čiarka je ich priemer. */
    private void versus(GuiGraphicsExtractor g, int y, String trait, double me, double others) {
        Ui.text(g, font, tr("trait." + trait), LX0, y, 74, Ui.INK);
        Ui.bar(g, LX0 + 76, y + 1, 100, 8, me, me >= others ? Ui.GREEN : Ui.STAMP);
        int x = LX0 + 76 + (int) (Math.min(0.98, others) * 100);
        g.fill(x, y - 1, x + 2, y + 11, Ui.INK);
    }

    /** Kde je nízka cena na stupnici: bežná cena mesta je v strede. */
    private static double cheap(Line l) { return Math.max(0.02, Math.min(1, 0.5 + (l.usual() - l.price()) / (double) Math.max(1, l.usual()))); }

    private void drawCustomers(GuiGraphicsExtractor g, View v) {
        Books b = v.books;
        for (int i = 0; i < TRAIT.length; i++) versus(g, 56 + i * 16, TRAIT[i], b.me().get(i), b.others().get(i));
        Line l = line(v);
        if (l != null) versus(g, 136, "price", cheap(l), 0.5);
        Ui.rule(g, LX0, LX1, 154);
        Ui.wrap(g, font, tr("versus_hint"), LX0, 160, PW, Ui.INK_SOFT, 5);
        if (l == null || b.day() < 0) {
            label(g, tr("bought"), RX0, Ui.RTOP);
            Ui.wrap(g, font, tr("no_day"), RX0, 36, PW, Ui.INK, 5);
            return;
        }
        label(g, tr("price_of", item(l.item())), RX0, Ui.RTOP);
        big(g, money(l.price()), tr("elsewhere_long", money(l.usual())), 33, Ui.INK);
        label(g, tr("bought"), RX0, 57);
        for (int i = 0; i < 3; i++) {
            int pct = b.pct().get(2 - i);
            right(g, Component.translatable("realms_economy.npc.class." + HouseholdClass.values()[2 - i].key()), pct < 0 ? tr("nobody").getString() : pct + " %", 69 + i * 12,
                    pct < 0 ? Ui.INK_SOFT : pct >= 70 ? Ui.GREEN : pct < 40 ? Ui.RED : Ui.INK);
        }
        right(g, tr("name_change"), (b.nameChangeBps() < 0 ? "−" : "+") + percent(Math.abs(b.nameChangeBps())), 105, tone(b.nameChangeBps()));
        Ui.rule(g, RX0, RX1, 120);
        label(g, tr("said"), RX0, 126);
        int best = 0, worst = 0;
        for (int i = 1; i < TRAIT.length; i++) {
            if (b.me().get(i) - b.others().get(i) > b.me().get(best) - b.others().get(best)) best = i;
            if (b.me().get(i) - b.others().get(i) < b.me().get(worst) - b.others().get(worst)) worst = i;
        }
        boolean good = b.me().get(best) > b.others().get(best) + 0.03, bad = b.me().get(worst) < b.others().get(worst) - 0.03;
        int y = 138;
        if (good) y += Ui.wrap(g, font, tr("said.good." + TRAIT[best]), RX0, y, PW, Ui.INK, 2) + 4;
        if (b.leftPrice() > b.leftStock() && b.leftPrice() > 0) Ui.wrap(g, font, tr("said.price"), RX0, y, PW, Ui.INK, 2);
        else if (bad) Ui.wrap(g, font, tr("said.bad." + TRAIT[worst]), RX0, y, PW, Ui.INK, 2);
        else if (!good) Ui.wrap(g, font, tr("said.plain"), RX0, y, PW, Ui.INK, 2);
    }

    private void drawStock(GuiGraphicsExtractor g, View v) {
        List<Goods> all = stock(v);
        Goods x = goods(v);
        label(g, tr("how"), RX0, Ui.RTOP);
        if (x == null) {
            empty(g, tr("empty_stock"));
            Ui.wrap(g, font, tr("how.text"), RX0, 36, PW, Ui.INK, 10);
            return;
        }
        page = pager(g, page, all.size(), 6, Ui.TOP + 6 * 25, p -> page = p);
        for (int i = 0; i < 6 && page * 6 + i < all.size(); i++) {
            Goods y = all.get(page * 6 + i);
            Line l = onCounter(v, y.item());
            two(g, Ui.TOP + i * 25, item(y.item()), y.count() > 0 ? tr("carried", y.count()).getString() : tr("not_carried").getString(),
                    l == null ? tr("not_sold").getString() : pieces(l.stock()), l != null && l.refill() > 0 ? tr("refills", l.refill()).getString() : "",
                    l == null ? Ui.INK_SOFT : l.stock() == 0 ? Ui.RED : Ui.INK, Ui.GREEN, y == x || y.item().equals(x.item()), () -> select(y.item()));
        }
        Line l = onCounter(v, x.item());
        Ui.title(g, font, Component.literal(item(x.item())), RX0, 33, PW, Ui.INK);
        right(g, tr("stock_here"), pieces(l == null ? 0 : l.stock()), 54, Ui.INK);
        right(g, tr("carried_label"), pieces(x.count()), 66, Ui.INK);
        right(g, tr("yesterday"), pieces(l == null ? 0 : l.sold()), 78, Ui.INK);
        label(g, tr("how_many"), RX0, 93);
        Ui.wrap(g, font, tr(l != null && l.onMarket() ? "refill_hint" : "put_hint"), RX0, 149, PW, Ui.INK_SOFT, 4);
    }

    private void drawQuality(GuiGraphicsExtractor g, View v) {
        Books b = v.books;
        label(g, tr("materials_title"), LX0, Ui.TOP);
        int add = v.materialsBps.get(b.level());
        Ui.wrap(g, font, add == 0 ? tr("materials_basic") : tr("materials_cost", percent(add)), LX0, 85, PW, Ui.INK_SOFT, 2);
        label(g, tr("advert_title"), LX0, 116);
        Ui.wrap(g, font, tr("advert_hint"), LX0, 148, PW, Ui.INK_SOFT, 4);
        label(g, tr("quality_title"), RX0, Ui.RTOP);
        big(g, share(b.me().getFirst()), tr("quality_others", share(b.others().getFirst())), 33, b.me().getFirst() >= b.others().getFirst() ? Ui.GREEN : Ui.INK);
        right(g, tr("equipment"), tr("equipment." + b.equipment()).getString(), 60, Ui.INK);
        right(g, tr("staff"), Integer.toString(b.workers()), 72, Ui.INK);
        right(g, tr("serves"), tr("per_day", b.serves()).getString(), 84, Ui.INK);
        right(g, tr("counters"), Integer.toString(b.places()), 96, Ui.INK);
        right(g, tr("firm_money"), money(b.balance()), 108, Ui.INK);
        Ui.rule(g, RX0, RX1, 123);
        Ui.wrap(g, font, tr("staff_hint"), RX0, 129, PW, Ui.INK_SOFT, 6);
    }
}
