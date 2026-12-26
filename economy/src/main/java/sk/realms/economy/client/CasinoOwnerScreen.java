package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.casino.CasinoBook;
import sk.realms.economy.casino.CasinoState;
import sk.realms.economy.casino.CasinoState.Evening;
import sk.realms.economy.casino.CasinoState.Game;
import sk.realms.economy.casino.CasinoState.Guest;
import sk.realms.economy.casino.CasinoState.Pledge;
import sk.realms.economy.casino.CasinoState.Room;
import sk.realms.economy.casino.CasinoState.Section;
import sk.realms.economy.casino.CasinoState.Trade;
import sk.realms.economy.casino.Plain;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.client.ui.UiSlider;
import sk.realms.economy.menu.CasinoMenu;
import sk.realms.economy.net.CasinoRequest;
import sk.realms.economy.net.CasinoSnapshot.View;
import sk.realms.economy.world.CasinoService;

/** Kancelária zakladateľa: prehľad, výhry, sekcie, podnikanie, hostia a Dare. Jazdec hneď ukazuje, čo číslo spraví; platí až po uložení. */
final class CasinoOwnerScreen extends CasinoScreen {
    private static final int OVERVIEW = 0, RETURNS = 1, SECTIONS = 2, TRADES = 3, GUESTS = 4;
    private static final int ROWS = 5;
    private int row, page;
    /** Rozrobené čísla jazdcov; −1 = zatiaľ nepohnuté. */
    private long one = -1, two = -1;
    private boolean homes, arrived;

