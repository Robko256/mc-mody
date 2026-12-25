package sk.realms.governance.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.governance.core.Corps;
import sk.realms.governance.core.Diplomacy;
import sk.realms.governance.core.Law;
import sk.realms.governance.core.Motion;
import sk.realms.governance.core.Power;
import sk.realms.governance.core.Province;
import sk.realms.governance.core.Realm;
import sk.realms.governance.core.Sector;
import sk.realms.governance.core.Terrain;
import sk.realms.governance.core.War;
import sk.realms.governance.menu.GovMenu;
import sk.realms.governance.net.GovNetwork.Action;
import sk.realms.governance.net.GovView;
import sk.realms.governance.net.GovView.Chart;
import sk.realms.governance.net.GovView.Country;
import sk.realms.governance.net.GovView.Tile;
import sk.realms.governance.net.GovView.Unit;

/** Politická mapa, provincie, vojsko a vojna. Mapu aj odhady posiela server; klik na mapu je len želanie. */
public class AtlasScreen extends StateScreen {
    private static final int MAP = 0, PROVINCES = 1, ARMY = 2, WAR = 3, MAP_W = 176, MAP_H = 128, UNITS = 5, LANDS = 4, HALF = 86;
    private static final int[] COUNTRY = {0xFFA8322E, 0xFF1F7A8C, 0xFF6B3FA0, 0xFFCC7A22, 0xFF3F7F3A, 0xFF2F5AA8, 0xFFB0487E, 0xFF6A6A6A},
            PROVINCE = {0xFFA8322E, 0xFFD09A2C, 0xFF3F7F6A, 0xFF4B62A8, 0xFF8A4F9E, 0xFF7A9A34, 0xFFC0603A, 0xFF4F8FB0},
            GROUND = {0xFFD3D6A2, 0xFF9DB57F, 0xFFC2B08D, 0xFF93BCCB, 0xFFE6D8A8, 0xFFEAEFEE, 0xFFA5B08C};

    private enum Layer { POLITICAL, PROVINCES, MILITARY, RELATIONS }

    private @Nullable GovView seen;
    private final Map<Long, Tile> tiles = new HashMap<>();
    private Layer layer = Layer.POLITICAL;
    /** Celý výrez po 4 bodoch na sektor, alebo okolie hlavného mesta po 8. */
    private boolean wide, rule;
    private int sx, sz, option;
    private boolean picked;
    /** Výber v zozname provincií, oddielov a krajín; posledná položka prvých dvoch zakladá nové. */
    private int row, page, kind = 1, aim;
    private War.Peace terms = War.Peace.WHITE;
    private String name = "";

