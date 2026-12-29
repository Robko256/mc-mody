package sk.realms.economy.client;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.commerce.Evening;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.menu.CommerceMenu;
import sk.realms.economy.net.CommerceRequest;
import sk.realms.economy.net.CommerceSnapshot.View;
import sk.realms.economy.world.PowerText;

/** Večerná karta: čo deň nechal, z čoho to je, jedna vec na naučenie a tri pokusy na zajtra. */
public class EveningScreen extends WideScreen {
    private static final int GOLD = 0xFFFFCB5C, GREY = 0xFF9296A8;
    private int picked = -1;

    public EveningScreen(CommerceMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "evening"); }

    /** Zvolí pokus (aj pre snímky). */
    public void choose(int i) {
        if (picked >= 0) return;
        picked = i;
        send(CommerceRequest.TRY, "", i, 0, 0);
    }

    @Override
    public void refreshView() {
        if (picked >= 0 && !view().messageOk && !view().message.isEmpty()) picked = -1;
        super.refreshView();
    }

    private int mid() { return x0 + (x1 - x0) * 49 / 100; }

    @Override
    protected void wide(View v) {
        // „Nič“ je odpoveď na otázku, čo skúsiť zajtra; bez karty sa hra na nič nepýta.
        boolean over = picked >= 0 || v.evening == null || v.evening.ideas().isEmpty();
        main = button(x1 - 90, bottom - 17, 90, 16, tr(over ? "done" : "later"), over ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, this::onClose);
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        Evening.Card c = v.evening;
        header(g, tr("title").getString(), "", "", Ui.INK);
        if (c == null) {
            Ui.wrap(g, font, tr("nothing"), x0, top, x1 - x0, Ui.INK_SOFT, 3);
            return;
        }
        int y = top - 8, w = mid() - x0 - 14;
        Ui.text(g, font, tr("left", c.day() + 1), x0, y, w, Ui.INK_SOFT);
        float up = grown(0, 900);
        g.pose().pushMatrix();
        g.pose().translate(x0, y + 11);
        g.pose().scale(1.9F, 1.9F);
        Ui.big(g, font, signed(Math.round(c.profit() * up)), 0, 0, (int) (w / 1.9F), c.profit() < 0 ? Ui.RED : GOLD);
        g.pose().popMatrix();
        y += 47;
        if (c.days().size() == 1) y = one(g, c.days().getFirst(), y, w);
        else y = more(g, c, y, w);
        Ui.rule(g, x0, x0 + w, y + 3);
        g.fill(x0, y + 3, x0 + (int) (w * grown(300, 700)), y + 4, skin().accent());
        y += 10;
        if (c.tried() != null) y += Ui.wrap(g, font, tr(c.change() >= 0 ? "tried.up" : "tried.down", idea(c.tried()), money(Math.abs(c.change()))), x0, y, w, c.change() >= 0 ? GOLD : 0xFFF0B4A0, 2) + 4;
        Ui.text(g, font, tr("learned"), x0, y, w, skin().accent());
        String key = "lesson." + c.lesson().key();
        Ui.title(g, font, tr(key), x0, y + 12, w, Ui.INK);
        Ui.wrap(g, font, tr(key + ".text", c.lesson().args().stream().map(PowerText::word).toArray()), x0, y + 27, w, SOFT, Math.max(1, (bottom - y - 27) / Ui.LINE));
        ideas(g, c);
    }

    private void bar(GuiGraphicsExtractor g, int y, int w, Component name, String inside, long amount, long max, int color, boolean cost) {
        int nw = 52, vw = 46, bw = w - nw - vw, fill = (int) (bw * Math.min(1, Math.abs(amount) / (double) Math.max(1, max)) * grown(cost ? 350 : 150, 700));
        Ui.tight(g, font, name.getString(), x0, y + 2, nw - 4, Ui.INK, Ui.BOLD);
        g.fill(x0 + nw, y, x0 + nw + bw, y + 12, CARD);
        g.fill(x0 + nw, y, x0 + nw + fill, y + 12, color);
        int iw = Ui.width(font, inside);
        if (iw + 8 < fill) Ui.text(g, font, inside, x0 + nw + 4, y + 2, fill - 6, Ui.OUTLINE);
        else Ui.tight(g, font, inside, x0 + nw + fill + 4, y + 2, bw - fill - 6, Ui.INK_SOFT, Ui.BODY);
        Ui.boldRight(g, font, (cost ? "−" : "+") + money(Math.abs(amount)), x0 + w, y + 2, Ui.INK);
    }

    private int one(GuiGraphicsExtractor g, Evening.Day d, int y, int w) {
        long max = Math.max(d.revenue(), d.goods() + d.wages() + d.running());
        bar(g, y, w, tr("sold"), d.sold() == 0 ? "" : tr("sold.what", d.sold(), item(d.item()), money(d.price())).getString(), d.revenue(), max, GOLD, false);
        y += 16;
        if (d.goods() > 0) {
            bar(g, y, w, tr("goods"), tr("goods.what", money(d.cost())).getString(), d.goods(), max, GREY, true);
            y += 16;
        }
        if (d.wages() > 0) {
            bar(g, y, w, tr("wages"), "", d.wages(), max, GREY, true);
            y += 16;
        }
        bar(g, y, w, tr("running"), "", d.running(), max, GREY, true);
        return y + 15;
    }

    /** Viac podnikov: čo nechal ktorý, od najväčšieho. */
    private int more(GuiGraphicsExtractor g, Evening.Card c, int y, int w) {
        long max = 1;
        for (Evening.Day d : c.days()) max = Math.max(max, Math.abs(d.profit()));
        for (int i = 0; i < Math.min(5, c.days().size()); i++) {
            Evening.Day d = c.days().get(i);
            pic(g, Trades.icon(CompanyType.valueOf(d.type())), x0, y, 12, 12);
            int nw = 84, bw = w - nw - 50, fill = (int) (bw * Math.abs(d.profit()) / max * grown(150 + i * 90, 600));
            Ui.tight(g, font, d.name(), x0 + 16, y + 2, nw - 20, Ui.INK, Ui.BODY);
            g.fill(x0 + nw, y, x0 + nw + bw, y + 12, CARD);
            g.fill(x0 + nw, y, x0 + nw + fill, y + 12, d.profit() < 0 ? 0xFFC76B5E : GOLD);
            Ui.boldRight(g, font, signed(d.profit()), x0 + w, y + 2, d.profit() < 0 ? Ui.RED : Ui.INK);
            y += 15;
        }
        return y;
    }

    private Component idea(Evening.Idea i) { return tr("idea." + i.kind().name().toLowerCase(Locale.ROOT), i.item().isEmpty() ? "" : item(i.item()), i.kind() == Evening.Kind.STOCK ? i.value() : money(i.value())); }

    private static String icon(Evening.Kind k) {
        return switch (k) {
            case STAFF -> "people";
            case PRICE -> "tag";
            case MATERIALS -> "star";
            case EQUIPMENT -> "hammer";
            case ADVERT -> "bell";
            case TERMINAL -> "card";
            default -> "crate";
        };
    }

    private void ideas(GuiGraphicsExtractor g, Evening.Card c) {
        int x = mid(), w = x1 - x, y = top - 8;
        Ui.title(g, font, tr("tomorrow"), x, y, w, Ui.INK);
        y += 18;
        int h = Math.min(50, (bottom - 40 - y) / 3 - 4);
        for (int i = 0; i < c.ideas().size(); i++) {
            Evening.Idea d = c.ideas().get(i);
            int n = i, slide = (int) ((1 - grown(200 + i * 120, 450)) * 24);
            boolean white = picked < 0 ? i == 0 : i == picked;
            boolean hot = card(g, x + slide, y, w - slide, h, white, picked < 0 ? () -> choose(n) : null);
            if (hot) g.fill(x + slide, y, x + slide + 3, y + h, skin().accent());
            int ix = x + slide + 8;
            if (d.item().isEmpty() || d.kind() == Evening.Kind.PRICE) pic(g, HubPages.icon(icon(d.kind())), ix, y + 8, 20, 20);
            else ware(g, d.item(), ix, y + 8, 20);
            int tx = ix + 28, tw = w - 42;
            Ui.tight(g, font, idea(d).getString(), tx, y + 6, tw, white ? Ui.OUTLINE : Ui.INK, Ui.BOLD);
            String k = "idea." + d.kind().name().toLowerCase(Locale.ROOT) + ".why";
            Ui.tight(g, font, tr(k, d.people()).getString(), tx, y + 18, tw, white ? 0xFF4A4D55 : Ui.INK_SOFT, Ui.BODY);
            String gain = picked == i ? tr("arranged").getString() : tr("gain", money(d.gain())).getString();
            Ui.tight(g, font, c.days().size() > 1 ? d.name() + ", " + gain : gain, tx, y + h - 13, tw, white ? 0xFFA0521F : skin().accent(), Ui.BOLD);
            y += h + 4;
        }
        if (c.ideas().isEmpty()) y += Ui.wrap(g, font, tr("no_ideas"), x, y, w, Ui.INK_SOFT, 3);
        Ui.wrap(g, font, tr(picked >= 0 ? "see" : "hint"), x, y + 2, w - 96, Ui.INK_SOFT, 3);
    }
}
