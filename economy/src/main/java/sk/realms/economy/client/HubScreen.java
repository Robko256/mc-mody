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
import sk.realms.economy.net.HubSnapshot.Service;
import sk.realms.economy.net.HubSnapshot.View;
import sk.realms.economy.world.HubService.Target;

/** Podnikateľský zápisník: Moje firmy a Peniaze. Otvára sa klávesom (predvolene B) kdekoľvek vo svete. */
public class HubScreen extends LedgerScreen<HubMenu> {
    public static final KeyMapping KEY = new KeyMapping("key.realms_economy.hub", GLFW.GLFW_KEY_B, KeyMapping.Category.INVENTORY);
    public static final int TAB_FIRMS = 0, TAB_MONEY = 1;
    private static final int ROWS = 6;
    /** Firma, ktorej karta sa má otvoriť hneď, ako príde register. */
    private static String openFirm = "";
    private int firm;
    private int service;
    private int page;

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

    @Override protected List<Component> tabs() { return List.of(tr("tab.firms"), tr("tab.money")); }
    @Override protected boolean loaded() { return menu.view() != null; }
    @Override protected long balance() { return menu.view().balance; }
    @Override protected Status message() { return null; }

    public void pickFirm(int i) { pick(() -> firm = i); }
    public void pickService(int i) { pick(() -> service = i); }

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
        if (tab == TAB_MONEY) {
            Service s = at(v.services, service);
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
        if (tab == TAB_MONEY) {
            money(g, v);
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
            two(g, Ui.TOP + i * 25, f.name(), Component.translatable(f.type()).getString(), money(f.balance()), "", tone(f.balance()), Ui.INK_SOFT, n == Math.min(firm, v.firms.size() - 1), () -> pickFirm(n));
        }
        Firm f = at(v.firms, firm);
        label(g, Component.translatable(f.type()), RX0, Ui.RTOP);
        Ui.title(g, font, Component.literal(f.name()), RX0, 33, PW, Ui.INK);
        big(g, money(f.balance()), tr("on_account"), 57, tone(f.balance()));
    }

    private void money(GuiGraphicsExtractor g, View v) {
        for (int i = 0; i < v.services.size(); i++) {
            int n = i;
            Service s = v.services.get(i);
            String key = "go." + target(s.target()).key();
            two(g, Ui.TOP + i * 25, tr(key).getString(), s.note().isEmpty() ? tr(key + ".short").getString() : s.note(), "", "", Ui.INK, Ui.INK_SOFT, n == service, () -> pickService(n));
        }
        Service s = at(v.services, service);
        if (s == null) return;
        String key = "go." + target(s.target()).key();
        Ui.title(g, font, tr(key), RX0, 33, PW, Ui.INK);
        int height = Ui.wrap(g, font, tr(key + ".text"), RX0, 57, PW, Ui.INK, 8);
        if (!s.open()) Ui.wrap(g, font, tr(key + ".locked"), RX0, 63 + height, PW, Ui.RED, 4);
    }
}
