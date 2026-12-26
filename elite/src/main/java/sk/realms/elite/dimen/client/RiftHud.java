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
