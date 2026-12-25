package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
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

    @Override
    protected Component subtitle() {
        PressBook.Issue i = view() == null ? null : view().issue;
        return i == null ? super.subtitle() : tr("no", PowerText.paper(i), i.no);
    }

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
            main = primary(86, tr("buy", money(v.price)), () -> send(PowerRequest.BUY, "", 0, 0, 0));
            main.active = v.balance >= v.price;
            second = side(86, tr("subscribe_short", money(v.subscribe)), () -> send(PowerRequest.SUBSCRIBE, "", 0, 0, 0));
            second.active = v.balance >= v.subscribe;
            return;
        }
        if (tab == TAB_FRONT && v.subscribe > 0) {
            main = primary(PW, tr("subscribe", money(v.subscribe)), () -> send(PowerRequest.SUBSCRIBE, "", 0, 0, 0));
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

    // ---------------------------------------------------------------- titulka

    private void front(GuiGraphicsExtractor g, View v) {
        PressBook.Issue i = v.issue;
        Engraving.draw(g, i.head.type, i.head.topic, LX0, 53, LX1, 108);
        Component title = PowerText.story(i.head, "title");
        if (Ui.width(font, title.getString(), Ui.TITLE) <= PW) Ui.title(g, font, title, LX0, 112, PW, Ui.INK);
        else Ui.bold(g, font, title, LX0, 114, PW, Ui.INK);
        Ui.wrap(g, font, PowerText.story(i.head, "body"), LX0, 130, PW, Ui.INK, 6);
        Ui.wrap(g, font, PowerText.story(i.head, "why"), LX0, 200, PW, Ui.INK_SOFT, 2);
        int y;
        if (v.stand) {
            label(g, tr("at_stand"), RX0, Ui.RTOP);
            y = 35 + Ui.wrap(g, font, tr("inside"), RX0, 35, PW, Ui.INK, 5) + 4;
        } else {
            label(g, tr("more"), RX0, Ui.RTOP);
            y = 34;
            int rows = i.comment == 0 ? 4 : 2;
            for (Story s : i.news.stream().limit(rows).toList()) {
                info(g, y, PowerText.story(s, "title").getString(), PowerText.story(s, "sub").getString(), tr("tab." + s.topic).getString().toLowerCase(java.util.Locale.ROOT), Ui.INK_SOFT);
                y += 26;
            }
            if (i.news.isEmpty()) y += Ui.wrap(g, font, tr("no_more"), RX0, y, PW, Ui.INK_SOFT, 2) + 4;
        }
        Ui.rule(g, RX0, RX1, y + 1);
        advert(g, i, y + 7);
        y += 58;
        if (i.comment > 0) {
            label(g, tr("editorial"), RX0, y);
            Ui.wrap(g, font, tr(i.comment == PressBook.PRAISE ? "praise" : "criticize", word(i.commentBank)), RX0, y + 12, PW, Ui.STAMP, 4);
        } else if (v.subscribedUntil >= v.day) {
            Ui.wrap(g, font, tr("subscribed", in(v.subscribedUntil - v.day)), RX0, Math.min(y, 184), PW, Ui.GREEN, 1);
        }
    }

    private void advert(GuiGraphicsExtractor g, PressBook.Issue i, int y0) {
        int y1 = y0 + 44;
        g.fill(RX0, y0, RX1, y1, 0xFF22365C);
        g.fill(RX0 + 2, y0 + 2, RX1 - 2, y1 - 2, Ui.BRASS);
        g.fill(RX0 + 3, y0 + 3, RX1 - 3, y1 - 3, 0xFF22365C);
        Ui.label(g, font, tr("advert"), RX0 + 9, y0 + 7, 80, Ui.BRASS_LIGHT);
        String name = i.advert.isEmpty() ? tr("advert.free").getString() : word(i.advert);
        if (Ui.width(font, name, Ui.TITLE) <= PW - 18) Ui.title(g, font, lit(name), RX0 + 9, y0 + 16, PW - 18, 0xFFF4E6C6);
        else Ui.bold(g, font, lit(name), RX0 + 9, y0 + 18, PW - 18, 0xFFF4E6C6);
        String slogan = i.advert.isEmpty() ? "advert.free.sub" : i.advert.startsWith("f:") ? "advert.firm" : "advert.bank";
        Ui.text(g, font, tr(slogan), RX0 + 9, y0 + 30, PW - 18, 0xFFD8CBAA);
    }

    // ---------------------------------------------------------------- rubriky

    private void table(GuiGraphicsExtractor g, List<Row> rows, String topic, PressBook.Issue i) {
        boolean change = rows.stream().anyMatch(r -> r.changeBps() != PressBook.FLAT);
        if (rows.isEmpty()) empty(g, tr("page_empty"));
        int y = 53;
        for (Row r : rows.stream().limit(13).toList()) {
            String c = change && r.changeBps() != PressBook.FLAT ? change(r.changeBps() / 100 * 100) : "";
            Ui.text(g, font, word(r.word()), LX0, y, change ? PW - 47 - Ui.width(font, word(r.value()), Ui.BOLD) : PW - Ui.width(font, word(r.value()), Ui.BOLD) - 5, Ui.INK);
            Ui.boldRight(g, font, word(r.value()), change ? LX1 - 42 : LX1, y, Ui.INK);
            if (change) Ui.textRight(g, font, c, LX1, y, color(r.changeBps() / 100));
            y += 13;
        }
        label(g, tr("page." + topic), RX0, Ui.RTOP);
        List<Story> all = new ArrayList<>(i.news);
        all.addFirst(i.head);
        all.removeIf(s -> !s.topic.equals(topic));
        int ry = 34;
        for (Story s : all.stream().limit(3).toList()) {
            Ui.bold(g, font, PowerText.story(s, "title"), RX0, ry, PW, Ui.INK);
            ry += 12 + Ui.wrap(g, font, PowerText.story(s, "body"), RX0, ry + 12, PW, Ui.INK_SOFT, 5) + 6;
        }
        if (all.isEmpty()) ry += Ui.wrap(g, font, tr("page." + topic + ".quiet"), RX0, ry, PW, Ui.INK_SOFT, 3);
        if (change && ry < 190) Ui.wrap(g, font, tr("page.change"), RX0, 200, PW, Ui.INK_SOFT, 2);
    }

    // ---------------------------------------------------------------- rebríček

    private void ranking(GuiGraphicsExtractor g, View v) {
        List<Rank> all = v.issue.ranking;
        if (all.isEmpty()) {
            empty(g, tr("page_empty"));
            return;
        }
        int p = pager(g, page, all.size(), RANKS, 156, n -> page = n);
        for (int i = 0; i < RANKS && p * RANKS + i < all.size(); i++) {
            int at = p * RANKS + i;
            Rank r = all.get(at);
            boolean me = r.account.equals(v.me);
            two(g, 53 + i * 26, (at + 1) + ". " + (me ? tr("you").getString() : word(r.word)), tr(me ? "your_wealth" : r.nature.isEmpty() ? "player" : natureKey(r.account, r.nature)).getString(), money(r.wealth),
                    tr("trend." + (r.trend + 1)).getString(), me ? Ui.STAMP : Ui.INK, color(r.trend), r == rank(v), () -> pickRank(at));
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
        label(g, tr(me ? "your_wealth" : r.nature.isEmpty() ? "player" : natureKey(r.account, r.nature) + ".title"), RX0, Ui.RTOP);
        Ui.title(g, font, lit(me ? tr("you").getString() : word(r.word)), RX0, 33, PW, Ui.INK);
        int y = 54;
        for (Row o : r.owns) {
            right(g, lit(word(o.word())), word(o.value()), y, Ui.INK);
            y += 12;
        }
        if (r.owns.isEmpty()) {
            Ui.text(g, font, tr("owns_nothing"), RX0, y, PW, Ui.INK_SOFT);
            y += 12;
        }
        right(g, tr("debts"), money(r.debt), y, r.debt > 0 ? Ui.RED : Ui.INK_SOFT);
        Ui.rule(g, RX0, RX1, 105);
        if (r.nature.isEmpty()) return;
        label(g, r.move.isEmpty() ? tr("moves_none") : lit(when(v.issue.day - r.moveDay)), RX0, 110);
        if (!r.move.isEmpty()) Ui.wrap(g, font, PowerText.news(r.move, "note", r.moveArgs), RX0, 122, PW, Ui.INK, 2);
        label(g, tr("known"), RX0, 150);
        StringBuilder known = new StringBuilder();
        for (Fact f : r.facts) known.append(known.isEmpty() ? "" : " ").append(power("standing.fact." + f.key(), f.args().stream().map(PowerText::word).toArray()).getString());
        Ui.wrap(g, font, lit(known.toString()), RX0, 162, PW, Ui.INK_SOFT, 3);
    }

    private String when(long days) { return days <= 0 ? tr("when.today").getString() : days == 1 ? tr("when.yesterday").getString() : tr("when.ago", days).getString(); }

    // ---------------------------------------------------------------- ponuka magnátovi

    private void offer(GuiGraphicsExtractor g, View v, Rank r, Partner p) {
        label(g, tr("offer.to"), RX0, Ui.RTOP);
        Ui.title(g, font, lit(word(r.word)), RX0, 33, PW, Ui.INK);
        String[] key = {"joint", "borrow", "pact"};
        for (int i = 0; i < 3; i++) {
            int at = i;
            check(g, RX0, 54 + i * 12, PW, tr("offer." + key[i]), kind == i, () -> ask(at));
        }
        Ui.rule(g, RX0, RX1, 93);
        switch (kind) {
            case MagnateBook.JOINT -> {
                Share s = at(v.shares, share);
                if (s == null) return;
                row(g, RX0 - 2, 98, PW + 4, 12, false, () -> pick(() -> share = (share + 1) % view().shares.size()));
                Ui.text(g, font, word(s.word()), RX0, 99, 130, Ui.STAMP);
                Ui.boldRight(g, font, money(Math.round(s.price() / 100.0)), RX1, 99, Ui.INK);
                Ui.wrap(g, font, tr("offer.joint.note"), RX0, 113, PW, Ui.INK_SOFT, 3);
                label(g, tr("offer.joint.how"), RX0, 151);
                if (amount() > 0) Ui.boldRight(g, font, money(amount() * s.price() / 100), RX1, 166, Ui.INK);
            }
            case MagnateBook.BORROW -> {
                right(g, tr("offer.borrow.max"), money(p.lends()), 98, Ui.INK);
                right(g, tr("offer.borrow.back"), amount() > 0 ? money(amount() + (amount() * MagnateBook.LOAN_BPS + 9_999) / 10_000) : "–", 110, Ui.RED);
                Ui.wrap(g, font, p.owes() > 0 ? tr("offer.borrow.owes", money(p.owes()), in(p.due() - v.day)) : tr("offer.borrow.note", days(MagnateBook.LOAN_DAYS)), RX0, 123, PW, p.owes() > 0 ? Ui.RED : Ui.INK_SOFT, 2);
                label(g, tr("offer.borrow.how"), RX0, 151);
            }
            default -> {
                right(g, tr("offer.pact.fee"), money(sk.realms.economy.core.PriceLevel.live(MagnateBook.PACT_FEE)), 98, Ui.INK);
                Ui.wrap(g, font, p.pact() >= v.day ? tr("offer.pact.on", in(p.pact() - v.day)) : tr("offer.pact.note"), RX0, 113, PW, Ui.INK_SOFT, 5);
            }
        }
        String mood = p.asked() ? "asked" : p.relation() >= 15 ? "good" : p.relation() <= -15 ? "bad" : "neutral";
        Ui.text(g, font, tr("offer.mood." + mood), RX0, 184, PW, p.asked() || p.relation() <= -15 ? Ui.RED : Ui.INK_SOFT);
    }
}
