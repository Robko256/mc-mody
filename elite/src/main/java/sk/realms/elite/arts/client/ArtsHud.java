package sk.realms.elite.arts.client;

import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.elite.arts.Act;
import sk.realms.elite.dimen.client.DimenClient;

/** Čo robí ktorý kláves: štyri činy s čakaním a pod nimi moci na číslach. Rovnaké miesto a poradie má každý člen. */
public final class ArtsHud {
    private static final int W = 152, ROW = 14, CELL = 19;

    private ArtsHud() {
    }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.arts." + key, args); }

    /** Horný okraj spoločného panela; doplnky členov stoja nad ním. */
    public static int top(GuiGraphicsExtractor g) { return Ui.corner(g, W) - CELL - 2 - Act.values().length * ROW - 16; }

    /** Ľavý okraj panela. */
    public static int left(GuiGraphicsExtractor g) { return g.guiWidth() - W - 4; }

    public static int width() { return W; }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        ArtsClient.Side s = ArtsClient.side();
        if (s == null || s.away() || mc.options.hideGui || mc.player == null || mc.player.isSpectator() || mc.screen != null || mc.getDebugOverlay().showDebugScreen()) return;
        Font font = mc.font;
        Skin skin = s.skin();
        int x = left(g), y = top(g), right = x + W;
        String seat = ArtsClient.seat().key();
        skin.panel(g, x, y, right, y + Act.values().length * ROW + 4, true);
        for (Act a : ArtsClient.acts()) {
            int ry = y + 3 + a.ordinal() * ROW, wait = ArtsClient.wait(a), kw = 24;
            boolean idle = wait > 0 && a != Act.STRIKE;
            boolean fly = a == Act.DASH && !mc.player.getAbilities().mayfly;
            String key = switch (a) {
                case STRIKE -> DimenClient.KEY.getTranslatedKeyMessage().getString();
                case CROWD -> ArtsClient.CROWD.getTranslatedKeyMessage().getString();
                case FINISH -> ArtsClient.FINISH.getTranslatedKeyMessage().getString();
                case DASH -> fly ? "2×" : ArtsClient.DASH.getTranslatedKeyMessage().getString();
            };
            key = key.toUpperCase(Locale.ROOT);
            g.fill(x + 5, ry, x + 5 + kw, ry + 11, idle ? 0x30FFFFFF : 0x60FFFFFF);
            // Medzerník nemá krátke meno, preto ho kreslí obrázok klávesu.
            if (fly) {
                g.fill(x + 16, ry + 5, x + 17, ry + 8, 0xFFFFFFFF);
                g.fill(x + 16, ry + 7, x + 27, ry + 8, 0xFFFFFFFF);
                g.fill(x + 26, ry + 5, x + 27, ry + 8, 0xFFFFFFFF);
                Ui.label(g, font, Component.literal(key), x + 6, ry + 2, 11, 0xFFFFFFFF);
            } else Ui.bold(g, font, Component.literal(key), x + 5 + (kw - Ui.width(font, key, Ui.BOLD)) / 2, ry + 2, kw, idle ? skin.inkSoft() : 0xFFFFFFFF);
            String t = idle ? Integer.toString((wait + 19) / 20) : "";
            Ui.text(g, font, tr(seat + "." + a.key()), x + 34, ry + 2, W - 40 - (idle ? 14 : 0), idle ? skin.inkSoft() : skin.ink());
            if (idle) Ui.textRight(g, font, t, right - 6, ry + 2, skin.accent());
            if (idle) g.fill(x + 34, ry + 11, x + 34 + (W - 40) * (a.wait - Math.min(wait, a.wait)) / a.wait, ry + 12, skin.accent());
        }
        y += Act.values().length * ROW + 7;
        Ui.label(g, font, tr("more", DimenClient.KEY.getTranslatedKeyMessage()), x + 2, y, W - 2, skin.inkSoft());
        y += 11;
        for (int i = 0; i < s.powers(); i++) {
            int cx = right - (s.powers() - i) * CELL + 1, wait = s.rest().applyAsInt(i), lasts = s.lasts().applyAsInt(i);
            skin.panel(g, cx, y, cx + 18, y + 18, lasts > 0);
            s.icon(g, i, cx + 1, y + 1, 16, wait > 0 && lasts == 0 ? 0x60FFFFFF : -1);
            int time = lasts > 0 ? lasts : wait;
            String t = time > 0 ? Integer.toString(Math.min(999, (time + 19) / 20)) : Integer.toString(i + 1);
            g.text(font, t, cx + 17 - font.width(t), y + 10, time > 0 ? skin.accent() : 0xFFFFFFFF, true);
        }
    }
}