    CasinoOwnerScreen(CasinoMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    static void menu() {
        HubPages.section("casino", "realms_economy.casino.name", HubPages.icon("crown"), Skin.CASINO, 4);
        HubPages.window(CasinoService.HUB, "casino", HubPages.icon("crown"))
                .tab("realms_economy.casino.tab.overview", HubPages.icon("stats")).tab("realms_economy.casino.tab.returns", HubPages.icon("coins"))
                .tab("realms_economy.casino.tab.sections", HubPages.icon("key")).tab("realms_economy.casino.tab.trades", HubPages.icon("tag"))
                .tab("realms_economy.casino.tab.guests", HubPages.icon("people")).tab("realms_economy.casino.tab.dare", HubPages.icon("star"));
    }

    @Override
    protected List<Component> tabs() {
        List<Component> out = new ArrayList<>();
        for (String t : List.of("overview", "returns", "sections", "trades", "guests", "dare")) out.add(tr("tab." + t));
        return out;
    }

    @Override protected Component subtitle() { return tr("owner.name"); }

    @Override
    protected List<Chip> chips() {
        if (!loaded() || view().state == null || !view().founded) return super.chips();
        return List.of(new Chip(tr("till.chip", money(view().till)), view().till < view().biggest ? Ui.RED : Ui.HEADER_TEXT));
    }

    @Override
    protected void beforeTabChange(int from, int to) {
        super.beforeTabChange(from, to);
        clear();
        row = page = 0;
    }

    private void clear() { one = two = -1; }

    @Override
    public void refreshView() {
        clear();
        typed = "";
        super.refreshView();
        // Klik na Dareho otvorí okno rovno na jeho stránke.
        if (!arrived && loaded()) {
            arrived = true;
            if (view().founded && view().section == Section.ALL_IN.ordinal()) selectTab(5);
        }
    }

    private void choose(int i) {
        clear();
        pick(() -> row = i);
    }

    private void set(String key, int a, long v) { send(CasinoRequest.SET, key, a, v); }

    private void slider(int y, String name, long min, long max, long step, long now, java.util.function.IntSupplier color, LongConsumer moved) {
        addRenderableWidget(new UiSlider(gx(RX0), gy(y), PW, tr(name), min, max, step, now, color, moved));
    }

    private static Evening last(CasinoState s) { return s.evenings.isEmpty() ? new Evening() : s.evenings.getLast(); }

    private List<Guest> guests(CasinoState s) { return new ArrayList<>(s.guests.values()); }

    private Guest guest(CasinoState s) { return at(guests(s), page * ROWS + row); }

    private static List<Pledge> homes(CasinoState s) { return s.pledges.stream().filter(p -> p.kind == Pledge.HOME).toList(); }

    // ================================================================ tlačidlá

    @Override
    protected void widgets(int tab, View v) {
        CasinoState s = v.state;
        if (s == null) return;
        if (!v.founded) {
            if (!v.building) main = primary(PW, tr("build.go"), () -> send(CasinoRequest.PLAN, "", 0, 0));
            return;
        }
        switch (tab) {
            case OVERVIEW -> {
                amountBox(RX0, 178, 74, 10);
                box.setHint(Ui.hint(advised(v) > 0 ? Component.literal(money(advised(v))) : tr("sum")));
                main = primary(86, tr("fill"), () -> send(CasinoRequest.FILL, "", 0, amount() > 0 ? amount() : advised(v)));
                for (int i = 0; i < CasinoState.STYLES.length; i++) {
                    int n = i;
                    button(RX0 + i * 59, 150, 57, 16, tr("style." + i), s.style() == i ? UiButton.Kind.CHOSEN : UiButton.Kind.SECONDARY, () -> set("style", n, 1)).skin(skin());
                }
                second = button(RX0 + 90, Ui.ACTION_Y, 86, Ui.ACTION_H, tr("draw"), UiButton.Kind.SECONDARY, () -> send(CasinoRequest.DRAW, "", 0, amount()));
            }
            case RETURNS -> {
                if (row < 4) {
                    boolean poker = row == Game.POKER.ordinal();
                    if (one < 0) one = s.returns[row];
                    slider(56, "game." + Game.values()[row].name().toLowerCase(java.util.Locale.ROOT), poker ? 0 : 5_000, poker ? 2_000 : 10_500, poker ? 50 : 50, one, () -> warn() ? Ui.RED : GOLD, x -> one = x);
                    ownPercent(RX1 - 56, 176, x -> set("returns", row, x));
                    main = primary(PW, tr("save"), () -> set("returns", row, one));
                } else {
                    if (one < 0) one = s.potCut;
                    slider(58, "pot.cut", 0, 2_000, 50, one, () -> GOLD, x -> one = x);
                    amountBox(RX0 + 100, 128, 76, 10);
                    box.setHint(Ui.hint(Component.literal(money(s.potGoal))));
                    button(RX0, 158, 86, 16, tr("pot.random"), s.potFor.isEmpty() ? UiButton.Kind.CHOSEN : UiButton.Kind.SECONDARY, () -> set("pot_for", 0, 0)).skin(skin());
                    Guest next = heir(s);
                    if (next != null) button(RX0 + 90, 158, 86, 16, tr("pot.mine"), s.potFor.isEmpty() ? UiButton.Kind.SECONDARY : UiButton.Kind.CHOSEN, () -> set("pot_for:" + next.id, 0, 0)).skin(skin());
                    main = primary(PW, tr("save"), () -> {
                        if (one != s.potCut) set("pot_cut", 0, one);
                        if (amount() > 0) set("pot_goal", 0, amount());
                    });
                }
            }
            case SECTIONS -> {
                Room r = s.rooms[row];
                if (row != Section.ALL_IN.ordinal()) for (int i = 0; i < 3; i++) {
                    int w = i;
                    button(RX0 + i * 59, 104, 57, 16, tr("who." + i), r.who == i ? UiButton.Kind.CHOSEN : UiButton.Kind.SECONDARY, () -> set("who", row, w)).skin(skin());
                }
                amountBox(RX0, 146, 62, 9);
                box.setHint(Ui.hint(tr("sum")));
                button(RX0 + 66, 146, 35, 16, tr("min"), UiButton.Kind.SECONDARY, () -> value("min"));
                button(RX0 + 103, 146, 35, 16, tr("max"), UiButton.Kind.SECONDARY, () -> value("max"));
                if (r.who == Room.RICH) button(RX0 + 140, 146, 36, 16, tr("wealth.set"), UiButton.Kind.SECONDARY, () -> value("wealth"));
                if (r.open) button(RX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr("section.close"), UiButton.Kind.SECONDARY, () -> set("open", row, 0));
                else main = primary(PW, tr("section.open"), () -> set("open", row, 1));
            }
            case TRADES -> trades(s);
            case GUESTS -> {
                if (homes) {
                    Pledge p = at(homes(s), row);
                    if (p != null && p.kept) main = primary(PW, tr("home.sell", money(p.value)), () -> send(CasinoRequest.SELL, Long.toString(p.id), 0, 0));
                } else {
                    Guest x = guest(s);
                    if (x != null) {
                        if (x.debt == 0 && s.on(Trade.LOANS)) {
                            amountBox(RX0, 160, 74, 9);
                            box.setHint(Ui.hint(Component.literal(money(s.loanMax))));
                            button(RX0 + 78, 160, 98, 16, tr("lend"), UiButton.Kind.SECONDARY, () -> send(CasinoRequest.LEND, x.id, 0, amount() > 0 ? amount() : s.loanMax));
                        }
                        button(RX0, 180, PW, 16, tr(x.banned ? "unban" : "ban"), UiButton.Kind.DANGER, () -> send(CasinoRequest.BAN, x.id, 0, 0));
                        main = primary(PW, tr(x.invited ? "uninvite" : "invite"), () -> send(CasinoRequest.INVITE, x.id, 0, 0));
                    }
                }
                button(LX0, Ui.ACTION_Y, 86, Ui.ACTION_H, tr("guests.people"), homes ? UiButton.Kind.SECONDARY : UiButton.Kind.CHOSEN, () -> pick(() -> { homes = false; row = page = 0; })).skin(skin());
                button(LX0 + 90, Ui.ACTION_Y, 86, Ui.ACTION_H, tr("guests.homes", homes(s).size()), homes ? UiButton.Kind.CHOSEN : UiButton.Kind.SECONDARY, () -> pick(() -> { homes = true; row = page = 0; })).skin(skin());
            }
            default -> {
                if (one < 0) one = s.dareStakes;
                if (two < 0) two = s.dareBonus;
                slider(54, "dare.stakes", 1, 20, 1, one, () -> GOLD, x -> one = x);
                slider(104, "dare.bonus", 0, 500, 10, two, () -> two > 260 ? Ui.RED : GOLD, x -> two = x);
                if (s.dare != CasinoState.NOWHERE) main = primary(PW, tr("save"), () -> {
                    if (one != s.dareStakes) set("dare_stakes", 0, one);
                    if (two != s.dareBonus) set("dare_bonus", 0, two);
                });
                boolean here = s.dare(), none = s.dare == CasinoState.NOWHERE;
                button(LX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr(none ? "dare.make" : here ? "dare.call" : "dare.home"), none ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY,
                        () -> send(CasinoRequest.DARE, "", 0, here ? CasinoState.WITH : CasinoState.HOME));
            }
        }
    }

    private void value(String key) { if (amount() > 0) set(key, row, amount()); }

    /** Kto dostane hlavnú výhru, keď ju zakladateľ určí: vybraný, inak najvernejší hosť. */
    private static Guest heir(CasinoState s) {
        Guest now = s.guests.get(s.potFor);
        return now != null ? now : s.guests.values().stream().filter(x -> !x.player).max(java.util.Comparator.comparingInt((Guest x) -> x.will)).orElse(null);
    }

    private void trades(CasinoState s) {
        Trade t = Trade.values()[row];
        boolean on = s.on(t);
        switch (t) {
            case LOANS -> {
                if (one < 0) one = s.loanBps;
                slider(54, "loan.rate", 0, 5_000, 100, one, () -> one > 3_000 ? Ui.RED : GOLD, x -> one = x);
                amountBox(RX0 + 100, 116, 76, 10);
                box.setHint(Ui.hint(Component.literal(money(s.loanMax))));
                button(RX0, 158, 86, 16, tr("loan.bailiff"), s.takeProperty ? UiButton.Kind.SECONDARY : UiButton.Kind.CHOSEN, () -> set("take", 0, 0)).skin(skin());
                button(RX0 + 90, 158, 86, 16, tr("loan.take"), s.takeProperty ? UiButton.Kind.CHOSEN : UiButton.Kind.SECONDARY, () -> set("take", 0, 1)).skin(skin());
            }
            case PROPERTY -> {
                if (one < 0) one = s.pledgeBps;
                if (two < 0) two = s.pledgeDays;
                slider(54, "pledge.rate", 2_000, 12_000, 500, one, () -> one > 10_000 ? Ui.RED : GOLD, x -> one = x);
                slider(130, "pledge.days", 1, 28, 1, two, () -> GOLD, x -> two = x);
            }
            case BAR, MEMBERSHIP, ROOMS -> {
                amountBox(RX0, 62, 86, 9);
                box.setHint(Ui.hint(tr("sum")));
            }
            default -> { }
        }
        if (!on) {
            main = primary(PW, tr("trade.on"), () -> set("trade", row, 1));
            return;
        }
        side(86, tr("trade.off"), () -> set("trade", row, 0));
        if (t != Trade.SECRETS) main = primary(86, tr("save"), () -> {
            switch (t) {
                case LOANS -> {
                    if (one != s.loanBps) set("loan_bps", 0, one);
                    if (amount() > 0) set("loan_max", 0, amount());
                }
                case PROPERTY -> {
                    if (one != s.pledgeBps) set("pledge_bps", 0, one);
                    if (two != s.pledgeDays) set("pledge_days", 0, two);
                }
                default -> { if (amount() > 0) set(t == Trade.BAR ? "bar" : t == Trade.ROOMS ? "room_price" : "membership", 0, amount()); }
            }
        });
    }

    private boolean warn() { return row < 4 && Plain.back(Game.values()[row], (int) one).warn(); }

    @Override
    protected void refresh() {
        if (tab() == OVERVIEW && main != null && second != null) {
            main.active = amount() > 0 || advised(view()) > 0;
            second.active = amount() > 0;
        }
    }

    // ================================================================ kreslenie

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        CasinoState s = v.state;
        if (s == null) return;
        if (!v.founded) {
            Ui.wrap(g, font, tr(v.building ? "build.now" : "build.text"), LX0, Ui.TOP, PW, Ui.INK, 12);
            label(g, tr("build.price"), RX0, Ui.RTOP);
            Ui.big(g, font, money(v.price), RX0, 34, PW, GOLD);
            Ui.wrap(g, font, tr("build.how"), RX0, 62, PW, Ui.INK_SOFT, 8);
            return;
        }
        switch (tab) {
            case OVERVIEW -> overview(g, v, s);
            case RETURNS -> returns(g, s);
            case SECTIONS -> sections(g, v, s);
            case TRADES -> tradePage(g, s);
            case GUESTS -> guestPage(g, v, s);
            default -> dare(g, v, s);
        }
    }

