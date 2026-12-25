package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.HubMenu;
import sk.realms.economy.net.CompanySnapshot;
import sk.realms.economy.net.HubRequest;
import sk.realms.economy.net.HubSnapshot.Firm;
import sk.realms.economy.net.HubSnapshot.Link;
import sk.realms.economy.net.HubSnapshot.Path;
import sk.realms.economy.net.HubSnapshot.Series;
import sk.realms.economy.net.HubSnapshot.Service;
import sk.realms.economy.net.HubSnapshot.View;
import sk.realms.economy.world.HubService.Target;
import sk.realms.economy.world.MarketTrend;

/**
 * Hlavné menu REALMS (zápisník): Cesta (čo robiť ďalej), Moje firmy, Peniaze a okná ďalších modov (osada, štát).
 * Otvára sa klávesom (predvolene B) kdekoľvek vo svete.
 */
public class HubScreen extends LedgerScreen<HubMenu> {
    public static final KeyMapping KEY = new KeyMapping("key.realms_economy.hub", GLFW.GLFW_KEY_B, KeyMapping.Category.INVENTORY);
    public static final int TAB_PATH = 0, TAB_FIRMS = 1, TAB_ADVICE = 2, TAB_MONEY = 3, TAB_MARKET = 4, TAB_WORLD = 5;
    private static final int ROWS = 6;
    /** Firma, ktorej karta sa má otvoriť hneď, ako príde register. */
    private static String openFirm = "";
    private int firm;
    private int service;
    private int page;
    private int path = -1;
    private int extra;
    private int trend;
    private int trendPage;
    private int trendGroup;
    private int tip;
    private int tipScroll;

