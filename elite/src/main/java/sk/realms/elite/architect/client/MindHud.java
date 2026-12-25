package sk.realms.elite.architect.client;

import static sk.realms.elite.architect.client.ArchitectClient.tr;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.mind.Folk;
import sk.realms.elite.architect.Architect;
import sk.realms.elite.architect.Architect.Command;
import sk.realms.elite.architect.Architect.Power;
import sk.realms.elite.architect.ArchitectNetwork.Seen;

/** Vybraná moc a pri mieridle myseľ, na ktorú sa Architekt pozerá: čo cíti a ako veľmi sa bráni. */
final class MindHud {
    private static final Skin S = Skin.MIND;

    private MindHud() {
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (ArchitectClient.now == null || mc.options.hideGui || mc.player == null || mc.player.isSpectator() || mc.screen != null || mc.getDebugOverlay().showDebugScreen()) return;
        Font font = mc.font;
        int aim = ArchitectClient.sight.aim();
        if (aim >= 0 && aim < ArchitectClient.sight.minds().size()) mind(g, font, ArchitectClient.sight.minds().get(aim));
        int sel = ArchitectClient.now.selected(), wait = ArchitectClient.wait(sel), lasts = ArchitectClient.lasts(sel);
        Power p = Power.of(sel);
        boolean idle = wait > 0 && lasts == 0;
        int w = 132, h = 40, x = g.guiWidth() - w - 4, y = g.guiHeight() - h - 4;
        if (p == Power.ORDER) {
            Command c = Command.of(ArchitectClient.now.command());
            S.panel(g, x, y - 20, x + w, y - 2, false);
            ArchitectClient.draw(g, ArchitectClient.icon(c.key()), x + 5, y - 19, 16, -1);
            Ui.text(g, font, tr("command." + c.key()), x + 26, y - 15, w - 30, S.ink());
        }
        S.panel(g, x, y, x + w, y + h, !idle);
        ArchitectClient.draw(g, ArchitectClient.icon(p.key()), x + 5, y + 4, 32, idle ? 0x70FFFFFF : -1);
        Ui.bold(g, font, tr("power." + p.key()), x + 41, y + 6, w - 45, idle ? S.inkSoft() : 0xFFFFFFFF);
        Component state = lasts > 0 ? tr("hud.lasts", (lasts + 19) / 20) : wait > 0 ? tr("hud.wait", (wait + 19) / 20) : tr("hud.ready", ArchitectClient.KEY.getTranslatedKeyMessage());
        Ui.text(g, font, state, x + 41, y + 18, w - 45, idle ? S.inkSoft() : S.accent());
        int bar = w - 47, full = lasts > 0 ? (p == Power.HEAD ? 30 : p.lasts) * 20 : p.wait * 20, left = lasts > 0 ? lasts : full - wait;
        g.fill(x + 41, y + 31, x + 41 + bar, y + 34, S.ruleColor());
        g.fill(x + 41, y + 31, x + 41 + (full == 0 ? bar : bar * Math.clamp(left, 0, full) / full), y + 34, lasts > 0 ? 0xFFD8FFFB : 0xFF5FD0C6);
    }

    private static void mind(GuiGraphicsExtractor g, Font font, Seen m) {
        int w = 126, h = 38, x = g.guiWidth() / 2 + 14, y = g.guiHeight() / 2 + 10;
        boolean firm = m.resistance() >= Architect.FIRM;
        S.panel(g, x, y, x + w, y + h, false);
        ArchitectClient.draw(g, ArchitectClient.feeling(m.emotion()), x + 4, y + 4, 24, -1);
        Ui.bold(g, font, Folk.name(m.name()), x + 32, y + 5, w - 36, 0xFFFFFFFF);
        Ui.label(g, font, m.emotion() < 0 ? tr("calm") : tr("hud.feels", ArchitectClient.emotion(m.emotion()), m.level()), x + 32, y + 17, w - 36, S.ink());
        Ui.label(g, font, tr("hud.resist"), x + 5, y + 29, 40, S.inkSoft());
        meter(g, x + 46, y + 29, w - 78, 5, m.resistance(), firm ? 0xFFE3A766 : 0xFF5FD0C6);
        Ui.labelRight(g, font, m.resistance() + " %", x + w - 5, y + 28, firm ? 0xFFE3A766 : S.ink());
    }

    /** Pásik v % na tmavej ploche. */
    static void meter(GuiGraphicsExtractor g, int x, int y, int w, int h, int percent, int color) {
        g.fill(x, y, x + w, y + h, 0x60000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x30FFFFFF);
        g.fill(x + 1, y + 1, x + 1 + (w - 2) * Math.clamp(percent, 0, 100) / 100, y + h - 1, color);
    }
}
