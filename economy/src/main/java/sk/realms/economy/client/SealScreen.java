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
import sk.realms.economy.net.PowerSnapshot.Fate;
import sk.realms.economy.net.PowerSnapshot.Pin;
import sk.realms.economy.net.PowerSnapshot.Plan;
import sk.realms.economy.net.PowerSnapshot.View;
import sk.realms.economy.power.PressBook;
import sk.realms.economy.power.Numbers;
import sk.realms.economy.power.Numbers.Num;
import sk.realms.economy.power.PressBook.Row;
import sk.realms.economy.power.SealBook;

/** Cisárska pečať, len pre operátora: Čísla, Vývoj, Udalosti, Informácie a Denník. */
public class SealScreen extends PowerScreen {
    public static final int TAB_NUMBERS = 0, TAB_FUTURE = 1, TAB_EVENTS = 2, TAB_INFO = 3, TAB_LOG = 4;
    private static final int MINE = 6, OUTCOMES = 7, ROWS = 4;
    /** Poradie skupín na obrazovke: najprv to, čo patrí hráčovi s pečaťou. */
    private static final int[] ORDER = {MINE, 0, 1, 2, 3, 4, 5};
    private static final int[] QUICK = {-50, -10, 10, 100};
    private static final int[] HOLD_DAYS = {1, 3, 5, 7, 14, 28};
    private int category = MINE;
    private boolean opened;
    /** Hľadanie naprieč všetkými skupinami. */
    private String query = "";
    private net.minecraft.client.gui.components.EditBox search;
    /** Trh: 0 ceny, 1 zásoby, 2 dopyt; jeden riadok na tovar. */
    private int kind;
    private int page;
    private String number = "";
    private int mode = SealBook.HOLD, hold = 2;
    // vývoj
    private boolean choosing;
    private String target = "";
    private int fate = -1;
    private int days = 2, path = SealBook.WAVE;
    private boolean sure = true, tell = true;
    // udalosti
    private int event = SealBook.Event.PANIC.ordinal(), strength = 2;
    private boolean spare = true, news = true;
    private long entry;