    /** Koľko do kasy chýba, aby pokryla dve najväčšie výhry; viac, ako máš na účte, hra neponúkne. */
    private static long advised(View v) { return Math.max(0, Math.min(v.balance, v.biggest * 2 - v.till)); }

    private void overview(GuiGraphicsExtractor g, View v, CasinoState s) {
        Evening e = last(s);
        label(g, tr("earned"), LX0, 52);
        Ui.big(g, font, signed(e.profit), LX0, 62, PW, e.profit < 0 ? Ui.RED : e.profit > 0 ? GOLD : Ui.INK);
        int y = 83;
        for (Game x : Game.values()) {
            line(g, Component.translatable(x.key()), e.games[x.ordinal()], y);
            y += 11;
        }
        for (Object[] x : new Object[][] {{"in.bar", e.bar + e.rooms}, {"in.members", e.members}, {"in.debts", e.interest + e.rent}}) {
            line(g, tr((String) x[0]), (long) x[1], y);
            y += 11;
        }
        Ui.rule(g, LX0, LX1, y + 1);
        line(g, tr("out.wages", CasinoBook.STAFF), -e.wages, y + 6);
        line(g, tr("out.tax"), -e.tax, y + 17);
        if (!e.why.isEmpty()) Ui.wrap(g, font, tr("why", tr("why." + e.why)), LX0, y + 32, PW, GOLD, 2);
        else Ui.wrap(g, font, tr("why.first"), LX0, y + 32, PW, Ui.INK_SOFT, 2);
        label(g, tr("till"), RX0, Ui.RTOP);
        Ui.big(g, font, money(v.till), RX0, 34, PW, v.till < v.biggest ? Ui.RED : Ui.INK);
        say(g, Plain.cover(v.till, v.biggest), RX0, 55, PW);
        List<Evening> week = s.evenings.subList(Math.max(0, s.evenings.size() - 7), s.evenings.size());
        label(g, tr("week", signed(week.stream().mapToLong(x -> x.profit).sum())), RX0, 90);
        long top = Math.max(1, week.stream().mapToLong(x -> Math.abs(x.profit)).max().orElse(1));
        for (int i = 0; i < week.size(); i++) {
            long p = week.get(i).profit;
            int h = (int) Math.max(1, Math.round(Math.abs(p) * (p < 0 ? 8.0 : 20.0) / top)), x = RX0 + i * 25;
            g.fill(x, p >= 0 ? 123 - h : 124, x + 21, p >= 0 ? 123 : 124 + h, p < 0 ? Ui.RED : week.get(i).dare ? 0xFFAE8CF0 : GOLD);
        }
        g.fill(RX0, 123, RX1, 124, Ui.RULE);
        label(g, tr("style"), RX0, 139);
    }

