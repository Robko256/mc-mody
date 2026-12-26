package sk.realms.economy.client;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.PowerMenu;
import sk.realms.economy.net.PowerRequest;
import sk.realms.economy.net.PowerSnapshot.Done;
import sk.realms.economy.net.PowerSnapshot.Target;
import sk.realms.economy.net.PowerSnapshot.View;
import sk.realms.economy.power.Might;
import sk.realms.economy.power.Might.Aim;
import sk.realms.economy.power.Might.Flag;
import sk.realms.economy.power.Might.Unit;
import sk.realms.economy.power.PressBook;

/**
 * Moc operátora (docs/economy/60): vľavo svet a osem mocí skupiny do kruhu, vpravo sila, trvanie, správa v novinách a čo sa stane.
 * Okno sa otvorí rovno na tom, na čo sa operátor pozeral.
 */
public final class MightScreen extends PowerScreen {
    public enum Page { ALL, RING, LOG, SECRETS }

    private static final int ORANGE = 0xFFFF9B47, PANEL = 0xF60C0E14, BAR = 0xD20C0E14, TILE = 0xC80C0E14, KEY = 0xFF272A33, KEY_HOT = 0xFF383C47, HEAD = 22, ROW = 19;
    private static final Identifier[] GROUPS = {HubPages.item("minecraft", "lantern"), HubPages.icon("people"), HubPages.icon("crate"), HubPages.icon("coins"), HubPages.icon("stats"),
            HubPages.icon("house"), HubPages.item("minecraft", "nether_star"), HubPages.item("minecraft", "ender_eye")};

    private Page page;
    private int group, chosen = -1, step = 1, time = 1, scroll;
    private boolean tell = true, picking;
    private final Map<Aim, String> targets = new EnumMap<>(Aim.class);
    private String query = "";
    private EditBox search;
    /** Kedy sa kruh začal rozkladať a kedy sa spustila posledná moc. */
    private long since = Util.getMillis(), fired;
    private boolean waiting;

