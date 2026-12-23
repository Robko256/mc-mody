package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.finance.HoldingBook;
import sk.realms.economy.menu.FinanceMenu;
import sk.realms.economy.net.FinanceRequest;
import sk.realms.economy.net.FinanceSnapshot.Candidate;
import sk.realms.economy.net.FinanceSnapshot.Daughter;
import sk.realms.economy.net.FinanceSnapshot.Holding;
import sk.realms.economy.net.FinanceSnapshot.View;

/** Holding: Skupina (dcéry a ich vedenie), Peniaze (dividenda hore, vklad dole), Pridať firmu; z trezora za portrétom Presuny. */
public class HoldingScreen extends FinanceScreen {
    public static final int TAB_GROUP = 0, TAB_MONEY = 1, TAB_ADD = 2;
    private static final int SIPHON = 9;
    private int holding, daughter, daughterPage, candidate, candidatePage, method;
    /** Rozpísané vedenie dcéry; uloží sa až tlačidlom. */
    private String editing = "";
    private int level, goal, own;

    public HoldingScreen(FinanceMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "hold"); }

    private boolean safe() { return menu.kind() == FinanceMenu.Kind.PORTRAIT; }

    private int page(int tab) { return safe() ? SIPHON : tab; }

    @Override
    protected Skin skin() { return Skin.HOLDING; }

    @Override
    protected List<Component> tabs() { return safe() ? List.of(tr("tab.siphon")) : List.of(tr("tab.group"), tr("tab.money"), tr("tab.add")); }

    private Holding holding() { return view() == null ? null : at(view().holdings, holding); }

    private Daughter daughter() {
        Holding h = holding();
        return h == null ? null : at(h.daughters(), daughter);
    }

    public void selectDaughter(int i) { pick(() -> daughter = i); }
    public void selectMethod(int i) { pick(() -> method = i); }

    private void load(Daughter d) {
        if (editing.equals(d.id())) return;
        editing = d.id();
        level = d.manager();
        goal = d.goal();
        own = d.own();
    }

    @Override
    public void refreshView() {
        editing = "";
        super.refreshView();
    }

    @Override
    protected void widgets(int tab, View v) {
        Holding h = holding();
        if (h == null) return;
        Daughter d = daughter();
        switch (page(tab)) {
            case TAB_GROUP -> {
                if (d == null) return;
                load(d);
                if (d.manageable()) {
                    for (int i = 0; i < 4; i++) {
                        int n = i;
                        button(RX0 + i % 2 * 90, 59 + i / 2 * 18, 86, 16, tr("goal." + i), goal == i ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> keep(() -> goal = n))
                                .active = level > 0;
                    }
                    main = primary(110, tr("save"), () -> send(FinanceRequest.MANAGE, h.id(), d.id(), level, goal | own << 2, 0));
                    main.active = level != d.manager() || goal != d.goal() || own != d.own();
                }
                second = side(d.manageable() ? 62 : PW, Component.empty(), () -> confirmed(() -> send(FinanceRequest.DETACH, h.id(), d.id(), 0, 0, 0)));
            }
            case TAB_MONEY -> {
                if (d == null) return;
                amountBox(RX0, 86, 86, 9);
                if (!d.npc()) main = primary(86, tr("up"), () -> send(FinanceRequest.MOVE, h.id(), d.id(), 1, 0, amount()));
                second = side(d.npc() ? PW : 86, tr("down"), () -> send(FinanceRequest.MOVE, h.id(), d.id(), 0, 0, amount()));
            }
            case SIPHON -> {
                if (d == null) return;
                amountBox(LX0, 200, 86, 9);
                main = primary(PW, Component.empty(), () -> send(FinanceRequest.SIPHON, h.id(), d.id(), method, 0, amount()));
            }
            default -> {
                Candidate c = at(v.candidates, candidate);
                if (c != null) main = primary(PW, tr("attach"), () -> send(FinanceRequest.ATTACH, h.id(), c.id(), 0, 0, 0));
            }
        }
    }

    @Override
    protected void refresh() {
        Holding h = holding();
        Daughter d = daughter();
        if (h == null) return;
        long n = amount();
        switch (page(tab())) {
            case TAB_GROUP -> {
                if (second != null) second.setMessage(tr(confirm ? "detach_sure" : "detach"));
            }
            case TAB_MONEY -> {
                if (main != null) main.active = n > 0 && n <= d.cash();
                if (second != null) second.active = n > 0 && n <= h.cash();
            }
            case SIPHON -> {
                if (main == null) return;
                main.setMessage(n > 0 ? tr("siphon", money(n)) : tr("siphon_none"));
                main.active = n > 0 && n <= d.max().get(method);
            }
            default -> {
            }
        }
    }

    private static Component name(String name) { return Component.translatable(name); }

    private String share(long shares) { return shares / 10 + " %"; }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        Holding h = holding();
        if (h == null) {
            empty(g, tr("none"));
            return;
        }
        if (page(tab) == TAB_ADD) {
            drawAdd(g, v);
            return;
        }
        if (h.daughters().isEmpty()) {
            empty(g, tr("no_daughter"));
            return;
        }
        switch (page(tab)) {
            case TAB_GROUP -> drawGroup(g, h, daughter());
            case TAB_MONEY -> drawMoney(g, h, daughter());
            default -> drawSiphon(g, v, daughter());
        }
    }

    private void list(GuiGraphicsExtractor g, Holding h, int rows, boolean cash) {
        int page = pager(g, daughterPage, h.daughters().size(), rows, 53 + rows * 26, p -> daughterPage = p);
        for (int i = 0; i < rows && page * rows + i < h.daughters().size(); i++) {
            int at = page * rows + i;
            Daughter d = h.daughters().get(at);
            two(g, 53 + i * 26, name(d.name()).getString(), tr(d.npc() ? "board" : d.manager() > 0 ? "by_manager" : "by_me", share(d.share())).getString(),
                    cash ? money(d.cash()) : signed(d.profit()), (cash ? tr("on_account") : tr(d.cash() <= 0 ? "dry" : d.profit() > 0 ? "well" : d.profit() < 0 ? "loss" : "flat")).getString(),
                    cash ? Ui.INK : tone(d.profit()), cash ? Ui.INK_SOFT : tone(d.cash() <= 0 ? -1 : d.profit()), at == daughter, () -> selectDaughter(at));
        }
    }

    private static final int[] SHIELD = {0xFF223662, 0xFF962824, 0xFF2F6B3A, 0xFF966828, 0xFF5C3870, 0xFF28686F, 0xFF783C22, 0xFF404654};
    private static final int[][] LEAVES = {{0xFFBE9E3A, 0xFFCEAE48, 0xFFAC8A2E}, {0xFF3E7A3A, 0xFF4A8C42, 0xFF589C4C}, {0xFF70462F, 0xFF623C2A, 0xFF7E5036}};

    /** Skupina ako strom z bloku: kmeň je holding, každý konár s erbom jedna dcéra; listy ukazujú, ako sa jej darí. */
    private void tree(GuiGraphicsExtractor g, Holding h) {
        int mid = (LX0 + LX1) / 2, page = Math.floorMod(daughterPage, Math.max(1, (h.daughters().size() + 7) / 8));
        g.fill(LX0, 50, LX1, 169, 0xFFE4E6D2);
        g.fill(LX0, 162, LX1, 169, 0xFFB9C58E);
        for (int y = 52; y < 162; y++) { // zlatý kmeň sa dole rozširuje
            int w = 3 + (y > 146 ? (y - 146) / 3 : 0);
            g.fill(mid - w, y, mid + w, y + 1, y % 5 == 0 ? Ui.BRASS_DARK : Ui.BRASS);
            g.fill(mid - w, y, mid - w + 1, y + 1, Ui.BRASS_LIGHT);
            g.fill(mid + w - 1, y, mid + w, y + 1, Ui.BRASS_DARK);
        }
        leaves(g, mid, 53, 46, LEAVES[1], 5);
        List<Daughter> shown = h.daughters().subList(page * 8, Math.min(h.daughters().size(), page * 8 + 8));
        for (int i = 0; i < shown.size(); i++) {
            Daughter d = shown.get(i);
            int at = page * 8 + i, side = i % 2 == 0 ? -1 : 1, y = 60 + i / 2 * 27, w = 78, x = side < 0 ? LX0 + 1 : LX1 - 1 - w;
            for (int k = 0; k <= 10; k++) { // konár od kmeňa hore k erbu
                int bx = mid + side * (3 + k), by = y + 16 - k;
                g.fill(bx, by, bx + 2, by + 3, k % 3 == 0 ? Ui.BRASS_LIGHT : Ui.BRASS);
            }
            int state = d.cash() <= 0 ? 2 : d.profit() < 0 ? 0 : 1;
            leaves(g, x + (side < 0 ? w - 6 : 6), y + 3, 9, LEAVES[state], at + 3);
            leaves(g, x + w / 2, y, state == 2 ? 10 : 34, LEAVES[state], at + 11);
            leaves(g, x + (side < 0 ? 8 : w - 8), y + 4, state == 2 ? 3 : 10, LEAVES[state], at + 21);
            boolean on = at == daughter;
            int top = y + 3, c = SHIELD[i % 8];
            g.fill(x, top, x + w, top + 22, on ? 0xFFFFE27A : Ui.BRASS_DARK);
            g.fill(x + 1, top + 1, x + w - 1, top + 21, Ui.BRASS);
            g.fill(x + 2, top + 2, x + w - 2, top + 20, c);
            g.fill(x + 2, top + 2, x + w - 2, top + 3, 0x40FFFFFF);
            row(g, x, top, w, 22, false, () -> selectDaughter(at));
            String n = name(d.name()).getString();
            float k = Math.min(1, (w - 9F) / Ui.width(font, n, Ui.BOLD)); // dlhé meno sa zmenší, neskráti
            g.pose().pushMatrix();
            g.pose().translate(x + 5, top + 2 + (1 - k) * 5);
            g.pose().scale(k, k);
            Ui.bold(g, font, Component.literal(n), 0, 0, 400, 0xFFFFF4DC);
            g.pose().popMatrix();
            Ui.text(g, font, d.cash() <= 0 ? tr("dry") : Component.literal(signed(d.profit())), x + 5, top + 11, w - 8, state == 1 ? 0xFFBDE8A8 : 0xFFFFB8A0);
        }
        if (h.daughters().size() > 8) {
            row(g, mid - 22, 158, 44, 12, false, () -> daughterPage++);
            Ui.text(g, font, common("more"), mid - 16, 159, 40, Ui.STAMP);
        }
    }

    /** Chumáč lístia; tvar závisí len od semena, takže sa nehýbe. */
    private static void leaves(GuiGraphicsExtractor g, int x, int y, int n, int[] colors, int seed) {
        java.util.Random r = new java.util.Random(seed);
        int spread = n > 15 ? 30 : 12;
        for (int i = 0; i < n; i++) {
            int a = x + (int) (r.nextGaussian() * spread * 0.45), b = y + (int) (r.nextGaussian() * 3.2), s = 4 + r.nextInt(4);
            a = Math.max(LX0 + 1, Math.min(LX1 - s - 1, a));
            b = Math.max(51, b);
            g.fill(a, b, a + s, b + s, colors[i % 3]);
            g.fill(a, b, a + s, b + 1, 0x30FFFFFF);
        }
    }

    private void drawGroup(GuiGraphicsExtractor g, Holding h, Daughter d) {
        tree(g, h);
        Ui.rule(g, LX0, LX1, 171);
        long profit = h.daughters().stream().mapToLong(Daughter::profit).sum();
        left(g, tr("group_profit"), signed(profit), 176, tone(profit));
        left(g, tr("group_cash"), money(h.cash() + h.daughters().stream().mapToLong(Daughter::cash).sum()), 188, Ui.INK);
        left(g, tr("group_debt"), money(h.debt()), 200, h.debt() > 0 ? Ui.RED : Ui.INK);
        label(g, tr("lead"), RX0, Ui.RTOP);
        Ui.title(g, font, name(d.name()), RX0, 32, PW, Ui.INK);
        if (!d.manageable()) {
            right(g, tr("my_share"), share(d.share()), 54, Ui.INK);
            right(g, tr("workers"), Integer.toString(d.workers()), 66, Ui.INK);
            right(g, tr("last_dividend"), money(d.dividend()), 78, Ui.INK);
            Ui.wrap(g, font, tr(d.npc() ? "own_board" : "licensed"), RX0, 96, PW, Ui.INK_SOFT, 6);
            return;
        }
        label(g, tr("goal"), RX0, 48);
        label(g, tr("manager"), RX0, 98);
        for (int i = 0; i <= 5; i++) {
            int n = i, w = i == 0 ? 30 : 15, x = i == 0 ? RX0 : RX0 + 16 + i * 17;
            row(g, x, 109, w, 14, false, () -> keep(() -> level = n));
            g.fill(x, 109, x + w, 123, Ui.INK_SOFT);
            g.fill(x + 1, 110, x + w - 1, 122, level == i || i > 0 && i < level ? Ui.BRASS : Ui.PAPER_HI);
            Ui.bold(g, font, i == 0 ? tr("me") : Component.literal("" + i), x + (i == 0 ? 6 : 5), 111, w - 6, Ui.INK);
        }
        Ui.boldRight(g, font, level == 0 ? money(0) : money(sk.realms.economy.core.PriceLevel.live(HoldingBook.SALARY[level - 1])), RX1, 106, Ui.INK);
        Ui.textRight(g, font, tr("weekly").getString(), RX1, 117, Ui.INK_SOFT);
        if (level == 0) {
            Ui.wrap(g, font, tr("me_hint"), RX0, 132, PW, Ui.INK_SOFT, 4);
        } else {
            label(g, tr("own"), RX0, 130);
            String[] flags = {"sale", "people", "dividends", "loans"};
            for (int i = 0; i < 4; i++) {
                int bit = 1 << i;
                check(g, RX0 + i % 2 * 90, 141 + i / 2 * 12, 86, tr("own." + flags[i]), (own & bit) != 0, () -> keep(() -> own ^= bit));
            }
            Ui.wrap(g, font, tr("goal_hint." + goal), RX0, 165, PW, Ui.INK_SOFT, 2);
        }
        if (!d.note().isEmpty()) Ui.text(g, font, tr("note." + d.note()), RX0, 188, PW, Ui.STAMP);
    }

    private void drawMoney(GuiGraphicsExtractor g, Holding h, Daughter d) {
        list(g, h, 5, true);
        left(g, tr("holding_cash"), money(h.cash()), 200, Ui.INK);
        label(g, tr("move"), RX0, Ui.RTOP);
        Ui.title(g, font, name(d.name()), RX0, 33, PW, Ui.INK);
        right(g, tr("on_account"), money(d.cash()), 52, Ui.INK);
        label(g, common("amount"), RX0, 74);
        Ui.wrap(g, font, tr(d.npc() ? "money_npc" : d.share() < 1000 ? "money_shared" : "money_hint"), RX0, 112, PW, Ui.INK_SOFT, 6);
    }

    private void drawAdd(GuiGraphicsExtractor g, View v) {
        label(g, tr("candidates"), LX0, Ui.TOP);
        if (v.candidates.isEmpty()) Ui.wrap(g, font, tr("no_candidate"), LX0, 65, PW, Ui.INK_SOFT, 5);
        int page = pager(g, candidatePage, v.candidates.size(), 10, 188, p -> candidatePage = p);
        for (int i = 0; i < 10 && page * 10 + i < v.candidates.size(); i++) {
            int at = page * 10 + i;
            Candidate c = v.candidates.get(at);
            one(g, 65 + i * 12, name(c.name()).getString(), share(c.share()), Ui.INK, at == candidate, () -> pick(() -> candidate = at));
        }
        label(g, tr("to"), RX0, Ui.RTOP);
        for (int i = 0; i < Math.min(4, v.holdings.size()); i++) {
            int at = i;
            Holding h = v.holdings.get(i);
            row(g, RX0 - 2, 33 + i * 12, PW + 4, 12, i == holding, () -> pick(() -> {
                holding = at;
                daughter = 0;
            }));
            right(g, Component.literal(h.name()), tr("firms", h.daughters().size()).getString(), 34 + i * 12, Ui.INK);
        }
        Ui.wrap(g, font, tr("add_hint"), RX0, 90, PW, Ui.INK_SOFT, 9);
    }

    private void drawSiphon(GuiGraphicsExtractor g, View v, Daughter d) {
        Holding h = holding();
        label(g, tr("from"), LX0, Ui.TOP);
        row(g, LX0 - 2, 63, PW + 4, 24, true, () -> selectDaughter((daughter + 1) % h.daughters().size()));
        Ui.bold(g, font, name(d.name()), LX0, 64, 110, Ui.INK);
        Ui.boldRight(g, font, money(d.cash()), LX1, 64, Ui.INK);
        Ui.text(g, font, h.daughters().size() > 1 ? tr("next_daughter", daughter + 1, h.daughters().size()) : tr("on_account"), LX0, 75, PW, Ui.STAMP);
        label(g, tr("way"), LX0, 94);
        for (int i = 0; i < 3; i++) {
            int n = i;
            row(g, LX0 - 2, 104 + i * 26, PW + 4, 25, i == method, () -> selectMethod(n));
            Ui.bold(g, font, tr("way." + i), LX0, 105 + i * 26, PW, Ui.INK);
            Ui.text(g, font, tr("way_hint." + i), LX0, 116 + i * 26, PW, Ui.INK_SOFT);
        }
        label(g, tr("max", money(d.max().get(method))), LX0, 189);
        long n = Math.min(amount(), d.max().get(method));
        int add = !d.outsiders() || n <= 0 ? 0 : (int) Math.min(100, Math.max(1, n * HoldingBook.SIPHON_WEIGHT[method] / Math.max(1, d.cash())));
        int after = Math.min(100, d.suspicion() + add);
        label(g, tr("arrives"), RX0, Ui.RTOP);
        big(g, money(n), tr("whole"), 33, Ui.INK);
        right(g, tr("as_dividend"), money(d.npc() ? 0 : n * d.share() / 1000), 58, Ui.INK);
        right(g, tr("others_lose"), money(n - n * d.share() / 1000), 70, d.share() < 1000 ? Ui.RED : Ui.INK);
        Ui.rule(g, RX0, RX1, 85);
        label(g, tr("suspicion"), RX0, 90);
        Ui.bar(g, RX0, 101, PW, 10, after / 100.0, Ui.RED);
        // Zo servera chodí šanca pre dnešné podozrenie; po presune rastie rovnakým pomerom.
        long chance = d.suspicion() > 0 ? (long) after * d.chance() / d.suspicion() : after * 35L / 100;
        right(g, tr("chance"), Math.min(95, chance) + " %", 117, Ui.RED);
        long back = d.siphoned() + (d.outsiders() ? n : 0);
        right(g, tr("give_back"), money(back), 129, Ui.INK);
        right(g, tr("fine"), money(back * v.finePct / 100), 141, Ui.RED);
        Ui.wrap(g, font, tr(d.outsiders() ? "risk" : "legal"), RX0, 156, PW, Ui.INK_SOFT, 4);
    }
}
