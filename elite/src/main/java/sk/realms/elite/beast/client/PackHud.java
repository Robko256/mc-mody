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
import sk.realms.elite.arts.client.ArtsHud;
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
        if (eyes != null) return;
        int x = ArtsHud.left(g), y = ArtsHud.top(g) - 20, w = ArtsHud.width();
        Command c = Command.of(BeastClient.now.command());
        S.panel(g, x, y, x + w, y + 18, false);
        BeastClient.draw(g, BeastClient.icon(c.key()), x + 5, y + 1, 16, -1);
        Ui.text(g, font, tr("command." + c.key() + ".short"), x + 26, y + 5, w - 70, S.ink());
        Ui.textRight(g, font, BeastClient.now.points() + " / " + Beastlord.LIMIT, x + w - 6, y + 5, S.inkSoft());
    }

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
