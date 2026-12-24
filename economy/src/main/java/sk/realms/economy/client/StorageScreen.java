package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.menu.StorageMenu;

/** Regál, sejf alebo schránka: vľavo 27 miest, vpravo inventár. */
public class StorageScreen extends FramedScreen<StorageMenu> {
    public StorageScreen(StorageMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, true); }

    @Override protected Skin skin() { return Skin.REGISTER; }
    @Override protected List<Component> tabs() { return List.of(); }
    @Override protected boolean showsInventory(int tab) { return true; }
    @Override protected void initTab(int tab) { }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        Ui.label(g, font, Component.translatable("realms_economy.central.box.content"), Ui.LX0, StorageMenu.BOX_Y - 12, Ui.PAGE_W, Ui.INK_SOFT);
        Ui.label(g, font, Component.translatable("realms_economy.ui.atm.inventory"), Ui.RX0, INVENTORY_TOP, Ui.PAGE_W, Ui.INK_SOFT);
        Ui.wrap(g, font, Component.translatable("realms_economy.fitting.storage"), Ui.LX0, 142, Ui.PAGE_W, Ui.INK_SOFT, 4);
    }
}
