package sk.realms.elite.phantom.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.elite.arts.client.ArtsHud;
import sk.realms.economy.mind.Folk;
import sk.realms.elite.phantom.Phantom.Power;

/** Vybraný klam a tvár, za ktorou sa Prízrak práve skrýva; pri predstieranej smrti aj ako dlho ho nikto nevidí. */
final class MaskHud {
    private MaskHud() {
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (PhantomClient.now == null || mc.options.hideGui || mc.player == null || mc.player.isSpectator() || mc.screen != null || mc.getDebugOverlay().showDebugScreen()) return;
        Font font = mc.font;
        Skin s = Skin.MASK;
        // Vlastná maska zvnútra: čierny lak s dvoma otvormi pre oči sa priblíži a zmizne.
        if (Veils.inside > 0 && mc.options.getCameraType().isFirstPerson()) inside(g, (Veils.inside - delta.getGameTimeDeltaPartialTick(false)) / 14);
        String face = PhantomClient.now.face();
        if (!face.isEmpty()) {
            int x = ArtsHud.left(g), y = ArtsHud.top(g) - 18, w = ArtsHud.width();
            s.panel(g, x, y, x + w, y + 16, true);
            Ui.text(g, font, Component.translatable("realms_elite.phantom.hud.as", Folk.name(face)), x + 6, y + 4, w - 10, 0xFFFFFFFF);
        }
        int hidden = PhantomClient.lasts(Power.DEATH.ordinal());
        if (hidden <= 0) return;
        String t = Component.translatable("realms_elite.phantom.hud.hidden", (hidden + 19) / 20).getString();
        int tw = Ui.width(font, t, Ui.BOLD), cx = g.guiWidth() / 2, cy = g.guiHeight() / 2 + 24;
        s.panel(g, cx - tw / 2 - 8, cy - 5, cx + tw / 2 + 8, cy + 13, true);
        Ui.bold(g, font, Component.literal(t), cx - tw / 2, cy, tw + 4, 0xFFFFFFFF);
    }

    private static void inside(GuiGraphicsExtractor g, float q) {
        int w = g.guiWidth(), h = g.guiHeight(), color = (int) (235 * Math.clamp(q, 0, 1)) << 24 | 0x0C0A10;
        // Otvory sa zväčšujú, až maska prejde za okraj obrazovky.
        double open = 1 + (1 - q) * 1.6;
        for (int y = 0; y < h; y += 2) {
            double v = Math.abs(y + 1 - h * 0.48) / (h * 0.16 * open);
            double half = v >= 1 ? 0 : w * 0.17 * open * Math.sqrt(1 - v * v);
            int a = (int) (w * 0.27 - half), b = (int) (w * 0.27 + half), c = (int) (w * 0.73 - half), d = (int) (w * 0.73 + half);
            if (half == 0) g.fill(0, y, w, y + 2, color);
            else {
                g.fill(0, y, Math.max(0, a), y + 2, color);
                if (c > b) g.fill(b, y, c, y + 2, color);
                g.fill(Math.min(w, d), y, w, y + 2, color);
            }
        }
    }
}
