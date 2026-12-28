package sk.realms.elite.reign.client;

import static sk.realms.elite.reign.client.PlumeClient.tr;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.client.ui.Wheel;
import sk.realms.elite.arts.client.ArtsHud;
import sk.realms.elite.core.Flock.Might;
import sk.realms.elite.core.Reign;
import sk.realms.elite.reign.PlumeNetwork;

/** Čistá obrazovka Argosa: pri výbave znak zvolenej moci, pri zameriavači kláves len vtedy, keď má čo urobiť. */
final class PlumeHud {
    private static final Skin S = Skin.ELITE;

    private PlumeHud() {
    }

    /** Akuma nemá ruky ani život človeka: lišta s vecami a srdcia by jej len zakrývali mesto. V Intrusion tiež nie sú. */
    static void clean(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre e) {
        if ((PlumeClient.now == null || PlumeClient.now.mode() != Reign.FLY) && !sk.realms.elite.client.AstralSky.mind()) return;
        var n = e.getName();
        if (n.equals(VanillaGuiLayers.HOTBAR) || n.equals(VanillaGuiLayers.PLAYER_HEALTH) || n.equals(VanillaGuiLayers.ARMOR_LEVEL) || n.equals(VanillaGuiLayers.FOOD_LEVEL) || n.equals(VanillaGuiLayers.AIR_LEVEL) || n.equals(VanillaGuiLayers.CROSSHAIR)) e.setCanceled(true);
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (PlumeClient.now == null || mc.options.hideGui || mc.player == null || mc.screen != null || mc.getDebugOverlay().showDebugScreen()) return;
        Font font = mc.font;
        int mode = PlumeClient.now.mode();
        if (sk.realms.elite.client.AstralSky.mind()) return;
        if (mode >= 0) {
            away(g, mc, font, mode);
            return;
        }
        if (mc.player.isSpectator()) return;
        Might m = Might.of(PlumeClient.now.selected());
        boolean deep = PlumeClient.deep;
        int wait = PlumeClient.wait(m.ordinal(), deep), accent = m.peacock() ? PlumeClient.BLUE : PlumeClient.MOTH, pulled = PlumeClient.now.pulled(), x = ArtsHud.signX(g), y = ArtsHud.signY(g);
        // Jeden znak: moc, ktorú zopakuje krátke stlačenie. Hlbšia podoba má dvojitú obruč.
        if (deep) Wheel.medal(g, x, y, 25, 1, accent);
        Wheel.medal(g, x, y, 22, 1 - wait / (float) Math.max(1, m.rest(deep)), accent);
        PlumeClient.sign(g, m.key(), x - 7, y - 7, 14, wait > 0 ? 0x50FFFFFF : -1);
        if (wait > 0) Ui.snug(g, font, Integer.toString(wait), x, y - 4, 20, -1, Ui.BOLD);
        if (pulled > 0) ArtsHud.note(g, font, tr("hud.pulled", Component.translatable(Emotion.values()[pulled - 1].key())), 0xFFC3D2FF);
        keys(g, font);
    }

    /** Pri zameriavači: kláves len vtedy, keď má práve teraz čo urobiť. */
    private static void keys(GuiGraphicsExtractor g, Font font) {
        PlumeNetwork.Hints h = PlumeClient.hints;
        Minecraft mc = Minecraft.getInstance();
        int row = 0;
        if (Wings.warding(mc.player)) {
            // S otvoreným vejárom platia iné veci než inokedy.
            row = ArtsHud.hint(g, font, row, tr("key.left").getString(), tr("hint.blades"));
            if (h.blows() > 0) ArtsHud.hint(g, font, row, ArtsHud.key(mc.options.keyShift), tr("hint.burst", h.blows()));
            return;
        }
        String snap = ArtsHud.key(PlumeClient.SNAP), doom = ArtsHud.key(PlumeClient.DOOM), sneak = ArtsHud.key(mc.options.keyShift) + " + ";
        if (!h.doom().isEmpty()) row = ArtsHud.hint(g, font, row, doom, tr("hint.doom." + h.doom(), name(h.doomed())));
        // Rozzúriť okolie sa dá vždy, preto to nestojí na obrazovke stále.
        if (!h.snap().isEmpty() && !h.snap().equals("rage")) row = ArtsHud.hint(g, font, row, snap, tr("hint.snap." + h.snap() + (h.snap().equals("order") && !h.on().isEmpty() ? ".on" : ""), name(h.by()), name(h.on())));
        if (!h.hold().isEmpty()) row = ArtsHud.hint(g, font, row, tr("key.hold", snap).getString(), tr("hint.hold." + h.hold()));
        if (h.held() > 0) row = ArtsHud.hint(g, font, row, sneak + snap, tr("hint.free", h.held()));
        if (h.snap().startsWith("take") || h.by().endsWith(".devourer")) ArtsHud.hint(g, font, row, sneak + doom, tr("hint.enter"));
    }

    private static Component name(String key) { return sk.realms.economy.mind.Folk.name(key); }

    /** Mimo svojho tela vidí len to, čo tam vie robiť. */
    private static void away(GuiGraphicsExtractor g, Minecraft mc, Font font, int mode) {
        Component text = tr(switch (mode) {
            case Reign.FLY -> "fly.keys";
            case Reign.WATCH -> "reign.watch.keys";
            case Reign.STEER -> "reign.steer.keys";
            default -> "reign.project.keys";
        }, PlumeClient.KEY.getTranslatedKeyMessage(), sk.realms.elite.client.EliteClient.KEY_CHANGE.getTranslatedKeyMessage());
        int w = Math.min(g.guiWidth() - 20, Ui.width(font, text.getString()) + 16), x = (g.guiWidth() - w) / 2, y = g.guiHeight() - (mode == Reign.PROJECT ? 106 : 24);
        S.panel(g, x, y, x + w, y + 18, false);
        Ui.text(g, font, text, x + 8, y + 5, w - 10, S.ink());
    }
}