    private void line(GuiGraphicsExtractor g, Component name, long v, int y) { left(g, name, signed(v), y, v > 0 ? GOLD : v < 0 ? Ui.RED : Ui.INK_SOFT); }

    private void returns(GuiGraphicsExtractor g, CasinoState s) {
        for (int i = 0; i < 4; i++) {
            int at = i;
            Game x = Game.values()[i];
            boolean poker = x == Game.POKER;
            two(g, Ui.TOP + i * 27, Component.translatable(x.key()).getString(), percent(s.returns[i]), tr(poker ? "returns.rake" : "returns.of", money(poker ? s.returns[i] / 100 : s.returns[i] / 10)).getString(), "", GOLD, Ui.INK_SOFT, i == row, () -> choose(at));
        }
        two(g, Ui.TOP + 4 * 27, tr("pot").getString(), money(s.potGoal), tr("pot.now", money(view().pot)).getString(), "", GOLD, Ui.INK_SOFT, row == 4, () -> choose(4));
        Evening e = last(s);
        if (row < 4) {
            Game x = Game.values()[row];
            label(g, tr(x == Game.POKER ? "returns.take" : "returns.give", Component.translatable(x.key())), RX0, Ui.RTOP);
            Ui.big(g, font, percent(one < 0 ? s.returns[row] : one), RX0, 34, PW, warn() ? Ui.RED : GOLD);
            int y = 74;
            if (x == Game.SLOTS) {
                for (Object[] m : new Object[][] {{"mark.lottery", Plain.LOTTERY}, {"mark.vegas", Plain.VEGAS}}) mark(g, tr((String) m[0]), RX0 + (int) (UiSlider.at((int) m[1], 5_000, 10_500) * PW), 70);
                y = 84;
            }
            y = say(g, Plain.back(x, (int) one), RX0, y + 2, PW) + 6;
            if (x != Game.POKER) {
                int people = Plain.people((int) one);
                kv(g, tr("people"), tr("people." + people).getString(), RX0, RX1, y, people <= 1 ? Ui.RED : people == 4 ? GOLD : Ui.INK);
                y += 13;
            }
            kv(g, tr("returns.last"), signed(e.games[row]), RX0, RX1, y, e.games[row] < 0 ? Ui.RED : Ui.INK);
            Ui.text(g, font, tr("returns.own"), RX0, 180, 110, Ui.INK_SOFT);
        } else {
            label(g, tr("pot.cut"), RX0, Ui.RTOP);
            Ui.big(g, font, percent(one < 0 ? s.potCut : one), RX0, 34, PW, GOLD);
            long daily = s.potCut <= 0 ? 0 : e.pot * Math.max(0, one) / s.potCut;
            say(g, Plain.pot((int) Math.max(0, one), amount() > 0 ? amount() : s.potGoal, daily), RX0, 76, PW);
            Ui.text(g, font, tr("pot.goal"), RX0, 132, 96, Ui.INK_SOFT);
            label(g, tr("pot.who"), RX0, 148);
            Guest next = heir(s);
            if (next != null) Ui.text(g, font, s.potFor.isEmpty() ? tr("pot.offer", who(next.name)) : tr("pot.gets", who(next.name)), RX0, 179, PW, s.potFor.isEmpty() ? Ui.INK_SOFT : GOLD);
        }
    }

