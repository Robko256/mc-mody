package sk.realms.economy.client;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.Parts;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.commerce.Advisor;
import sk.realms.economy.menu.PowerMenu;
import sk.realms.economy.net.PowerRequest;
import sk.realms.economy.net.PowerSnapshot.Desk;
import sk.realms.economy.net.PowerSnapshot.Fate;
import sk.realms.economy.net.PowerSnapshot.Pin;
import sk.realms.economy.net.PowerSnapshot.Plan;
import sk.realms.economy.net.PowerSnapshot.View;
import sk.realms.economy.power.Numbers;
import sk.realms.economy.power.Numbers.Num;
import sk.realms.economy.power.PressBook.Row;
import sk.realms.economy.power.SealBook;

/**
 * Cisárska pečať, len pre operátora (docs/economy/53). Tri stĺpce: kam idem, čo tam je, čo s tým. Podnik ukáže zisk a rady,
 * ostatné miesta zoznam vecí a posuvník.
 */
public class SealScreen extends PowerScreen {
    /** Miesta v ľavom stĺpci pod podnikmi. */
    public enum Place { DESK, MINE, RIVALS, MARKET, FINANCE, CITY, EVENTS, SECRETS, LOG }

    private static final int NX = 6, NW = 84, MX = 104, MW = 132, DX = 254, DW = 140, FOOT = 206;
    private static final int TOP = 24, STEP = 23, SHOWN = 8;
    private static final int ONCE = 0, HOLD = 1, LOCK = 2, SLOWLY = 3;
    private static final int[] DAYS = SealBook.DAYS;

    private Place place;
    private String desk = "";
    private int tip, scroll;
    private String query = "";
    private EditBox search;
    /** Vybraná skupina čísel a číslo v nej. */
    private String group = "", number = "";
    private int mode = HOLD, days = 1;
    private boolean sliding;
    private int event = -1, fate = -1, strength = 2;
    private boolean spare = true, news = true;
    private long entry;

