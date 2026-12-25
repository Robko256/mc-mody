package sk.realms.elite.dimen.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.elite.dimen.Dimen.Power;
import sk.realms.elite.dimen.DimenNetwork;

/** Koleso ôsmich mocí v podobe brány: drž kláves, ukáž smer a pusti. V strede je okno siete. Hra pod ním beží ďalej. */
public final class RiftWheel extends Screen {
    private static final int R = 78, BOX = 38;
    private final DimenNetwork.Hud hud;
    /** 0–7 moc, 8 = okno, −1 = nič. */
    private int picked = -1;

    public RiftWheel(DimenNetwork.Hud hud) {
        super(Component.translatable("realms_elite.dimen.wheel"));
        this.hud = hud;
    }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.dimen." + key, args); }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) { g.fill(0, 0, width, height, 0x60040612); }

    private static double angle(int i) { return -Math.PI / 2 + i * Math.PI / 4; }

    private int cy() { return height / 2 - 10; }

    private int at(double mx, double my) {
        double dx = mx - width / 2.0, dy = my - cy(), d = Math.hypot(dx, dy);
        if (d < 24) return 8;
        return d > R + 50 ? -1 : Math.floorMod((int) Math.round((Math.atan2(dy, dx) + Math.PI / 2) / (Math.PI / 4)), 8);
    }

    /** Kruh z vodorovných pásov. */
    private static void disc(GuiGraphicsExtractor g, int cx, int cy, int out, int in, int color) {
        for (int y = -out; y <= out; y++) {
            int a = (int) Math.sqrt(out * out - y * y), b = Math.abs(y) < in ? (int) Math.sqrt(in * in - y * y) : 0;
            if (b == 0) g.fill(cx - a, cy + y, cx + a, cy + y + 1, color);
            else {
                g.fill(cx - a, cy + y, cx - b, cy + y + 1, color);
                g.fill(cx + b, cy + y, cx + a, cy + y + 1, color);
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        picked = at(mouseX, mouseY);
        int cx = width / 2, cy = cy();
        Skin s = Skin.RIFT;
        disc(g, cx, cy, R + 27, R - 27, 0xB00A0F24);
        disc(g, cx, cy, R + 28, R + 25, 0xFF93A3C9);
        disc(g, cx, cy, R + 25, R + 24, 0xFFEEF2FC);
        disc(g, cx, cy, R - 26, R - 28, 0xFF93A3C9);
        for (int i = 0; i < 8; i++) {
            double m = angle(i) + Math.PI / 8;
            Skin.diamond(g, cx + (int) Math.round(Math.cos(m) * (R + 27)), cy + (int) Math.round(Math.sin(m) * (R + 27)), 4, 0xFF4F86FF, 0xFFEEF2FC);
        }
        for (int i = 0; i < 8; i++) {
            int x = cx + (int) Math.round(Math.cos(angle(i)) * R), y = cy + (int) Math.round(Math.sin(angle(i)) * R);
            boolean on = i == picked;
            if (on || i == hud.selected()) {
                disc(g, x, y, BOX / 2 + 3, 0, on ? 0xFF2B48A8 : 0xFF1B2650);
                disc(g, x, y, BOX / 2 + 3, BOX / 2 + 1, on ? 0xFFEEF2FC : 0xFF4F86FF);
            }
            int wait = DimenClient.wait(i);
            g.blit(RenderPipelines.GUI_TEXTURED, DimenClient.icon(Power.of(i).key()), x - 16, y - 16, 0, 0, 32, 32, 32, 32, wait > 0 ? 0x60FFFFFF : -1);
            if (wait > 0) {
                String t = Integer.toString((wait + 19) / 20);
                Ui.bold(g, font, Component.literal(t), x - Ui.width(font, t, Ui.BOLD) / 2, y - 4, 30, 0xFFFFFFFF);
            }
        }
        disc(g, cx, cy, 21, 0, picked == 8 ? 0xFF2B48A8 : 0xE0101836);
        disc(g, cx, cy, 21, 19, picked == 8 ? 0xFFEEF2FC : 0xFF93A3C9);
        g.blit(RenderPipelines.GUI_TEXTURED, DimenClient.icon("network"), cx - 16, cy - 16, 0, 0, 32, 32, 32, 32);

        int w = 250, x0 = cx - w / 2, y0 = cy + R + 34;
        s.panel(g, x0, y0, x0 + w, y0 + 36, picked >= 0);
        Component name = picked < 0 ? tr("wheel") : picked == 8 ? tr("wheel.open") : tr("power." + Power.of(picked).key());
        Component text = picked < 0 ? tr("wheel.hint") : picked == 8 ? tr("wheel.open.short") : tr("power." + Power.of(picked).key() + ".short");
        Ui.bold(g, font, name, x0 + 8, y0 + 6, w - 16, 0xFFFFFFFF);
        Ui.text(g, font, text, x0 + 8, y0 + 20, w - 14, s.ink());
    }

    private void choose(int i) {
        onClose();
        if (i == 8) DimenClient.send(DimenNetwork.Action.OPEN, 0);
        else if (i >= 0) DimenClient.send(DimenNetwork.Action.SELECT, i);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        choose(at(event.x(), event.y()));
        return true;
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (DimenClient.KEY.matches(event)) {
            choose(picked);
            return true;
        }
        return super.keyReleased(event);
    }
}
