package sk.realms.elite.judge.client;

import static sk.realms.elite.judge.client.LawWheel.tr;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.elite.judge.Judge.Power;
import sk.realms.elite.judge.Judge.Rule;

/** Vybraná moc Sudcu a pravidlá kruhu, v ktorom hráč práve stojí; tie vidí každý, koho sa týkajú. */
final class LawHud {
    private static final Skin S = Skin.OATH;

    private LawHud() {
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.player.isSpectator() || mc.screen != null || mc.getDebugOverlay().showDebugScreen()) return;
        Font font = mc.font;
        laws(g, font, mc);
        if (JudgeClient.now == null) return;
        int sel = JudgeClient.now.selected(), wait = JudgeClient.wait(sel), lasts = JudgeClient.lasts(sel);
        Power p = Power.of(sel);
        boolean idle = wait != 0 && lasts == 0;
        int w = 132, h = 40, x = g.guiWidth() - w - 4, y = g.guiHeight() - h - 4;
        if (JudgeClient.now.oaths() > 0) {
            S.panel(g, x, y - 18, x + w, y - 2, false);
            Ui.text(g, font, tr("hud.oaths", JudgeClient.now.oaths()), x + 6, y - 14, w - 10, S.ink());
        }
        S.panel(g, x, y, x + w, y + h, !idle);
        g.blit(RenderPipelines.GUI_TEXTURED, JudgeClient.icon(p.key()), x + 5, y + 4, 0, 0, 32, 32, 32, 32, idle ? 0x70FFFFFF : -1);
        Ui.bold(g, font, tr("power." + p.key()), x + 41, y + 6, w - 45, idle ? S.inkSoft() : 0xFFFFFFFF);
        Component state = lasts > 0 ? tr("hud.lasts", (lasts + 19) / 20) : wait < 0 ? tr("hud.days", -wait) : wait > 0 ? tr("hud.wait", (wait + 19) / 20) : tr("hud.ready", JudgeClient.KEY.getTranslatedKeyMessage());
        Ui.text(g, font, state, x + 41, y + 18, w - 45, idle ? S.inkSoft() : S.accent());
        int bar = w - 47, full = lasts > 0 ? p.lasts * 20 : p.wait * 20, left = lasts > 0 ? lasts : full - wait;
        g.fill(x + 41, y + 31, x + 41 + bar, y + 34, S.ruleColor());
        if (wait >= 0 || lasts > 0) g.fill(x + 41, y + 31, x + 41 + (full == 0 ? bar : bar * Math.clamp(left, 0, full) / full), y + 34, lasts > 0 ? 0xFFFFE9A8 : 0xFFC99A3A);
    }

    private static void laws(GuiGraphicsExtractor g, Font font, Minecraft mc) {
        Circles.Live c = Circles.around(mc.player.position());
        if (c == null) return;
        Power p = Power.of(c.power);
        int n = p == Power.TRIBUNAL ? Integer.bitCount(c.rules) : 1, w = 176, h = 22 + n * 19, x = 4, y = Math.max(4, g.guiHeight() / 2 - h / 2);
        S.panel(g, x, y, x + w, y + h, true);
        Ui.bold(g, font, tr("power." + p.key()), x + 8, y + 6, w - 50, 0xFFFFFFFF);
        Ui.labelRight(g, font, tr("hud.time", (c.left + 19) / 20).getString(), x + w - 6, y + 7, S.accent());
        if (p != Power.TRIBUNAL) {
            Ui.text(g, font, tr("hud." + p.key()), x + 8, y + 22, w - 14, S.ink());
            return;
        }
        int i = 0;
        for (Rule r : Rule.values()) if ((c.rules & 1 << r.ordinal()) != 0) {
            int ry = y + 19 + i++ * 19;
            g.blit(RenderPipelines.GUI_TEXTURED, JudgeClient.icon(r.key()), x + 6, ry, 0, 0, 16, 16, 32, 32, 32, 32);
            Ui.text(g, font, tr("rule." + r.key() + ".law"), x + 26, ry + 5, w - 30, S.ink());
        }
    }
}