    public MightScreen(PowerMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "might"); }

    @Override protected List<Component> tabs() { return List.of(title); }
    @Override protected boolean fullPage() { return true; }

    // ---------------------------------------------------------------- pohyb po okne (volá ho aj scenár snímok)

    public void show(Page to) {
        pick(() -> {
            page = to;
            scroll = 0;
            since = Util.getMillis();
        });
    }

    public void open(int to) {
        pick(() -> {
            page = Page.RING;
            group = to;
            chosen = -1;
            since = Util.getMillis();
        });
    }

    public void choose(Might m) {
        if (page != Page.RING || group != m.group()) open(m.group());
        pick(() -> {
            chosen = m.ordinal();
            step = time = 1;
            scroll = 0;
            query = "";
            List<Target> l = list(m);
            if (l.size() == 1) targets.put(m.aim, l.getFirst().id());
            picking = asks(m) && target(m) == null;
        });
    }

    public void aim(int i) { pick(() -> { targets.put(might().aim, list(might()).get(i).id()); picking = false; }); }

    public void force(int s, int t, boolean news) { pick(() -> { step = s; time = t; tell = news; }); }

    // ---------------------------------------------------------------- výber

    private Might might() { return chosen < 0 ? null : Might.values()[chosen]; }

    private static boolean asks(Might m) { return m.aim != Aim.NONE && m.aim != Aim.TEXT; }

    private List<Target> list(Might m) { return view().targets.getOrDefault(m.aim, List.of()); }

    private Target target(Might m) {
        String id = targets.get(m.aim);
        return id == null ? null : list(m).stream().filter(t -> t.id().equals(id)).findFirst().orElse(null);
    }

    private long now(Might m) {
        Target t = target(m);
        return t == null ? view().now.getOrDefault(m.key(), 0L) : t.now();
    }

    private long strength(Might m) {
        if (box != null && m.strong() && !box.getValue().isEmpty()) {
            long v = PlayerBankScreen.parse(box.getValue(), m.unit == Unit.PERCENT);
            if (v >= 0) return Math.min(Might.MAX, v);
        }
        return m.step(step, now(m));
    }

    private static String say(Might m, long v) {
        return switch (m.unit) {
            case EURO -> money(v);
            case PERCENT -> percent(v);
            case PEOPLE -> tr0("unit.people", number(v));
            case DAYS -> days(v);
            case PIECES -> m == Might.SCHOOL ? tr0("unit.level", v) : tr0("unit.pieces", number(v));
            default -> "";
        };
    }

    private static String number(long v) {
        String s = money(v);
        return s.substring(0, s.length() - 2);
    }

    private static String tr0(String key, Object... args) { return Component.translatable("realms_economy.might." + key, args).getString(); }

    private static String text(Might m, String part, Object... args) { return Component.translatable(m.text(part), args).getString(); }

    public void run() {
        Might m = might();
        if (m == null || asks(m) && target(m) == null) return;
        if (m.is(Flag.FINAL) && !confirm) {
            confirm = true;
            return;
        }
        confirm = false;
        waiting = true;
        long v = strength(m);
        send(PowerRequest.MIGHT, m.aim == Aim.TEXT ? search.getValue() : asks(m) ? target(m).id() : "", m.ordinal(), PowerRequest.flags(m.lasting() ? time : 0, tell && !m.is(Flag.QUIET)), v);
        // Stupne sa počítajú z dnešnej hodnoty a tá sa práve zmenila: v poli ostane, čo sa spustilo.
        if (m.is(Flag.OF_NOW)) typed = Long.toString(v);
    }

    // ---------------------------------------------------------------- rozloženie

    private int pw() { return Math.max(164, Math.min(216, width / 3)); }
    private int left() { return -leftPos; }
    private int top() { return -topPos; }
    private int px() { return left() + width - pw(); }
    private boolean low() { return height < 300; }

    @Override
    protected void widgets(int tab, View v) {
        search = null;
        if (page == null) start(v);
        if (waiting && v.messageOk && !v.message.isEmpty()) {
            fired = Util.getMillis();
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BEACON_POWER_SELECT, 1F));
        }
        waiting = false;
        Might m = might();
        if (page != Page.RING || m == null) return;
        int x = px() + 14, w = pw() - 28;
        if (picking) {
            search = field(x + 5, top() + HEAD + 48, w - 10, 24, query);
            search.setResponder(t -> {
                query = t;
                scroll = 0;
            });
            return;
        }
        if (m.aim == Aim.TEXT) {
            search = field(x + 5, targetY() + 5, w - 10, 60, query);
            search.setResponder(t -> query = t);
        }
        if (m.strong() && m.unit != Unit.WORD) {
            box = field(x + w - 60, strengthY() + 23, 54, 9, typed);
            box.setFilter(s -> s.matches(m.unit == Unit.PERCENT ? "[0-9]*([.,][0-9]{0,2})?" : "[0-9]*"));
            box.setResponder(s -> {
                typed = s;
                confirm = false;
            });
        }
    }

    /** Prvé otvorenie: skupina a cieľ podľa toho, na čo sa operátor pozeral. */
    private void start(View v) {
        for (var e : v.targets.entrySet()) for (Target t : e.getValue()) if (!v.aimed.isEmpty() && aimed(t)) targets.put(e.getKey(), t.id());
        page = targets.isEmpty() ? Page.ALL : Page.RING;
        group = targets.isEmpty() ? 0 : home(v);
    }

    private static int home(View v) { return v.aimed.startsWith("c|") ? 0 : v.aimed.startsWith("b|") ? 3 : 1; }

    private boolean aimed(Target t) { return t.id().equals(view().aimed) || view().aimed.equals("b|" + t.id()); }

    /** Pole bez rámu; podklad pod ním kreslí okno. */
    private EditBox field(int x, int y, int w, int max, String text) {
        EditBox b = new EditBox(font, gx(x), gy(y), w, 10, tr("search"));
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
        if (e.isEscape() && page == Page.RING && picking && target(might()) != null) {
            pick(() -> picking = false);
            return true;
        }
        return super.keyPressed(e);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (dy == 0) return super.mouseScrolled(x, y, dx, dy);
        scroll = Math.max(0, scroll + (dy < 0 ? 1 : -1));
        return true;
    }

    // ---------------------------------------------------------------- kreslenie

    private Runnable loud(Runnable r) {
        return () -> {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1F));
            r.run();
        };
    }

    private static Identifier art(Might m) {
        String[] at = m.icon.split("/", 2);
        return switch (at[0]) {
            case "menu" -> HubPages.icon(at[1]);
            case "block" -> Identifier.withDefaultNamespace("textures/block/" + at[1] + ".png");
            default -> at[1].startsWith(RealmsEconomy.MODID) ? HubPages.item(RealmsEconomy.MODID, at[1].substring(at[1].indexOf(':') + 1)) : HubPages.item("minecraft", at[1]);
        };
    }

    private float grown(int delay, int length) {
        float t = Math.max(0, Math.min(1, (Util.getMillis() - since - delay) / (float) length));
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    /** Celé okno je podklad, aby polia na písanie ostali nad ním. */
    @Override protected void drawTabBackground(GuiGraphicsExtractor g, int tab) { super.drawTab(g, tab); }

    @Override protected void drawTab(GuiGraphicsExtractor g, int tab) { }

    @Override
    protected void draw(GuiGraphicsExtractor g, int tab, View v) {
        int l = left(), t = top();
        if (page != Page.RING) g.fill(l, t, l + width, t + height, 0xF2121419);
        switch (page) {
            case ALL -> all(g);
            case RING -> {
                ring(g);
                panel(g, v);
            }
            case LOG -> log(g, v);
            case SECRETS -> secrets(g, v);
        }
        bar(g, v);
    }

    private void bar(GuiGraphicsExtractor g, View v) {
        int l = left(), t = top(), r = l + width, y = t + 7, x = l + 8;
        g.fill(l, t, r, t + HEAD, BAR);
        Might m = page == Page.RING ? might() : null;
        Target at = m != null && asks(m) ? target(m) : null;
        boolean aimed = page == Page.RING && group == home(v) && !aimedName(v).isEmpty();
        String name = at != null ? word(at.word()) : page == Page.RING ? m == null && aimed ? aimedName(v) : tr0("group." + Might.group(group)) : tr("title." + page.name().toLowerCase(Locale.ROOT)).getString();
        int room = Math.max(60, width - pw() - 150);
        name = Ui.fit(font, name, room, Ui.BOLD);
        Ui.bold(g, font, lit(name), x, y, room, Ui.INK);
        String sub = at != null && aimed(at) || m == null && aimed ? tr("aimed").getString() : "";
        if (!sub.isEmpty() && width > 500) Ui.text(g, font, sub, x + Ui.width(font, name, Ui.BOLD) + 6, y, 80, Ui.INK_SOFT);
        int right = page == Page.RING ? px() - 8 : r - 8;
        for (Page p : List.of(Page.LOG, Page.ALL)) {
            if (p == page) continue;
            String s = tr("title." + p.name().toLowerCase(Locale.ROOT) + ".short").getString();
            int w = Ui.width(font, s, Ui.BOLD);
            boolean hot = zone(right - w - 4, t, w + 8, HEAD, loud(() -> show(p)));
            Ui.boldRight(g, font, s, right, y, hot ? ORANGE : Ui.INK_SOFT);
            right -= w + 14;
        }
        if (page == Page.RING) {
            Status said = status();
            if (said == null) {
                Ui.boldRight(g, font, tr("endless").getString(), r - 8, y, Ui.INK);
                Ui.bold(g, font, tr("emperor"), px() + 14, y, 60, ORANGE);
            } else {
                g.fill(px(), t, r, t + HEAD, said.ok() ? ORANGE : 0xFF8E2F2F);
                Ui.snug(g, font, said.text().getString(), (px() + r) / 2, y, pw() - 12, said.ok() ? 0xFF16120C : Ui.INK, Ui.BOLD);
            }
        }
    }

    private String aimedName(View v) {
        for (var e : targets.entrySet()) for (Target t : v.targets.getOrDefault(e.getKey(), List.of())) if (aimed(t)) return word(t.word());
        return "";
    }

    /** Všetkých 64 v stĺpcoch podľa skupín. */
    private void all(GuiGraphicsExtractor g) {
        int w = Math.min(width - 16, 660), x0 = left() + (width - w) / 2, y0 = top() + HEAD + 8, cw = w / 8, head = 24, rh = (height - HEAD - 16 - head) / 8;
        for (int i = 0; i < 8; i++) {
            int x = x0 + i * cw, to = i;
            float in = grown(i * 30, 260);
            int dy = Math.round((1 - in) * 14);
            boolean hot = zone(x, y0, cw - 3, head - 3, loud(() -> open(to)));
            g.fill(x, y0 + dy, x + cw - 3, y0 + head - 3 + dy, hot ? 0xFFFFB878 : ORANGE);
            String name = tr0("group." + Might.group(i));
            boolean pic = cw >= 62;
            if (pic) PageScreen.pic(g, GROUPS[i], x + 6, y0 + 3 + dy, 14, 14);
            Ui.snug(g, font, name, x + (cw - 3 + (pic ? 18 : 0)) / 2, y0 + 7 + dy, cw - (pic ? 26 : 6), 0xFF16120C, Ui.BOLD);
            for (int j = 0; j < 8; j++) {
                Might m = Might.of(i, j);
                int y = y0 + head + j * rh;
                float mine = grown(60 + i * 30 + j * 22, 260);
                if (mine <= 0) continue;
                boolean over = zone(x, y, cw - 3, rh - 3, loud(() -> choose(m)));
                int up = over ? 1 : 0;
                g.fill(x, y, x + cw - 3, y + rh - 3, over ? WHITE() : KEY & 0xFFFFFF | Math.round(255 * mine) << 24);
                int s = Math.min(16, rh - 17);
                if (s >= 8) PageScreen.pic(g, art(m), x + (cw - 3 - s) / 2, y + 3 - up, s, s);
                Ui.snug(g, font, text(m, "name"), x + (cw - 3) / 2, y + rh - 14, cw - 7, over ? 0xFF16181D : Ui.INK, Ui.BOLD);
            }
        }
    }

    private static int WHITE() { return 0xFFF1EFE9; }

    /** Osem mocí do kruhu nad svetom; dole prepínač skupín. */
    private void ring(GuiGraphicsExtractor g) {
        int w = width - pw(), l = left(), t = top(), foot = 24, cx = l + w / 2, cy = t + HEAD + (height - HEAD - foot) / 2;
        int tw = Math.max(60, Math.min(78, w * 18 / 100)), th = Math.min(46, (height - HEAD - foot) / 6 + 4);
        int rx = w / 2 - tw / 2 - 12, ry = (height - HEAD - foot) / 2 - th / 2 - 6;
        for (int i = 0; i < 8; i++) {
            Might m = Might.of(group, i);
            float in = grown(i * 28, 300);
            double a = Math.PI * 2 * i / 8 - Math.PI / 2 - (1 - in) * 0.9;
            int x = cx + (int) Math.round(Math.cos(a) * rx * in) - tw / 2, y = cy + (int) Math.round(Math.sin(a) * ry * in) - th / 2;
            boolean on = chosen == m.ordinal(), hot = zone(x, y, tw, th, loud(() -> choose(m)));
            boolean runs = view().acts.stream().anyMatch(d -> d.runs() && d.might() == m.ordinal());
            if (on) {
                // Po spustení sa od dlaždice rozbehne obrys.
                float p = (Util.getMillis() - fired) / 700F;
                if (p < 1) for (int k = 0; k < 2; k++) {
                    float q = p - k * 0.18F;
                    if (q <= 0) continue;
                    int o = Math.round(q * 34), c = Math.round((1 - q) * 230) << 24 | ORANGE & 0xFFFFFF;
                    frame(g, x - o, y - o, x + tw + o, y + th + o, c);
                }
            }
            g.fill(x, y, x + tw, y + th, on ? WHITE() : hot ? 0xE6272A33 : TILE);
            int s = 16, up = hot && !on ? 1 : 0;
            PageScreen.pic(g, art(m), x + (tw - s) / 2, y + (th - 28) / 2 - up, s, s);
            Ui.snug(g, font, text(m, "name"), x + tw / 2, y + (th - 28) / 2 + 20, tw - 6, on ? 0xFF16181D : Ui.INK, Ui.BOLD);
            if (runs) g.fill(x, y + th - 2, x + tw, y + th, ORANGE);
        }
        int y = t + height - foot, gw = w / 8;
        g.fill(l, y, l + w, y + foot, PANEL | 0xFF000000);
        for (int i = 0; i < 8; i++) {
            int x = l + i * gw, to = i;
            boolean on = i == group, hot = zone(x, y, gw, foot, loud(() -> open(to)));
            if (on) g.fill(x, y, x + gw, y + 2, ORANGE);
            String name = tr0("group." + Might.group(i));
            boolean pic = gw >= 50;
            int wide = Math.min(gw - (pic ? 18 : 4), Ui.width(font, name, Ui.BOLD)), at = x + (gw - wide - (pic ? 14 : 0)) / 2;
            if (pic) PageScreen.pic(g, GROUPS[i], at, y + 6, 12, 12);
            Ui.snug(g, font, name, at + (pic ? 15 : 0) + wide / 2, y + 8, wide + 1, on ? Ui.INK : hot ? ORANGE : Ui.INK_SOFT, Ui.BOLD);
        }
    }

    private static void frame(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int c) {
        g.fill(x0, y0, x1, y0 + 2, c);
        g.fill(x0, y1 - 2, x1, y1, c);
        g.fill(x0, y0 + 2, x0 + 2, y1 - 2, c);
        g.fill(x1 - 2, y0 + 2, x1, y1 - 2, c);
    }

    // ---------------------------------------------------------------- pravý panel

    private int whatLines() { return font.split(Ui.in(Ui.BODY, text(might(), "what")), pw() - 28).size(); }

    private int targetY() { return top() + HEAD + 31 + Math.min(2, whatLines()) * 10 + (low() ? 0 : 4); }

    private int strengthY() {
        Might m = might();
        int y = targetY() + (m.aim == Aim.NONE ? 0 : low() ? 23 : 28);
        return y + (low() ? 0 : 13);
    }

    private void panel(GuiGraphicsExtractor g, View v) {
        int x0 = px(), t = top(), x = x0 + 14, w = pw() - 28, b = t + height;
        g.fill(x0, t + HEAD, x0 + pw(), b, PANEL);
        Might m = might();
        if (m == null) {
            Ui.tight(g, font, tr0("group." + Might.group(group)), x, t + HEAD + 12, w, Ui.INK, Ui.BIG);
            Ui.wrap(g, font, tr("choose"), x, t + HEAD + 34, w, Ui.INK_SOFT, 4);
            running(g, v, x, t + HEAD + 70, w, b - 10);
            return;
        }
        Ui.tight(g, font, text(m, "name"), x, t + HEAD + 10, w, Ui.INK, Ui.BIG);
        if (picking) {
            targets(g, m, x, t + HEAD + 30, w, b - 8);
            return;
        }
        Ui.wrap(g, font, lit(text(m, "what")), x, t + HEAD + 29, w, Ui.INK_SOFT, 2);
        int y = targetY();
        Target at = asks(m) ? target(m) : null;
        if (asks(m)) {
            boolean hot = zone(x, y, w, 20, loud(() -> pick(() -> { picking = true; scroll = 0; query = ""; })));
            g.fill(x, y, x + w, y + 20, hot ? KEY_HOT : KEY);
            String change = tr("change").getString();
            int cw = Ui.width(font, change);
            Ui.bold(g, font, lit(at == null ? tr("whom").getString() : word(at.word())), x + 6, y + 6, w - cw - 18, Ui.INK);
            Ui.textRight(g, font, change, x + w - 6, y + 6, hot ? ORANGE : Ui.INK_SOFT);
        } else if (m.aim == Aim.TEXT) {
            g.fill(x, y, x + w, y + 20, KEY);
            g.fill(x, y + 18, x + w, y + 20, ORANGE);
            if (query.isEmpty() && !search.isFocused()) Ui.text(g, font, tr("headline.hint"), x + 5, y + 5, w - 10, Ui.INK_SOFT);
        }
        y += m.aim == Aim.NONE ? 0 : low() ? 23 : 28;
        if (m.strong()) {
            if (!low()) {
                Ui.bold(g, font, tr(worded(m) ? "strength" : "how_much"), x, y, w, Ui.INK);
                y += 13;
            }
            String[] names = new String[3];
            for (int i = 0; i < 3; i++) names[i] = worded(m) ? tr0(m.unit == Unit.WORD ? m.key() + ".force." + i : "force." + i) : say(m, m.step(i, now(m)));
            boolean own = box != null && !box.getValue().isEmpty();
            keys(g, x, y, w, names, own ? -1 : step, i -> pick(() -> step = i));
            y += 21;
            if (box != null) {
                Ui.text(g, font, tr("exactly"), x, y + 2, w - 70, Ui.INK_SOFT);
                g.fill(x + w - 66, y - 1, x + w, y + 13, KEY);
                g.fill(x + w - 66, y + 12, x + w, y + 14, ORANGE);
                if (!own && !box.isFocused()) Ui.text(g, font, say(m, strength(m)), x + w - 60, y + 2, 58, Ui.INK);
                else Ui.textRight(g, font, m.unit == Unit.PERCENT ? "%" : m.unit == Unit.EURO ? "€" : "", x + w - 4, y + 2, Ui.INK_SOFT);
                y += low() ? 17 : 22;
            }
        }
        if (m.lasting()) {
            if (!low()) {
                Ui.bold(g, font, tr("how_long"), x, y, w, Ui.INK);
                y += 13;
            }
            keys(g, x, y, w, new String[]{tr0("time.0"), tr0("time.1"), tr0("time.2"), tr0("time.3")}, time, i -> keep(() -> time = i));
            y += low() ? 21 : 26;
        }
        if (m == Might.SEE_ALL && v.seeing) {
            keys(g, x, y, w, new String[]{tr0("reveal")}, 0, i -> show(Page.SECRETS));
            y += 26;
        }
        if (!m.is(Flag.QUIET)) {
            if (!low()) {
                Ui.bold(g, font, tr("told"), x, y, w, Ui.INK);
                y += 13;
            }
            keys(g, x, y, w, new String[]{tr0("told.0"), tr0("told.1")}, tell ? 1 : 0, i -> keep(() -> tell = i == 1));
            y += low() ? 21 : 28;
        }
        int floor = b - 40;
        List<?> lines = font.split(Ui.in(Ui.BODY, after(m, at)), w - 9);
        int n = Math.max(1, Math.min(lines.size(), (floor - y) / 10));
        if (floor - y >= 10) {
            g.fill(x, y, x + 2, y + n * 10, ORANGE);
            Ui.wrap(g, font, lit(after(m, at)), x + 9, y + 1, w - 9, Ui.INK, n);
        }
        boolean can = !asks(m) || at != null;
        int by = b - 36;
        boolean hot = can && zone(x, by, w, 21, loud(this::run));
        g.fill(x, by, x + w, by + 21, !can ? KEY : confirm ? ORANGE : hot ? 0xFFFFFFFF : WHITE());
        Ui.snug(g, font, tr(confirm ? "sure" : "run").getString(), x + w / 2, by + 6, w - 8, can ? 0xFF16181D : Ui.INK_DISABLED, Ui.BOLD);
        Ui.snug(g, font, tr(m.is(Flag.FINAL) ? "final" : "undoable").getString(), x + w / 2, b - 12, w, Ui.INK_SOFT, Ui.BODY);
    }

    /** Percentá zmeny sa volia slovom, ostatné rovno číslom. */
    private static boolean worded(Might m) { return m.unit == Unit.WORD || m.unit == Unit.PERCENT && !m.is(Flag.EXACT); }

    private void keys(GuiGraphicsExtractor g, int x, int y, int w, String[] names, int on, java.util.function.IntConsumer set) {
        int n = names.length, kw = (w - (n - 1) * 3) / n;
        for (int i = 0; i < n; i++) {
            int at = x + i * (kw + 3), to = i;
            boolean hot = zone(at, y, kw, 18, loud(() -> set.accept(to)));
            g.fill(at, y, at + kw, y + 18, i == on ? ORANGE : hot ? KEY_HOT : KEY);
            Ui.snug(g, font, names[i], at + kw / 2, y + 5, kw - 4, i == on ? 0xFF16120C : Ui.INK, Ui.BOLD);
        }
    }

    /** Čo sa stane, jednou vetou a s dnešnými číslami. */
    private String after(Might m, Target at) {
        long v = strength(m), now = now(m);
        String who = at == null ? "" : word(at.word()), much = say(m, v), was = m.unit == Unit.NONE ? "" : say(m, now);
        return switch (m) {
            case RUN -> at == null ? text(m, "what") : text(m, v > at.hint() ? "after" : "after_ok", much, who, percent(at.hint()));
            case REPRICE -> text(m, v == 10_000 ? "after_same" : v > 10_000 ? "after" : "after_low", much, who);
            case SOAR, RUMOUR -> text(m, "after", much, who, money(now), money(Math.round(now * (10_000 + v) / 10_000.0)));
            case SINK -> text(m, "after", much, who, money(now), money(Math.round(now * Math.max(100, 10_000 - v) / 10_000.0)));
            case TRUE_PRICE -> at == null ? text(m, "what") : text(m, "after", much, who, money(now), money(at.hint()));
            case ATTACK -> text(m, "after." + (v <= 1 ? 0 : v == 2 ? 1 : 2), who);
            default -> text(m, "after", much, who, was);
        };
    }

    private void targets(GuiGraphicsExtractor g, Might m, int x, int y, int w, int b) {
        Ui.text(g, font, tr("whom." + m.aim.name().toLowerCase(Locale.ROOT)), x, y, w, Ui.INK_SOFT);
        List<Target> all = list(m);
        if (all.isEmpty()) {
            Ui.wrap(g, font, tr("none." + (m.aim == Aim.BID || m.aim == Aim.SHARE || m.aim == Aim.LOAN || m.aim == Aim.SHOP ? m.aim.name().toLowerCase(Locale.ROOT) : "any")), x, y + 40, w, Ui.INK, 5);
        }
        g.fill(x, y + 14, x + w, y + 30, KEY);
        if (query.isEmpty() && !search.isFocused()) Ui.text(g, font, tr("search"), x + 5, y + 18, w - 10, Ui.INK_DISABLED);
        String q = plain(query);
        List<Target> l = q.isBlank() ? all : all.stream().filter(t -> plain(word(t.word())).contains(q)).toList();
        int top = y + 35, rows = Math.max(1, (b - top) / ROW);
        scroll = Math.max(0, Math.min(scroll, l.size() - rows));
        for (int i = 0; i < rows && i + scroll < l.size(); i++) {
            Target t = l.get(i + scroll);
            int ry = top + i * ROW;
            boolean hot = zone(x, ry, w, ROW - 2, loud(() -> pick(() -> {
                targets.put(m.aim, t.id());
                picking = false;
                query = "";
            })));
            boolean on = t.id().equals(targets.get(m.aim));
            g.fill(x, ry, x + w, ry + ROW - 2, hot ? KEY_HOT : KEY);
            if (on) g.fill(x, ry, x + 2, ry + ROW - 2, ORANGE);
            int at = x + 6;
            if (!t.item().isEmpty()) {
                PageScreen.ware(g, t.item(), x + 3, ry + 2, 13);
                at = x + 20;
            }
            String note = word(t.note());
            int nw = Math.min(w / 2, Ui.width(font, note));
            Ui.bold(g, font, lit(word(t.word())), at, ry + 5, x + w - at - nw - 10, Ui.INK);
            Ui.textRight(g, font, Ui.fit(font, note, nw), x + w - 5, ry + 5, Ui.INK_SOFT);
        }
        slider(g, x + w + 4, top, rows * ROW - 2, rows, l.size());
    }

    private void slider(GuiGraphicsExtractor g, int x, int y, int h, int rows, int count) {
        if (count <= rows) return;
        int len = Math.max(10, h * rows / count), at = y + (h - len) * scroll / (count - rows);
        g.fill(x, y, x + 2, y + h, KEY);
        g.fill(x, at, x + 2, at + len, Ui.INK_SOFT);
    }

    private static String plain(String s) { return java.text.Normalizer.normalize(s.strip(), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT); }

    // ---------------------------------------------------------------- čo práve platí

    private void running(GuiGraphicsExtractor g, View v, int x, int y, int w, int b) {
        List<Done> l = v.acts.stream().filter(Done::runs).toList();
        if (l.isEmpty()) return;
        Ui.bold(g, font, tr("running"), x, y, w, Ui.INK);
        y += 14;
        for (Done d : l) {
            if (y + 26 > b) return;
            act(g, d, x, y, w);
            y += 27;
        }
    }

    /** Jeden zásah: čo, komu, dokedy, a vrátiť. */
    private void act(GuiGraphicsExtractor g, Done d, int x, int y, int w) {
        Might m = d.might() < 0 ? null : Might.values()[d.might()];
        g.fill(x, y, x + w, y + 25, KEY);
        if (d.runs()) g.fill(x, y, x + 2, y + 25, ORANGE);
        PageScreen.pic(g, m == null ? HubPages.icon("scroll") : art(m), x + 6, y + 5, 15, 15);
        String back = tr(d.undone() ? "undone" : "undo").getString();
        int bw = d.back() || d.undone() ? Ui.width(font, back, Ui.BOLD) + 10 : 0;
        if (d.back()) {
            boolean hot = zone(x + w - bw, y, bw, 25, loud(() -> send(d.id() < 0 ? PowerRequest.UNDO_OLD : PowerRequest.UNDO, "", 0, 0, Math.abs(d.id()))));
            Ui.boldRight(g, font, back, x + w - 5, y + 9, hot ? ORANGE : Ui.INK);
        } else if (d.undone()) Ui.boldRight(g, font, back, x + w - 5, y + 9, Ui.INK_DISABLED);
        String amount = word(d.amount()), name = m == null ? word(d.old()) : text(m, "name");
        if (m == Might.CARTS) amount = days(Long.parseLong(amount));
        Ui.bold(g, font, lit(amount.isEmpty() ? name : name + " · " + amount), x + 27, y + 3, w - bw - 32, d.undone() ? Ui.INK_SOFT : Ui.INK);
        String whom = d.word().isEmpty() ? tr0("whole_city") : word(d.word());
        String until = !d.runs() ? tr("day", d.day()).getString() : d.until() < 0 ? tr0("time.3") : tr("until", d.until()).getString();
        Ui.text(g, font, whom + " · " + until, x + 27, y + 14, w - bw - 32, Ui.INK_SOFT);
    }

    private void log(GuiGraphicsExtractor g, View v) {
        int w = Math.min(width - 24, 520), x = left() + (width - w) / 2, y = top() + HEAD + 12, col = (w - 8) / 2, rows = Math.max(1, (height - HEAD - 20) / 28);
        if (v.acts.isEmpty()) {
            Ui.wrap(g, font, tr("log.none"), x, y, w, Ui.INK_SOFT, 3);
            return;
        }
        scroll = Math.max(0, Math.min(scroll, (v.acts.size() + 1) / 2 - rows));
        for (int i = scroll * 2; i < v.acts.size() && i < (scroll + rows) * 2; i++) act(g, v.acts.get(i), x + i % 2 * (col + 8), y + (i / 2 - scroll) * 28, col);
        slider(g, x + w + 5, y, rows * 28 - 3, rows, (v.acts.size() + 1) / 2);
    }

    /** {@code d:} dni udalosti, {@code h:} ťah magnáta a hodina, pri akcii skutočná hodnota a či je dnes lacná. */
    private static String secret(PressBook.Row r) {
        String v = r.value();
        int cut = v.indexOf('|');
        if (v.startsWith("d:") && cut > 0) return tr0("secret.days", v.substring(2, cut), v.substring(cut + 1));
        if (v.startsWith("h:") && cut > 0) return tr0("secret.move", power("power.move." + v.substring(2, cut)), v.substring(cut + 1));
        if (r.changeBps() == PressBook.FLAT) return word(v);
        return tr0(r.changeBps() >= 0 ? "secret.cheap" : "secret.dear", word(v), whole(Math.abs(r.changeBps())));
    }

    /** Vidíš všetko: čo o meste nevie nikto iný. */
    private void secrets(GuiGraphicsExtractor g, View v) {
        int w = Math.min(width - 24, 480), x = left() + (width - w) / 2, y = top() + HEAD + 12, rows = Math.max(1, (height - HEAD - 20) / 15);
        scroll = Math.max(0, Math.min(scroll, v.secrets.size() - rows));
        for (int i = scroll; i < v.secrets.size() && i < scroll + rows; i++) {
            PressBook.Row r = v.secrets.get(i);
            int at = y + (i - scroll) * 15;
            Ui.text(g, font, word(r.word()), x, at, w / 2, Ui.INK);
            Ui.boldRight(g, font, secret(r), x + w, at, ORANGE);
        }
        slider(g, x + w + 5, y, rows * 15, rows, v.secrets.size());
    }
}