    public HubScreen(HubMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "hub"); }

    /** Prišiel prehľad zo servera. */
    public static void updated() {
        if (Minecraft.getInstance().screen instanceof HubScreen screen) screen.refreshView();
    }

    /** Raz za tik klienta: kláves a prechod na kartu vybranej firmy. */
    static void tick(Minecraft mc) {
        while (KEY.consumeClick()) {
            if (mc.player != null && mc.screen == null) send(Target.HUB, "");
        }
        if (openFirm.isEmpty() || !(mc.screen instanceof CompanyScreen screen)) return;
        CompanySnapshot s = screen.getMenu().snapshot();
        if (s == null) return;
        for (int i = 0; i < s.companies().size(); i++) if (s.companies().get(i).id().equals(openFirm)) screen.select(i);
        openFirm = "";
    }

    public static void send(Target t, String id) {
        openFirm = t == Target.FIRM ? id : "";
        ClientPacketDistributor.sendToServer(new HubRequest(t.ordinal(), id));
    }

    @Override
    protected List<Component> tabs() {
        View v = menu.view();
        List<Component> all = List.of(tr("tab.path"), tr("tab.firms"), tr("tab.advice"), tr("tab.money"), tr("tab.market"), tr("tab.world"));
        return v == null || v.extras.isEmpty() ? all.subList(0, TAB_WORLD) : all;
    }
    @Override protected boolean loaded() { return menu.view() != null; }
    @Override protected long balance() { return menu.view().balance; }

    @Override
    protected Status message() {
        View v = menu.view();
        return v == null || v.message.isEmpty() ? null : new Status(Component.translatable(v.message, money(v.messageAmount)), v.messageOk);
    }

    /** Rady majú vlastné rozloženie bez nadpisu strany: vľavo podnik, vpravo čo urobiť. */
    @Override protected Component subtitle() { return tab() == TAB_ADVICE ? Component.empty() : super.subtitle(); }
    @Override protected Component heading() { return tab() == TAB_ADVICE ? Component.empty() : super.heading(); }

    public void pickFirm(int i) { pick(() -> firm = i); }
    public void pickService(int i) { pick(() -> service = i); }
    public void pickPath(int i) { pick(() -> path = i); }
    /** Strana Trh: skupina (mesto, tovar, akcie, fondy) a riadok v nej. */
    public void pickTrend(int group, int row) { pick(() -> { trendGroup = group; trendPage = 0; trend = row; }); }

    /** Vybraná cesta; bez voľby tá, ktorej krok je práve na obrazovke. */
    private Path path(View v) {
        if (path < 0) for (int i = 0; i < v.paths.size(); i++) if (v.paths.get(i).key().equals(v.tracked)) path = i;
        return at(v.paths, Math.max(0, path));
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (KEY.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    private static Target target(int t) { return Target.values()[t]; }

    @Override
    protected void widgets(int tab) {
        View v = menu.view();
        if (tab == TAB_PATH) {
            Path p = path(v);
            if (p == null) return;
            boolean mine = p.key().equals(v.tracked);
            int half = (PW - 4) / 2;
            if (!p.locked() && !p.step().isEmpty() && !mine) button(RX0, 178, half, 16, tr("path.track"), UiButton.Kind.SECONDARY, () -> send(Target.PATH_TRACK, p.key()));
            button(mine || p.locked() || p.step().isEmpty() ? RX0 : RX0 + half + 4, 178, mine || p.locked() || p.step().isEmpty() ? PW : half, 16, tr("path.steps"), UiButton.Kind.SECONDARY, () -> {
                GuideScreen.openAt = p.key();
                send(Target.PATH_STEPS, p.key());
            });
            if (p.open()) main = primary(PW, tr("path.do"), () -> send(Target.PATH_DO, p.key()));
            return;
        }
        if (tab == TAB_MARKET) return;
        if (tab == TAB_ADVICE) {
            var d = at(v.desks, firm);
            if (d == null || d.report().tips().isEmpty()) return;
            int on = Math.min(tip, d.report().tips().size() - 1);
            var t = d.report().tips().get(on);
            main = primary(PW, DeskPanel.action(t), () -> send(Target.ADVICE, on + "|" + d.id() + "|" + t.key()));
            main.active = t.go() != sk.realms.economy.commerce.Advisor.Go.NONE;
            return;
        }
        if (tab == TAB_MONEY || tab == TAB_WORLD) {
            Service s = tab == TAB_MONEY ? at(v.services, service) : at(v.extras, extra);
            if (s == null) return;
            main = primary(PW, tr("open"), () -> send(target(s.target()), s.id()));
            main.active = s.open();
            return;
        }
        Firm f = at(v.firms, firm);
        if (f == null) {
            main = primary(PW, tr("found"), () -> send(Target.FIRM, ""));
            return;
        }
        int y = 88;
        for (Link l : f.links()) {
            button(RX0, y, PW, 18, tr("go." + target(l.target()).key()), l == f.links().getFirst() ? UiButton.Kind.PRIMARY : UiButton.Kind.SECONDARY, () -> send(target(l.target()), l.id()));
            y += 22;
        }
    }

    @Override
    protected void drawLoaded(GuiGraphicsExtractor g, int tab) {
        View v = menu.view();
        if (tab == TAB_PATH) {
            paths(g, v);
            return;
        }
        if (tab == TAB_ADVICE) {
            advice(g, v);
            return;
        }
        if (tab == TAB_MARKET) {
            market(g, v);
            return;
        }
        if (tab == TAB_MONEY || tab == TAB_WORLD) {
            services(g, tab == TAB_MONEY ? v.services : v.extras, tab == TAB_MONEY ? service : extra, tab == TAB_MONEY);
            return;
        }
        if (v.firms.isEmpty()) {
            empty(g, tr("no_firm"));
            return;
        }
        int p = pager(g, page, v.firms.size(), ROWS, 206, n -> page = n);
        for (int i = 0; i < ROWS && p * ROWS + i < v.firms.size(); i++) {
            int n = p * ROWS + i;
            Firm f = v.firms.get(n);
            boolean bad = f.alert() != null && !f.alert().isEmpty();
            two(g, Ui.TOP + i * 25, f.name(), Component.translatable(f.type()).getString(), money(f.balance()), bad ? tr("alert." + f.alert() + ".short").getString() : "", tone(f.balance()), Ui.RED, n == Math.min(firm, v.firms.size() - 1), () -> pickFirm(n));
        }
        Firm f = at(v.firms, firm);
        label(g, Component.translatable(f.type()), RX0, Ui.RTOP);
        Ui.title(g, font, Component.literal(f.name()), RX0, 33, PW, Ui.INK);
        big(g, money(f.balance()), tr("on_account"), 57, tone(f.balance()));
        if (f.alert() != null && !f.alert().isEmpty()) Ui.wrap(g, font, tr("alert." + f.alert(), f.name()), RX0, 72, PW, Ui.RED, 1);
    }

    /** Rady: vľavo zisk a smer podniku, vpravo čo teraz urobiť. Podnik prepína riadok hore. */
    private void advice(GuiGraphicsExtractor g, View v) {
        var d = at(v.desks, firm);
        if (d == null) {
            Ui.wrap(g, font, tr("advice.none"), LX0, 24, PW, Ui.INK_SOFT, 5);
            return;
        }
        if (v.desks.size() > 1) {
            Ui.textRight(g, font, tr("advice.next").getString(), LX1, 34, Ui.STAMP);
            row(g, LX0 - 3, 30, PW + 6, 18, false, () -> pick(() -> { firm = (v.desks.indexOf(d) + 1) % v.desks.size(); tip = tipScroll = 0; }));
        }
        DeskPanel panel = new DeskPanel(this, font, skin().accent());
        panel.summary(g, d.report(), tr("advice.profit", d.name()), LX0, 20, PW, null);
        Ui.text(g, font, Component.translatable("realms_economy.seal.desk.todo"), RX0, 20, PW, Ui.INK_SOFT);
        List<sk.realms.economy.commerce.Advisor.Tip> tips = d.report().tips();
        tipScroll = panel.tips(g, tips, RX0, 38, PW, Ui.ACTION_Y - 5, Math.min(tip, Math.max(0, tips.size() - 1)), tipScroll, i -> pick(() -> tip = i));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (tab() != TAB_ADVICE || dy == 0) return super.mouseScrolled(x, y, dx, dy);
        tipScroll = Math.max(0, tipScroll + (dy < 0 ? 1 : -1));
        return true;
    }

    /** Cesta: vľavo cesty s postupom, vpravo krok, ktorý je na rade. */
    private void paths(GuiGraphicsExtractor g, View v) {
        Path on = path(v);
        for (int i = 0; i < v.paths.size() && i < 6; i++) {
            int n = i;
            Path p = v.paths.get(i);
            String sub = p.locked() ? tr("path.locked").getString() : p.step().isEmpty() ? tr("path.done").getString() : Component.translatable(p.key() + "." + p.step()).getString();
            String mark = p.key().equals(v.tracked) ? tr("path.mine").getString() : "";
            two(g, Ui.TOP + i * 25, Component.translatable(p.key()).getString(), sub, p.locked() ? "" : p.done() + " / " + p.all(), mark, p.done() == p.all() ? Ui.GREEN : Ui.INK_SOFT, Ui.STAMP, p == on, () -> pickPath(n));
        }
        if (on == null) return;
        check(g, LX0, 208, PW, tr("path.hud"), v.hud, () -> send(Target.PATH_HUD, ""));
        if (on.locked()) {
            label(g, tr("path.locked"), RX0, Ui.RTOP);
            Ui.title(g, font, Component.translatable(on.key()), RX0, 33, PW, Ui.INK);
            Ui.wrap(g, font, Component.translatable(on.key() + ".lock"), RX0, 57, PW, Ui.INK, 8);
            return;
        }
        if (on.step().isEmpty()) {
            label(g, tr("path.done"), RX0, Ui.RTOP);
            Ui.title(g, font, Component.translatable(on.key()), RX0, 33, PW, Ui.GREEN);
            Ui.wrap(g, font, tr("path.done.text"), RX0, 57, PW, Ui.INK, 8);
            return;
        }
        String key = on.key() + "." + on.step();
        label(g, tr(on.key().equals(v.tracked) ? "path.now" : "path.next"), RX0, Ui.RTOP);
        Ui.title(g, font, Component.translatable(key), RX0, 33, PW, Ui.INK);
        int y = 54 + Ui.wrap(g, font, Component.translatable(key + ".text"), RX0, 54, PW, Ui.INK, 9) + 5;
        Ui.rule(g, RX0, RX1, y);
        Ui.wrap(g, font, tr(on.open() ? "path.here" : "path.there"), RX0, y + 5, PW, Ui.STAMP, 3);
    }

    /** Zoznam okien: služby Economy (kľúče {@code go.<cieľ>}) alebo okná ďalších modov (celý kľúč v {@code id}). */
    private void services(GuiGraphicsExtractor g, List<Service> all, int on, boolean own) {
        for (int i = 0; i < all.size(); i++) {
            int n = i;
            Service s = all.get(i);
            String key = own ? "realms_economy.hub.go." + target(s.target()).key() : s.id();
            two(g, Ui.TOP + i * 25, Component.translatable(key).getString(), s.note().isEmpty() ? Component.translatable(key + ".short").getString() : s.note(), "", "", Ui.INK, Ui.INK_SOFT, n == on,
                    () -> pick(() -> { if (own) service = n; else extra = n; }));
        }
        Service s = at(all, on);
        if (s == null) return;
        String key = own ? "realms_economy.hub.go." + target(s.target()).key() : s.id();
        Ui.title(g, font, Component.translatable(key), RX0, 33, PW, Ui.INK);
        int height = Ui.wrap(g, font, Component.translatable(key + ".text"), RX0, 57, PW, Ui.INK, 8);
        if (!s.open()) Ui.wrap(g, font, Component.translatable(key + ".locked"), RX0, 63 + height, PW, Ui.RED, 4);
    }

    private static final String[] GROUPS = {MarketTrend.CITY, MarketTrend.GOOD, MarketTrend.STOCK, MarketTrend.FUND};

    private static String trendName(Series s) {
        return switch (s.group()) {
            case MarketTrend.CITY -> Component.translatable("realms_economy.hub.trend." + s.name()).getString();
            case MarketTrend.GOOD -> item(s.name());
            case MarketTrend.FUND -> {
                int cut = s.name().indexOf('|');
                String firm = s.name().substring(cut + 1);
                yield Component.translatable(s.name().substring(0, cut)).getString() + (firm.isEmpty() ? "" : " · " + firm);
            }
            default -> Component.translatable(s.name()).getString();
        };
    }

    private static String trendValue(Series s, long v) {
        return switch (s.unit()) {
            case MarketTrend.PERCENT -> (v < 0 ? "−" : "") + percent(Math.abs(v));
            case MarketTrend.COUNT -> Long.toString(v);
            case MarketTrend.PRICE -> MarketScreen.price(v);
            default -> money(v);
        };
    }

    /** Zmena od prvej po poslednú hodnotu: pri percentách rozdiel v bodoch, inak v % z prvej hodnoty. */
    private static long trendChange(Series s) {
        if (s.values().size() < 2) return 0;
        long first = s.values().getFirst(), last = s.values().getLast();
        return s.unit() == MarketTrend.PERCENT ? last - first : first == 0 ? 0 : (last - first) * 10_000 / Math.abs(first);
    }

    /** Trh: vľavo čo sa dá sledovať (mesto, tovar, akcie, fondy), vpravo graf vývoja a zmena za zapísané dni. */
    private void market(GuiGraphicsExtractor g, View v) {
        int x = LX0;
        for (int i = 0; i < GROUPS.length; i++) {
            int n = i;
            Component name = tr("trend.group." + GROUPS[i]);
            int w = Ui.width(font, name.getString(), Ui.BOLD) + 8;
            boolean on = i == trendGroup;
            row(g, x, Ui.TOP - 2, w, 13, on, () -> pick(() -> { trendGroup = n; trendPage = 0; trend = 0; }));
            Ui.text(g, font, name, x + 4, Ui.TOP + 1, w, on ? Ui.INK : Ui.INK_SOFT);
            x += w + 2;
        }
        List<Series> all = v.market.stream().filter(s -> s.group().equals(GROUPS[trendGroup])).toList();
        if (all.isEmpty()) {
            Ui.wrap(g, font, tr("trend.none"), LX0, Ui.TOP + 20, PW, Ui.INK_SOFT, 4);
            return;
        }
        int rows = 7, top = Ui.TOP + 17;
        int p = pager(g, trendPage, all.size(), rows, 206, n -> trendPage = n);
        int sel = Math.min(trend, all.size() - 1);
        for (int i = 0; i < rows && p * rows + i < all.size(); i++) {
            int n = p * rows + i;
            Series s = all.get(n);
            long change = trendChange(s);
            String arrow = change > 0 ? "▲ " : change < 0 ? "▼ " : "";
            one(g, top + i * 19, trendName(s), s.values().isEmpty() ? "–" : arrow + trendValue(s, s.values().getLast()), change > 0 ? Ui.GREEN : change < 0 ? Ui.RED : Ui.INK, n == sel, () -> pick(() -> trend = n));
        }
        Series s = all.get(sel);
        label(g, tr("trend.group." + s.group()), RX0, Ui.RTOP);
        Ui.title(g, font, Component.literal(trendName(s)), RX0, 33, PW, Ui.INK);
        if (s.values().isEmpty()) {
            Ui.wrap(g, font, tr("trend.wait"), RX0, 57, PW, Ui.INK_SOFT, 5);
            return;
        }
        long change = trendChange(s);
        big(g, trendValue(s, s.values().getLast()), tr("trend.now"), 57, Ui.INK);
        String delta = (change > 0 ? "+" : change < 0 ? "−" : "") + percent(Math.abs(change));
        Ui.text(g, font, tr(s.values().size() < 2 ? "trend.first" : "trend.change", delta, s.values().size()), RX0, 74, PW, change > 0 ? Ui.GREEN : change < 0 ? Ui.RED : Ui.INK_SOFT);
        long min = s.values().stream().mapToLong(Long::longValue).min().orElse(0), max = s.values().stream().mapToLong(Long::longValue).max().orElse(0);
        Ui.lineChart(g, s.values(), RX0, 92, RX1, 166, change < 0 ? Ui.RED : Ui.STAMP, false);
        Ui.text(g, font, tr("trend.days", s.values().size()), RX0, 170, PW / 2, Ui.INK_SOFT);
        Ui.textRight(g, font, tr("trend.today").getString(), RX1, 170, Ui.INK_SOFT);
        right(g, tr("trend.min"), trendValue(s, min), 184, Ui.INK);
        right(g, tr("trend.max"), trendValue(s, max), 184 + Ui.LINE, Ui.INK);
        Ui.wrap(g, font, tr("trend.hint." + s.group()), RX0, 208, PW, Ui.INK_SOFT, 2);
    }
}
