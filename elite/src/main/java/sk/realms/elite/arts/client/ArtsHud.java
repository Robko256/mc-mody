package sk.realms.elite.arts.client;

import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.client.ui.Wheel;
import sk.realms.elite.arts.Act;
import sk.realms.elite.dimen.client.DimenClient;

/**
 * Čistá obrazovka Elity: pri výbave jeden znak, pri zameriavači kláves len vtedy, keď má čo robiť. Všetky klávesy naraz ukáže až koleso.
 */
public final class ArtsHud {
    private static final int SIGN = 22;

    private ArtsHud() {
    }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.arts." + key, args); }

    /** Stred znaku moci vpravo od výbavy; ľavákovi, ktorý má vpravo druhú ruku, uhne ďalej. */
    public static int signX(GuiGraphicsExtractor g) { return g.guiWidth() / 2 + 91 + 18 + (Minecraft.getInstance().player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT ? 29 : 0); }

    public static int signY(GuiGraphicsExtractor g) { return g.guiHeight() - 13; }

    /** Krátka poznámka vedľa znaku (vojaci, prísahy, držaný cit), bez rámu. */
    public static void note(GuiGraphicsExtractor g, Font font, Component text, int color) {
        int x = signX(g) + SIGN / 2 + 6, w = g.guiWidth() - x - 4;
        int whole = Ui.width(font, text.getString());
        // Na úzkej obrazovke sa vedľa znaku nezmestí: vtedy stojí pri pravom okraji nad jedlom.
        if (whole > w) shade(g, font, text, g.guiWidth() - whole - 6, g.guiHeight() - 62, whole + 2, color);
        else shade(g, font, text, x, signY(g) - 4, w, color);
    }

    /** Text rovno na svete: tenký tmavý tieň namiesto panela. */
    private static void shade(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int w, int color) {
        Ui.tight(g, font, text.getString(), x + 1, y + 1, w, 0xB0000000, Ui.BODY);
        Ui.tight(g, font, text.getString(), x, y, w, color, Ui.BODY);
    }

    public static String key(KeyMapping k) { return k.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT); }

    /** Riadok pri zameriavači: kláves a čo práve teraz urobí. Vráti ďalší riadok. */
    public static int hint(GuiGraphicsExtractor g, Font font, int row, String key, Component text) {
        int x = g.guiWidth() / 2 + 14, y = g.guiHeight() / 2 - 14 + row * 14;
        x += Wheel.cap(g, font, key, x, y) + 5;
        shade(g, font, text, x, y + 2, Math.min(200, g.guiWidth() - x - 4), -1);
        return row + 1;
    }

    /** Všetky klávesy člena v jednom riadku pod kolesom. */
    static void legend(GuiGraphicsExtractor g, Font font, int cx, int y) {
        if (ArtsClient.seat() == null) return;
        String[] keys = {key(DimenClient.KEY), key(ArtsClient.CROWD), key(ArtsClient.FINISH), Minecraft.getInstance().player.getAbilities().mayfly ? key(ArtsClient.DASH) : tr("jump").getString()};
        int[] caps = new int[keys.length];
        String[] names = new String[keys.length];
        int whole = 0;
        for (Act a : ArtsClient.acts()) {
            int i = a.ordinal();
            names[i] = tr(ArtsClient.seat().key() + "." + a.key()).getString();
            caps[i] = Math.max(11, Ui.width(font, keys[i], Ui.BOLD) + 6);
            whole += caps[i] + 4 + Ui.width(font, names[i]) + (i > 0 ? 14 : 0);
        }
        // Na úzkej obrazovke dva riadky po dvoch.
        boolean two = whole > g.guiWidth() - 16;
        for (int line = 0; line < (two ? 2 : 1); line++) {
            int from = line * 2, to = two ? from + 2 : keys.length, w = -14;
            for (int i = from; i < to; i++) w += caps[i] + 4 + Ui.width(font, names[i]) + 14;
            int x = cx - w / 2;
            for (int i = from; i < to; i++) {
                Wheel.cap(g, font, keys[i], x, y + line * 14);
                Ui.text(g, font, names[i], x + caps[i] + 4, y + 2 + line * 14, 200, 0xFFD5D8E6);
                x += caps[i] + 4 + Ui.width(font, names[i]) + 14;
            }
        }
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        ArtsClient.Side s = ArtsClient.side();
        if (s == null || s.away() || mc.options.hideGui || mc.player == null || mc.player.isSpectator() || mc.screen != null || mc.getDebugOverlay().showDebugScreen()) return;
        Font font = mc.font;
        int i = ArtsClient.last(), wait = i < 0 ? 0 : s.rest().applyAsInt(i), lasts = i < 0 ? 0 : s.lasts().applyAsInt(i), x = signX(g), y = signY(g);
        if (i >= 0) {
            Wheel.medal(g, x, y, SIGN, wait > 0 && lasts <= 0 ? 0 : 1, s.skin().accent());
            s.icon(g, i, x - 7, y - 7, 14, wait > 0 && lasts <= 0 ? 0x50FFFFFF : -1);
            int time = lasts > 0 ? lasts : wait;
            if (time > 0) Ui.snug(g, font, Integer.toString(Math.min(999, (time + 19) / 20)), x, y - 4, 20, -1, Ui.BOLD);
        }
        // Nekromant má pri zameriavači aj duše, preto sa jeho riadky začínajú vyššie než povely.
        int row = 0;
        String seat = ArtsClient.seat().key();
        if (ArtsClient.aimed && ArtsClient.wait(Act.FINISH) == 0) row = hint(g, font, row, key(ArtsClient.FINISH), tr(seat + ".finish"));
        if (ArtsClient.crowd && ArtsClient.wait(Act.CROWD) == 0) hint(g, font, row, key(ArtsClient.CROWD), tr(seat + ".crowd"));
    }
}
