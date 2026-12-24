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
import sk.realms.economy.net.HubSnapshot.Service;
import sk.realms.economy.net.HubSnapshot.View;
import sk.realms.economy.world.HubService.Target;

/**
 * Hlavné menu REALMS (zápisník): Cesta (čo robiť ďalej), Moje firmy, Peniaze a okná ďalších modov (osada, štát).
 * Otvára sa klávesom (predvolene B) kdekoľvek vo svete.
 */
public class HubScreen extends LedgerScreen<HubMenu> {
    public static final KeyMapping KEY = new KeyMapping("key.realms_economy.hub", GLFW.GLFW_KEY_B, KeyMapping.Category.INVENTORY);
    public static final int TAB_PATH = 0, TAB_FIRMS = 1, TAB_MONEY = 2, TAB_WORLD = 3;
    private static final int ROWS = 6;
    /** Firma, ktorej karta sa má otvoriť hneď, ako príde register. */
    private static String openFirm = "";
    private int firm;
    private int service;
    private int page;
    private int path = -1;
    private int extra;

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
        return v == null || v.extras.isEmpty() ? List.of(tr("tab.path"), tr("tab.firms"), tr("tab.money")) : List.of(tr("tab.path"), tr("tab.firms"), tr("tab.money"), tr("tab.world"));
    }
    @Override protected boolean loaded() { return menu.view() != null; }
    @Override protected long balance() { return menu.view().balance; }
    @Override protected Status message() { return null; }

    public void pickFirm(int i) { pick(() -> firm = i); }
    public void pickService(int i) { pick(() -> service = i); }
    public void pickPath(int i) { pick(() -> path = i); }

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
}
