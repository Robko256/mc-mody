package sk.realms.economy.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.menu.FinanceMenu;
import sk.realms.economy.net.FinanceRequest;
import sk.realms.economy.net.FinanceSnapshot;

/** Okná poisťovne, holdingu, registra, úverov a obchodnej stanice; podtrieda dodá záložky a obsah. */
public abstract class FinanceScreen extends LedgerScreen<FinanceMenu> {
    protected FinanceScreen(FinanceMenu menu, Inventory inventory, Component title, String prefix) { super(menu, inventory, title, prefix); }

    public static FinanceScreen create(FinanceMenu menu, Inventory inventory, Component title) {
        return switch (menu.kind()) {
            case INSURANCE -> new InsuranceScreen(menu, inventory, title);
            case HOLDING, PORTRAIT -> new HoldingScreen(menu, inventory, title);
            case REGISTER -> new RegisterScreen(menu, inventory, title);
            case LOANS -> new LoanScreen(menu, inventory, title);
            case TRADE -> new TradeScreen(menu, inventory, title);
        };
    }

    /** Obsah záložky; volá sa len s prehľadom zo servera. */
    protected abstract void draw(GuiGraphicsExtractor g, int tab, FinanceSnapshot.View v);

    protected abstract void widgets(int tab, FinanceSnapshot.View v);

    protected FinanceSnapshot.View view() { return menu.view(); }

    @Override protected boolean loaded() { return view() != null; }
    @Override protected long balance() { return view().balance; }
    @Override protected void widgets(int tab) { widgets(tab, view()); }
    @Override protected void drawLoaded(GuiGraphicsExtractor g, int tab) { draw(g, tab, view()); }

    @Override
    protected Status message() {
        FinanceSnapshot.View v = view();
        return v.message.isEmpty() ? null : new Status(Component.translatable(v.message, money(v.messageAmount)), v.messageOk);
    }

    protected void send(int action, String id, String target, int a, int b, long amount) {
        ClientPacketDistributor.sendToServer(new FinanceRequest(menu.containerId, action, id, target, a, b, amount));
        typed = "";
    }
}
