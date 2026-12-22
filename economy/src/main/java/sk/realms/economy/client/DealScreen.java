package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.CommerceMenu;
import sk.realms.economy.net.CommerceRequest;
import sk.realms.economy.net.CommerceSnapshot.FirmFacts;
import sk.realms.economy.net.CommerceSnapshot.Item;
import sk.realms.economy.net.CommerceSnapshot.Seat;
import sk.realms.economy.net.CommerceSnapshot.View;

/** Zmluvný stôl: vľavo dávam ja, vpravo druhý hráč; v druhej záložke pridávam a uberám. Vymení sa až pri oboch pečatiach. */
public class DealScreen extends CommerceScreen {
    public static final int TAB_TABLE = 0, TAB_ADD = 1;
    private static final int GOOD = 0, SHARES = 1, FIRM = 2, MONEY = 3;
    private int page, choice;

    public DealScreen(CommerceMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "deal"); }

    @Override
    protected Skin skin() { return Skin.BOOK; }

    @Override
    protected List<Component> tabs() { return view() != null && view().seat < 0 ? List.of(tr("tab.table")) : List.of(tr("tab.table"), tr("tab.add")); }

    public void choose(int i) { pick(() -> choice = i); }

    private Seat mine(View v) { return v.seats.get(Math.max(0, v.seat)); }

    private Seat other(View v) { return v.seats.get(1 - Math.max(0, v.seat)); }

    /** Čo môžem dať na stôl; prvé sú peniaze. */
    private List<Item> options(View v) {
        List<Item> out = new ArrayList<>();
        out.add(new Item(MONEY, "", "", v.balance));
        out.addAll(v.mineItems);
        return out;
    }

    private static long offered(Seat s, Item x) {
        if (x.kind() == MONEY) return s.money();
        for (Item y : s.items()) if (y.kind() == x.kind() && y.id().equals(x.id())) return y.count();
        return 0;
    }

    private String name(Item x) { return x.kind() == MONEY ? tr("money").getString() : x.kind() == GOOD ? item(x.id()) : x.kind() == FIRM ? x.name() : I18n.get(x.name()); }

    private String count(Item x) {
        return switch (x.kind()) {
            case MONEY -> money(x.count());
            case GOOD -> pieces(x.count());
            case SHARES -> tr("shares", x.count()).getString();
            default -> "100 %";
        };
    }

    @Override
    protected void widgets(int tab, View v) {
        if (v.seat < 0) return;
        if (tab == TAB_TABLE) {
            Seat me = mine(v);
            main = primary(112, tr(me.sealed() ? "unseal" : "seal"), () -> send(me.sealed() ? CommerceRequest.UNSEAL : CommerceRequest.SEAL, "", 0, 0, 0));
            main.active = !other(v).name().isEmpty();
            side(60, tr("leave"), () -> send(CommerceRequest.LEAVE, "", 0, 0, 0));
            return;
        }
        Item x = at(options(v), choice);
        boolean on = offered(mine(v), x) > 0;
        if (x.kind() == FIRM) {
            main = primary(PW, tr(on ? "take_off" : "put_firm"), () -> send(CommerceRequest.FIRM, x.id(), on ? 0 : 1, 0, 0));
            return;
        }
        amountBox(RX0, 104, 80, 9);
        button(RX0 + 86, 104, 90, 16, tr("all"), UiButton.Kind.SECONDARY, () -> type(Long.toString(x.count())));
        int action = x.kind() == MONEY ? CommerceRequest.MONEY : x.kind() == GOOD ? CommerceRequest.GOOD : CommerceRequest.SHARES;
        main = primary(112, tr("put"), () -> send(action, x.id(), 0, 0, amount()));
        second = side(60, tr("take"), () -> send(action, x.id(), 0, 0, 0));
        second.active = on;
    }

    @Override
    protected void refresh() {
        View v = view();
        if (tab() != TAB_ADD || main == null || v.seat < 0) return;
        Item x = at(options(v), choice);
        if (x.kind() != FIRM) main.active = amount() > 0 && amount() <= x.count();
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        if (tab == TAB_ADD && v.seat >= 0) {
            drawAdd(g, v);
            return;
        }
        side(g, v, mine(v), LX0, Ui.TOP, v.seat < 0 ? Component.literal(mine(v).name()) : tr("i_give"));
        Seat o = other(v);
        side(g, v, o, RX0, Ui.RTOP, o.name().isEmpty() ? tr("waiting") : tr("gives", o.name()));
        if (o.name().isEmpty()) Ui.wrap(g, font, tr("waiting.text"), RX0, 36, PW, Ui.INK, 4);
        Ui.wrap(g, font, tr("rules"), RX0, 151, PW, Ui.INK_SOFT, 4);
    }

    private void side(GuiGraphicsExtractor g, View v, Seat s, int x, int y0, Component head) {
        label(g, head, x, y0);
        int y = y0 + 12;
        if (s.money() > 0) {
            entry(g, x, y, tr("money").getString(), money(s.money()));
            y += 12;
        }
        for (Item i : s.items()) {
            entry(g, x, y, name(i), count(i));
            y += 12;
            FirmFacts f = i.kind() == FIRM ? facts(v, i.id()) : null;
            if (f == null) continue;
            // Čo kupujúci musí vedieť o firme: peniaze, dlh, posledný výsledok. Úsudok je na ňom.
            Ui.text(g, font, tr("firm_money", money(f.balance()), money(f.debt())), x + 6, y - 1, PW - 6, f.debt() > 0 ? Ui.RED : Ui.INK_SOFT);
            Ui.text(g, font, tr("firm_profit", signed(f.lastProfit()), f.workers()), x + 6, y + 10, PW - 6, Ui.INK_SOFT);
            y += 23;
        }
        if (s.money() == 0 && s.items().isEmpty() && !s.name().isEmpty()) Ui.text(g, font, tr("nothing"), x, y, PW, Ui.INK_SOFT);
        if (s.name().isEmpty()) return;
        int sy = x == LX0 ? 183 : 134;
        Ui.rule(g, x, x + PW, sy - 6);
        kv(g, tr("seal_label"), tr(s.sealed() ? "sealed" : "not_sealed").getString(), x, x + PW, sy, s.sealed() ? Ui.GREEN : Ui.RED);
    }

    private void entry(GuiGraphicsExtractor g, int x, int y, String name, String count) {
        Ui.text(g, font, name, x, y, PW - Ui.width(font, count, Ui.BOLD) - 5, Ui.INK);
        Ui.boldRight(g, font, count, x + PW, y, Ui.INK);
    }

    private static FirmFacts facts(View v, String id) {
        for (FirmFacts f : v.facts) if (f.id().equals(id)) return f;
        return null;
    }

    private void drawAdd(GuiGraphicsExtractor g, View v) {
        List<Item> all = options(v);
        page = pager(g, page, all.size(), 12, Ui.TOP + 12 * 12, p -> page = p);
        for (int i = 0; i < 12 && page * 12 + i < all.size(); i++) {
            int at = page * 12 + i;
            Item x = all.get(at);
            one(g, Ui.TOP + i * 12, name(x), count(x), offered(mine(v), x) > 0 ? Ui.GREEN : Ui.INK, at == choice, () -> choose(at));
        }
        Item x = at(all, choice);
        label(g, tr("kind." + x.kind()), RX0, Ui.RTOP);
        Ui.title(g, font, Component.literal(name(x)), RX0, 33, PW, Ui.INK);
        right(g, tr("have"), count(x), 58, Ui.INK);
        long on = offered(mine(v), x);
        right(g, tr("on_table"), on == 0 ? tr("nothing").getString() : count(new Item(x.kind(), x.id(), x.name(), on)), 70, on > 0 ? Ui.GREEN : Ui.INK_SOFT);
        if (x.kind() != FIRM) label(g, tr("how_many"), RX0, 93);
        Ui.wrap(g, font, tr("kind_hint." + x.kind()), RX0, 129, PW, Ui.INK_SOFT, 6);
    }
}
