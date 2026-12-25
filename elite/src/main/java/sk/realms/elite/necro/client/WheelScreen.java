package sk.realms.elite.necro.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.elite.necro.Necro;
import sk.realms.elite.necro.NecroNetwork;

/** Koleso rozkazov: drž pravé tlačidlo, ukáž smer a pusti. Nie je to okno, hra pod ním beží ďalej. */
public final class WheelScreen extends Screen {
    /** Štyri rozkazy v poradí {@link Necro.Command}, potom návrat do Podsvetia a okno Nekromanta. */
    private static final String[] NAMES = {"command.follow", "command.defend", "command.guard", "command.free", "wheel.recall", "wheel.open"};
    private static final ItemStack[] ICONS = {new ItemStack(Items.LEAD), new ItemStack(Items.SHIELD), new ItemStack(Items.IRON_BARS), new ItemStack(Items.BONE), new ItemStack(Items.SOUL_SAND), new ItemStack(Items.WRITABLE_BOOK)};
    private static final int W = 104, H = 34, RX = 112, RY = 66;
    private final NecroNetwork.Hud hud;
    private final Skin skin;
    private int picked = -1;

    public WheelScreen(NecroNetwork.Hud hud) {
        super(Component.translatable("realms_elite.necro.wheel"));
        this.hud = hud;
        skin = ScytheHud.skin(hud.color());
    }

    private static Component tr(String key) { return Component.translatable("realms_elite.necro." + key); }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) { g.fill(0, 0, width, height, 0x60080406); }

    private static double angle(int i) { return -Math.PI / 2 + i * Math.PI / 3; }

    private int at(double mx, double my) {
        double dx = (mx - width / 2.0) / RX, dy = (my - height / 2.0) / RY;
        if (dx * dx + dy * dy < 0.05) return -1;
        return Math.floorMod((int) Math.round((Math.atan2(dy, dx) + Math.PI / 2) / (Math.PI / 3)), 6);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        picked = at(mouseX, mouseY);
        int cx = width / 2, cy = height / 2;
        // Kostené lúče z kryštálu k rozkazom.
        for (int i = 0; i < 6; i++) {
            int n = 13;
            for (int k = 3; k < n; k++) {
                int px = cx + (int) Math.round(Math.cos(angle(i)) * RX * k / n), py = cy + (int) Math.round(Math.sin(angle(i)) * RY * k / n);
                int r = k % 3 == 0 ? 2 : 1;
                g.fill(px - r, py - 1, px + r, py + 1, i == picked ? skin.accent() : 0xFF8F877A);
            }
        }
        Skin.diamond(g, cx, cy, 13, 0xFF17131A, 0xFF2A2328);
        Skin.diamond(g, cx, cy, 9, skin.accent(), skin.ink());
        for (int i = 0; i < 6; i++) {
            int x = cx + (int) Math.round(Math.cos(angle(i)) * RX) - W / 2, y = cy + (int) Math.round(Math.sin(angle(i)) * RY * 1.12) - H / 2;
            boolean on = i == picked, now = i == hud.command();
            skin.card(g, x, y, x + W, y + H, on);
            g.item(ICONS[i], x + 7, y + 9);
            Ui.bold(g, font, tr(NAMES[i]), x + 28, y + (now ? 8 : 13), W - 32, on ? 0xFFFFFFFF : skin.ink());
            if (now) Ui.label(g, font, tr("wheel.now"), x + 28, y + 20, W - 32, skin.accent());
        }
        Component about = picked < 0 ? tr("wheel.hint") : tr(NAMES[picked] + ".short");
        String s = about.getString();
        int w = Ui.width(font, s), by = cy + RY + H + 6;
        g.fill(cx - w / 2 - 6, by - 3, cx + w / 2 + 6, by + 11, 0xC0100B0E);
        Ui.text(g, font, s, cx - w / 2, by, w + 6, skin.ink());
    }

    private void choose(int i) {
        onClose();
        if (i < 0) return;
        if (i < Necro.Command.values().length) ScytheHud.send(NecroNetwork.Action.COMMAND, i);
        else ScytheHud.send(i == 4 ? NecroNetwork.Action.RECALL : NecroNetwork.Action.OPEN, 0);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        choose(at(event.x(), event.y()));
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (minecraft != null && minecraft.options.keyUse.matches(event)) {
            choose(picked);
            return true;
        }
        return super.keyReleased(event);
    }

}
