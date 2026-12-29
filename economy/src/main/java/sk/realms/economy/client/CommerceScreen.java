package sk.realms.economy.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.CommerceMenu;
import sk.realms.economy.net.CommerceRequest;
import sk.realms.economy.net.CommerceSnapshot.Firm;
import sk.realms.economy.net.CommerceSnapshot.View;

/** Okná predajne, trhoviska, dodávky vopred a zmluvného stola; podtrieda dodá záložky a obsah. */
public abstract class CommerceScreen extends PageScreen<CommerceMenu> {
    private int firm;

    protected CommerceScreen(CommerceMenu menu, Inventory inventory, Component title, String prefix) { super(menu, inventory, title, prefix); }

    public static CommerceScreen create(CommerceMenu menu, Inventory inventory, Component title) {
        return switch (menu.kind()) {
            case SHOP -> new ShopScreen(menu, inventory, title);
            case MARKETPLACE -> new MarketplaceScreen(menu, inventory, title);
            case FORWARD -> new ForwardScreen(menu, inventory, title);
            case DEAL -> new DealScreen(menu, inventory, title);
            case OPEN -> new OpenScreen(menu, inventory, title);
            case EVENING -> new EveningScreen(menu, inventory, title);
            case EMPIRE -> new EmpireScreen(menu, inventory, title);
            case WEALTH -> new WealthScreen(menu, inventory, title);
        };
    }

    @Override protected boolean fullPage() { return false; }

    /** Prišiel prehľad: prázdny pult ukáže výber podniku, ktorý po otvorení uvoľní miesto oknu podniku. */
    static void updated(CommerceScreen screen) {
        CommerceMenu menu = screen.menu;
        View v = menu.view();
        boolean empty = menu.kind() == CommerceMenu.Kind.SHOP && v != null && v.name.isEmpty();
        if (menu.kind() == CommerceMenu.Kind.SHOP && empty != screen instanceof OpenScreen) {
            var mc = net.minecraft.client.Minecraft.getInstance();
            Inventory inv = mc.player.getInventory();
            // Rovnaké menu, iná obrazovka; bez zavretia okna na serveri.
            mc.screen = null;
            mc.setScreen(empty ? new OpenScreen(menu, inv, screen.getTitle()) : new ShopScreen(menu, inv, screen.getTitle()));
            return;
        }
        screen.refreshView();
    }

    protected abstract void draw(GuiGraphicsExtractor g, int tab, View v);

    protected abstract void widgets(int tab, View v);

    protected View view() { return menu.view(); }

    @Override protected boolean loaded() { return view() != null; }
    @Override protected long balance() { return view().balance; }
    @Override protected void widgets(int tab) { widgets(tab, view()); }
    @Override protected void drawLoaded(GuiGraphicsExtractor g, int tab) { draw(g, tab, view()); }

    @Override
    protected Status message() {
        View v = view();
        return v.message.isEmpty() ? null : new Status(Component.translatable(v.message, money(v.messageAmount), v.messageUnits), v.messageOk);
    }

    protected void send(int action, String id, int a, int b, long amount) {
        ClientPacketDistributor.sendToServer(new CommerceRequest(menu.containerId, action, id, a, b, amount));
        typed = "";
    }

    protected static String share(double v) { return Math.round(v * 100) + " %"; }

    protected String pieces(long n) { return Component.translatable("realms_economy.market.pieces", n).getString(); }

    /** Meno NPC firmy zo servera ({@code kľúč|zakladateľ}). */
    protected static String npc(String name) {
        int cut = name.indexOf('|');
        if (cut < 0) return name;
        String founder = name.substring(cut + 1);
        return founder.isEmpty() ? I18n.get(name.substring(0, cut)) : I18n.get(name.substring(0, cut), I18n.get("realms_economy.npc.founder." + founder));
    }

    // ---------------------------------------------------------------- prázdny blok: ktorá firma tu otvorí

    protected void openWidgets(View v, int action) {
        if (!v.firms.isEmpty()) main = primary(PW, tr("open"), () -> send(action, at(v.firms, firm).id(), 0, 0, 0));
    }

    protected void drawOpen(GuiGraphicsExtractor g, View v) {
        if (v.firms.isEmpty()) {
            empty(g, tr("no_firm"));
        } else {
            for (int i = 0; i < Math.min(6, v.firms.size()); i++) {
                int at = i;
                Firm f = v.firms.get(i);
                one(g, Ui.TOP + i * 13, f.name(), money(f.balance()), Ui.INK, f == at(v.firms, firm), () -> pick(() -> firm = at));
            }
        }
        label(g, tr("about"), RX0, Ui.RTOP);
        Ui.wrap(g, font, tr("about.text"), RX0, 36, PW, Ui.INK, 13);
    }
}
