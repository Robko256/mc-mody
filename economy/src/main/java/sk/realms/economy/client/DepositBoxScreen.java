package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.DepositBoxMenu;

/** Bezpečnostná schránka: vľavo 27 miest, vpravo inventár; pred prvým použitím ponuka na prenájom. */
public class DepositBoxScreen extends FramedScreen<DepositBoxMenu> {
    private int shown = -1;

    public DepositBoxScreen(DepositBoxMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, true); }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_economy.central.box." + key, args); }

    @Override protected Skin skin() { return Skin.BANK; }
    @Override protected List<Component> tabs() { return List.of(); }
    @Override protected boolean showsInventory(int tab) { return true; }
    @Override protected Component subtitle() { return Component.translatable("realms_economy.counter.subtitle"); }

    @Override
    protected void initTab(int tab) {
        shown = menu.state();
        if (!menu.rented()) button(Ui.LX0, 140, Ui.PAGE_W, 16, tr("rent", CounterScreen.money(menu.fee())), UiButton.Kind.PRIMARY, () -> {
            if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, DepositBoxMenu.RENT);
        });
    }

    /** Stav prichádza zo servera až po otvorení okna. */
    @Override
    protected void containerTick() {
        super.containerTick();
        if (shown != menu.state() || !menu.rented() && menu.fee() != fee) {
            fee = menu.fee();
            rebuildWidgets();
        }
    }

    private int fee = -1;

    @Override
    protected Status status() { return menu.state() == DepositBoxMenu.POOR ? new Status(tr("poor"), false) : null; }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        if (menu.rented()) {
            Ui.label(g, font, tr("content"), Ui.LX0, DepositBoxMenu.BOX_Y - 12, Ui.PAGE_W, Ui.INK_SOFT);
            Ui.wrap(g, font, tr("safe"), Ui.LX0, 142, Ui.PAGE_W, Ui.INK_SOFT, 5);
        } else {
            Ui.wrap(g, font, tr("offer"), Ui.LX0, 66, Ui.PAGE_W, Ui.INK, 6);
        }
        Ui.label(g, font, Component.translatable("realms_economy.ui.atm.inventory"), Ui.RX0, INVENTORY_TOP, Ui.RX1 - Ui.RX0, Ui.INK_SOFT);
        Ui.wrap(g, font, tr("private"), Ui.RX0, Ui.RTOP + 6, Ui.RX1 - Ui.RX0, Ui.INK_SOFT, 5);
    }
}