    public SealScreen(PowerMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "seal"); }

    @Override protected List<Component> tabs() { return List.of(title); }
    @Override protected boolean fullPage() { return true; }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        skin().frame(g, sk.realms.economy.client.ui.Skin.EDGE, sk.realms.economy.client.ui.Skin.MIDDLE);
    }

    // ---------------------------------------------------------------- pohyb po okne (volá ho aj scenár snímok)

    public void go(Place to) {
        pick(() -> {
            place = to;
            scroll = 0;
            query = group = number = "";
        });
    }

    public void pickDesk(int i) {
        go(Place.DESK);
        pick(() -> {
            desk = view().desks.get(i).id();
            tip = 0;
        });
    }

    public void pickTip(int i) { pick(() -> tip = i); }

    public void pickNumber(String id) {
        go(at(id));
        pick(() -> select(id));
    }

    public void search(String text) { pick(() -> { query = text; scroll = 0; group = number = ""; }); }
    public void pickMode(int m, int d) { keep(() -> { mode = m; days = d; }); }
    public void pickEvent(int e) { pick(() -> { event = e; fate = -1; }); }
    public void pickFate(int f) { pick(() -> { fate = f; event = -1; }); }

    private static Place at(String id) {
        return switch (id.split("\\|", 2)[0]) {
            case "purse", "company", "name", "shopprice", "paper", "auditor", "fundtrust" -> Place.MINE;
            case "cash", "workers", "firmprice" -> Place.RIVALS;
            case "price", "stock", "demand", "fee" -> Place.MARKET;
            case "cbrate", "trust", "deposit", "reserves", "share", "fundnav", "fundentry", "fundmanage", "xfee", "xevent", "xcrisis" -> Place.FINANCE;
            default -> Place.CITY;
        };
    }

    private void select(String id) {
        for (var e : groups(view()).entrySet()) for (Num n : e.getValue()) if (n.id().equals(id)) {
            group = e.getKey();
            number = id;
            scroll = Math.max(0, new ArrayList<>(groups(view()).keySet()).indexOf(group) - SHOWN + 1);
        }
    }

    // ---------------------------------------------------------------- čísla a skupiny

    /** Čo miesto ukazuje: jedna vec (firma, banka, tovar) má jeden riadok a jej čísla sú až v detaile. */
    private Map<String, List<Num>> groups(View v) {
        List<Num> l = new ArrayList<>();
        List<Num> mine = v.numbers.size() > 6 ? v.numbers.get(6) : List.of();
        if (!query.isBlank()) for (int i = 0; i < 6; i++) l.addAll(v.numbers.get(i));
        else switch (place) {
            case MINE -> l.addAll(mine);
            case RIVALS -> l.addAll(v.numbers.get(Numbers.Category.FIRMS.ordinal()));
            case MARKET -> l.addAll(v.numbers.get(Numbers.Category.MARKET.ordinal()));
            case FINANCE -> {
                l.addAll(v.numbers.get(Numbers.Category.BANKS.ordinal()));
                l.addAll(v.numbers.get(Numbers.Category.EXCHANGE.ordinal()));
            }
            case CITY -> {
                l.addAll(v.numbers.get(Numbers.Category.CITY.ordinal()));
                l.addAll(v.numbers.get(Numbers.Category.PEOPLE.ordinal()));
            }
            default -> { }
        }
        if (query.isBlank() && place != Place.MINE) l.removeIf(n -> mine.stream().anyMatch(m -> m.id().equals(n.id())));
        Map<String, List<Num>> out = new LinkedHashMap<>();
        // Vlastné firmy majú meno ako text, rovnaké slovo ako ich ceny v predajni: patria do jednej skupiny.
        for (Num n : l) out.computeIfAbsent(n.subject().isEmpty() ? n.id() : n.subject(), k -> new ArrayList<>()).add(n);
        if (!query.isBlank()) {
            String q = plain(query.strip());
            out.entrySet().removeIf(e -> !plain(heading(e.getValue())).contains(q) && e.getValue().stream().noneMatch(n -> plain(label(n)).contains(q)));
        } else if (place == Place.MARKET) {
            List<Map.Entry<String, List<Num>>> sorted = new ArrayList<>(out.entrySet());
            sorted.sort(java.util.Comparator.comparing((Map.Entry<String, List<Num>> e) -> !e.getKey().startsWith("i:")).thenComparing(e -> heading(e.getValue()), java.text.Collator.getInstance()));
            out.clear();
            for (var e : sorted) out.put(e.getKey(), e.getValue());
        }
        return out;
    }

    /** Malé písmená bez dĺžňov a mäkčeňov, aby „zelezo“ našlo železo. */
    private static String plain(String t) { return java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT); }

    private static String type(Num n) { return n.id().substring(0, n.id().indexOf('|')); }

    private static String heading(List<Num> l) {
        Num n = l.getFirst();
        return n.subject().isEmpty() ? power(n.key()).getString() : word(n.subject());
    }

    /** Krátky názov čísla v rámci svojej skupiny. */
    private static String label(Num n) {
        if (type(n).equals("shopprice")) return item(n.id().split("\\|", 3)[2]);
        return power("seal.short." + type(n)).getString();
    }

    private Num number(View v) {
        List<Num> l = groups(v).get(group);
        if (l == null) l = groups(v).values().stream().findFirst().orElse(List.of());
        for (Num n : l) if (n.id().equals(number)) return n;
        return l.isEmpty() ? null : l.getFirst();
    }

    private Desk desk(View v) {
        for (Desk d : v.desks) if (d.id().equals(desk)) return d;
        return v.desks.isEmpty() ? null : v.desks.getFirst();
    }

    static String value(int unit, long v) {
        return switch (Numbers.Unit.values()[unit]) {
            case EURO -> money(v);
            case PERCENT -> percent(v);
            case PIECES -> Component.translatable("realms_economy.market.pieces", v).getString();
            case PEOPLE -> Component.translatable("realms_economy.seal.people", v).getString();
        };
    }

    private static String value(Num n, long v) { return value(n.unit().ordinal(), v); }

    /** Napísaná hodnota v jednotkách servera; −1 = nič alebo mimo rozsahu. */
    private long written(Num n) {
        if (n == null || typed.isBlank()) return -1;
        long v = PlayerBankScreen.parse(typed, n.unit() == Numbers.Unit.PERCENT);
        return v < n.min() || v > n.max() ? -1 : v;
    }

    /** Pravý koniec posuvníka: dvojnásobok dneška, pri podieloch 100 %. Väčšie číslo sa dá napísať. */
    private static long top(Num n) {
        if (n.unit() == Numbers.Unit.PERCENT && n.max() == 10_000 && n.value() > 500) return 10_000;
        long small = n.unit() == Numbers.Unit.EURO ? 10 : n.unit() == Numbers.Unit.PERCENT ? 1_000 : 20;
        return Math.min(n.max(), Math.max(small, n.value() * 2));
    }

    private void slide(double mouse) {
        Num n = number(view());
        if (n == null) return;
        double part = Math.max(0, Math.min(1, (mouse - leftPos - DX - 2) / (DW - 4)));
        long lo = n.min(), hi = top(n), v = Math.round(lo + (hi - lo) * part), step = 1;
        if (n.unit() == Numbers.Unit.PERCENT) step = hi > 2_000 ? 100 : 25;
        else while (hi / step > 400) step *= 10;
        v = Math.max(lo, Math.min(n.max(), Math.round(v / (double) step) * step));
        type(n.unit() == Numbers.Unit.PERCENT ? v / 100 + (v % 100 == 0 ? "" : "," + (v % 100 < 10 ? "0" : "") + v % 100) : Long.toString(v));
    }

    // ---------------------------------------------------------------- ovládanie

    @Override
    protected void widgets(int tab, View v) {
        search = null;
        if (v.numbers.isEmpty()) return;
        if (place == null) place = v.desks.isEmpty() ? Place.MARKET : Place.DESK;
        if (!listed()) return;
        search = field(MX, 6, MW, 24, query);
        search.setHint(tr("search").copy().withStyle(s -> s.withFont(Ui.BODY)));
        search.setResponder(t -> {
            if (t.equals(query)) return;
            query = t;
            scroll = 0;
            group = number = "";
        });
        Num n = number(v);
        if (n == null) return;
        box = field(DX, 196 - 12, 64, 12, typed);
        box.setFilter(s -> s.matches(n.unit() == Numbers.Unit.PERCENT ? "[0-9]*([.,][0-9]{0,2})?" : "[0-9]*"));
        box.setResponder(s -> typed = s);
    }

    /** Miesta so zoznamom čísel a posuvníkom. */
    private boolean listed() { return place.ordinal() >= Place.MINE.ordinal() && place.ordinal() <= Place.CITY.ordinal(); }

    /** Pole bez rámu; linku pod ním kreslí okno. */
    private EditBox field(int x, int y, int w, int max, String text) {
        EditBox b = new EditBox(font, gx(x), gy(y), w, 11, tr("search"));
        b.setBordered(false);
        b.setTextShadow(false);
        b.setTextColor(Ui.INK);
        b.setMaxLength(max);
        b.setValue(text);
        return addRenderableWidget(b);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (search != null && search.isFocused() && !e.isEscape() && (search.keyPressed(e) || search.canConsumeInput())) return true;
        return super.keyPressed(e);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (dy == 0) return super.mouseScrolled(x, y, dx, dy);
        scroll = Math.max(0, scroll + (dy < 0 ? 1 : -1));
        return true;
    }

    private boolean over(double mx, double my, int x, int y, int w, int h) { return mx >= leftPos + x && mx < leftPos + x + w && my >= topPos + y && my < topPos + y + h; }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        if (e.button() == 0 && loaded() && place != null && listed() && over(e.x(), e.y(), DX - 3, 62, DW + 6, 18)) {
            sliding = true;
            slide(e.x());
            return true;
        }
        return super.mouseClicked(e, twice);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (!sliding) return super.mouseDragged(e, dx, dy);
        slide(e.x());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        sliding = false;
        return super.mouseReleased(e);
    }

    // ---------------------------------------------------------------- kreslenie

    private boolean hot(int x, int y, int w, int h) { return over(mouseX(), mouseY(), x, y, w, h); }

    private void zone(GuiGraphicsExtractor g, int x, int y, int w, int h, Runnable run) { row(g, x, y, w, h, false, run); }

    private void action(GuiGraphicsExtractor g, int x, int w, Component text, boolean active, Runnable run) {
        Parts.button(g, font, text, x, FOOT, w, active, hot(x, FOOT, w, 18));
        if (active) zone(g, x, FOOT, w, 18, run);
    }

    private int choice(GuiGraphicsExtractor g, Component text, int x, int y, boolean on, Runnable run) {
        int w = Parts.choice(g, font, text, x, y, on, hot(x, y - 2, Ui.width(font, text.getString()), 13), skin().accent());
        zone(g, x - 2, y - 2, w + 4, 14, run);
        return w;
    }

    private void mark(GuiGraphicsExtractor g, int x, int y, int h) { g.fill(x, y, x + 2, y + h, skin().accent()); }

    private void soft(GuiGraphicsExtractor g, Component text, int x, int y, int w) { Ui.text(g, font, text, x, y, w, Ui.INK_SOFT); }

    private void line(GuiGraphicsExtractor g, Component a, String b, int x, int w, int y, int ca, int cb) {
        Ui.text(g, font, a, x, y, w - Ui.width(font, b, Ui.BOLD) - 5, ca);
        Ui.boldRight(g, font, b, x + w, y, cb);
    }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        if (v.numbers.isEmpty() || place == null) {
            Ui.wrap(g, font, tr("not_operator"), MX, TOP, 200, Ui.INK_SOFT, 6);
            return;
        }
        nav(g, v);
        switch (place) {
            case DESK -> desk(g, v);
            case EVENTS -> events(g, v);
            case SECRETS -> secrets(g, v);
            case LOG -> log(g, v);
            default -> numbers(g, v);
        }
        Status st = status();
        if (st != null) Ui.text(g, font, st.text(), MX, 230, DX + DW - MX, st.ok() ? Ui.GREEN : Ui.RED);
    }

    private void nav(GuiGraphicsExtractor g, View v) {
        soft(g, title, NX, 6, NW);
        int y = TOP;
        Desk on = desk(v);
        int from = v.desks.size() <= 4 || on == null ? 0 : Math.min(v.desks.size() - 4, Math.max(0, v.desks.indexOf(on) - 1));
        for (int i = from; i < Math.min(v.desks.size(), from + 4); i++) {
            int at = i;
            y = nav(g, lit(v.desks.get(i).name()), y, place == Place.DESK && v.desks.get(i) == on, () -> pickDesk(at));
        }
        if (!v.desks.isEmpty()) {
            Ui.rule(g, NX, NX + NW, y + 2);
            y += 8;
        }
        for (Place p : Place.values()) if (p != Place.DESK && (p != Place.MINE || !v.numbers.get(6).isEmpty())) y = nav(g, tr("place." + p.name().toLowerCase(Locale.ROOT)), y, place == p, () -> go(p));
    }

    private int nav(GuiGraphicsExtractor g, Component text, int y, boolean on, Runnable run) {
        boolean hot = hot(NX - 6, y - 3, NW + 8, 15);
        if (on) mark(g, NX - 6, y - 2, 13);
        if (on) Ui.bold(g, font, text, NX, y, NW, Ui.INK);
        else Ui.text(g, font, text, NX, y, NW, hot ? Ui.INK : Ui.INK_SOFT);
        zone(g, NX - 6, y - 3, NW + 8, 15, run);
        return y + 15;
    }

    // ---------------------------------------------------------------- môj podnik

    private void desk(GuiGraphicsExtractor g, View v) {
        Desk d = desk(v);
        if (d == null) {
            Ui.wrap(g, font, tr("mine.none"), MX, TOP, 200, Ui.INK_SOFT, 6);
            return;
        }
        Advisor.Report r = d.report();
        boolean shop = r.name() >= 0;
        soft(g, tr("desk.profit"), MX, 6, MW);
        Ui.big(g, font, r.profits().isEmpty() ? "–" : signed(r.profit()), MX, 18, MW, Parts.tone(r.profit()));
        if (r.profits().size() > 1) Parts.line(g, r.profits(), MX, 46, MX + MW, 72, Parts.tone(r.profit()));
        else soft(g, tr("desk.first"), MX, 52, MW);
        int y = 82;
        line(g, tr("desk.revenue"), money(r.revenue()), MX, MW, y, Ui.INK, Ui.INK);
        if (shop) line(g, tr("desk.goods"), minus(r.goods()), MX, MW, y += 12, Ui.INK_SOFT, Ui.INK_SOFT);
        line(g, tr("desk.wages"), minus(r.wages()), MX, MW, y += 12, Ui.INK_SOFT, Ui.INK_SOFT);
        line(g, tr("desk.running"), minus(r.running()), MX, MW, y += 12, Ui.INK_SOFT, Ui.INK_SOFT);
        Ui.rule(g, MX, MX + MW, y += 14);
        if (shop) {
            y += 5;
            change(g, tr("desk.name", percent(r.rivals() * 100L)), percent(r.name() * 100L), y, "name|" + d.id());
            y += 8;
        } else y += 1;
        change(g, tr("desk.balance"), money(r.balance()), y += 4, "company|" + d.id());
        Ui.rule(g, MX, MX + MW, y += 14);
        // Cesta: kde firma je a čo ešte chýba k ďalšiemu stupňu.
        Ui.bold(g, font, tr("stage", r.stage().ordinal() + 1, tr("stage." + r.stage().name().toLowerCase(Locale.ROOT))), MX, y += 5, MW, Ui.INK);
        y += 13;
        for (Advisor.Goal goal : r.goals()) {
            String unit = goal.key().endsWith("days") ? "days" : goal.key().equals("places") ? "count" : "percent";
            line(g, tr("goal." + goal.key()), tr("goal.of." + unit, goal.now(), goal.goal()).getString(), MX, MW, y, Ui.INK_SOFT, goal.done() ? Ui.GREEN : Ui.INK);
            Parts.bar(g, MX, MX + MW, y + 12, goal.goal() == 0 ? 1 : goal.now() / (double) goal.goal(), goal.done() ? Ui.GREEN : Ui.INK);
            y += 19;
        }
        tips(g, d);
    }

    /** Riadok s číslom, ktoré sa dá pečaťou zmeniť; šípka hovorí, že sa naň kliká. */
    private void change(GuiGraphicsExtractor g, Component a, String b, int y, String id) {
        boolean hot = hot(MX - 3, y - 2, MW + 6, 13);
        line(g, a, b, MX, MW - 8, y, hot ? Ui.INK : Ui.INK_SOFT, Ui.INK);
        Ui.textRight(g, font, "›", MX + MW, y, hot ? Ui.INK : Ui.RED);
        zone(g, MX - 3, y - 2, MW + 6, 13, () -> pickNumber(id));
    }

    private static Component advice(Advisor.Tip t, String part) { return power("advice." + t.key() + part, t.args().stream().map(sk.realms.economy.world.PowerText::word).toArray()); }

    private void tips(GuiGraphicsExtractor g, Desk d) {
        List<Advisor.Tip> tips = d.report().tips();
        soft(g, tr("desk.todo"), DX, 6, DW);
        if (tips.isEmpty()) {
            Ui.wrap(g, font, tr("desk.fine"), DX, TOP, DW, Ui.INK, 5);
            return;
        }
        int on = Math.min(tip, tips.size() - 1), y = TOP, from = Math.min(scroll, Math.max(0, tips.size() - 2));
        for (int i = from; i < tips.size(); i++) {
            Advisor.Tip t = tips.get(i);
            Component title = advice(t, ""), why = advice(t, ".why");
            int h = Math.min(2, lines(title, DW, Ui.BOLD)) * 11 + (i == on || i < from + 2 ? Math.min(3, lines(why, DW, Ui.BODY)) * 11 : 0) + (t.gain() > 0 ? 11 : 0);
            if (y + h > FOOT - 6) break;
            int at = i, y0 = y;
            if (i == on) mark(g, DX - 8, y - 1, h);
            y += bold(g, title, DX, y, DW, i == on || hot(DX - 8, y0 - 3, DW + 8, h + 4) ? Ui.INK : 0xFFD4D7DB);
            if (i == on || i < from + 2) y += Ui.wrap(g, font, why, DX, y, DW, Ui.INK_SOFT, 3);
            if (t.gain() > 0) {
                Ui.text(g, font, tr("desk.gain", money(t.gain())), DX, y, DW, Ui.GREEN);
                y += 11;
            }
            zone(g, DX - 8, y0 - 3, DW + 8, h + 4, () -> pickTip(at));
            Ui.rule(g, DX, DX + DW, y + 3);
            y += 9;
        }
        Advisor.Tip t = tips.get(on);
        boolean can = t.go() != Advisor.Go.NONE;
        action(g, DX, DW, can ? power("advice." + t.key().split("\\.")[0] + ".do") : tr("desk.self"), can, () -> send(PowerRequest.ADVICE, d.id() + "|" + t.key(), on, 0, 0));
    }

    private int lines(Component c, int w, net.minecraft.network.chat.FontDescription f) { return font.split(Ui.in(f, c), w).size(); }

    private int bold(GuiGraphicsExtractor g, Component c, int x, int y, int w, int color) {
        var l = font.split(Ui.in(Ui.BOLD, c), w);
        for (int i = 0; i < Math.min(2, l.size()); i++) g.text(font, l.get(i), x, y + i * 11, color, false);
        return Math.min(2, l.size()) * 11;
    }

    // ---------------------------------------------------------------- zoznam a posuvník

    private interface Line { void draw(int index, int y, boolean on); }

    /** Zoznam s kolieskom a tenkým ukazovateľom, kde som. */
    private void list(GuiGraphicsExtractor g, int count, int on, int top, int step, int shown, Line line, java.util.function.IntConsumer pick) {
        scroll = Math.max(0, Math.min(scroll, count - shown));
        for (int i = 0; i < shown && scroll + i < count; i++) {
            int at = scroll + i, y = top + i * step;
            if (at == on) mark(g, MX - 6, y - 1, step - 3);
            line.draw(at, y, at == on || hot(MX - 6, y - 2, MW + 8, step));
            zone(g, MX - 6, y - 2, MW + 8, step, () -> pick.accept(at));
        }
        if (count > shown) {
            int h = shown * step, bar = Math.max(8, h * shown / count);
            g.fill(MX + MW + 6, top, MX + MW + 7, top + h, Ui.RAIL);
            g.fill(MX + MW + 6, top + (h - bar) * scroll / (count - shown), MX + MW + 7, top + (h - bar) * scroll / (count - shown) + bar, Ui.INK_SOFT);
        }
    }

    private void numbers(GuiGraphicsExtractor g, View v) {
        Ui.rule(g, MX, MX + MW, 17);
        Map<String, List<Num>> all = groups(v);
        List<String> keys = new ArrayList<>(all.keySet());
        Num n = number(v);
        if (n == null) {
            Ui.wrap(g, font, tr("search.none"), MX, TOP, MW, Ui.INK_SOFT, 4);
            return;
        }
        String at = all.containsKey(group) ? group : keys.getFirst();
        list(g, keys.size(), keys.indexOf(at), TOP + 1, STEP, SHOWN, (i, y, on) -> {
            List<Num> l = all.get(keys.get(i));
            Num first = l.getFirst();
            boolean held = v.pins.stream().anyMatch(p -> l.stream().anyMatch(x -> x.id().equals(p.id()))) || v.plans.stream().anyMatch(p -> l.stream().anyMatch(x -> x.id().equals(p.number())));
            line(g, lit(heading(l)), value(first, first.value()), MX, MW, y, on ? Ui.INK : 0xFFD4D7DB, on ? Ui.INK : Ui.INK_SOFT);
            Ui.text(g, font, held ? tr("held") : lit(l.size() > 1 ? String.join(", ", l.stream().map(SealScreen::label).limit(3).toList()) : note(first)), MX, y + 10, MW, held ? Ui.RED : Ui.INK_DISABLED);
        }, i -> pick(() -> {
            group = keys.get(i);
            number = "";
        }));
        detail(g, v, n, all.get(at));
    }

    /** Čo číslo je, keď je v skupine samo. */
    private static String note(Num n) { return n.subject().isEmpty() ? power(n.key() + ".sub").getString() : label(n); }

    private void detail(GuiGraphicsExtractor g, View v, Num n, List<Num> group) {
        Ui.bold(g, font, lit(heading(group)), DX, 6, DW, Ui.INK);
        int x = DX, y = 20;
        if (group.size() > 1) for (Num o : group) {
            String l = Ui.fit(font, label(o), 60);
            int w = Ui.width(font, l, Ui.BOLD);
            if (x + w > DX + DW) break;
            choice(g, lit(l), x, y, o == n, () -> pick(() -> number = o.id()));
            x += w + 9;
        } else soft(g, lit(note(n)), DX, y, DW);
        long to = written(n), shown = to < 0 ? n.value() : to;
        String was = value(n, n.value()), will = value(n, shown);
        boolean moved = to >= 0 && to != n.value();
        if (moved && Ui.width(font, was, Ui.TITLE) + Ui.width(font, will, Ui.TITLE) + 18 <= DW) {
            Ui.title(g, font, lit(was), DX, 42, DW, Ui.INK_SOFT);
            int w = Ui.width(font, was, Ui.TITLE);
            Ui.text(g, font, "→", DX + w + 5, 44, 10, Ui.INK_SOFT);
            Ui.title(g, font, lit(will), DX + w + 18, 42, DW, Parts.tone(to - n.value()));
        } else Ui.title(g, font, lit(will), DX, 42, DW, moved ? Parts.tone(to - n.value()) : Ui.INK);
        long lo = n.min(), hi = top(n);
        Parts.slider(g, DX, DX + DW, 68, hi == lo ? 0 : (shown - lo) / (double) (hi - lo));
        Ui.text(g, font, value(n, lo), DX, 79, 60, Ui.INK_DISABLED);
        Ui.textRight(g, font, value(n, hi), DX + DW, 79, Ui.INK_DISABLED);

        effect(g, v, n, shown, moved);

        Plan plan = v.plans.stream().filter(p -> p.number().equals(n.id())).findFirst().orElse(null);
        Pin pin = v.pins.stream().filter(p -> p.id().equals(n.id())).findFirst().orElse(null);
        x = DX;
        for (int i = 0; i < 4; i++) {
            int at = i;
            x += choice(g, tr("when." + i), x, 150, mode == i, () -> keep(() -> mode = at)) + 9;
        }
        if (mode == HOLD || mode == SLOWLY) {
            soft(g, tr(mode == HOLD ? "when.for" : "when.in"), DX, 167, 44);
            x = DX + 44;
            for (int i = 0; i < DAYS.length; i++) {
                int at = i;
                x += choice(g, lit(Integer.toString(DAYS[i])), x, 167, days == i, () -> keep(() -> days = at)) + 11;
            }
            soft(g, tr("when.days"), x - 3, 167, 30);
        } else Ui.text(g, font, tr(mode == ONCE ? "when.once" : "when.lock"), DX, 167, DW, Ui.INK_DISABLED);
        Ui.rule(g, DX, DX + 64, 195);
        if (typed.isEmpty() && !box.isFocused()) Ui.text(g, font, tr("exact"), DX, 184, 64, Ui.INK_DISABLED);
        String state = plan != null ? tr("by_plan").getString() : pin == null ? "" : pin.mode() == SealBook.LOCK ? tr("by_lock").getString() : tr("by_you", in(pin.until() - v.day)).getString();
        Ui.textRight(g, font, Ui.fit(font, state, DW - 70), DX + DW, 184, Ui.RED);
        action(g, DX, DW, to >= 0 ? tr(mode == SLOWLY ? "slowly" : "set", value(n, to)) : tr("write"), to >= 0, this::apply);
    }

    /** Odošle zmenu podľa toho, ako má platiť. */
    public void apply() {
        Num n = number(view());
        long to = written(n);
        if (to < 0) return;
        if (mode == SLOWLY) send(PowerRequest.PLAN, n.id(), SealBook.WAVE, PowerRequest.flags(DAYS[days], true, true), to);
        else send(PowerRequest.SET, n.id(), mode == ONCE ? SealBook.RELEASE : mode == HOLD ? SealBook.HOLD : SealBook.LOCK, mode == HOLD ? DAYS[days] : 0, to);
    }

    private void effect(GuiGraphicsExtractor g, View v, Num n, long to, boolean moved) {
        soft(g, tr("effect"), DX, 93, DW);
        List<long[]> curve = v.effects.getOrDefault(n.id(), List.of());
        if (curve.isEmpty()) {
            Ui.wrap(g, font, tr("effect." + type(n)), DX, 105, DW, Ui.INK, 3);
            return;
        }
        long[] a = curve.getFirst(), b = a;
        for (long[] p : curve) {
            b = p;
            if (p[0] >= to) break;
            a = p;
        }
        double t = !moved || b[0] == a[0] ? 0 : Math.max(0, Math.min(1, (to - a[0]) / (double) (b[0] - a[0])));
        long gain = moved ? Math.round(a[1] + (b[1] - a[1]) * t) : 0, people = moved ? Math.round(a[2] + (b[2] - a[2]) * t) : 0;
        line(g, tr("effect.profit"), signed(gain), DX, DW, 105, Ui.INK, Parts.tone(gain));
        line(g, tr("effect.people"), (people > 0 ? "+" : people < 0 ? "−" : "") + Math.abs(people), DX, DW, 117, Ui.INK, Parts.tone(people));
        Ui.text(g, font, tr(type(n).equals("name") ? "effect.name.how" : gain < 0 ? "effect.price.less" : "effect.price.more"), DX, 131, DW, Ui.INK_SOFT);
    }

    // ---------------------------------------------------------------- udalosti a osudy

    private void events(GuiGraphicsExtractor g, View v) {
        soft(g, tr("events.what"), MX, 6, MW);
        int six = SealBook.Event.values().length, count = six + v.fates.size(), on = fate >= 0 && fate < v.fates.size() ? six + fate : Math.max(0, event);
        list(g, count, on, TOP + 1, STEP, SHOWN, (i, y, hot) -> {
            Fate f = i < six ? null : v.fates.get(i - six);
            Ui.text(g, font, f == null ? tr("event." + i) : lit(fateName(f.kind())), MX, y, MW, hot ? Ui.INK : 0xFFD4D7DB);
            Ui.text(g, font, f == null ? tr("event.city") : lit(word(f.word()) + (f.note().isEmpty() ? "" : ", " + word(f.note()))), MX, y + 10, MW, Ui.INK_DISABLED);
        }, i -> {
            if (i < six) pickEvent(i);
            else pickFate(i - six);
        });
        if (on >= six) {
            Fate f = v.fates.get(on - six);
            boolean bid = f.kind() <= SealBook.Fate.BID_LOSE.ordinal();
            bold(g, lit(fateName(f.kind())), DX, 6, DW, Ui.INK);
            Ui.wrap(g, font, lit(word(f.word()) + (f.note().isEmpty() ? "" : ", " + word(f.note()))), DX, 32, DW, Ui.INK_SOFT, 2);
            Ui.wrap(g, font, tr("future.fate_note"), DX, 66, DW, Ui.INK, 5);
            if (bid) line(g, tr("future.when"), tr("future.at_end").getString(), DX, DW, 150, Ui.INK_SOFT, Ui.INK);
            else {
                soft(g, tr("when.in"), DX, 150, 44);
                int x = DX + 44;
                for (int i = 0; i < DAYS.length; i++) {
                    int at = i;
                    x += choice(g, lit(Integer.toString(DAYS[i])), x, 150, days == i, () -> keep(() -> days = at)) + 11;
                }
                soft(g, tr("when.days"), x - 3, 150, 30);
            }
            tick(g, tr("future.tell"), 172, news, () -> news = !news);
            action(g, DX, DW, tr("plan"), true, () -> send(PowerRequest.FATE, f.subject(), f.kind(), PowerRequest.flags(DAYS[days], true, news), 0));
            return;
        }
        Ui.title(g, font, tr("event." + on), DX, 4, DW, Ui.INK);
        Ui.wrap(g, font, tr("event." + on + ".why"), DX, 26, DW, Ui.INK, 5);
        soft(g, tr("events.strength"), DX, 100, DW);
        int x = DX;
        for (int i = 1; i <= 3; i++) {
            int at = i;
            x += choice(g, tr("strength." + i), x, 114, strength == i, () -> keep(() -> strength = at)) + 12;
        }
        if (v.ownBank) tick(g, tr("events.spare"), 142, spare, () -> spare = !spare);
        tick(g, tr("events.news"), 156, news, () -> news = !news);
        Ui.wrap(g, font, tr("events.note"), DX, 176, DW, Ui.INK_DISABLED, 2);
        action(g, DX, DW, confirm ? tr("start_confirm") : tr("start." + on), true, () -> {
            if (confirm) send(PowerRequest.EVENT, "", on, PowerRequest.flags(0, spare && view().ownBank, news), strength);
            else confirm = true;
        });
    }

    private void tick(GuiGraphicsExtractor g, Component text, int y, boolean on, Runnable change) {
        g.fill(DX, y + 1, DX + 8, y + 9, Ui.INK_SOFT);
        g.fill(DX + 1, y + 2, DX + 7, y + 8, 0xFF14161A);
        if (on) g.fill(DX + 2, y + 3, DX + 6, y + 7, Ui.RED);
        Ui.text(g, font, text, DX + 13, y, DW - 13, on ? Ui.INK : Ui.INK_SOFT);
        zone(g, DX, y - 1, DW, 13, () -> keep(change));
    }

    private static String fateName(int kind) { return power("power.fate." + SealBook.Fate.values()[kind].name().toLowerCase(Locale.ROOT)).getString(); }

    // ---------------------------------------------------------------- čo hráči nevidia

    private void secrets(GuiGraphicsExtractor g, View v) {
        soft(g, tr("info.hidden"), MX, 6, MW);
        list(g, v.secrets.size(), -1, TOP + 1, STEP, SHOWN, (i, y, hot) -> {
            Row r = v.secrets.get(i);
            Ui.text(g, font, secretName(r), MX, y, MW, Ui.INK);
            Ui.text(g, font, secret(r.value()), MX, y + 10, MW, r.changeBps() == sk.realms.economy.power.PressBook.FLAT ? Ui.INK_SOFT : Parts.tone(r.changeBps()));
        }, i -> { });
        soft(g, tr("info.how"), DX, 6, DW);
        int y = TOP;
        for (int i = 0; i < 4; i++) y += Ui.wrap(g, font, tr("info." + i), DX, y, DW, i == 3 ? Ui.INK_SOFT : Ui.INK, 5) + 6;
    }

    /** Pri magnátovi aj druh ťahu ({@code h:}), aby v druhom riadku ostala len hodina. */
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

    private static String title(SealBook.Entry e) {
        if (e.number.isEmpty()) return power(e.word).getString();
        if (!e.subject.startsWith("i:")) return power(e.word).getString();
        return power(e.word, power("seal.good." + (e.word.endsWith("demand") ? "loc." : "gen.") + e.subject.substring(e.subject.lastIndexOf(':') + 1))).getString();
    }

    private String after(SealBook.Entry e) { return !e.number.isEmpty() ? value(e.unit, e.after) : e.strength > 0 ? tr("strength.of." + e.strength).getString() : ""; }

    private void log(GuiGraphicsExtractor g, View v) {
        soft(g, tr("log.mine"), MX, 6, MW);
        if (v.log.isEmpty()) {
            Ui.wrap(g, font, tr("log.none"), MX, TOP, MW, Ui.INK_SOFT, 4);
            return;
        }
        SealBook.Entry on = v.log.stream().filter(e -> e.id == entry).findFirst().orElse(v.log.getFirst());
        list(g, v.log.size(), v.log.indexOf(on), TOP + 1, STEP, SHOWN, (i, y, hot) -> {
            SealBook.Entry e = v.log.get(i);
            line(g, lit(title(e)), after(e), MX, MW, y, hot ? Ui.INK : 0xFFD4D7DB, Ui.INK_SOFT);
            Ui.text(g, font, tr("log.day", e.day).getString() + (e.undone ? ", " + tr("log.undone").getString() : ""), MX, y + 10, MW, Ui.INK_DISABLED);
        }, i -> pick(() -> entry = v.log.get(i).id));
        bold(g, lit(title(on)), DX, 6, DW, Ui.INK);
        if (!on.subject.isEmpty() && !on.subject.startsWith("i:")) Ui.wrap(g, font, lit(word(on.subject)), DX, 32, DW, Ui.INK_SOFT, 2);
        if (!on.number.isEmpty()) {
            line(g, tr("log.before"), value(on.unit, on.before), DX, DW, 66, Ui.INK_SOFT, Ui.INK);
            line(g, tr("log.after"), value(on.unit, on.after), DX, DW, 79, Ui.INK_SOFT, Ui.INK);
        } else if (on.strength > 0) line(g, tr("events.strength"), after(on), DX, DW, 66, Ui.INK_SOFT, Ui.INK);
        String until = on.undone ? "undone" : on.mode == SealBook.LOCK ? "lock" : on.mode == SealBook.HOLD ? "hold" : on.mode < 0 ? "plan" : "once";
        Ui.wrap(g, font, tr("log.mode." + until, on.until), DX, 98, DW, Ui.INK, 3);
        Ui.wrap(g, font, tr("events.log"), DX, 150, DW, Ui.INK_DISABLED, 3);
        if (!on.undone && (!on.number.isEmpty() || v.plans.stream().anyMatch(p -> p.entry() == on.id)))
            action(g, DX, DW, tr(on.number.isEmpty() ? "undo_plan" : "undo", on.number.isEmpty() ? "" : value(on.unit, on.before)), true, () -> send(PowerRequest.UNDO, "", 0, 0, on.id));
    }
}