    private void mark(GuiGraphicsExtractor g, Component text, int x, int y) {
        g.fill(x, y - 3, x + 1, y, Ui.INK_SOFT);
        int w = Ui.width(font, text.getString(), Ui.LABEL);
        Ui.label(g, font, text, Math.max(RX0, Math.min(RX1 - w, x - w / 2)), y + 1, PW, Ui.INK_SOFT);
    }

    private void sections(GuiGraphicsExtractor g, View v, CasinoState s) {
        boolean dare = s.dare();
        for (int i = 0; i < 4; i++) {
            int at = i;
            Room r = s.rooms[i];
            boolean locked = i == 3 && !dare;
            String state = locked ? tr("section.locked").getString() : !r.open ? tr("section.shut").getString() : tr("guests.n", r.guests).getString();
            two(g, Ui.TOP + i * 27, Component.translatable(Section.values()[i].key()).getString(), state, i == 3 ? tr("section.dare").getString() : money(r.min) + " – " + money(s.max(Section.values()[i], v.day)), tr("who." + r.who).getString(),
                    locked || !r.open ? Ui.INK_DISABLED : GOLD, Ui.INK_SOFT, i == row, () -> choose(at));
        }
        Room r = s.rooms[row];
        label(g, tr("chosen"), RX0, Ui.RTOP);
        Ui.title(g, font, Component.translatable(Section.values()[row].key()), RX0, 34, PW, Ui.INK);
        kv(g, tr("section.stake"), money(r.min) + " – " + money(r.max), RX0, RX1, 54, Ui.INK);
        kv(g, tr("section.wealth"), r.who == Room.RICH ? money(r.wealth) : "–", RX0, RX1, 66, Ui.INK);
        kv(g, tr("section.earned"), signed(r.earned), RX0, RX1, 78, r.earned < 0 ? Ui.RED : GOLD);
        if (row != 3) label(g, tr("section.who"), RX0, 93);
        else Ui.wrap(g, font, tr("section.all"), RX0, 96, PW, Ui.INK_SOFT, 3);
        label(g, tr("section.set"), RX0, 134);
        Ui.wrap(g, font, tr("section.text." + r.who), RX0, 168, PW, Ui.INK_SOFT, 2);
    }

