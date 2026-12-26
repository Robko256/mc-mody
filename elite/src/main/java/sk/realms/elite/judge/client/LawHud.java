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
import sk.realms.elite.arts.client.ArtsHud;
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
        if (JudgeClient.now == null || JudgeClient.now.oaths() == 0) return;
        int x = ArtsHud.left(g), y = ArtsHud.top(g) - 18, w = ArtsHud.width();
        S.panel(g, x, y, x + w, y + 16, false);
        Ui.text(g, font, tr("hud.oaths", JudgeClient.now.oaths()), x + 6, y + 4, w - 10, S.ink());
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