    public AtlasScreen(GovMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override
    protected void containerTick() {
        super.containerTick();
        GovView now = menu.view();
        if (now == null || now == seen || now.chart == null) return;
        seen = now;
        tiles.clear();
        for (Tile t : now.chart.tiles) tiles.put(Sector.key(t.x(), t.z()), t);
        if (!picked) {
            sx = home().x();
            sz = home().z();
            picked = true;
        }
        refreshView();
    }

    @Override
    protected boolean loaded() { return super.loaded() && view().chart != null; }

    @Override
    protected Skin skin() { return Skin.WAR; }

    @Override
    protected List<Component> tabs() { return loaded() ? List.of(tr("tab.map"), tr("tab.provinces"), tr("tab.army"), tr("tab.war")) : List.of(); }

    @Override
    protected Component subtitle() { return loaded() ? Component.literal(state().name) : Component.empty(); }

    @Override
    protected void beforeTabChange(int from, int to) {
        super.beforeTabChange(from, to);
        row = page = 0;
        rule = false;
    }

    // ------------------------------------------------------------------ výber

    private Chart chart() { return view().chart; }

    private Country home() { return chart().countries.getFirst(); }

    private @Nullable Tile tile() { return tiles.get(Sector.key(sx, sz)); }

    private List<Unit> mine() { return chart().units.stream().filter(u -> u.owner() == 0).toList(); }

    private @Nullable Unit unit() { return tab() == ARMY && row < mine().size() ? mine().get(row) : null; }

    /** 0 = stred krajiny, potom provincie. */
    private @Nullable Province province() { return row == 0 || row > state().provinces.size() ? null : state().provinces.get(row - 1); }

    private boolean founding() { return row > state().provinces.size(); }

    private Country country() { return chart().countries.get(Math.min(row + 1, chart().countries.size() - 1)); }

    private @Nullable War war() {
        String me = home().key(), foe = country().key();
        return chart().wars.stream().filter(w -> w.open() && w.enemies(me).contains(foe)).findFirst().orElse(null);
    }

    private War.@Nullable Offer offered(War w) { return w.offers.get(w.enemies(home().key()).getFirst()); }

    private String where() { return sx + "," + sz; }

    private void select(int index) {
        pick(() -> {
            row = index;
            rule = false;
        });
    }

    // ------------------------------------------------------------------ tlačidlá

    private UiButton half(boolean right, Component text, UiButton.Kind kind, Runnable action) { return button(right ? RX0 + 90 : RX0, Ui.ACTION_Y, HALF, Ui.ACTION_H, text, kind, action); }

    @Override
    protected void widgets(int tab) {
        if (rule) {
            if (may()) main = primary(PW, tr(iDecide(Power.LAWS) ? "law.enact" : "law.propose"), () -> send(Action.LAW, Law.SERVICE.ordinal() * 10 + option, ""));
            return;
        }
        switch (tab) {
            case MAP -> {
                switchButtons();
                if (view().keys && tile() == null) main = primary(PW, tr("claim", money(chart().claimCost)), () -> send(Action.CLAIM, 0, where()));
            }
            case PROVINCES -> {
                if (!view().keys) return;
                if (founding()) {
                    field(RX0, 122, PW, Province.MAX_NAME, name, text("province.hint"), v -> name = v);
                    main = primary(PW, tr("province.found"), () -> send(Action.PROVINCE, 0, where() + "," + name));
                    return;
                }
                Province p = province();
                main = p == null ? primary(PW, tr("province.assign"), () -> send(Action.ASSIGN, 0, where())) : half(false, tr("province.assign"), UiButton.Kind.PRIMARY, () -> send(Action.ASSIGN, p.id, where()));
                if (p != null) second = half(true, tr("province.replace"), UiButton.Kind.SECONDARY, () -> send(Action.GOVERNOR, p.id, ""));
            }
            case ARMY -> {
                if (!view().keys) return;
                Unit u = unit();
                if (u != null) {
                    second = button(RX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr("army.disband"), UiButton.Kind.DANGER, () -> confirmed(() -> send(Action.DISBAND, u.id(), "")));
                    return;
                }
                amountBox(RX0, 162, 70, 4);
                main = primary(PW, tr("army.recruit"), () -> send(Action.RECRUIT, (int) amount(), Corps.Kind.values()[kind].name()));
            }
            default -> {
                War w = war();
                if (w == null) {
                    if (may()) second = button(RX0, Ui.ACTION_Y, PW, Ui.ACTION_H, tr("war.declare"), UiButton.Kind.DANGER, () -> confirmed(() -> send(Action.WAR, aim, country().key())));
                } else if (view().keys && w.leads(home().key())) {
                    if (offered(w) != null) {
                        main = half(false, tr("peace.accept"), UiButton.Kind.PRIMARY, () -> send(Action.ANSWER_PEACE, w.id, "yes"));
                        second = half(true, tr("peace.reject"), UiButton.Kind.SECONDARY, () -> send(Action.ANSWER_PEACE, w.id, "no"));
                    } else main = primary(PW, tr("peace.propose"), () -> send(Action.PEACE, w.id * 10 + terms.ordinal(), ""));
                }
            }
        }
    }

    @Override
    protected void refresh() {
        if (!loaded()) return;
        Chart c = chart();
        if (rule) {
            if (main != null) main.active = state().law(Law.SERVICE) != option && open(Law.SERVICE) == null;
            return;
        }
        Tile t = tile();
        boolean own = t != null && t.owner() == 0;
        switch (tab()) {
            case MAP -> {
                if (main != null) main.active = c.claimWait == 0 && c.claimCost <= view().treasury && beside();
            }
            case PROVINCES -> {
                if (main == null) return;
                Province p = province();
                if (founding()) main.active = name.strip().length() > 1 && own && !t.core();
                else main.active = own && !t.core() && t.province() != (p == null ? 0 : p.id);
                if (second != null) second.active = view().day - p.governorSince >= 7;
            }
            case ARMY -> {
                if (second != null) second.setMessage(tr(confirm ? "sure" : "army.disband"));
                if (main != null) main.active = amount() > 0 && amount() + c.men <= c.limit && amount() * c.gear.get(kind) <= view().treasury;
            }
            default -> {
                War w = war();
                if (w == null && second != null) {
                    second.setMessage(tr(confirm ? "sure" : "war.declare"));
                    second.active = country().barred() == Realm.Refusal.NONE && open() == null;
                } else if (w != null && main != null && offered(w) == null)
                    main.active = !w.offers.containsKey(home().key()) && (terms != War.Peace.LAND || c.gains > 0) && (terms != War.Peace.YIELD || home().tribute() <= view().treasury);
            }
        }
    }

    /** Susedí vybraný sektor s vlastnou zemou? */
    private boolean beside() {
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            Tile t = tiles.get(Sector.key(sx + d[0], sz + d[1]));
            if (t != null && t.owner() == 0) return true;
        }
        return false;
    }

