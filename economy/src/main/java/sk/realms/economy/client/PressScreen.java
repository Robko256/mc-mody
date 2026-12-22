package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.PowerMenu;
import sk.realms.economy.net.PowerRequest;
import sk.realms.economy.net.PowerSnapshot.Firm;
import sk.realms.economy.net.PowerSnapshot.Place;
import sk.realms.economy.net.PowerSnapshot.View;
import sk.realms.economy.power.PressBook;
import sk.realms.economy.world.PowerText;

/** Vydavateľstvo pri tlačiarenskom lise: Vydanie (titulka, komentár, účet), Inzeráty, Predaj (cena, stánky) a Redakcia (kvalita, licencia). */
public class PressScreen extends PowerScreen {
    public static final int TAB_ISSUE = 0, TAB_ADS = 1, TAB_SALES = 2, TAB_STAFF = 3;
    private static final int ROWS = 3;
    private int firm;
    private long story;
    private int comment = -1;
    private int page;
    /** Ktorá z dvoch cien na záložke sa mení. */
    private int which;

    public PressScreen(PowerMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "press"); }

    @Override protected Skin skin() { return Skin.PRESS; }

    @Override
    protected List<Component> tabs() {
        return view() == null || !view().open ? List.of(tr("tab.new")) : List.of(tr("tab.issue"), tr("tab.ads"), tr("tab.sales"), tr("tab.staff"));
    }

    @Override
    protected Component subtitle() { return view() == null || view().name.isEmpty() ? super.subtitle() : tr("house", view().name); }

    @Override
    protected void beforeTabChange(int from, int to) {
        super.beforeTabChange(from, to);
        which = 0;
        page = 0;
    }

    public void pickStory(int i) { pick(() -> story = view().stories.get(i).id); }

    public void pickComment(int c) { pick(() -> comment = c); }

    public void pickPrice(int i) { pick(() -> which = i); }

    private PressBook.Story chosen(View v) {
        long id = story != 0 ? story : v.headline;
        for (PressBook.Story s : v.stories) if (s.id == id) return s;
        return v.stories.isEmpty() ? null : v.stories.getFirst();
    }

    private int comment(View v) { return comment >= 0 ? comment : v.comment; }

    @Override
    protected void widgets(int tab, View v) {
        if (!v.open) {
            if (v.name.isEmpty() && !v.firms.isEmpty()) main = primary(PW, tr("open"), () -> send(PowerRequest.OPEN_PRESS, at(view().firms, firm).id(), 0, 0, 0));
            return;
        }
        switch (tab) {
            case TAB_ISSUE -> {
                PressBook.Story s = chosen(v);
                if (s != null) main = primary(PW, tr(v.ready ? "print_change" : "print"), () -> send(PowerRequest.PRINT, "", comment(view()), 0, chosen(view()).id));
            }
            case TAB_ADS, TAB_SALES -> {
                amountBox(LX0, 121, 92, 6);
                // Druhá cena na záložke má akciu hneď za prvou (PRICE, SUBSCRIPTION a AD_PRICE, POSTER_PRICE).
                main = primary(PW, Component.empty(), () -> send((tab() == TAB_ADS ? PowerRequest.AD_PRICE : PowerRequest.PRICE) + which, "", 0, 0, amount()));
            }
            default -> {
                if (!v.license) main = primary(PW, tr("license.buy", money(v.licenseFee)), () -> confirmed(() -> send(PowerRequest.LICENSE, "", 0, 0, 0)));
            }
        }
    }

    private long price(View v, int tab, int i) { return tab == TAB_ADS ? i == 0 ? v.adPrice : v.posterPrice : i == 0 ? v.price : v.subscription; }

    @Override
    protected void refresh() {
        View v = view();
        if (main == null || !v.open) return;
        if (tab() == TAB_ADS || tab() == TAB_SALES) {
            main.setMessage(amount() > 0 ? tr("save_price", money(amount())) : tr("enter_price"));
            main.active = amount() > 0 && amount() != price(v, tab(), which) && (tab() == TAB_ADS || amount() <= PressBook.MAX_PRICE);
        } else if (tab() == TAB_STAFF) {
            main.active = v.reachBps >= v.licenseReach && v.firms.getFirst().balance() >= v.licenseFee;
            if (confirm) main.setMessage(tr("license.confirm", money(v.licenseFee)));
        }
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        if (!v.open) {
            fresh(g, v);
            return;
        }
        switch (tab) {
            case TAB_ISSUE -> issue(g, v);
            case TAB_ADS -> ads(g, v);
            case TAB_SALES -> sales(g, v);
            default -> staff(g, v);
        }
    }

    private void fresh(GuiGraphicsExtractor g, View v) {
        if (!v.name.isEmpty()) {
            empty(g, tr("not_yours", v.name));
            return;
        }
        if (v.firms.isEmpty()) empty(g, tr("no_firm"));
        else label(g, tr("which"), LX0, Ui.TOP);
        for (int i = 0; i < Math.min(5, v.firms.size()); i++) {
            Firm f = v.firms.get(i);
            int at = i;
            two(g, 65 + i * 25, f.name(), tr("firm_kind").getString(), money(f.balance()), "", Ui.INK, Ui.INK, i == Math.min(firm, v.firms.size() - 1), () -> pick(() -> firm = at));
        }
        label(g, tr("how"), RX0, Ui.RTOP);
        for (int i = 0, y = 35; i < 4; i++) y += Ui.wrap(g, font, tr("how." + i, percent(v.cityReachBps)), RX0, y, PW, Ui.INK, 4) + 6;
    }

    // ---------------------------------------------------------------- vydanie

    private void issue(GuiGraphicsExtractor g, View v) {
        label(g, tr("headline"), LX0, Ui.TOP);
        PressBook.Story on = chosen(v);
        if (v.stories.isEmpty()) Ui.wrap(g, font, tr("no_story"), LX0, 64, PW, Ui.INK_SOFT, 4);
        int p = pager(g, page, v.stories.size(), ROWS, 137, n -> page = n);
        for (int i = 0; i < ROWS && p * ROWS + i < v.stories.size(); i++) {
            PressBook.Story s = v.stories.get(p * ROWS + i);
            two(g, 64 + i * 24, PowerText.story(s, "title").getString(), PowerText.story(s, "sub").getString(), tr("strength." + s.strength).getString(), "",
                    s.strength == 3 ? Ui.GREEN : s.strength == 2 ? Ui.BRASS_DARK : Ui.INK_SOFT, Ui.INK_SOFT, s == on, () -> pick(() -> story = s.id));
        }
        Ui.rule(g, LX0, LX1, 150);
        label(g, tr("comment"), LX0, 154);
        int c = comment(v);
        check(g, LX0, 166, PW, tr("comment.0"), c == 0, () -> pick(() -> comment = 0));
        if (!v.praise.isEmpty()) check(g, LX0, 178, PW, tr("comment.1", word(v.praise)), c == 1, () -> pick(() -> comment = 1));
        if (!v.criticize.isEmpty()) check(g, LX0, v.praise.isEmpty() ? 178 : 190, PW, tr("comment.2", word(v.criticize)), c == 2, () -> pick(() -> comment = 2));
        Ui.wrap(g, font, tr("comment.marked"), LX0, 205, PW, Ui.INK_SOFT, 2);

        PressBook.Books b = v.books;
        Ui.label(g, font, tr("comes", v.name, v.no, in(v.nextDay - v.day)), RX0, Ui.RTOP, PW, Ui.INK_SOFT);
        if (b.day < 0) {
            big(g, tr("first").getString(), Component.empty(), 33, Ui.INK);
            Ui.wrap(g, font, tr("first.note"), RX0, 58, PW, Ui.INK_SOFT, 5);
        } else {
            big(g, signed(b.profit()), tr("per_issue"), 33, tone(b.profit()));
            right(g, tr("row.sold", b.sold, money(v.price)), money(b.sales), 58, Ui.INK);
            right(g, tr("row.subs", b.subscribers, money(v.subscription)), money(b.subscriptions), 70, Ui.INK);
            right(g, tr("row.ads"), money(b.adverts + b.posters + b.shopAdverts), 82, Ui.INK);
            right(g, tr("row.paper"), minus(b.material), 94, Ui.RED);
            right(g, tr("row.wages"), minus(b.wages), 106, Ui.RED);
        }
        Ui.rule(g, RX0, RX1, 121);
        right(g, tr("reach"), percent(v.reachBps), 126, Ui.INK);
        Ui.bar(g, RX0, 139, PW, 9, v.reachBps / 10_000.0, Ui.GREEN);
        right(g, tr("trust"), percent(v.trustBps / 100 * 100), 153, Ui.INK);
        Ui.wrap(g, font, tr("city", money(v.cityPrice), percent(v.cityReachBps / 100 * 100)), RX0, 168, PW, Ui.INK_SOFT, 3);
    }

    // ---------------------------------------------------------------- inzeráty a predaj

    private void prices(GuiGraphicsExtractor g, View v, int tab, String a, String b) {
        String[] key = {a, b};
        label(g, tr("prices"), LX0, Ui.TOP);
        for (int i = 0; i < 2; i++) {
            int at = i;
            two(g, 64 + i * 24, tr("price." + key[i]).getString(), tr("price." + key[i] + ".sub").getString(), money(price(v, tab, i)), "", Ui.INK, Ui.INK, i == which, () -> pick(() -> which = at));
        }
        label(g, tr("price." + key[which] + ".new"), LX0, 111);
    }

    private void ads(GuiGraphicsExtractor g, View v) {
        PressBook.Books b = v.books;
        prices(g, v, TAB_ADS, "ad", "poster");
        Ui.rule(g, LX0, LX1, 144);
        Ui.wrap(g, font, tr("ads.note"), LX0, 150, PW, Ui.INK_SOFT, 6);
        label(g, tr("ads.last"), RX0, Ui.RTOP);
        big(g, money(b.adverts + b.posters + b.shopAdverts), tr("per_issue"), 33, Ui.INK);
        right(g, tr("ads.sold"), percent(b.adCount * 10_000L / PressBook.AD_SLOTS), 58, b.adCount > 0 ? Ui.INK : Ui.RED);
        right(g, tr("ads.money"), money(b.adverts), 70, Ui.INK);
        int boards = (int) v.places.stream().filter(Place::board).count();
        right(g, tr("posters.sold"), percent(b.posterCount * 10_000L / Math.max(1, boards * PressBook.POSTERS)), 82, b.posterCount > 0 ? Ui.INK : Ui.RED);
        right(g, tr("posters.money"), money(b.posters), 94, Ui.INK);
        right(g, tr("ads.shops"), money(b.shopAdverts), 106, Ui.INK);
        Ui.rule(g, RX0, RX1, 121);
        right(g, tr("ads.seen"), Integer.toString(b.sold + b.subscribers), 126, Ui.INK);
        right(g, tr("trust"), percent(v.trustBps / 100 * 100), 138, Ui.INK);
        String why = b.day < 0 ? "none" : b.adCount == 0 ? "empty" : boards == 0 ? "no_board" : "full";
        Ui.wrap(g, font, tr("ads.why." + why), RX0, 153, PW, Ui.INK_SOFT, 4);
    }

    private void sales(GuiGraphicsExtractor g, View v) {
        PressBook.Books b = v.books;
        prices(g, v, TAB_SALES, "copy", "sub");
        Ui.rule(g, LX0, LX1, 144);
        long stands = v.places.stream().filter(x -> !x.board()).count();
        left(g, tr("stands"), Long.toString(stands), 150, stands > 0 ? Ui.INK : Ui.RED);
        left(g, tr("boards"), Long.toString(v.places.size() - stands), 162, Ui.INK);
        Ui.wrap(g, font, tr("places.note"), LX0, 177, PW, Ui.INK_SOFT, 4);
        label(g, tr("sales.last"), RX0, Ui.RTOP);
        big(g, Integer.toString(b.sold + b.subscribers), tr("sales.copies"), 33, Ui.INK);
        right(g, tr("sales.stand"), Integer.toString(b.sold), 58, Ui.INK);
        right(g, tr("sales.subs"), Integer.toString(b.subscribers), 70, Ui.INK);
        right(g, tr("sales.city"), money(v.cityPrice), 82, Ui.INK);
        Ui.rule(g, RX0, RX1, 97);
        label(g, tr("sales.chart"), RX0, 102);
        if (v.reach.size() > 1) Ui.lineChart(g, v.reach.stream().map(Integer::longValue).toList(), RX0, 114, RX1, 162, Ui.GREEN, false);
        else Ui.wrap(g, font, tr("sales.chart_later"), RX0, 116, PW, Ui.INK_SOFT, 3);
        right(g, tr("reach"), percent(v.reachBps), 170, Ui.INK);
        right(g, tr("reach_city"), percent(v.cityReachBps), 182, Ui.INK_SOFT);
    }

    // ---------------------------------------------------------------- redakcia

    private void trait(GuiGraphicsExtractor g, int y, String key, int bps, String note) {
        left(g, tr(key), percent(bps / 100 * 100), y, Ui.INK);
        Ui.bar(g, LX0, y + 12, PW, 8, bps / 10_000.0, Ui.GREEN);
        Ui.text(g, font, note, LX0, y + 22, PW, Ui.INK_SOFT);
    }

    private void staff(GuiGraphicsExtractor g, View v) {
        trait(g, 54, "quality", v.qualityBps, tr("quality.note", v.editors).getString());
        trait(g, 92, "trust", v.trustBps, tr("trust.note").getString());
        trait(g, 130, "network", v.networkBps, tr("network.note").getString());
        Ui.rule(g, LX0, LX1, 167);
        Ui.wrap(g, font, tr("staff.note"), LX0, 172, PW, Ui.INK_SOFT, 4);
        label(g, tr("license"), RX0, Ui.RTOP);
        Ui.title(g, font, tr(v.license ? "license.has" : "license.none"), RX0, 33, PW, v.license ? Ui.GREEN : Ui.INK);
        Ui.wrap(g, font, tr("license.what"), RX0, 54, PW, Ui.INK, 5);
        Ui.rule(g, RX0, RX1, 113);
        right(g, tr("license.reach", percent(v.licenseReach)), percent(v.reachBps), 118, v.reachBps >= v.licenseReach ? Ui.GREEN : Ui.RED);
        right(g, tr("license.fee"), money(v.licenseFee), 130, Ui.INK);
        right(g, tr("account"), money(v.firms.getFirst().balance()), 142, Ui.INK);
        Ui.wrap(g, font, tr(v.early ? "license.early" : v.license ? "license.no_cote" : "license.later"), RX0, 158, PW, v.early ? Ui.GREEN : Ui.INK_SOFT, 3);
    }
}
