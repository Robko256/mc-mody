package sk.realms.elite.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.elite.home.LiftMenu;

/** Tlačidlá výťahu: každé podlažie jedno, najvyššie hore; kde kabína stojí, sa kliknúť nedá. */
public final class LiftScreen extends FramedScreen<LiftMenu> {
    private int shown = -1;

    public LiftScreen(LiftMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    @Override protected Skin skin() { return Skin.ELITE; }
    @Override protected List<Component> tabs() { return List.of(); }

    private int floors() {
        int n = 0;
        while (n < LiftMenu.MOST && menu.up(n) >= 0) n++;
        return n;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (shown != floors() * 100 + menu.at()) rebuildWidgets();
    }

    @Override
    protected void initTab(int tab) {
        int n = floors();
        shown = n * 100 + menu.at();
        for (int i = 0; i < n; i++) {
            int up = menu.up(i);
            button(Ui.LX0 + 40, 10 + (n - 1 - i) * 26, Ui.RX1 - Ui.LX0 - 80, 20, Component.translatable("realms_elite.home.floor." + menu.floor(i)), UiButton.Kind.SECONDARY, () -> ClientPacketDistributor.sendToServer(new LiftMenu.Go(menu.containerId, up))).active = up != menu.at();
        }
    }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) { }
}
