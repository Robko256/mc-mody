package sk.realms.elite.reign.client;

import static sk.realms.elite.reign.client.PlumeClient.tr;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.elite.core.Flock;
import sk.realms.elite.core.Flock.Might;

/** Zvolená moc a zásoby: pierka vo vejári, mory v palici a kukly pod stropom. Pri Noci môr všetkým sčervená obraz. */
final class PlumeHud {
    private static final Skin S = Skin.ELITE;

    private PlumeHud() {
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        float red = PlumeClient.redness();
        if (red > 0) g.fillGradient(0, 0, g.guiWidth(), g.guiHeight(), (int) (0x50 * red) << 24 | 0xA00010, (int) (0x14 * red) << 24 | 0x600010);
        if (PlumeClient.now == null || mc.options.hideGui || mc.player == null || mc.player.isSpectator() || mc.screen != null || mc.getDebugOverlay().showDebugScreen()) return;
        Font font = mc.font;
        int sel = PlumeClient.now.selected(), wait = PlumeClient.wait(sel), w = 138, h = 40, x = g.guiWidth() - w - 4, y = g.guiHeight() - h - 4;
        Might m = Might.of(sel);
        S.panel(g, x, y - 20, x + w, y - 2, false);
        stock(g, font, "pierko", Integer.toString(PlumeClient.now.feathers()), x + 5, y - 18);
        stock(g, font, "akuma", Integer.toString(PlumeClient.now.moths()), x + 48, y - 18);
        stock(g, font, "kukla", PlumeClient.now.cocoons() * 100 / Flock.CEILING + " %", x + 88, y - 18);
        S.panel(g, x, y, x + w, y + h, wait == 0);
        PlumeClient.draw(g, m.key(), x + 4, y + 4, 32, wait != 0 ? 0x70FFFFFF : -1);
        Ui.bold(g, font, tr("might." + m.key()), x + 41, y + 6, w - 45, wait != 0 ? S.inkSoft() : 0xFFFFFFFF);
        Component state = wait > 0 ? tr("might.wait", wait) : wait < 0 ? tr("might.wait.days", -wait) : tr("might.ready", PlumeClient.KEY.getTranslatedKeyMessage());
        int accent = m.peacock() ? PlumeClient.BLUE : PlumeClient.MOTH;
        Ui.text(g, font, state, x + 41, y + 18, w - 45, wait != 0 ? S.inkSoft() : accent);
        int bar = w - 47, full = m.days > 0 ? m.days : m.rest;
        g.fill(x + 41, y + 31, x + 41 + bar, y + 34, S.ruleColor());
        g.fill(x + 41, y + 31, x + 41 + bar * Math.clamp(full - Math.abs(wait), 0, full) / full, y + 34, accent);
    }

    private static void stock(GuiGraphicsExtractor g, Font font, String icon, String text, int x, int y) {
        PlumeClient.draw(g, icon, x, y, 14, -1);
        Ui.text(g, font, text, x + 18, y + 3, 40, S.ink());
    }
}