    private void tradePage(GuiGraphicsExtractor g, CasinoState s) {
        for (int i = 0; i < Trade.values().length; i++) {
            int at = i;
            boolean on = s.trades[i];
            row(g, LX0 - 2, Ui.TOP - 1 + i * 22, PW + 4, 20, i == row, () -> choose(at));
            Ui.bold(g, font, Component.translatable(Trade.values()[i].key()), LX0 + 2, Ui.TOP + 5 + i * 22, 130, on ? Ui.INK : Ui.INK_DISABLED);
            Ui.textRight(g, font, tr(on ? "on" : "off").getString(), LX1 - 2, Ui.TOP + 5 + i * 22, on ? GOLD : Ui.INK_DISABLED);
        }
        Trade t = Trade.values()[row];
        String k = t.name().toLowerCase(java.util.Locale.ROOT);
        switch (t) {
            case LOANS -> {
                label(g, tr("loan.rate"), RX0, Ui.RTOP);
                Ui.big(g, font, percent(Math.max(0, one)), RX0, 34, PW, one > 3_000 ? Ui.RED : GOLD);
                say(g, Plain.loan((int) Math.max(0, one), amount() > 0 ? amount() : s.loanMax), RX0, 74, PW);
                Ui.text(g, font, tr("loan.max"), RX0, 120, 96, Ui.INK_SOFT);
                long out = s.guests.values().stream().mapToLong(x -> x.debt).sum();
                kv(g, tr("loan.out"), money(out), RX0, RX1, 136, Ui.INK);
                label(g, tr("loan.fail"), RX0, 148);
                Ui.text(g, font, tr(s.takeProperty ? "loan.take.text" : "loan.bailiff.text"), RX0, 179, PW, Ui.INK_SOFT);
            }
            case PROPERTY -> {
                label(g, tr("pledge.rate"), RX0, Ui.RTOP);
                Ui.big(g, font, percent(Math.max(0, one)), RX0, 34, PW, one > 10_000 ? Ui.RED : GOLD);
                say(g, Plain.pledge((int) Math.max(0, one)), RX0, 74, PW);
                kv(g, tr("pledge.days"), days(Math.max(1, two)), RX0, RX1, 120, Ui.INK);
                Ui.wrap(g, font, tr("trade.property.text"), RX0, 152, PW, Ui.INK_SOFT, 4);
            }
            case BAR, MEMBERSHIP, ROOMS -> {
                label(g, tr("price." + k), RX0, Ui.RTOP);
                Ui.big(g, font, money(t == Trade.BAR ? s.barPrice : t == Trade.ROOMS ? s.roomPrice : s.membership), RX0, 34, PW, GOLD);
                Ui.wrap(g, font, tr("trade." + k + ".text"), RX0, 90, PW, Ui.INK_SOFT, 6);
            }
            default -> {
                label(g, tr("chosen"), RX0, Ui.RTOP);
                Ui.title(g, font, Component.translatable(t.key()), RX0, 34, PW, Ui.INK);
                Ui.wrap(g, font, tr("trade.secrets.text"), RX0, 56, PW, Ui.INK_SOFT, 7);
                kv(g, tr("secrets.have"), Long.toString(s.guests.values().stream().filter(x -> x.secret).count()), RX0, RX1, 140, GOLD);
            }
        }
    }

