package sk.realms.elite.beast.client;

import static sk.realms.elite.beast.client.BeastClient.tr;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.elite.beast.Beastlord;
import sk.realms.elite.beast.Beastlord.Aspect;
import sk.realms.elite.beast.Beastlord.Command;
import sk.realms.elite.beast.Beastlord.Power;

/** Vybraná moc, svorka jedným riadkom a okraje obrazu, keď sa Vládca pozerá očami zvieraťa. */
final class PackHud {
    private static final Skin S = Skin.PACK;

    private PackHud() {
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (BeastClient.now == null || mc.options.hideGui || mc.player == null || mc.player.isSpectator() || mc.screen != null || mc.getDebugOverlay().showDebugScreen()) return;
        Font font = mc.font;
        Entity eyes = BeastClient.eyes();
        if (eyes != null) sight(g, font, eyes);
        int sel = BeastClient.now.selected(), wait = BeastClient.wait(sel), lasts = BeastClient.lasts(sel);
        Power p = Power.of(sel);
        boolean idle = wait > 0 && lasts == 0;
        int w = 138, h = 40, x = g.guiWidth() - w - 4, y = g.guiHeight() - h - 4;
        Command c = Command.of(BeastClient.now.command());
        S.panel(g, x, y - 20, x + w, y - 2, false);
        BeastClient.draw(g, BeastClient.icon(c.key()), x + 5, y - 19, 16, -1);
        Ui.text(g, font, tr("command." + c.key() + ".short"), x + 26, y - 15, w - 70, S.ink());
        Ui.textRight(g, font, BeastClient.now.points() + " / " + Beastlord.LIMIT, x + w - 6, y - 15, S.inkSoft());
        S.panel(g, x, y, x + w, y + h, !idle);
        BeastClient.draw(g, BeastClient.icon(p == Power.ASPECT ? Aspect.of(BeastClient.now.aspect()).key() : p.key()), x + 4, y + 4, 32, idle ? 0x70FFFFFF : -1);
        Ui.bold(g, font, p == Power.ASPECT ? tr("aspect." + Aspect.of(BeastClient.now.aspect()).key()) : tr("power." + p.key()), x + 41, y + 6, w - 45, idle ? S.inkSoft() : 0xFFFFFFFF);
        Component state = lasts > 0 ? left("hud.lasts", lasts) : wait > 0 ? left("hud.wait", wait) : tr("hud.ready", BeastClient.KEY.getTranslatedKeyMessage());
        Ui.text(g, font, state, x + 41, y + 18, w - 45, idle ? S.inkSoft() : S.accent());
        int bar = w - 47, full = lasts > 0 ? p == Power.BORDER ? Beastlord.BORDER_LASTS : p.lasts * 20 : (p.wait + (p == Power.GATE ? 0 : p.lasts)) * 20, now = lasts > 0 ? lasts : full - wait;
        g.fill(x + 41, y + 31, x + 41 + bar, y + 34, S.ruleColor());
        g.fill(x + 41, y + 31, x + 41 + (full == 0 ? bar : (int) ((long) bar * Math.clamp(now, 0, full) / full)), y + 34, lasts > 0 ? 0xFFFFD08A : S.accent());
    }

    /** Do dvoch minút sekundy, potom minúty. */
    private static Component left(String key, int ticks) { return ticks > 2400 ? tr(key + ".min", (ticks + 1199) / 1200) : tr(key, (ticks + 19) / 20); }

    private static void sight(GuiGraphicsExtractor g, Font font, Entity e) {
        int w = g.guiWidth(), h = g.guiHeight(), edge = 0x801A0E08, none = 0x001A0E08;
        g.fillGradient(0, 0, w, h / 4, edge, none);
        g.fillGradient(0, h - h / 4, w, h, none, edge);
        for (int i = 0; i < 12; i++) {
            int a = (int) (0x80 * (1 - i / 12.0)) << 24 | 0x1A0E08, s = w / 60 + 1;
            g.fill(i * s, 0, (i + 1) * s, h, a);
            g.fill(w - (i + 1) * s, 0, w - i * s, h, a);
        }
        Component name = e.getType().getDescription();
        int pw = 190, x = (w - pw) / 2;
        S.panel(g, x, 8, x + pw, 38, true);
        BeastClient.draw(g, BeastClient.icon("eyes"), x + 4, 10, 26, -1);
        Ui.bold(g, font, tr("hud.eyes", name), x + 36, 13, pw - 40, 0xFFFFFFFF);
        Ui.label(g, font, tr("hud.eyes.end"), x + 36, 26, pw - 40, S.ink());
    }
}