    private @Nullable Motion open() { return state().motions.stream().filter(m -> m.kind == Motion.Kind.WAR && m.status == Motion.Status.OPEN && m.other.equals(country().key())).findFirst().orElse(null); }

    // ------------------------------------------------------------------ mapa

    private int cell() { return wide ? 4 : 8; }

    private int west() { return wide ? chart().x : home().x() - 10; }

    private int north() { return wide ? chart().z : home().z() - 8; }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && loaded() && tab() != WAR) {
            int x = (int) Math.floor(event.x()) - leftPos - LX0, y = (int) Math.floor(event.y()) - topPos - Ui.TOP;
            if (x >= 0 && y >= 0 && x < MAP_W && y < MAP_H) {
                if (x >= MAP_W - 13 && y < 13) pick(() -> wide = !wide);
                else click(west() + x / cell(), north() + y / cell());
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void click(int x, int z) {
        keep(() -> {
            sx = x;
            sz = z;
        });
        Unit u = unit();
        if (u != null && view().keys) send(Action.MARCH, u.id(), where());
    }

    private static int country(int i) { return COUNTRY[i == 0 ? 0 : 1 + (i - 1) % (COUNTRY.length - 1)]; }

    private int paint(Tile t, Layer l) {
        return switch (l) {
            case PROVINCES -> t.owner() == 0 ? PROVINCE[t.province() % PROVINCE.length] : 0xFF8F887A;
            case RELATIONS -> t.owner() == 0 ? 0xFF6E5A3A : colour(chart().countries.get(t.owner()).relation());
            case MILITARY -> country(t.held() >= 0 ? t.held() : t.owner());
            default -> country(t.owner());
        };
    }

    private void map(GuiGraphicsExtractor g, Layer l) {
        int c = cell(), w = MAP_W / c, h = MAP_H / c, wx = west(), nz = north();
        g.fill(LX0 - 2, Ui.TOP - 2, LX0 + MAP_W + 2, Ui.TOP + MAP_H + 2, Ui.OUTLINE);
        g.fill(LX0 - 1, Ui.TOP - 1, LX0 + MAP_W + 1, Ui.TOP + MAP_H + 1, Ui.RULE);
        for (int i = 0; i < w; i++) for (int k = 0; k < h; k++) {
            int x = LX0 + i * c, y = Ui.TOP + k * c, at = (nz + k - chart().z) * Chart.W + wx + i - chart().x;
            int ground = at < 0 || at >= chart().terrain.length() ? 0 : chart().terrain.charAt(at) - '0';
            g.fill(x, y, x + c, y + c, GROUND[ground]);
            if (c == 8) detail(g, x, y, Terrain.values()[ground], wx + i, nz + k);
            Tile t = tiles.get(Sector.key(wx + i, nz + k));
            if (t == null) continue;
            int color = paint(t, l);
            g.fill(x, y, x + c, y + c, color & 0xFFFFFF | 0x88000000);
            // Obsadená zem má pásy vo farbe toho, kto ju drží.
            if (t.held() >= 0) for (int s = 0; s < c; s += 2) g.fill(x + s, y + (c - 1 - s) / 2, x + s + 1, y + (c - 1 - s) / 2 + c / 2, country(t.held()));
        }
        for (Tile t : tiles.values()) {
            int x = LX0 + (t.x() - wx) * c, y = Ui.TOP + (t.z() - nz) * c;
            if (x < LX0 || y < Ui.TOP || x >= LX0 + MAP_W || y >= Ui.TOP + MAP_H) continue;
            int dark = darker(paint(t, l == Layer.PROVINCES && t.owner() != 0 ? Layer.POLITICAL : l));
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                Tile o = tiles.get(Sector.key(t.x() + d[0], t.z() + d[1]));
                boolean land = o == null || o.owner() != t.owner(), part = !land && t.owner() == 0 && o.province() != t.province();
                if (!land && !part) continue;
                int line = land ? dark : dark & 0xFFFFFF | 0x90000000;
                g.fill(d[0] > 0 ? x + c - 1 : x, d[1] > 0 ? y + c - 1 : y, d[0] < 0 ? x + 1 : x + c, d[1] < 0 ? y + 1 : y + c, line);
            }
        }
        for (int i = 0; i < chart().countries.size(); i++) {
            Country n = chart().countries.get(i);
            int x = LX0 + (n.x() - wx) * c, y = Ui.TOP + (n.z() - nz) * c;
            if (x >= LX0 && y >= Ui.TOP && x < LX0 + MAP_W && y < Ui.TOP + MAP_H) castle(g, x + c / 2, y + c / 2, c == 8);
        }
        if (l == Layer.MILITARY) units(g, wx, nz, c);
        frame(g, LX0 + (sx - wx) * c, Ui.TOP + (sz - nz) * c, c);
        int bx = LX0 + MAP_W - 12;
        g.fill(bx, Ui.TOP + 1, bx + 11, Ui.TOP + 12, 0xFF4A3420);
        g.fill(bx + 1, Ui.TOP + 2, bx + 10, Ui.TOP + 11, Ui.PAPER_HI);
        g.fill(bx + 3, Ui.TOP + 6, bx + 8, Ui.TOP + 7, Ui.INK);
        if (wide) g.fill(bx + 5, Ui.TOP + 4, bx + 6, Ui.TOP + 9, Ui.INK);
    }

    private static int darker(int c) { return 0xFF000000 | (c >> 16 & 255) * 5 / 9 << 16 | (c >> 8 & 255) * 5 / 9 << 8 | (c & 255) * 5 / 9; }

    /** Kresba povrchu ako na starej mape: stromčeky, kopce, vlnky, duny a trsy. */
    private static void detail(GuiGraphicsExtractor g, int x, int y, Terrain t, int sx, int sz) {
        int h = Math.floorMod(sx * 73_856_093 ^ sz * 19_349_663, 16), a = 1 + h % 3, b = h / 4 % 3;
        switch (t) {
            case FOREST -> {
                for (int[] p : new int[][]{{a, b}, {a + 3, b + 3}}) {
                    g.fill(x + p[0], y + p[1] + 1, x + p[0] + 3, y + p[1] + 3, 0xFF5F8050);
                    g.fill(x + p[0] + 1, y + p[1], x + p[0] + 2, y + p[1] + 4, 0xFF4B6A40);
                }
            }
            case HILLS -> {
                g.fill(x + a + 1, y + 2 + b, x + a + 2, y + 3 + b, 0xFF7C6A4A);
                g.fill(x + a, y + 3 + b, x + a + 3, y + 4 + b, 0xFF8E7B58);
                g.fill(x + a - 1, y + 4 + b, x + a + 4, y + 5 + b, 0xFF9C8963);
            }
            case WATER -> {
                g.fill(x + a, y + 1 + b, x + a + 3, y + 2 + b, 0xFFB7D5DE);
                if (h > 7) g.fill(x + 4 - b, y + 5, x + 7 - b, y + 6, 0xFF7FACBD);
            }
            case DESERT -> g.fill(x + a, y + 3 + b, x + a + 4, y + 4 + b, 0xFFD2BF84);
            case SNOW -> g.fill(x + a, y + 2 + b, x + a + 2, y + 3 + b, 0xFFC4D3D6);
            case MARSH -> {
                g.fill(x + a, y + 2 + b, x + a + 1, y + 5 + b, 0xFF6F7D58);
                g.fill(x + a + 2, y + 3 + b, x + a + 3, y + 5 + b, 0xFF6F7D58);
            }
            default -> {
                if (h < 5) g.fill(x + a + 1, y + 2 + b, x + a + 2, y + 4 + b, 0xFFB4BB80);
            }
        }
    }

    private static void castle(GuiGraphicsExtractor g, int x, int y, boolean big) {
        int s = big ? 4 : 3;
        g.fill(x - s, y - s + 1, x + s, y + s, Ui.OUTLINE);
        for (int i = -s; i < s; i += 2) g.fill(x + i, y - s, x + i + 1, y - s + 1, Ui.OUTLINE);
        g.fill(x - s + 1, y - s + 2, x + s - 1, y + s - 1, 0xFFF6EDD2);
        g.fill(x - 1, y, x + 1, y + s - 1, Ui.OUTLINE);
    }

    private static void frame(GuiGraphicsExtractor g, int x, int y, int c) {
        if (x < LX0 || y < Ui.TOP || x >= LX0 + MAP_W || y >= Ui.TOP + MAP_H) return;
        for (int s = 0; s < 2; s++) {
            int a = x - s, b = y - s, r = x + c + s, d = y + c + s, color = s == 0 ? 0xFFFFE27A : Ui.OUTLINE;
            g.fill(a, b, r, b + 1, color);
            g.fill(a, d - 1, r, d, color);
            g.fill(a, b, a + 1, d, color);
            g.fill(r - 1, b, r, d, color);
        }
    }

    /** Oddiely ako zástavky; vybraný má vyznačenú cestu k cieľu. */
    private void units(GuiGraphicsExtractor g, int wx, int nz, int c) {
        Unit on = unit();
        if (on != null && (on.x() != on.toX() || on.z() != on.toZ())) {
            int x = on.x(), z = on.z();
            for (int i = 0; i < 64 && (x != on.toX() || z != on.toZ()); i++) {
                if (Math.abs(on.toX() - x) >= Math.abs(on.toZ() - z)) x += Integer.signum(on.toX() - x);
                else z += Integer.signum(on.toZ() - z);
                dot(g, LX0 + (x - wx) * c + c / 2, Ui.TOP + (z - nz) * c + c / 2, 0xFFFFE27A);
            }
        }
        Map<Long, Unit> top = new HashMap<>();
        for (Unit u : chart().units) top.merge(Sector.key(u.x(), u.z()), u, (a, b) -> a == on || b != on && a.men() >= b.men() ? a : b);
        for (Unit u : top.values()) {
            int x = LX0 + (u.x() - wx) * c + c / 2, y = Ui.TOP + (u.z() - nz) * c + c / 2;
            if (x < LX0 + 4 || y < Ui.TOP + 6 || x >= LX0 + MAP_W - 7 || y >= Ui.TOP + MAP_H - 4) continue;
            g.fill(x - 3, y - 6, x - 2, y + 4, Ui.OUTLINE);
            g.fill(x - 2, y - 6, x + 6, y, u == on ? 0xFFFFE27A : Ui.OUTLINE);
            g.fill(x - 1, y - 5, x + 5, y - 1, country(u.owner()));
            g.fill(x, y - 4, x + (u.kind() == Corps.Kind.MILITIA ? 1 : u.kind() == Corps.Kind.INFANTRY ? 2 : 4), y - 2, 0xFFF6EDD2);
        }
    }

    private static void dot(GuiGraphicsExtractor g, int x, int y, int color) {
        if (x < LX0 + 1 || y < Ui.TOP + 1 || x >= LX0 + MAP_W - 1 || y >= Ui.TOP + MAP_H - 1) return;
        g.fill(x - 1, y - 1, x + 2, y + 2, Ui.OUTLINE);
        g.fill(x, y, x + 1, y + 1, color);
    }

    // ------------------------------------------------------------------ kreslenie

    @Override
    protected void drawLoaded(GuiGraphicsExtractor g, int tab) {
        switch (tab) {
            case MAP -> land(g);
            case PROVINCES -> provinces(g);
            case ARMY -> army(g);
            default -> war(g);
        }
    }

    /** Riadok zoznamu na pravej strane. */
    private void pickRow(GuiGraphicsExtractor g, int y, String a, String r, int color, boolean on, Runnable action) {
        row(g, RX0 - 2, y - 1, PW + 4, 12, on, action);
        Ui.text(g, font, a, RX0, y, PW - Ui.width(font, r, Ui.BOLD) - 5, Ui.INK);
        Ui.boldRight(g, font, r, RX1, y, color);
    }

    private int meter(GuiGraphicsExtractor g, String label, int percent, int color, int y) {
        label(g, Component.literal(label), RX0, y);
        Ui.bar(g, RX0, y + 11, PW - 34, 9, Math.max(0, Math.min(100, percent)) / 100.0, color);
        Ui.boldRight(g, font, percent + " %", RX1, y + 11, Ui.INK);
        return y + 24;
    }

    private String name(int country) { return land(chart().countries.get(country).name()); }

    private String province(int id) {
        Province p = state().province(id);
        return p == null ? text("province.home") : land(p.name);
    }

    private void land(GuiGraphicsExtractor g) {
        map(g, layer);
        int x = LX0;
        for (int i = 0; i < Math.min(3, chart().countries.size()); i++) {
            String n = i == 0 ? text("map.ours") : name(i);
            swatch(g, x, 185, layer == Layer.RELATIONS ? i == 0 ? 0xFF6E5A3A : colour(chart().countries.get(i).relation()) : layer == Layer.PROVINCES && i > 0 ? 0xFF8F887A : country(i));
            Ui.text(g, font, n, x + 11, 185, 72, Ui.INK_SOFT);
            x += 17 + Math.min(72, Ui.width(font, n));
        }
        Tile t = tile();
        int y = title(g, t == null ? text("map.free") : name(t.owner()), Ui.RTOP);
        int at = (sz - chart().z) * Chart.W + sx - chart().x;
        Terrain ground = Terrain.values()[at < 0 || at >= chart().terrain.length() ? 0 : chart().terrain.charAt(at) - '0'];
        line(g, text("map.ground"), text("ground." + key(ground)), y);
        y += 12;
        if (ground.defence > 0) {
            line(g, text("map.defence"), "+" + ground.defence + " %", y);
            y += 12;
        }
        if (t == null) {
            y = para(g, tr("map.free.text"), y + 4, 4) + 5;
            if (!view().keys) return;
            if (!beside()) para(g, tr("refusal.far"), y, 2);
            else if (chart().claimWait > 0) line(g, text("map.next"), in(chart().claimWait), y);
        } else {
            if (t.owner() == 0) {
                line(g, text("map.province"), t.core() ? text("map.core") : province(t.province()), y);
                y += 12;
            }
            if (t.held() >= 0) {
                right(g, tr("map.held"), name(t.held()), y, Ui.RED);
                y += 12;
            }
            Country n = chart().countries.get(t.owner());
            line(g, text("map.sectors"), Integer.toString(n.sectors()), y);
            if (t.owner() > 0) line(g, text("map.relation"), n.relation() + " %", y += 12);
            int men = chart().units.stream().filter(u -> u.x() == sx && u.z() == sz).mapToInt(Unit::men).sum();
            if (men > 0) line(g, text("map.men"), Integer.toString(men), y += 12);
        }
        label(g, tr("map.layer"), RX0, 149);
        for (Layer l : Layer.values()) check(g, RX0 + l.ordinal() % 2 * 88, 162 + l.ordinal() / 2 * 14, 86, tr("layer." + key(l)), layer == l, () -> pick(() -> layer = l));
    }

    private void provinces(GuiGraphicsExtractor g) {
        map(g, Layer.PROVINCES);
        Ui.wrap(g, font, tr("province.click"), LX0, 188, PW, Ui.INK_SOFT, 3);
        List<Province> all = state().provinces;
        int y = Ui.RTOP + 2, shown = Math.min(4, all.size()), from = Math.max(0, Math.min(row - 4, all.size() - 4));
        int home = home().sectors() - all.stream().mapToInt(p -> chart().sizes.getOrDefault(p.id, 0)).sum();
        pickRow(g, y, text("province.home"), sectors(home), Ui.INK, row == 0, () -> select(0));
        for (int i = from; i < from + shown; i++) {
            Province p = all.get(i);
            int index = i + 1;
            pickRow(g, y += 12, land(p.name), p.loyalty + " %", colour(p.loyalty), row == index, () -> select(index));
        }
        pickRow(g, y += 12, text("province.new"), "", Ui.INK, founding(), () -> select(all.size() + 1));
        y += 17;
        if (founding()) {
            y = para(g, tr("province.new.text"), y, 3);
            if (view().keys) label(g, tr("province.name"), RX0, 111);
            Tile t = tile();
            if (view().keys && (t == null || t.owner() != 0 || t.core())) para(g, tr(t != null && t.owner() == 0 ? "refusal.core" : "province.where"), 146, 3);
            return;
        }
        Province p = province();
        if (p == null) {
            para(g, tr("province.home.text"), y, 5);
            return;
        }
        line(g, text("province.governor"), p.governor.name + ", " + p.governor.skill + " %", y);
        List<Map.Entry<String, Integer>> why = new ArrayList<>(chart().ties.getOrDefault(p.id, Map.of()).entrySet());
        why.removeIf(e -> e.getKey().equals("start") || e.getValue() == 0);
        why.sort(Comparator.comparingInt(e -> -Math.abs(e.getValue())));
        y += 13;
        for (var e : why.subList(0, Math.min(3, why.size()))) {
            right(g, tr("bond." + e.getKey()), (e.getValue() > 0 ? "+" : "−") + Math.abs(e.getValue()), y, e.getValue() > 0 ? Ui.GREEN : Ui.RED);
            y += 11;
        }
        if (p.angry > 0) right(g, tr("province.angry"), in(14 - p.angry), y, Ui.RED);
        for (Province.Rule r : Province.Rule.values()) check(g, RX0, 160 + r.ordinal() * 12, PW, tr("rule." + key(r)), p.rule == r, () -> {
            if (view().keys && p.rule != r) send(Action.RULE, p.id * 10 + r.ordinal(), "");
        });
    }

    private String sectors(int n) { return text(n == 1 ? "sector" : n > 1 && n < 5 ? "sectors_few" : "sectors", n); }

    private void army(GuiGraphicsExtractor g) {
        Chart c = chart();
        map(g, Layer.MILITARY);
        Ui.wrap(g, font, tr(unit() != null ? "army.click" : "army.home"), LX0, 188, PW, Ui.INK_SOFT, 3);
        List<Unit> all = mine();
        int y = Ui.RTOP + 2, from = Math.max(0, Math.min(row, all.size() - 1) - UNITS + 1);
        line(g, text("army.men"), text("army.of", c.men, c.limit), y);
        line(g, text("army.upkeep"), money(c.upkeep), y += 12);
        y += 4;
        for (int i = from; i < Math.min(all.size(), from + UNITS); i++) {
            Unit u = all.get(i);
            int index = i;
            pickRow(g, y += 12, text("corps." + key(u.kind())), Integer.toString(u.men()), Ui.INK, row == index, () -> select(index));
        }
        pickRow(g, y += 12, text("army.new"), "", Ui.INK, unit() == null, () -> select(all.size()));
        y += 17;
        Unit u = unit();
        if (u != null) {
            line(g, text("army.power"), Integer.toString(u.power()), y);
            right(g, tr("army.morale"), u.morale() + " %", y += 12, u.morale() < 40 ? Ui.RED : Ui.INK);
            line(g, text("army.training"), u.training() + " %", y += 12);
            boolean goes = u.x() != u.toX() || u.z() != u.toZ();
            int far = Math.abs(u.toX() - u.x()) + Math.abs(u.toZ() - u.z()), speed = u.kind().speed;
            line(g, text(goes ? "army.goal" : "army.order"), goes ? in((far + speed - 1) / speed) : text("army.stands"), y += 12);
            return;
        }
        if (!view().keys) {
            para(g, tr("army.closed"), y, 3);
            return;
        }
        y = Math.max(y, 112);
        for (Corps.Kind k : Corps.Kind.values()) check(g, RX0 + k.ordinal() % 2 * 88, y + k.ordinal() / 2 * 13, 86, tr("corps." + key(k)), kind == k.ordinal(), () -> keep(() -> kind = k.ordinal()));
        Ui.text(g, font, tr("corps." + key(Corps.Kind.values()[kind]) + ".text"), RX0, y + 27, PW, Ui.INK_SOFT);
        label(g, tr("army.amount"), RX0, 153);
        Ui.textRight(g, font, text("army.gear", money(Math.max(1, amount()) * c.gear.get(kind))), RX1, 162, Ui.INK);
        Ui.textRight(g, font, text("army.wage", money(Math.max(1, amount()) * c.wage.get(kind))), RX1, 174, Ui.INK_SOFT);
        if (amount() + c.men > c.limit) Ui.text(g, font, tr("refusal.men"), RX0, 187, PW, Ui.RED);
    }

    private void war(GuiGraphicsExtractor g) {
        Chart c = chart();
        List<Country> all = c.countries.subList(1, c.countries.size());
        int y = Ui.TOP, p = pager(g, page, all.size(), LANDS, 158, n -> pick(() -> page = n));
        String me = home().key();
        for (int i = p * LANDS; i < Math.min(all.size(), (p + 1) * LANDS); i++) {
            Country n = all.get(i);
            int index = i;
            boolean fight = c.wars.stream().anyMatch(w -> w.open() && w.enemies(me).contains(n.key()));
            String how = fight ? text("war.now") : n.threat() > 0 ? text("war.threat", in(n.threat())) : n.truce() > 0 ? text("war.truce", days(n.truce())) : text("war.none");
            two(g, y, land(n.name()), how, n.relation() + " %", n.men() < 0 ? text("war.unknown") : text("war.men", n.men()), Ui.INK, Ui.INK_SOFT, !rule && row == i, () -> select(index));
            y += 26;
        }
        one(g, 172, text("war.ours"), text("war.men", c.men), Ui.INK, false, () -> { });
        one(g, 185, text("law.service"), text("law.service." + state().law(Law.SERVICE)), Ui.STAMP, rule, () -> pick(() -> {
            rule = true;
            option = state().law(Law.SERVICE);
        }));
        if (rule) {
            rule(g, Law.SERVICE, option, v -> pick(() -> option = v));
            return;
        }
        War w = war();
        if (w == null) peaceful(g);
        else fighting(g, w);
    }

    private void peaceful(GuiGraphicsExtractor g) {
        Country n = country();
        int y = title(g, land(n.name()), Ui.RTOP);
        line(g, text("map.relation"), n.relation() + " %", y);
        line(g, text("map.sectors"), Integer.toString(n.sectors()), y += 12);
        line(g, text("army.power"), n.power() < 0 ? text("war.unknown") : n.power() + " : " + home().power(), y += 12);
        if (n.threat() > 0) y = para(g, tr("war.threat.text", in(n.threat())), y + 14, 3) - 12;
        if (n.barred() != Realm.Refusal.NONE) {
            para(g, tr("refusal." + key(n.barred())), y + 18, 4);
            return;
        }
        label(g, tr("war.aim"), RX0, y += 18);
        for (War.Aim a : War.Aim.values()) check(g, RX0, y += 12, PW, tr("aim." + key(a)), aim == a.ordinal(), () -> pick(() -> aim = a.ordinal()));
        y = para(g, tr("aim." + key(War.Aim.values()[aim]) + ".text"), y + 15, 3) + 6;
        note(g, open(), Power.TREATIES, y);
    }

    private void fighting(GuiGraphicsExtractor g, War w) {
        Chart c = chart();
        Country n = country();
        String me = home().key();
        int y = meter(g, text("war.score"), 50 + c.score / 2, c.score >= 0 ? 0xFF4E8A3A : 0xFF9B2C1F, title(g, text("war.with", land(n.name())), Ui.RTOP));
        line(g, text("war.weary"), w.weary.getOrDefault(me, 0) + " % : " + w.weary.getOrDefault(n.key(), 0) + " %", y);
        line(g, text("war.battles"), Long.toString(w.log.stream().filter(b -> w.side(me).contains(b.winner())).count()) + " : " + w.log.stream().filter(b -> !w.side(me).contains(b.winner())).count(), y += 12);
        y += 13;
        for (int i = w.log.size() - 1; i >= Math.max(0, w.log.size() - 2); i--) {
            War.Battle b = w.log.get(i);
            boolean won = w.side(me).contains(b.winner());
            right(g, tr(won ? "war.won" : "war.lost", b.day()), text("war.losses", won ? b.lost() : b.foe(), won ? b.foe() : b.lost()), y, won ? Ui.GREEN : Ui.RED);
            y += 12;
        }
        War.Offer in = offered(w);
        if (in != null) {
            label(g, tr("peace.offered"), RX0, 134);
            para(g, tr("peace.in." + key(in.peace()), money(in.peace() == War.Peace.YIELD ? n.tribute() : home().tribute())), 146, 4);
            return;
        }
        label(g, tr("peace"), RX0, 124);
        y = 136;
        for (War.Peace p : War.Peace.values()) {
            Map<String, Integer> wants = c.peace.get(p.name());
            String will = wants == null ? "" : Diplomacy.sum(wants) + " %";
            check(g, RX0, y, PW - 30, tr("peace." + key(p)), terms == p, () -> pick(() -> terms = p));
            if (wants != null) Ui.boldRight(g, font, will, RX1, y, Diplomacy.sum(wants) >= 50 ? Ui.GREEN : Ui.RED);
            y += 12;
        }
        War.Offer out = w.offers.get(me);
        Component more = out != null ? tr("peace.waits") : switch (terms) {
            case LAND -> tr("peace.land.text", sectors(c.gains));
            case TRIBUTE -> tr("peace.tribute.text", money(n.tribute()));
            case YIELD -> tr("peace.yield.text", money(home().tribute()));
            default -> tr("peace.white.text");
        };
        Ui.text(g, font, more, RX0, 186, PW, Ui.INK_SOFT);
    }

    // ------------------------------------------------------------------ snímky náhľadu

    /** Nastaví výber pre snímku; mimo snímania sa nevolá. */
    public void show(int row, int dx, int dz, String layer, int law, String name) {
        this.row = row;
        this.name = name;
        sx = home().x() + dx;
        sz = home().z() + dz;
        if (!layer.isEmpty()) this.layer = Layer.valueOf(layer);
        rule = law >= 0;
        if (rule) option = law;
        changed();
    }

    public void zoom(boolean out) { pick(() -> wide = out); }

    public void order(int dx, int dz) { click(home().x() + dx, home().z() + dz); }

    public void peace(War.Peace p) { pick(() -> terms = p); }
}