    private void guestPage(GuiGraphicsExtractor g, View v, CasinoState s) {
        if (homes) {
            List<Pledge> all = homes(s);
            if (all.isEmpty()) {
                empty(g, tr("homes.none"));
                return;
            }
            for (int i = 0; i < Math.min(ROWS, all.size()); i++) {
                int at = i;
                Pledge p = all.get(i);
                two(g, Ui.TOP + i * 27, tr("home.of", who(p.ownerName)).getString(), money(p.value), p.kept ? tr("home.kept").getString() : tr("held").getString(), p.kept ? "" : in(p.until - v.day), GOLD, Ui.INK_SOFT, i == row, () -> choose(at));
            }
            Pledge p = at(all, row);
            label(g, tr("chosen"), RX0, Ui.RTOP);
            Ui.title(g, font, tr("home.of", who(p.ownerName)), RX0, 34, PW, Ui.INK);
            kv(g, tr("worth"), money(p.value), RX0, RX1, 56, Ui.INK);
            kv(g, tr("home.paid"), money(p.paid), RX0, RX1, 69, Ui.INK);
            if (p.kept) kv(g, tr("home.rent"), money(p.value * 4 / 1_000), RX0, RX1, 82, GOLD);
            Ui.wrap(g, font, tr(p.kept ? "home.kept.text" : "home.held.text"), RX0, 102, PW, Ui.INK_SOFT, 5);
            return;
        }
        List<Guest> all = guests(s);
        if (all.isEmpty()) {
            empty(g, tr("guests.none"));
            return;
        }
        page = pager(g, page, all.size(), ROWS, 186, p -> pick(() -> { page = p; row = 0; }));
        for (int i = 0; i < ROWS && page * ROWS + i < all.size(); i++) {
            int at = i;
            Guest x = all.get(page * ROWS + i);
            two(g, Ui.TOP + i * 26, who(x.name), signed(x.total), Component.translatable(Game.values()[x.game].key()).getString(), x.banned ? tr("banned").getString() : x.invited ? tr("invited").getString() : "",
                    x.total < 0 ? Ui.RED : GOLD, x.banned ? Ui.RED : GOLD, i == row, () -> choose(at));
        }
        Guest x = guest(s);
        label(g, tr(x.player ? "guest.player" : x.rich ? "guest.rich" : "guest.town"), RX0, Ui.RTOP);
        Ui.title(g, font, Component.literal(who(x.name)), RX0, 34, PW, Ui.INK);
        kv(g, tr("guest.today"), signed(x.today), RX0, RX1, 54, tone(x.today));
        kv(g, tr("guest.total"), signed(x.total), RX0, RX1, 66, tone(x.total));
        kv(g, tr("guest.debt"), money(x.debt), RX0, RX1, 78, x.debt > 0 ? Ui.RED : Ui.INK);
        if (x.homeless) Ui.text(g, font, tr("guest.homeless"), RX0, 90, PW, Ui.RED);
        else if (x.secret) Ui.text(g, font, tr("guest.secret"), RX0, 90, PW, GOLD);
        if (!x.player) {
            kv(g, tr("guest.will"), x.will + " %", RX0, RX1, 104, x.will < 45 ? Ui.RED : GOLD);
            say(g, Plain.will(x.will), RX0, 120, PW);
        }
    }