    public SealScreen(PowerMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "seal"); }

    @Override protected Skin skin() { return Skin.INFLUENCE; }

    @Override protected List<Component> tabs() { return List.of(tr("tab.numbers"), tr("tab.future"), tr("tab.events"), tr("tab.info"), tr("tab.log")); }

    @Override
    protected void beforeTabChange(int from, int to) {
        super.beforeTabChange(from, to);
        page = 0;
        choosing = false;
    }

    // ---------------------------------------------------------------- výber (volá ho aj scenár snímok)

    public void pickCategory(int c) { pick(() -> { category = c; page = 0; query = ""; }); }
    public void search(String text) { pick(() -> { query = text; page = 0; }); }
    public void pickNumber(String id) {
        pick(() -> {
            number = id;
            List<Num> l = shown(view());
            for (int i = 0; i < l.size(); i++) if (l.get(i).id().equals(id)) page = i / rows();
        });
    }
    public void pickTarget(String id) { pick(() -> { target = id; fate = -1; choosing = false; page = 0; }); }
    public void pickFate(int i) { pick(() -> { fate = i; choosing = false; page = 0; }); }
    public void choose() { pick(() -> { choosing = true; page = 0; }); }
    public void pickEvent(int e) { keep(() -> event = e); }

    /** Kým sa píše do hľadania, klávesy (E, čísla) nezatvárajú okno. */
    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (search != null && search.isFocused() && (search.keyPressed(event) || search.canConsumeInput()) && !event.isEscape()) return true;
        return super.keyPressed(event);
    }

    @Override
    protected void initTab(int tab) {
        search = null;
        super.initTab(tab);
    }

    /** Koliesko listuje v dlhých zoznamoch. */
    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (dy == 0) return super.mouseScrolled(x, y, dx, dy);
        page += dy < 0 ? 1 : -1;
        return true;
    }

    private Num find(View v, String id) {
        for (List<Num> l : v.numbers) for (Num n : l) if (n.id().equals(id)) return n;
        return null;
    }

    private boolean market() { return category == Numbers.Category.MARKET.ordinal(); }

    private int rows() { return ROWS; }

    private boolean searching() { return !query.isBlank() && tab() == TAB_NUMBERS; }

    /** Malé písmená bez dĺžňov a mäkčeňov, aby „zelezo“ našlo železo. */
    private static String plain(String t) {
        return java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT);
    }

    private static boolean named(Num n) { return !n.subject().isEmpty() && !n.subject().startsWith("i:"); }

    /**
     * Zoznam zvolenej skupiny tak, ako ho hráč číta: na trhu jeden druh čísla naraz a tovar podľa abecedy,
     * inde najprv to, čo patrí hráčom (ich banky a firmy majú meno ako text, mestské ako kľúč prekladu).
     */
    private List<Num> shown(View v) {
        if (searching()) {
            String q = plain(query.strip());
            List<Num> found = new ArrayList<>();
            for (int i = 0; i < Numbers.Category.values().length; i++) {
                for (Num n : v.numbers.get(i)) if (plain(name(n.key(), n.subject()) + " " + (named(n) ? word(n.subject()) : sub(n))).contains(q)) found.add(n);
            }
            return found;
        }
        List<Num> l = new ArrayList<>(v.numbers.get(Math.min(category, v.numbers.size() - 1)));
        if (category == MINE) return l;
        if (market()) {
            String[] prefix = {"price|", "stock|", "demand|"};
            l.removeIf(n -> n.subject().startsWith("i:") && !n.id().startsWith(prefix[kind]));
            l.sort(java.util.Comparator.comparing((Num n) -> !n.subject().startsWith("i:")).thenComparing(n -> name(n.key(), n.subject()), java.text.Collator.getInstance()));
        } else {
            l.sort(java.util.Comparator.comparing((Num n) -> !n.subject().startsWith("t:")));
        }
        return l;
    }

    private Num number(View v) {
        List<Num> l = shown(v);
        for (Num n : l) if (n.id().equals(number)) return n;
        return l.isEmpty() ? null : l.getFirst();
    }

    private Num target(View v) {
        Num n = find(v, target);
        return n != null ? n : v.numbers.get(Numbers.Category.EXCHANGE.ordinal()).getFirst();
    }

    private Fate fate(View v) { return fate >= 0 && fate < v.fates.size() ? v.fates.get(fate) : null; }

    // ---------------------------------------------------------------- čísla ako text

    static String value(int unit, long v) {
        return switch (Numbers.Unit.values()[unit]) {
            case EURO -> money(v);
            case PERCENT -> percent(v);
            case PIECES -> Component.translatable("realms_economy.market.pieces", v).getString();
            case PEOPLE -> Component.translatable("realms_economy.seal.people", v).getString();
        };
    }

    private static String value(Num n, long v) { return value(n.unit().ordinal(), v); }

    /** Názov čísla; tovar sa skloňuje, ostatné majú meno v druhom riadku. */
    static String name(String key, String subject) {
        if (!subject.startsWith("i:")) return power(key).getString();
        String good = subject.substring(subject.lastIndexOf(':') + 1);
        return power(key, power("seal.good." + (key.endsWith("demand") ? "loc." : "gen.") + good)).getString();
    }

    private static String sub(Num n) { return n.subject().isEmpty() || n.subject().startsWith("i:") ? power(n.key() + ".sub").getString() : word(n.subject()); }

    private static String unit(Num n) { return switch (n.unit()) { case EURO -> "€"; case PERCENT -> "%"; case PIECES -> power("seal.unit.pieces").getString(); case PEOPLE -> power("seal.unit.people").getString(); }; }

    /** Napísaná hodnota v jednotkách servera; −1 = nič. */
    private long written(Num n) {
        if (n == null || typed.isBlank()) return -1;
        long v = PlayerBankScreen.parse(typed, n.unit() == Numbers.Unit.PERCENT);
        return v < n.min() || v > n.max() ? -1 : v;
    }

    private static String difference(Num n, long to) { return n.value() == 0 ? value(n, to) : change(Math.round((to - n.value()) * 100.0 / Math.abs(n.value())) * 100); }

    private void numberBox(Num n, int x, int y) {
        amountBox(x, y, 92, 9);
        if (n.unit() == Numbers.Unit.PERCENT) box.setFilter(s -> s.matches("[0-9]*([.,][0-9]{0,2})?"));
    }

    // ---------------------------------------------------------------- tlačidlá

    private UiButton toggle(int x, int y, int w, Component text, boolean on, Runnable change) {
        return button(x, y, w, 16, text, on ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> keep(change));
    }

    private void categories(boolean outcomes) {
        for (int i = 0; i < ORDER.length; i++) {
            int at = ORDER[i];
            toggle(LX0 + i % 4 * 45, 53 + i / 4 * 19, 41, tr("category." + at), at == category && !searching(), () -> { category = at; page = 0; typed = ""; query = ""; });
        }
        if (outcomes) toggle(LX0, 91, PW, tr("category.outcomes"), category == OUTCOMES, () -> { category = OUTCOMES; page = 0; });
    }

    /** Rýchla zmena napísanej (alebo dnešnej) hodnoty o percentá; z nuly sa začína malou sumou. */
    private void quick(int percent) {
        Num n = number(view());
        if (n == null) return;
        long base = written(n) >= 0 ? written(n) : n.value();
        long step = n.unit() == Numbers.Unit.EURO || n.unit() == Numbers.Unit.PERCENT ? 1_000 : 10;
        long to = base == 0 ? (percent > 0 ? step : 0) : Math.round(base * (100 + percent) / 100.0);
        if (to == base && percent != 0) to += percent > 0 ? 1 : -1;
        to = Math.max(n.min(), Math.min(n.max(), to));
        type(n.unit() == Numbers.Unit.PERCENT ? to / 100 + (to % 100 == 0 ? "" : "," + (to % 100 < 10 ? "0" : "") + to % 100) : Long.toString(to));
    }

    @Override
    protected void widgets(int tab, View v) {
        if (v.numbers.isEmpty()) return;
        switch (tab) {
            case TAB_NUMBERS -> {
                if (category == OUTCOMES) category = 0;
                // Kto nemá nič vlastné, začína na trhu.
                if (!opened && (v.numbers.size() <= MINE || v.numbers.get(MINE).isEmpty())) category = 0;
                opened = true;
                categories(false);
                boolean kinds = market() && !searching();
                search = addRenderableWidget(new net.minecraft.client.gui.components.EditBox(font, gx(LX0), gy(92), kinds ? 46 : PW, 16, tr("search")));
                search.setHint(Ui.hint(tr("search")));
                search.setMaxLength(24);
                search.setValue(query);
                search.setResponder(t -> {
                    if (t.equals(query)) return;
                    boolean was = searching();
                    query = t;
                    page = 0;
                    // Tlačidlá skupín a druhov sa menia len pri začiatku a konci hľadania; políčko ostáva na písanie.
                    if (was != searching()) {
                        keep(() -> { });
                        setFocused(search);
                        search.setFocused(true);
                        search.moveCursorToEnd(false);
                    }
                });
                if (kinds) for (int i = 0; i < 3; i++) {
                    int at = i;
                    toggle(LX0 + 50 + i * 42, 92, 41, tr("kind." + i), i == kind, () -> { kind = at; page = 0; typed = ""; });
                }
                Num n = number(v);
                if (n == null) return;
                numberBox(n, RX0, 69);
                for (int i = 0; i < QUICK.length; i++) {
                    int by = QUICK[i];
                    button(RX0 + i * 45, 89, 41, 14, lit(by == 100 ? "2×" : (by > 0 ? "+" : "−") + Math.abs(by) + " %"), UiButton.Kind.SECONDARY, () -> quick(by));
                }
                main = primary(PW, Component.empty(), () -> {
                    Num x = number(view());
                    send(PowerRequest.SET, x.id(), mode, mode == SealBook.HOLD ? HOLD_DAYS[hold] : 0, written(x));
                });
            }
            case TAB_FUTURE -> {
                if (choosing) {
                    categories(true);
                    return;
                }
                Fate f = fate(v);
                if (f == null) numberBox(target(v), LX0, 104);
                if (f == null || f.kind() > SealBook.Fate.BID_LOSE.ordinal()) for (int i = 0; i < 4; i++) {
                    int at = i;
                    toggle(LX0 + i * 45, f == null ? 140 : 107, 41, lit(Integer.toString(SealBook.DAYS[i])), i == days, () -> days = at);
                }
                if (f == null) for (int i = 0; i < 3; i++) {
                    int at = i;
                    toggle(LX0 + i * 60, 176, 56, tr("path." + i), i == path, () -> path = at);
                }
                main = primary(PW, tr("plan"), () -> {
                    Fate x = fate(view());
                    if (x == null) send(PowerRequest.PLAN, target(view()).id(), path, PowerRequest.flags(SealBook.DAYS[days], sure, tell), written(target(view())));
                    else send(PowerRequest.FATE, x.subject(), x.kind(), PowerRequest.flags(SealBook.DAYS[days], true, tell), 0);
                });
            }
            case TAB_EVENTS -> {
                for (int i = 0; i < 6; i++) {
                    int at = i;
                    toggle(LX0 + i % 2 * 90, 65 + i / 2 * 19, 86, tr("event." + i), i == event, () -> event = at);
                }
                for (int i = 0; i < 3; i++) {
                    int at = i + 1;
                    toggle(LX0 + i * 60, 141, 56, tr("strength." + at), at == strength, () -> strength = at);
                }
                main = primary(PW, tr("start." + event), () -> confirmed(() -> send(PowerRequest.EVENT, "", event, PowerRequest.flags(0, spare && view().ownBank, news), strength)));
            }
            case TAB_LOG -> {
                SealBook.Entry e = entry(v);
                if (e != null && !e.undone) main = primary(PW, tr(e.number.isEmpty() ? "undo_plan" : "undo", e.number.isEmpty() ? "" : value(e.unit, e.before)), () -> send(PowerRequest.UNDO, "", 0, 0, entry(view()).id));
            }
            default -> { }
        }
    }

    @Override
    protected void refresh() {
        View v = view();
        if (main == null) return;
        switch (tab()) {
            case TAB_NUMBERS -> {
                Num n = number(v);
                long to = written(n);
                main.active = to >= 0;
                main.setMessage(to >= 0 ? tr("set", value(n, to)) : tr("write"));
            }
            case TAB_FUTURE -> main.active = fate(v) != null || written(target(v)) >= 0;
            case TAB_EVENTS -> main.setMessage(confirm ? tr("start_confirm") : tr("start." + event));
            case TAB_LOG -> {
                SealBook.Entry e = entry(v);
                main.active = e != null && (!e.number.isEmpty() || v.plans.stream().anyMatch(p -> p.entry() == e.id));
            }
            default -> { }
        }
    }

    // ---------------------------------------------------------------- obsah

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        if (v.numbers.isEmpty()) {
            empty(g, tr("not_operator"));
            return;
        }
        switch (tab) {
            case TAB_NUMBERS -> numbers(g, v);
            case TAB_FUTURE -> future(g, v);
            case TAB_EVENTS -> events(g, v);
            case TAB_INFO -> info(g, v);
            default -> log(g, v);
        }
    }

    private void list(GuiGraphicsExtractor g, View v, int y0, int rows, String on, java.util.function.Consumer<String> pick) {
        List<Num> l = shown(v);
        int p = pager(g, page, l.size(), rows, y0 + rows * 25 + 1, n -> page = n);
        for (int i = 0; i < rows && p * rows + i < l.size(); i++) {
            Num n = l.get(p * rows + i);
            boolean held = v.pins.stream().anyMatch(x -> x.id().equals(n.id()));
            // Najprv čie to je (firma, banka), až pod tým, ktoré jej číslo.
            two(g, y0 + i * 25, named(n) ? word(n.subject()) : name(n.key(), n.subject()), named(n) ? name(n.key(), n.subject()) : sub(n), value(n, n.value()), held ? tr("held").getString() : "", held ? Ui.STAMP : Ui.INK, Ui.STAMP, n.id().equals(on), () -> pick.accept(n.id()));
        }
    }

    private void numbers(GuiGraphicsExtractor g, View v) {
        Num n = number(v);
        if (n == null) {
            Ui.wrap(g, font, tr(searching() ? "search.none" : "mine.none"), LX0, 116, PW, Ui.INK_SOFT, 4);
            return;
        }
        list(g, v, 113, rows(), n.id(), this::pickNumber);
        Pin pin = v.pins.stream().filter(x -> x.id().equals(n.id())).findFirst().orElse(null);
        Plan plan = v.plans.stream().filter(x -> x.number().equals(n.id())).findFirst().orElse(null);
        // Dlhé meno firmy by nadpis skrátilo: vtedy stačí názov čísla, firma je označená v zozname vľavo.
        Component full = tr("now", named(n) ? word(n.subject()) + ": " + name(n.key(), n.subject()) : name(n.key(), n.subject()));
        Ui.label(g, font, Ui.width(font, full.getString(), Ui.LABEL) > PW ? tr("now", name(n.key(), n.subject())) : full, RX0, Ui.RTOP, PW, Ui.INK_SOFT);
        big(g, value(n, n.value()), pin != null ? pin.mode() == SealBook.LOCK ? tr("by_lock") : tr("by_you", in(pin.until() - v.day)) : plan != null ? tr("by_plan") : tr("by_market"), 33, Ui.INK);
        label(g, tr("new_value", unit(n)), RX0, 58);
        long to = written(n);
        kv(g, tr("change"), to < 0 ? "–" : difference(n, to), RX0, RX1, 109, to < 0 ? Ui.INK_SOFT : Ui.STAMP);
        Ui.rule(g, RX0, RX1, 123);
        label(g, tr("then"), RX0, 128);
        check(g, RX0, 140, PW, tr("mode.0"), mode == SealBook.RELEASE, () -> keep(() -> mode = SealBook.RELEASE));
        // Ďalší klik na zvolené držanie mení počet dní.
        check(g, RX0, 152, PW, tr("mode.1", days(HOLD_DAYS[hold])), mode == SealBook.HOLD, () -> keep(() -> {
            if (mode == SealBook.HOLD) hold = (hold + 1) % HOLD_DAYS.length;
            mode = SealBook.HOLD;
        }));
        check(g, RX0, 164, PW, tr("mode.2"), mode == SealBook.LOCK, () -> keep(() -> mode = SealBook.LOCK));
        Ui.wrap(g, font, tr("numbers.note"), RX0, 178, PW, Ui.INK_SOFT, 2);
    }

    private void future(GuiGraphicsExtractor g, View v) {
        if (choosing) {
            if (category == OUTCOMES) {
                int p = pager(g, page, v.fates.size(), 3, 189, n -> page = n);
                for (int i = 0; i < 3 && p * 3 + i < v.fates.size(); i++) {
                    int at = p * 3 + i;
                    Fate f = v.fates.get(at);
                    two(g, 113 + i * 25, fateName(f.kind()), word(f.word()), f.note().isEmpty() ? "" : word(f.note()), "", Ui.INK, Ui.INK, false, () -> pickFate(at));
                }
            } else list(g, v, 113, 3, "", this::pickTarget);
            label(g, tr("future.plans"), RX0, Ui.RTOP);
            plans(g, v, 35, 7);
            return;
        }
        Fate f = fate(v);
        label(g, tr("future.what"), LX0, Ui.TOP);
        if (f != null) {
            boolean bid = f.kind() <= SealBook.Fate.BID_LOSE.ordinal();
            two(g, 64, fateName(f.kind()), word(f.word()), tr("future.change").getString(), "", Ui.STAMP, Ui.INK, true, this::choose);
            if (!bid) label(g, tr("future.days"), LX0, 95);
            Ui.rule(g, LX0, LX1, 131);
            Ui.wrap(g, font, tr("future.fate_note"), LX0, 137, PW, Ui.INK_SOFT, 5);
            label(g, tr("future.result"), RX0, Ui.RTOP);
            Ui.title(g, font, lit(fateName(f.kind())), RX0, 33, PW, Ui.INK);
            Ui.wrap(g, font, lit(word(f.word()) + (f.note().isEmpty() ? "" : ", " + word(f.note()))), RX0, 54, PW, Ui.INK, 2);
            kv(g, tr("future.when"), bid ? tr("future.at_end").getString() : in(SealBook.DAYS[days]), RX0, RX1, 80, Ui.STAMP);
            Ui.rule(g, RX0, RX1, 95);
            if (f.kind() != SealBook.Fate.MOVE.ordinal()) Ui.wrap(g, font, tr("future.public"), RX0, 101, PW, Ui.INK_SOFT, 4);
            return;
        }
        Num n = target(v);
        long to = written(n), shown = to < 0 ? n.value() : to;
        two(g, 64, name(n.key(), n.subject()), tr("future.now", value(n, n.value())).getString() + (n.subject().isEmpty() || n.subject().startsWith("i:") ? "" : ", " + word(n.subject())), tr("future.change").getString(), "", Ui.STAMP, Ui.INK, true, this::choose);
        label(g, tr("future.target", unit(n)), LX0, 93);
        if (to >= 0) Ui.boldRight(g, font, difference(n, to), LX1, 108, color(to - n.value()));
        label(g, tr("future.days"), LX0, 128);
        label(g, tr("future.path"), LX0, 164);
        label(g, tr("future.will"), RX0, Ui.RTOP);
        Ui.wrap(g, font, tr("future.note"), RX0, 176, PW, Ui.INK_SOFT, 3);
        big(g, value(n, shown), lit(in(SealBook.DAYS[days])), 33, to < 0 ? Ui.INK_SOFT : color(to - n.value()));
        int d = SealBook.DAYS[days];
        List<Long> line = new ArrayList<>();
        for (int i = 0; i <= d; i++) line.add(SealBook.at(n.value(), shown, d, path, i, 3));
        Ui.lineChart(g, line, RX0, 60, RX1, 112, shown >= n.value() ? Ui.GREEN : Ui.RED, false);
        Ui.rule(g, RX0, RX1, 119);
        label(g, tr("future.sure"), RX0, 124);
        check(g, RX0, 136, PW, tr("future.sure.1"), sure, () -> keep(() -> sure = true));
        check(g, RX0, 148, PW, tr("future.sure.0", percent(SealBook.CHANCE * 100)), !sure, () -> keep(() -> sure = false));
        check(g, RX0, 160, PW, tr("future.tell"), tell, () -> keep(() -> tell = !tell));
    }

    private static String fateName(int kind) { return power("power.fate." + SealBook.Fate.values()[kind].name().toLowerCase(java.util.Locale.ROOT)).getString(); }

    private void plans(GuiGraphicsExtractor g, View v, int y, int max) {
        if (v.plans.isEmpty()) Ui.wrap(g, font, tr("future.none"), RX0, y, PW, Ui.INK_SOFT, 4);
        for (Plan p : v.plans.stream().limit(max).toList()) {
            boolean fate = p.number().isEmpty();
            info(g, y, fate ? power(p.word()).getString() : name(p.word(), p.subject()), fate || !p.subject().startsWith("i:") ? p.subject().isEmpty() ? "" : word(p.subject()) : value(p.unit(), p.from()),
                    fate ? in(p.start() + p.days() - v.day) : value(p.unit(), p.target()), Ui.STAMP);
            y += 25;
        }
    }

    private void events(GuiGraphicsExtractor g, View v) {
        label(g, tr("events.what"), LX0, Ui.TOP);
        label(g, tr("events.strength"), LX0, 129);
        Ui.rule(g, LX0, LX1, 165);
        if (v.ownBank) check(g, LX0, 171, PW, tr("events.spare"), spare, () -> keep(() -> spare = !spare));
        else Ui.text(g, font, tr("events.no_bank"), LX0, 171, PW, Ui.INK_SOFT);
        check(g, LX0, 184, PW, tr("events.news"), news, () -> keep(() -> news = !news));
        Ui.wrap(g, font, tr("events.note"), LX0, 203, PW, Ui.INK_SOFT, 1);
        label(g, tr("tab.log.long"), RX0, Ui.RTOP);
        Ui.title(g, font, tr("log.mine"), RX0, 33, PW, Ui.INK);
        int y = 54;
        for (SealBook.Entry e : v.log.stream().limit(4).toList()) {
            kv(g, tr("log.line", e.day, title(e).toLowerCase(java.util.Locale.ROOT)), after(e), RX0, RX1, y, Ui.INK);
            y += 12;
        }
        if (v.log.isEmpty()) Ui.text(g, font, tr("log.none"), RX0, y, PW, Ui.INK_SOFT);
        Ui.rule(g, RX0, RX1, 105);
        Ui.wrap(g, font, tr("events.only"), RX0, 111, PW, Ui.INK_SOFT, 4);
        Ui.wrap(g, font, tr("events.log"), RX0, 160, PW, Ui.INK_SOFT, 3);
    }

    // ---------------------------------------------------------------- informácie

    private void info(GuiGraphicsExtractor g, View v) {
        label(g, tr("info.hidden"), LX0, Ui.TOP);
        int rows = 12, p = pager(g, page, v.secrets.size(), rows, 210, n -> page = n);
        for (int i = 0; i < rows && p * rows + i < v.secrets.size(); i++) {
            Row r = v.secrets.get(p * rows + i);
            String value = secret(r.value());
            Ui.text(g, font, secretName(r), LX0, 65 + i * 12, PW - Ui.width(font, value, Ui.BOLD) - 5, Ui.INK_SOFT);
            Ui.boldRight(g, font, value, LX1, 65 + i * 12, r.changeBps() == PressBook.FLAT ? Ui.INK : color(r.changeBps()));
        }
        label(g, tr("info.how"), RX0, Ui.RTOP);
        int y = 35;
        for (int i = 0; i < 4; i++) y += Ui.wrap(g, font, tr("info." + i), RX0, y, PW, i == 3 ? Ui.STAMP : Ui.INK, 5) + 6;
    }

    /** Pri magnátovi aj druh ťahu ({@code h:}), aby vpravo ostala len hodina. */
    private String secretName(Row r) {
        int cut = r.value().indexOf('|');
        return r.value().startsWith("h:") && cut > 0 ? word(r.word()) + ": " + power("power.move." + r.value().substring(2, cut)).getString() : word(r.word());
    }

    /** {@code d:} dni udalosti, {@code h:} druh ťahu a hodina, inak bežné slovo. */
    private String secret(String w) {
        int cut = w.indexOf('|');
        if (cut < 0 || !w.startsWith("d:") && !w.startsWith("h:")) return word(w);
        String a = w.substring(2, cut), b = w.substring(cut + 1);
        return w.startsWith("d:") ? tr("info.days", a, b).getString() : tr("info.hour", b).getString();
    }

    // ---------------------------------------------------------------- denník

    private SealBook.Entry entry(View v) {
        for (SealBook.Entry e : v.log) if (e.id == entry) return e;
        return v.log.isEmpty() ? null : v.log.getFirst();
    }

    private static String title(SealBook.Entry e) { return e.number.isEmpty() ? power(e.word).getString() : name(e.word, e.subject); }

    private String after(SealBook.Entry e) { return !e.number.isEmpty() ? value(e.unit, e.after) : e.strength > 0 ? tr("strength.of." + e.strength).getString() : ""; }

    private void log(GuiGraphicsExtractor g, View v) {
        if (v.log.isEmpty()) {
            empty(g, tr("log.none"));
            return;
        }
        SealBook.Entry on = entry(v);
        int rows = 6, p = pager(g, page, v.log.size(), rows, 206, n -> page = n);
        for (int i = 0; i < rows && p * rows + i < v.log.size(); i++) {
            SealBook.Entry e = v.log.get(p * rows + i);
            two(g, 53 + i * 25, title(e), tr("log.day", e.day).getString() + (e.subject.isEmpty() || e.subject.startsWith("i:") ? "" : ", " + word(e.subject)), after(e), e.undone ? tr("log.undone").getString() : "", Ui.INK, Ui.INK_SOFT, e == on, () -> pick(() -> entry = e.id));
        }
        label(g, tr("log.who", on.who), RX0, Ui.RTOP);
        Ui.title(g, font, lit(title(on)), RX0, 33, PW, Ui.INK);
        int y = 54;
        if (!on.subject.isEmpty() && !on.subject.startsWith("i:")) y += Ui.wrap(g, font, lit(word(on.subject)), RX0, y, PW, Ui.INK, 2) + 2;
        if (!on.number.isEmpty()) {
            kv(g, tr("log.before"), value(on.unit, on.before), RX0, RX1, 80, Ui.INK);
            kv(g, tr("log.after"), value(on.unit, on.after), RX0, RX1, 92, Ui.STAMP);
        } else if (on.strength > 0) kv(g, tr("events.strength"), after(on), RX0, RX1, 80, Ui.STAMP);
        String until = on.undone ? "undone" : on.mode == SealBook.LOCK ? "lock" : on.mode == SealBook.HOLD ? "hold" : on.mode < 0 ? "plan" : "once";
        Ui.wrap(g, font, tr("log.mode." + until, on.until), RX0, 108, PW, Ui.INK_SOFT, 3);
        Ui.rule(g, RX0, RX1, 146);
        Ui.wrap(g, font, tr("events.log"), RX0, 152, PW, Ui.INK_SOFT, 3);
    }
}
