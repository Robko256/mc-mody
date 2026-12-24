package sk.realms.economy.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.lwjgl.glfw.GLFW;
import sk.realms.economy.client.ui.FramedScreen;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.UiButton;
import sk.realms.economy.menu.PinMenu;

/** Klávesnica na PIN: vľavo štyri okienka, vpravo číslice. Dá sa písať aj na klávesnici počítača. */
public class PinScreen extends FramedScreen<PinMenu> {
    private String typed = "";
    private int wrong;
    private boolean failed;

    public PinScreen(PinMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, false); }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_economy.pin." + key, args); }

    @Override protected Skin skin() { return Skin.TERMINAL; }
    @Override protected List<Component> tabs() { return List.of(); }

    @Override
    protected void initTab(int tab) {
        for (int i = 1; i <= 9; i++) key(i, (i - 1) % 3, (i - 1) / 3);
        key(0, 1, 3);
        button(Ui.RX0 + 118, 158, 52, 32, Component.literal("←"), UiButton.Kind.SECONDARY, () -> press(PinMenu.BACK));
    }

    private void key(int digit, int column, int row) {
        button(Ui.RX0 + 4 + column * 57, 44 + row * 38, 52, 32, Component.literal(Integer.toString(digit)), UiButton.Kind.SECONDARY, () -> press(digit));
    }

    public void press(int button) {
        if (menu.blocked() > 0 || minecraft == null || minecraft.gameMode == null) return;
        failed = false;
        if (button == PinMenu.BACK) typed = typed.isEmpty() ? "" : typed.substring(0, typed.length() - 1);
        else typed = typed.length() >= PinMenu.LENGTH ? Integer.toString(button) : typed + button;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        if (k >= GLFW.GLFW_KEY_0 && k <= GLFW.GLFW_KEY_9) press(k - GLFW.GLFW_KEY_0);
        else if (k >= GLFW.GLFW_KEY_KP_0 && k <= GLFW.GLFW_KEY_KP_9) press(k - GLFW.GLFW_KEY_KP_0);
        else if (k == GLFW.GLFW_KEY_BACKSPACE) press(PinMenu.BACK);
        else return super.keyPressed(event);
        return true;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (menu.wrong() == wrong) return;
        wrong = menu.wrong();
        typed = "";
        failed = true;
    }

    @Override
    protected Status status() { return menu.blocked() > 0 ? new Status(tr("blocked", menu.blocked()), false) : failed ? new Status(tr("wrong"), false) : null; }

    @Override
    protected void drawTab(GuiGraphicsExtractor g, int tab) {
        for (int i = 0; i < PinMenu.LENGTH; i++) {
            int x = Ui.LX0 + 6 + i * 42;
            g.fill(x, 74, x + 36, 118, failed ? Ui.RED : Ui.INK_SOFT);
            g.fill(x + 1, 75, x + 35, 117, Ui.PAPER_HI);
            if (i < typed.length()) Ui.big(g, font, menu.setting() ? typed.substring(i, i + 1) : "•", x + 14, 88, 20, Ui.INK);
        }
        Ui.wrap(g, font, tr(menu.setting() ? "choose" : "enter"), Ui.LX0, 134, Ui.PAGE_W, Ui.INK_SOFT, 5);
    }
}
