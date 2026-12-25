package sk.realms.elite.phantom.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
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
        int sel = PhantomClient.now.selected(), wait = PhantomClient.wait(sel), lasts = PhantomClient.lasts(sel);
        Power p = Power.of(sel);
        String face = PhantomClient.now.face();
        int w = 128, h = 40, x = g.guiWidth() - w - 4, y = g.guiHeight() - h - 4;
        if (!face.isEmpty()) {
            Component as = Component.translatable("realms_elite.phantom.hud.as", Folk.name(face));
            s.panel(g, x, y - 18, x + w, y - 2, true);
            Ui.text(g, font, as, x + 6, y - 14, w - 10, 0xFFFFFFFF);
        }
        s.panel(g, x, y, x + w, y + h, wait == 0);
        g.blit(RenderPipelines.GUI_TEXTURED, PhantomClient.icon(p.key()), x + 4, y + 4, 0, 0, 32, 32, 32, 32, wait != 0 && lasts == 0 ? 0x70FFFFFF : -1);
        Ui.bold(g, font, Component.translatable("realms_elite.phantom.power." + p.key()), x + 40, y + 6, w - 44, wait != 0 ? s.inkSoft() : 0xFFFFFFFF);
        Component state = lasts > 0 ? Component.translatable("realms_elite.phantom.hud.lasts", (lasts + 19) / 20)
                : wait < 0 ? Component.translatable("realms_elite.phantom.hud.tomorrow")
                : wait > 0 ? Component.translatable("realms_elite.phantom.hud.wait", (wait + 19) / 20)
                : Component.translatable("realms_elite.phantom.hud." + (p == Power.FACE && !face.isEmpty() ? "off" : "ready"), PhantomClient.KEY.getTranslatedKeyMessage());
        Ui.text(g, font, state, x + 40, y + 18, w - 44, wait != 0 && lasts == 0 ? s.inkSoft() : s.accent());
        int bar = w - 46, full = lasts > 0 ? p.lasts * 20 : p.wait * 20, left = lasts > 0 ? lasts : full - wait;
        g.fill(x + 40, y + 31, x + 40 + bar, y + 34, s.ruleColor());
        if (wait >= 0 || lasts > 0) g.fill(x + 40, y + 31, x + 40 + (full == 0 ? bar : bar * Math.clamp(left, 0, full) / full), y + 34, lasts > 0 ? 0xFFFFE9A8 : 0xFFD9D5E2);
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
