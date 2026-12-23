package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.CommerceMenu;
import sk.realms.economy.net.CommerceRequest;
import sk.realms.economy.net.CommerceSnapshot.Forward;
import sk.realms.economy.net.CommerceSnapshot.Good;
import sk.realms.economy.net.CommerceSnapshot.View;

/** Dodávka vopred: Dopyty (kto kupuje), Moje zmluvy, Vypísať dopyt. Ukazuje dnešnú a dohodnutú cenu, nie odhad vývoja. */
public class ForwardScreen extends CommerceScreen {
    public static final int TAB_DEMAND = 0, TAB_MINE = 1, TAB_POST = 2;
    private static final int OPEN = 0, SIGNED = 1;
    private static final int[] DAYS = {3, 7, 14, 21};
    private long selected = -1;
    private int page, good, days = 7;
    private String units = "", price = "";
    /** Ktoré políčko sa práve píše: kusy alebo cena. */
    private boolean pricing;

    public ForwardScreen(CommerceMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "forward"); }

    @Override
    protected Skin skin() { return Skin.MARKET; }

    @Override
    protected List<Component> tabs() { return List.of(tr("tab.demand"), tr("tab.mine"), tr("tab.post")); }

    @Override
    protected void beforeTabChange(int from, int to) {
        super.beforeTabChange(from, to);
        page = 0;
    }

    private List<Forward> list(View v, int tab) { return v.forwards.stream().filter(k -> tab == TAB_DEMAND ? k.role() == 0 && k.status() == OPEN : k.role() != 0).toList(); }

    private Forward chosen(View v, int tab) {
        List<Forward> all = list(v, tab);
        for (Forward k : all) if (k.id() == selected) return k;
        return all.isEmpty() ? null : all.getFirst();
    }

    private static Good good(View v, String id) {
        for (Good x : v.goods) if (x.id().equals(id)) return x;
        return new Good(id, 0, 0);
    }

    private String side(int kind, String name) { return kind == 0 ? name : kind == 1 ? tr("city").getString() : npc(name); }

    /** Napíše kusy a cenu (aj pre scenár snímok). */
    public void fill(String units, String price) {
        this.units = units;
        this.price = price;
        pricing = true;
        typed = price;
        rebuildWidgets();
    }

    private static long number(String s) { return s.isEmpty() ? 0 : Math.max(0, PlayerBankScreen.parse(s, false)); }

    @Override
    protected void widgets(int tab, View v) {
        if (tab == TAB_POST) {
            if (v.goods.isEmpty()) return;
            button(RX0, 35, 86, 16, tr("units"), pricing ? UiButton.Kind.SECONDARY : UiButton.Kind.PRIMARY, () -> field(false));
            button(RX0 + 90, 35, 86, 16, tr("price"), pricing ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> field(true));
            typed = pricing ? price : units;
            amountBox(RX0, 55, PW, 5);
            for (int i = 0; i < DAYS.length; i++) {
                int n = DAYS[i];
                button(RX0 + (i < 3 ? i * 41 : 130), 88, i < 2 ? 38 : 46, 16, Component.literal(days(n)), n == days ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> keep(() -> days = n));
            }
            main = primary(PW, Component.empty(), () -> {
                send(CommerceRequest.POST, at(view().goods, good).id(), days, (int) number(price), number(units));
                units = price = "";
                pricing = false;
            });
            return;
        }
        Forward k = chosen(v, tab);
        if (k == null) return;
        if (tab == TAB_DEMAND) {
            main = primary(PW, tr("sign", money(k.deposit())), () -> send(CommerceRequest.SIGN, "", 0, 0, k.id()));
            main.active = v.balance >= k.deposit();
        } else if (k.status() == OPEN) {
            main = primary(PW, tr("withdraw"), () -> send(CommerceRequest.WITHDRAW, "", 0, 0, k.id()));
        } else if (k.status() == SIGNED && k.role() == 2) {
            main = primary(PW, tr("deliver"), () -> send(CommerceRequest.DELIVER, "", 0, 0, k.id()));
            main.active = good(v, k.good()).stored() >= k.units();
        }
    }

    private void field(boolean toPrice) {
        pricing = toPrice;
        rebuildWidgets();
    }

    @Override
    protected void refresh() {
        if (tab() != TAB_POST || main == null) return;
        if (pricing) price = typed;
        else units = typed;
        long total = number(units) * number(price);
        main.active = total > 0 && view().balance >= deposit(total);
        main.setMessage(total > 0 ? tr("post", money(deposit(total))) : tr("post_empty"));
    }

    private long deposit(long total) { return Math.max(1, (total * view().depositBps + 9_999) / 10_000); }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        if (tab == TAB_POST) {
            drawPost(g, v);
            return;
        }
        List<Forward> all = list(v, tab);
        Forward sel = chosen(v, tab);
        if (sel == null) {
            empty(g, tr(tab == TAB_DEMAND ? "none" : "none_mine"));
            label(g, tr("about"), RX0, Ui.RTOP);
            Ui.wrap(g, font, tr("about.text"), RX0, 36, PW, Ui.INK, 13);
            return;
        }
        page = pager(g, page, all.size(), 6, Ui.TOP + 6 * 25, p -> page = p);
        for (int i = 0; i < 6 && page * 6 + i < all.size(); i++) {
            Forward k = all.get(page * 6 + i);
            String who = tab == TAB_DEMAND ? side(k.buyerKind(), k.buyer()) : tr(k.role() == 1 ? "i_buy" : "i_sell").getString();
            two(g, Ui.TOP + i * 25, who, item(k.good()) + ", " + pieces(k.units()), money(k.price()), when(v, k), Ui.INK, k.status() > SIGNED ? stateColor(k) : Ui.INK_SOFT, k == sel, () -> pick(() -> selected = k.id()));
        }
        Good x = good(v, sel.good());
        long total = sel.units() * sel.price();
        label(g, Component.literal(item(sel.good()) + ", " + pieces(sel.units())), RX0, Ui.RTOP);
        big(g, money(total), Component.literal(when(v, sel)), 33, Ui.INK);
        right(g, tr("today"), money(x.price()), 58, Ui.INK);
        right(g, tr("agreed"), money(sel.price()), 70, Ui.INK);
        right(g, tr("deposit"), money(sel.deposit()), 82, Ui.INK);
        Ui.rule(g, RX0, RX1, 97);
        if (tab == TAB_MINE) {
            right(g, tr("buyer"), sel.role() == 1 ? v(sel) : side(sel.buyerKind(), sel.buyer()), 103, Ui.INK);
            right(g, tr("seller"), sel.status() == OPEN ? tr("waiting").getString() : sel.role() == 2 ? v(sel) : side(sel.sellerKind(), sel.seller()), 115, Ui.INK);
            right(g, tr("state"), tr("state." + sel.status()).getString(), 127, stateColor(sel));
        }
        if (sel.role() != 1 && sel.status() <= SIGNED) {
            long pct = Math.min(100, x.stored() * 100 / Math.max(1, sel.units()));
            int y = tab == TAB_MINE ? 139 : 103;
            right(g, tr("stored"), pct + " %", y, Ui.INK);
            Ui.bar(g, RX0, y + 13, PW, 9, pct / 100.0, pct >= 100 ? Ui.GREEN : Ui.STAMP);
        }
        if (tab == TAB_DEMAND) Ui.wrap(g, font, tr("rules"), RX0, 133, PW, Ui.INK_SOFT, 6);
        else Ui.wrap(g, font, tr("rules_short"), RX0, 166, PW, Ui.INK_SOFT, 3);
    }

    private String v(Forward k) { return tr("me").getString(); }

    private String when(View v, Forward k) { return k.status() > SIGNED ? tr("state." + k.status()).getString() : in(k.due() - v.day); }

    /** Zelená = dopadlo to dobre pre mňa. */
    private static int stateColor(Forward k) {
        return switch (k.status()) {
            case 2 -> Ui.GREEN;
            case 3 -> k.role() == 1 ? Ui.GREEN : Ui.RED;
            case 4 -> k.role() == 2 ? Ui.GREEN : Ui.RED;
            default -> Ui.INK;
        };
    }

    private void drawPost(GuiGraphicsExtractor g, View v) {
        if (v.goods.isEmpty()) return;
        page = pager(g, page, v.goods.size(), 12, Ui.TOP + 12 * 12, p -> page = p);
        for (int i = 0; i < 12 && page * 12 + i < v.goods.size(); i++) {
            int at = page * 12 + i;
            Good x = v.goods.get(at);
            one(g, Ui.TOP + i * 12, item(x.id()), money(x.price()), Ui.INK, at == good, () -> keep(() -> good = at));
        }
        Good x = at(v.goods, good);
        label(g, tr("i_want", item(x.id())), RX0, Ui.RTOP);
        label(g, tr("due"), RX0, 77);
        long total = number(units) * number(price);
        right(g, tr("units"), units.isEmpty() ? "0" : units, 111, Ui.INK);
        right(g, tr("price"), money(number(price)), 123, Ui.INK);
        right(g, tr("today"), money(x.price()), 135, Ui.INK);
        right(g, tr("total"), money(total), 147, Ui.INK);
        Ui.wrap(g, font, tr("post_hint"), RX0, 162, PW, Ui.INK_SOFT, 3);
    }
}
