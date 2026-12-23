package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.core.Denomination;
import sk.realms.economy.menu.NotesMenu;

/** Výmena bankoviek: vľavo tabuľka hodnôt, vpravo priehradka a dve tlačidlá podľa vloženej bankovky. */
public class NotesScreen extends FramedScreen<NotesMenu> {
    private UiButton split, merge;

    public NotesScreen(NotesMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, true); }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_economy.central.notes." + key, args); }

    @Override protected Skin skin() { return Skin.BANK; }
    @Override protected List<Component> tabs() { return List.of(); }
    @Override protected boolean showsInventory(int tab) { return true; }
    @Override protected Component subtitle() { return Component.translatable("realms_economy.counter.subtitle"); }

    @Override
    protected void initTab(int tab) {
        int w = Ui.RX1 - Ui.RX0;
        split = button(Ui.RX0, 52, w, 16, Component.empty(), UiButton.Kind.PRIMARY, () -> click(NotesMenu.SPLIT));
        merge = button(Ui.RX0, 72, w, 16, Component.empty(), UiButton.Kind.SECONDARY, () -> click(NotesMenu.MERGE));
        refresh();
    }

    private void click(int id) {
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refresh();
    }

    private void refresh() {
        ItemStack in = menu.inputStack();
        Denomination down = NotesMenu.result(in, NotesMenu.SPLIT), up = NotesMenu.result(in, NotesMenu.MERGE);
        split.active = down != null;
        merge.active = up != null;
        split.setMessage(down == null ? tr("split") : tr("split_to", in.getCount() * 10, CounterScreen.money(down.value())));
        merge.setMessage(up == null ? tr("merge") : tr("merge_to", in.getCount() / 10, CounterScreen.money(up.value())));
    }

    @Override
    protected void drawTabBackground(GuiGraphicsExtractor g, int tab) {
        Denomination[] all = Denomination.values();
        for (int i = 0; i < all.length; i++) g.item(new ItemStack(EconomyContent.coin(all[all.length - 1 - i])), Ui.LX0, 74 + i * 24);
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        int w = Ui.PAGE_W;
        Ui.label(g, font, tr("table"), Ui.LX0, Ui.TOP + 6, w, Ui.INK_SOFT);
        Ui.rule(g, Ui.LX0, Ui.LX1, Ui.TOP + 15);
        Denomination[] all = Denomination.values();
        for (int i = 0; i < all.length; i++) {
            Denomination d = all[all.length - 1 - i];
            Ui.bold(g, font, Component.literal(CounterScreen.money(d.value())), Ui.LX0 + 22, 78 + i * 24, 60, Ui.INK);
            if (i < all.length - 1) Ui.textRight(g, font, "= 10 × " + CounterScreen.money(d.value() / 10), Ui.LX1, 78 + i * 24, Ui.INK);
        }
        Ui.wrap(g, font, tr("note"), Ui.LX0, 156, w, Ui.INK_SOFT, 5);
        Ui.wrap(g, font, menu.inputStack().isEmpty() ? tr("hint") : tr("value", CounterScreen.money(sk.realms.economy.world.EconomyService.cashValue(menu.inputStack()))),
                Ui.RX0 + 24, Ui.RTOP + 2, Ui.RX1 - Ui.RX0 - 24, Ui.INK, 2);
        Ui.label(g, font, Component.translatable("realms_economy.ui.atm.inventory"), Ui.RX0, INVENTORY_TOP, Ui.RX1 - Ui.RX0, Ui.INK_SOFT);
    }
}
