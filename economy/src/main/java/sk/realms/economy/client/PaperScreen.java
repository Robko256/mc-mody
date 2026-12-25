package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.PowerMenu;
import sk.realms.economy.net.PowerRequest;
import sk.realms.economy.net.PowerSnapshot.Offer;
import sk.realms.economy.net.PowerSnapshot.Partner;
import sk.realms.economy.net.PowerSnapshot.Share;
import sk.realms.economy.net.PowerSnapshot.View;
import sk.realms.economy.power.MagnateBook;
import sk.realms.economy.power.PressBook;
import sk.realms.economy.power.PressBook.Row;
import sk.realms.economy.power.PressBook.Story;
import sk.realms.economy.power.StandingBook.Fact;
import sk.realms.economy.power.StandingBook.Rank;
import sk.realms.economy.world.PowerText;

/** Čítanie novín z ruky alebo pri stánku: Titulka, Trh, Burza, Mesto a Rebríček magnátov a hráčov s ponukou magnátovi. */
public class PaperScreen extends PowerScreen {
    public static final int TAB_FRONT = 0, TAB_MARKET = 1, TAB_EXCHANGE = 2, TAB_CITY = 3, TAB_RANKING = 4;
    /** Tajná strana, ktorú doplní iný mod; komu nepatrí, ten o nej v novinách nenájde nič. */
    public interface Secret {
        boolean open(PressBook.Issue issue);

        Component title();

        void draw(GuiGraphicsExtractor g, PressBook.Issue issue);
    }

    public static final int TAB_SECRET = 5;
    public static @org.jspecify.annotations.Nullable Secret secret;
    private static final int RANKS = 4;
    /** −1 = najvyšší iný než ja. */
    private int rank = -1;
    private int page;
    private boolean asking;
    private int kind;
    private int share;