    protected static int tone(long v) { return v > 0 ? GOLD : v < 0 ? Ui.RED : Ui.INK_SOFT; }

    private void dare(GuiGraphicsExtractor g, View v, CasinoState s) {
        Evening usual = null, with = null;
        for (Evening e : s.evenings) if (e.dare) with = e; else usual = e;
        Ui.labelRight(g, font, tr("dare.usual").getString(), 138, 53, Ui.INK_SOFT);
        Ui.labelRight(g, font, tr("dare.with").getString(), LX1, 53, GOLD);
        pair(g, "dare.guests", 66, usual == null ? "–" : Integer.toString(usual.guests), with == null ? "–" : Integer.toString(with.guests));
        pair(g, "dare.bets", 80, usual == null ? "–" : money(usual.bets), with == null ? "–" : money(with.bets));
        pair(g, "dare.max", 94, money(s.rooms[0].max), money(s.rooms[0].max * one));
        pair(g, "dare.back", 108, percent(s.returns[0]), percent(s.returns[0] + two));
        pair(g, "dare.profit", 122, usual == null ? "–" : signed(usual.profit), with == null ? "–" : signed(with.profit));
        Ui.wrap(g, font, tr("dare.text"), LX0, 142, PW, Ui.INK_SOFT, 4);
        label(g, tr("dare.stakes"), RX0, Ui.RTOP);
        Ui.big(g, font, tr("times", one).getString(), RX0, 34, PW, GOLD);
        label(g, tr("dare.bonus"), RX0, 74);
        Ui.big(g, font, percent(Math.max(0, two)), RX0, 84, PW, two > 260 ? Ui.RED : GOLD);
        int y = say(g, Plain.dare((int) Math.max(0, two)), RX0, 124, PW) + 8;
        boolean here = s.dare();
        kv(g, Component.translatable(Section.ALL_IN.key()), here ? tr("dare.open").getString() : tr("dare.wait").getString(), RX0, RX1, y, here ? GOLD : Ui.INK_SOFT);
    }

    private void pair(GuiGraphicsExtractor g, String key, int y, String a, String b) {
        Ui.text(g, font, tr(key), LX0, y, 68, Ui.INK_SOFT);
        Ui.boldRight(g, font, a, 138, y, Ui.INK);
        Ui.boldRight(g, font, b, LX1, y, GOLD);
    }
}
