package sk.realms.elite.dimen.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.elite.dimen.Dimen.Power;

/** Vybraná moc vpravo dole a priebeh sústredenia pod zameriavačom. */
final class RiftHud {
    private RiftHud() {
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (DimenClient.now == null || mc.options.hideGui || mc.player == null || mc.player.isSpectator() || mc.screen != null || mc.getDebugOverlay().showDebugScreen()) return;
        Font font = mc.font;
        Skin s = Skin.RIFT;
        int sel = DimenClient.now.selected(), wait = DimenClient.wait(sel);
        Power p = Power.of(sel);
        int w = 118, h = 40, x = g.guiWidth() - w - 4, y = g.guiHeight() - h - 4;
        s.panel(g, x, y, x + w, y + h, wait == 0);
        g.blit(RenderPipelines.GUI_TEXTURED, DimenClient.icon(p.key()), x + 4, y + 4, 0, 0, 32, 32, 32, 32, wait > 0 ? 0x70FFFFFF : -1);
        Ui.bold(g, font, Component.translatable("realms_elite.dimen.power." + p.key()), x + 40, y + 6, w - 44, wait > 0 ? s.inkSoft() : 0xFFFFFFFF);
        Component state = wait > 0 ? Component.translatable("realms_elite.dimen.hud.wait", (wait + 19) / 20) : Component.translatable("realms_elite.dimen.hud.ready", DimenClient.KEY.getTranslatedKeyMessage());
        Ui.text(g, font, state, x + 40, y + 18, w - 44, wait > 0 ? s.inkSoft() : s.accent());
        g.fill(x + 40, y + 31, x + w - 6, y + 34, s.ruleColor());
        g.fill(x + 40, y + 31, x + 40 + (w - 46) * (p.wait * 20 - Math.min(wait, p.wait * 20)) / (p.wait * 20), y + 34, wait > 0 ? 0xFF93A3C9 : 0xFF4F86FF);
        // Skok vidí skákajúci ako trhlinu, ktorá sa pred ním roztvorí.
        float jump = Rifts.jumped(mc.player.getId(), delta.getGameTimeDeltaPartialTick(false));
        if (jump > 0) for (int i = 0; i < g.guiHeight(); i += 4) {
            int mid = g.guiWidth() / 2 + (i * 37 % 13 - 6), gap = (int) ((1 - jump * jump) * g.guiWidth() / 2), a = (int) (200 * jump);
            g.fill(mid - gap - 3, i, mid - gap, i + 4, a << 24 | 0xEEF2FC);
            g.fill(mid - gap - 14, i, mid - gap - 3, i + 4, a / 2 << 24 | 0x2450E0);
            g.fill(mid + gap, i, mid + gap + 3, i + 4, a << 24 | 0xEEF2FC);
            g.fill(mid + gap + 3, i, mid + gap + 14, i + 4, a / 2 << 24 | 0x4F86FF);
        }
        float charge = Rifts.charge(mc.player.getId(), delta.getGameTimeDeltaPartialTick(false));
        if (charge < 0) return;
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2 + 16;
        g.fill(cx - 32, cy - 1, cx + 32, cy + 5, 0xFF060812);
        g.fill(cx - 31, cy, cx + 31, cy + 4, 0xFF1B2650);
        g.fill(cx - 31, cy, cx - 31 + (int) (62 * charge), cy + 4, 0xFF4F86FF);
        g.fill(cx - 31, cy, cx - 31 + (int) (62 * charge), cy + 1, 0xFFEEF2FC);
    }
}