    public PaperScreen(PowerMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "press"); }

    @Override protected Skin skin() { return Skin.PRESS; }

    private boolean secret() { return secret != null && view() != null && view().issue != null && secret.open(view().issue); }

    @Override
    protected List<Component> tabs() {
        List<Component> out = new ArrayList<>(List.of(tr("tab.front"), tr("tab.market"), tr("tab.exchange"), tr("tab.city"), tr("tab.ranking")));
        if (secret()) out.add(secret.title());
        return out;
    }

    /** Noviny sú papier; tajná strana je čierna. */
    @Override protected Ui.Print print() { return tab() == TAB_SECRET && secret() ? Ui.Print.NIGHT : Ui.Print.PAPER; }

    /** Nadpis a názov novín má list v hlavičke, nie v ľavom rohu okna. */
    @Override protected Component heading() { return Component.empty(); }
    @Override protected Component subtitle() { return Component.empty(); }

    @Override
    protected void beforeTabChange(int from, int to) {
        super.beforeTabChange(from, to);
        asking = false;
    }

    public void pickRank(int i) {
        pick(() -> {
            rank = i;
            asking = false;
        });
    }

    public void ask(int what) {
        pick(() -> {
            asking = true;
            kind = what;
        });
    }

    private Rank rank(View v) { return v.issue == null ? null : at(v.issue.ranking, rank < 0 ? firstOther(v.issue.ranking, v.me) : rank); }

    private Partner partner(View v) {
        Rank r = rank(v);
        if (r != null) for (Partner p : v.partners) if (r.account.equals("magnate:" + p.id())) return p;
        return null;
    }

    @Override
    protected void widgets(int tab, View v) {
        if (v.issue == null) return;
        if (v.stand) {
            main = button(COLUMN, Ui.ACTION_Y + 1, 91, Ui.ACTION_H, tr("buy", money(v.price)), UiButton.Kind.PRIMARY, () -> send(PowerRequest.BUY, "", 0, 0, 0));
            main.active = v.balance >= v.price;
            second = button(X1 - 91, Ui.ACTION_Y + 1, 91, Ui.ACTION_H, tr("subscribe_short", money(v.subscribe)), UiButton.Kind.SECONDARY, () -> send(PowerRequest.SUBSCRIBE, "", 0, 0, 0));
            second.active = v.balance >= v.subscribe;
            return;
        }
        if (tab == TAB_FRONT && v.subscribe > 0) {
            main = button(COLUMN, Ui.ACTION_Y + 1, X1 - COLUMN, Ui.ACTION_H, tr("subscribe", money(v.subscribe)), UiButton.Kind.PRIMARY, () -> send(PowerRequest.SUBSCRIBE, "", 0, 0, 0));
            main.active = v.balance >= v.subscribe;
        }
        if (tab != TAB_RANKING || partner(v) == null) return;
        if (!asking) {
            main = primary(PW, power("press.offer.open"), () -> ask(MagnateBook.JOINT));
            return;
        }
        if (kind != MagnateBook.PACT) amountBox(RX0, 162, 80, 7);
        main = primary(110, power("press.offer.send"), () -> {
            Share s = at(view().shares, share);
            send(PowerRequest.PROPOSE, partner(view()).id() + "|" + (kind == MagnateBook.JOINT && s != null ? s.id() : ""), kind, 0, kind == MagnateBook.PACT ? 1 : amount());
        });
        second = side(62, power("press.offer.back"), () -> pick(() -> asking = false));
    }

    @Override
    protected void refresh() {
        if (main == null || !asking) return;
        Partner p = partner(view());
        main.active = p != null && !p.asked() && (kind == MagnateBook.PACT ? view().balance >= sk.realms.economy.core.PriceLevel.live(MagnateBook.PACT_FEE) : amount() > 0);
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        if (v.issue == null) {
            empty(g, tr("no_issue"));
            return;
        }
        header(g, tab, v.issue);
        if (tab == TAB_SECRET && secret()) {
            secret.draw(g, v.issue);
            return;
        }
        if (v.stand && tab != TAB_FRONT) {
            empty(g, tr("inside"));
            return;
        }
        switch (tab) {
            case TAB_FRONT -> front(g, v);
            case TAB_MARKET -> table(g, v.issue.market, "market", v.issue);
            case TAB_EXCHANGE -> table(g, v.issue.exchange, "exchange", v.issue);
            case TAB_CITY -> table(g, v.issue.city, "city", v.issue);
            default -> ranking(g, v);
        }
    }

    // ---------------------------------------------------------------- list

    private static final int X0 = 12, X1 = 388, MID = 200, COLUMN = 201;

    private void centered(GuiGraphicsExtractor g, String s, net.minecraft.network.chat.FontDescription f, int cx, int y, int color) {
        g.text(font, Ui.in(f, s), cx - Ui.width(font, s, f) / 2, y, Ui.tone(color), false);
    }

    private static void line(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) { g.fill(x0, y0, x1, y1, Ui.tone(Ui.INK)); }

    /** Hlavička: na titulke veľký názov novín, na ďalších stranách názov rubriky; po stranách noviny, číslo a deň. */
    private void header(GuiGraphicsExtractor g, int tab, PressBook.Issue i) {
        String paper = PowerText.paper(i).getString(), number = tr("no_day", i.no, i.day).getString();
        boolean first = tab == TAB_FRONT;
        var face = Ui.MASTHEAD;
        String name = first ? paper : tabs().get(Math.min(tab, tabs().size() - 1)).getString();
        if (!first || Ui.width(font, name, face) > 200) face = Ui.BIG;
        centered(g, Ui.fit(font, name, 230, face), face, MID, 24, Ui.INK);
        Ui.label(g, font, first ? tr("tagline") : lit(paper), X0, 35, 80, Ui.INK_SOFT);
        Ui.labelRight(g, font, number, X1, 35, Ui.INK_SOFT);
        line(g, X0, 45, X1, 47);
        line(g, X0, 48, X1, 49);
    }

    /** Text v stĺpci zarovnaný na oba okraje; {@code cap} = veľké začiatočné písmeno cez dva riadky. Vráti výšku. */
    private int column(GuiGraphicsExtractor g, Component text, int x, int y, int w, int max, int color, boolean cap) {
        String s = text.getString().replaceAll("(?<=\\d) (?=[\\d%€])", "\u00a0");
        int indent = 0;
        if (cap && s.length() > 40 && Character.isLetter(s.charAt(0))) {
            String c = s.substring(0, 1);
            g.text(font, Ui.in(Ui.MASTHEAD, c), x, y, Ui.tone(color), false);
            indent = Ui.width(font, c, Ui.MASTHEAD) + 2;
            s = s.substring(1);
        }
        List<String> words = new ArrayList<>(List.of(s.trim().split(" ")));
        int row = 0;
        while (!words.isEmpty() && row < max) {
            int left = row < 2 ? indent : 0, room = w - left, n = 1, used = Ui.width(font, words.getFirst());
            while (n < words.size() && used + 3 + Ui.width(font, words.get(n)) <= room) used += 3 + Ui.width(font, words.get(n++));
            boolean last = n == words.size();
            if (!last && row == max - 1) {
                Ui.text(g, font, String.join(" ", words), x + left, y + row * 10, room, color);
                return max * 10;
            }
            int spare = last || n == 1 || room - used > (n - 1) * 5 ? 0 : room - used, at = x + left;
            for (int k = 0; k < n; k++) {
                Ui.text(g, font, words.get(k), at, y + row * 10, room, color);
                at += Ui.width(font, words.get(k)) + 3 + (n == 1 ? 0 : spare * (k + 1) / (n - 1) - spare * k / (n - 1));
            }
            words = words.subList(n, words.size());
            row++;
        }
        return Math.max(row, indent > 0 ? 2 : 0) * 10;
    }

    /** Tučný titulok zalomený do stĺpca. Vráti výšku. */
    private int headline(GuiGraphicsExtractor g, Component text, int x, int y, int w, int max) {
        var lines = font.split(Ui.in(Ui.BOLD, text), w);
        int n = Math.min(max, lines.size());
        for (int i = 0; i < n; i++) g.text(font, lines.get(i), x, y + i * 10, Ui.tone(Ui.INK), false);
        return n * 10;
    }

    // ---------------------------------------------------------------- titulka

    private void front(GuiGraphicsExtractor g, View v) {
        PressBook.Issue i = v.issue;
        String title = PowerText.story(i.head, "title").getString();
        var face = Ui.width(font, title, Ui.BIG) <= X1 - X0 ? Ui.BIG : Ui.TITLE;
        centered(g, Ui.fit(font, title, X1 - X0, face), face, MID, face == Ui.BIG ? 54 : 56, Ui.INK);
        line(g, X0, 73, X1, 74);
        // Hlavná správa: rytina a text s veľkým začiatočným písmenom.
        Engraving.draw(g, i.head.type, i.head.topic, X0, 79, X0 + PW, 134);
        int y = 139 + column(g, PowerText.story(i.head, "body"), X0, 139, PW, 6, Ui.INK, true) + 3;
        g.fill(X0, y, X0 + 40, y + 1, Ui.tone(Ui.RULE));
        y += 6 + column(g, PowerText.story(i.head, "why"), X0, y + 4, PW, Math.max(1, (222 - y) / 10), Ui.INK_SOFT, false);
        // Zvyšok stĺpca vyplní pár cien z trhu, aspoň dva riadky pod titulkom.
        if (!v.stand && !i.market.isEmpty() && y + 34 <= 234) {
            line(g, X0, y + 2, X0 + PW, y + 3);
            headline(g, tr("page.market"), X0, y + 5, PW, 1);
            y += 16;
            for (Row r : i.market) {
                if (y + 9 > 234) break;
                kv(g, lit(word(r.word())), word(r.value()), X0, X0 + PW, y, Ui.INK);
                y += 10;
            }
        }
        g.fill(194, 79, 195, 234, Ui.tone(Ui.RULE));

        // Vpravo krátke správy v dvoch stĺpcoch, pod nimi inzerát.
        int x0 = COLUMN, w = 89, x1 = 299;
        if (v.stand) {
            headline(g, tr("at_stand"), x0, 79, X1 - x0, 1);
            column(g, tr("inside"), x0, 91, X1 - x0, 5, Ui.INK, false);
        } else if (i.news.isEmpty()) column(g, tr("no_more"), x0, 79, X1 - x0, 3, Ui.INK_SOFT, false);
        else {
            int rows = i.comment > 0 ? 1 : 2;
            for (int k = 0; k < Math.min(rows * 2, i.news.size()); k++) {
                Story s = i.news.get(k);
                int x = k % 2 == 0 ? x0 : x1, top = 78 + k / 2 * 43;
                int h = headline(g, PowerText.story(s, "title"), x, top, w, 2);
                column(g, PowerText.story(s, "sub"), x, top + h, w, 4 - h / 10, Ui.INK_SOFT, false);
            }
            g.fill(294, 80, 295, rows == 2 && i.news.size() > 2 ? 158 : i.comment > 0 ? 112 : 117, Ui.tone(Ui.RULE));
            if (rows == 2 && i.news.size() > 2) g.fill(x0, 119, X1, 120, Ui.tone(Ui.RULE));
        }
        if (i.comment > 0 && !v.stand) {
            g.fill(x0, 114, X1, 115, Ui.tone(Ui.RULE));
            headline(g, tr("editorial"), x0, 118, X1 - x0, 1);
            column(g, tr(i.comment == PressBook.PRAISE ? "praise" : "criticize", word(i.commentBank)), x0, 129, X1 - x0, 3, Ui.STAMP, false);
        }
        advert(g, i, x0, 163);
        if (!v.stand && v.subscribedUntil >= v.day && main == null) Ui.text(g, font, tr("subscribed", in(v.subscribedUntil - v.day)), x0, 204, X1 - x0, Ui.GREEN);
    }

    /** Inzerát v dvojitom rámiku, písmo na stred. */
    private void advert(GuiGraphicsExtractor g, PressBook.Issue i, int x0, int y0) {
        int y1 = y0 + 34, cx = (x0 + X1) / 2, w = X1 - x0 - 12;
        line(g, x0, y0, X1, y1);
        g.fill(x0 + 2, y0 + 2, X1 - 2, y1 - 2, Ui.SHEET);
        line(g, x0 + 3, y0 + 3, X1 - 3, y1 - 3);
        g.fill(x0 + 4, y0 + 4, X1 - 4, y1 - 4, Ui.SHEET);
        String name = i.advert.isEmpty() ? tr("advert.free").getString() : word(i.advert);
        var face = Ui.width(font, name, Ui.TITLE) <= w ? Ui.TITLE : Ui.BOLD;
        centered(g, Ui.fit(font, name, w, face), face, cx, y0 + 5, Ui.INK);
        String slogan = i.advert.isEmpty() ? "advert.free.sub" : i.advert.startsWith("f:") ? "advert.firm" : "advert.bank";
        centered(g, Ui.fit(font, tr(slogan).getString(), w), Ui.BODY, cx, y0 + 18, Ui.INK_SOFT);
    }

    // ---------------------------------------------------------------- rubriky

    private void table(GuiGraphicsExtractor g, List<Row> rows, String topic, PressBook.Issue i) {
        boolean change = rows.stream().anyMatch(r -> r.changeBps() != PressBook.FLAT);
        if (rows.isEmpty()) empty(g, tr("page_empty"));
        int y = 54;
        for (Row r : rows.stream().limit(13).toList()) {
            String c = change && r.changeBps() != PressBook.FLAT ? change(r.changeBps() / 100 * 100) : "";
            Ui.text(g, font, word(r.word()), LX0, y, change ? PW - 47 - Ui.width(font, word(r.value()), Ui.BOLD) : PW - Ui.width(font, word(r.value()), Ui.BOLD) - 5, Ui.INK);
            Ui.boldRight(g, font, word(r.value()), change ? LX1 - 42 : LX1, y, Ui.INK);
            if (change) Ui.textRight(g, font, c, LX1, y, color(r.changeBps() / 100));
            Ui.rule(g, LX0, LX1, y + 11);
            y += 13;
        }
        g.fill(MID, 54, MID + 1, 232, Ui.tone(Ui.RULE));
        List<Story> all = new ArrayList<>(i.news);
        all.addFirst(i.head);
        all.removeIf(s -> !s.topic.equals(topic));
        int ry = 54;
        for (Story s : all.stream().limit(3).toList()) {
            if (ry > 170) break;
            if (ry > 54) Ui.rule(g, RX0, RX1, ry - 5);
            ry += headline(g, PowerText.story(s, "title"), RX0, ry, PW, 2) + 2;
            ry += column(g, PowerText.story(s, "body"), RX0, ry, PW, 5, Ui.INK, ry < 80) + 10;
        }
        if (all.isEmpty()) column(g, tr("page." + topic + ".quiet"), RX0, ry, PW, 3, Ui.INK_SOFT, false);
        if (change) Ui.label(g, font, tr("page.change"), LX0, 226, PW, Ui.INK_SOFT);
    }

    // ---------------------------------------------------------------- rebríček

    private void ranking(GuiGraphicsExtractor g, View v) {
        List<Rank> all = v.issue.ranking;
        if (all.isEmpty()) {
            empty(g, tr("page_empty"));
            return;
        }
        int p = pager(g, page, all.size(), RANKS, 159, n -> page = n);
        for (int i = 0; i < RANKS && p * RANKS + i < all.size(); i++) {
            int at = p * RANKS + i;
            Rank r = all.get(at);
            boolean me = r.account.equals(v.me);
            two(g, 55 + i * 26, (at + 1) + ". " + (me ? tr("you").getString() : word(r.word)), tr(me ? "your_wealth" : r.nature.isEmpty() ? "player" : natureKey(r.account, r.nature)).getString(), money(r.wealth),
                    tr("trend." + (r.trend + 1)).getString(), Ui.INK, color(r.trend), r == rank(v), () -> pickRank(at));
        }
        Ui.rule(g, LX0, LX1, 169);
        if (v.offers.isEmpty()) Ui.wrap(g, font, tr("ranking.note"), LX0, 175, PW, Ui.INK_SOFT, 4);
        else {
            Offer o = v.offers.getFirst();
            row(g, LX0 - 2, 173, PW + 4, 36, false, () -> send(PowerRequest.SEE_OFFER, o.company(), 0, 0, 0));
            Ui.wrap(g, font, tr("ranking.offer", power("magnate." + o.magnate()), o.name(), money(o.price())), LX0, 175, PW, Ui.STAMP, 3);
        }
        Rank r = rank(v);
        if (asking && partner(v) != null) offer(g, v, r, partner(v));
        else detail(g, v, r);
    }

    private void detail(GuiGraphicsExtractor g, View v, Rank r) {
        boolean me = r.account.equals(v.me);
        String nature = tr(me ? "your_wealth" : r.nature.isEmpty() ? "player" : natureKey(r.account, r.nature)).getString();
        g.fill(MID, 54, MID + 1, 232, Ui.tone(Ui.RULE));
        Ui.labelRight(g, font, nature, RX1, 57, Ui.INK_SOFT);
        Ui.title(g, font, lit(me ? tr("you").getString() : word(r.word)), RX0, 53, PW - Ui.width(font, nature, Ui.LABEL) - 5, Ui.INK);
        int y = 69;
        for (Row o : r.owns) {
            right(g, lit(word(o.word())), word(o.value()), y, Ui.INK);
            y += 12;
        }
        if (r.owns.isEmpty()) {
            Ui.text(g, font, tr("owns_nothing"), RX0, y, PW, Ui.INK_SOFT);
            y += 12;
        }
        right(g, tr("debts"), money(r.debt), y, r.debt > 0 ? Ui.RED : Ui.INK_SOFT);
        Ui.rule(g, RX0, RX1, 119);
        if (r.nature.isEmpty()) return;
        label(g, r.move.isEmpty() ? tr("moves_none") : lit(when(v.issue.day - r.moveDay)), RX0, 123);
        if (!r.move.isEmpty()) Ui.wrap(g, font, PowerText.news(r.move, "note", r.moveArgs), RX0, 133, PW, Ui.INK, 2);
        label(g, tr("known"), RX0, 157);
        StringBuilder known = new StringBuilder();
        for (Fact f : r.facts) known.append(known.isEmpty() ? "" : " ").append(power("standing.fact." + f.key(), f.args().stream().map(PowerText::word).toArray()).getString());
        Ui.wrap(g, font, lit(known.toString()), RX0, 167, PW, Ui.INK_SOFT, 3);
    }

    private String when(long days) { return days <= 0 ? tr("when.today").getString() : days == 1 ? tr("when.yesterday").getString() : tr("when.ago", days).getString(); }

    // ---------------------------------------------------------------- ponuka magnátovi

    private void offer(GuiGraphicsExtractor g, View v, Rank r, Partner p) {
        g.fill(MID, 54, MID + 1, 232, Ui.tone(Ui.RULE));
        Ui.title(g, font, lit(word(r.word)), RX0, 53, PW, Ui.INK);
        String[] key = {"joint", "borrow", "pact"};
        for (int i = 0; i < 3; i++) {
            int at = i;
            check(g, RX0, 69 + i * 11, PW, tr("offer." + key[i]), kind == i, () -> ask(at));
        }
        Ui.rule(g, RX0, RX1, 103);
        switch (kind) {
            case MagnateBook.JOINT -> {
                Share s = at(v.shares, share);
                if (s == null) return;
                row(g, RX0 - 2, 105, PW + 4, 12, false, () -> pick(() -> share = (share + 1) % view().shares.size()));
                Ui.text(g, font, word(s.word()), RX0, 106, 130, Ui.STAMP);
                Ui.boldRight(g, font, money(Math.round(s.price() / 100.0)), RX1, 106, Ui.INK);
                Ui.wrap(g, font, tr("offer.joint.note"), RX0, 118, PW, Ui.INK_SOFT, 3);
                label(g, tr("offer.joint.how"), RX0, 153);
                if (amount() > 0) Ui.boldRight(g, font, money(amount() * s.price() / 100), RX1, 166, Ui.INK);
            }
            case MagnateBook.BORROW -> {
                right(g, tr("offer.borrow.max"), money(p.lends()), 106, Ui.INK);
                right(g, tr("offer.borrow.back"), amount() > 0 ? money(amount() + (amount() * MagnateBook.LOAN_BPS + 9_999) / 10_000) : "–", 117, Ui.RED);
                Ui.wrap(g, font, p.owes() > 0 ? tr("offer.borrow.owes", money(p.owes()), in(p.due() - v.day)) : tr("offer.borrow.note", days(MagnateBook.LOAN_DAYS)), RX0, 129, PW, p.owes() > 0 ? Ui.RED : Ui.INK_SOFT, 2);
                label(g, tr("offer.borrow.how"), RX0, 153);
            }
            default -> {
                right(g, tr("offer.pact.fee"), money(sk.realms.economy.core.PriceLevel.live(MagnateBook.PACT_FEE)), 106, Ui.INK);
                Ui.wrap(g, font, p.pact() >= v.day ? tr("offer.pact.on", in(p.pact() - v.day)) : tr("offer.pact.note"), RX0, 119, PW, Ui.INK_SOFT, 5);
            }
        }
        String mood = p.asked() ? "asked" : p.relation() >= 15 ? "good" : p.relation() <= -15 ? "bad" : "neutral";
        Ui.text(g, font, tr("offer.mood." + mood), RX0, 184, PW, p.asked() || p.relation() <= -15 ? Ui.RED : Ui.INK_SOFT);
    }
}
