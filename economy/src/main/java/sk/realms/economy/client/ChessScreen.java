package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.PowerMenu;
import sk.realms.economy.net.PowerSnapshot.Hold;
import sk.realms.economy.net.PowerSnapshot.View;
import sk.realms.economy.power.PressBook.Row;
import sk.realms.economy.power.StandingBook.Fact;
import sk.realms.economy.power.StandingBook.Rank;
import sk.realms.economy.world.PowerText;

/** Šachový stôl: Postavenie, Súperi a História. Len ukazuje, nič sa tu nedá zmeniť. */
public class ChessScreen extends PowerScreen {
    public static final int TAB_STANDING = 0, TAB_RIVALS = 1, TAB_HISTORY = 2;
    private static final int ROWS = 4;
    private int hold;
    /** −1 = najvyšší iný než ja. */
    private int rival = -1;
    private int page;

    public ChessScreen(PowerMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "standing"); }

    @Override protected Skin skin() { return Skin.INFLUENCE; }

    @Override protected List<Component> tabs() { return List.of(tr("tab.standing"), tr("tab.rivals"), tr("tab.history")); }

    @Override
    protected void beforeTabChange(int from, int to) {
        super.beforeTabChange(from, to);
        page = 0;
    }

    public void pickHold(int i) { pick(() -> hold = i); }
    public void pickRival(int i) { pick(() -> rival = i); }

    @Override
    protected void widgets(int tab, View v) { if (tab == TAB_STANDING) main = primary(PW, tr("compare"), () -> selectTab(TAB_RIVALS)); }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        switch (tab) {
            case TAB_STANDING -> standing(g, v);
            case TAB_RIVALS -> rivals(g, v);
            default -> history(g, v);
        }
    }

    private void holds(GuiGraphicsExtractor g, View v) {
        label(g, tr("holds"), LX0, Ui.TOP);
        if (v.holds.isEmpty()) Ui.wrap(g, font, tr("holds_none"), LX0, 65, PW, Ui.INK_SOFT, 5);
        int p = pager(g, page, v.holds.size(), ROWS, 164, n -> page = n);
        for (int i = 0; i < ROWS && p * ROWS + i < v.holds.size(); i++) {
            int at = p * ROWS + i;
            Hold h = v.holds.get(at);
            two(g, 64 + i * 25, h.name(), tr("of." + h.of()).getString(), whole(h.bps()), change(h.change()), Ui.INK, color(h.change()), at == Math.min(hold, v.holds.size() - 1), () -> pickHold(at));
        }
    }

    private void standing(GuiGraphicsExtractor g, View v) {
        holds(g, v);
        Ui.rule(g, LX0, LX1, 177);
        Ui.wrap(g, font, tr("note"), LX0, 182, PW, Ui.INK_SOFT, 3);
        label(g, tr("place"), RX0, Ui.RTOP);
        if (v.place > 0) big(g, v.place + ".", tr("place_before", v.placeBefore), 33, Ui.INK);
        else big(g, "–", tr("tomorrow"), 33, Ui.INK_SOFT);
        label(g, tr("wealth"), RX0, 58);
        chart(g, v.wealth, 70, 122);
        Ui.rule(g, RX0, RX1, 129);
        label(g, tr("why"), RX0, 134);
        StringBuilder why = new StringBuilder();
        for (Fact f : v.why) why.append(why.isEmpty() ? "" : " ").append(tr("fact." + f.key(), f.args().stream().map(PowerText::word).toArray()).getString());
        Ui.wrap(g, font, why.isEmpty() ? tr("why_none") : lit(why.toString()), RX0, 146, PW, Ui.INK, 4);
    }

    private void chart(GuiGraphicsExtractor g, List<Long> values, int y0, int y1) {
        if (values.size() < 2) Ui.wrap(g, font, tr("chart_later"), RX0, y0 + 4, PW, Ui.INK_SOFT, 3);
        else Ui.lineChart(g, values, RX0, y0, RX1, y1, values.getLast() >= values.getFirst() ? Ui.GREEN : Ui.RED, false);
    }

    private Rank rival(View v) { return at(v.ranking, rival < 0 ? firstOther(v.ranking, v.me) : rival); }

    private void rivals(GuiGraphicsExtractor g, View v) {
        if (v.ranking.isEmpty()) {
            empty(g, tr("tomorrow_long"));
            return;
        }
        int p = pager(g, page, v.ranking.size(), 6, 210, n -> page = n);
        for (int i = 0; i < 6 && p * 6 + i < v.ranking.size(); i++) {
            int at = p * 6 + i;
            Rank r = v.ranking.get(at);
            boolean me = r.account.equals(v.me);
            two(g, 53 + i * 26, (at + 1) + ". " + (me ? power("press.you").getString() : word(r.word)), nature(r, me), money(r.wealth), power("press.trend." + (r.trend + 1)).getString(),
                    me ? Ui.STAMP : Ui.INK, color(r.trend), r == rival(v), () -> pickRival(at));
        }
        Rank r = rival(v), me = v.ranking.stream().filter(x -> x.account.equals(v.me)).findFirst().orElse(null);
        label(g, tr("versus"), RX0, Ui.RTOP);
        Ui.title(g, font, lit(r == me ? power("press.you").getString() : word(r.word)), RX0, 33, PW, Ui.INK);
        long top = Math.max(1, Math.max(r.wealth, me == null ? 0 : me.wealth));
        right(g, lit(r == me ? power("press.your_wealth").getString() : word(r.word)), money(r.wealth), 54, Ui.INK);
        Ui.bar(g, RX0, 66, PW, 9, Math.max(0, r.wealth) / (double) top, Ui.STAMP);
        if (me != null && r != me) {
            right(g, power("press.you"), money(me.wealth), 80, Ui.INK);
            Ui.bar(g, RX0, 92, PW, 9, Math.max(0, me.wealth) / (double) top, Ui.GREEN);
        }
        right(g, power("press.debts"), money(r.debt), 107, r.debt > 0 ? Ui.RED : Ui.INK_SOFT);
        Ui.rule(g, RX0, RX1, 122);
        label(g, tr("owns"), RX0, 127);
        int y = 139;
        for (Row o : r.owns) {
            right(g, lit(word(o.word())), word(o.value()), y, Ui.INK);
            y += 12;
        }
        if (r.owns.isEmpty()) Ui.text(g, font, power("press.owns_nothing"), RX0, y, PW, Ui.INK_SOFT);
        if (!r.move.isEmpty()) Ui.wrap(g, font, PowerText.news(r.move, "note", r.moveArgs), RX0, 182, PW, Ui.INK_SOFT, 3);
    }

    private static String nature(Rank r, boolean me) { return power(me ? "press.your_wealth" : r.nature.isEmpty() ? "press.player" : "press." + natureKey(r.account, r.nature)).getString(); }

    private void history(GuiGraphicsExtractor g, View v) {
        holds(g, v);
        Ui.rule(g, LX0, LX1, 177);
        if (!v.placeHistory.isEmpty()) {
            left(g, tr("best_place"), v.placeHistory.stream().min(Integer::compare).orElse(0) + ".", 182, Ui.INK);
            left(g, tr("worst_place"), v.placeHistory.stream().max(Integer::compare).orElse(0) + ".", 194, Ui.INK);
        }
        Hold h = at(v.holds, hold);
        label(g, h == null ? tr("parts") : tr("share_of", h.name()), RX0, Ui.RTOP);
        if (h != null) chart(g, h.history().stream().map(Integer::longValue).toList(), 36, 88);
        Ui.rule(g, RX0, RX1, 95);
        label(g, tr("parts"), RX0, 100);
        right(g, tr("part.cash"), money(v.parts.cash), 112, Ui.INK);
        right(g, tr("part.firms"), money(v.parts.firms), 124, Ui.INK);
        right(g, tr("part.shares"), money(v.parts.shares), 136, Ui.INK);
        right(g, tr("part.funds"), money(v.parts.funds), 148, Ui.INK);
        right(g, tr("part.debt"), minus(v.parts.debt), 160, v.parts.debt > 0 ? Ui.RED : Ui.INK);
        Ui.rule(g, RX0, RX1, 175);
        right(g, tr("total"), money(v.parts.total()), 180, Ui.INK);
    }
}
