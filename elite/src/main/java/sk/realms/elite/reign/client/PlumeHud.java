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
import sk.realms.elite.core.Flock.Might;
import sk.realms.elite.core.Reign;
import sk.realms.elite.reign.PlumeNetwork;

/** Zvolená moc v oboch podobách a zásoby: mory v palici, spiace mory v ľuďoch a cit, ktorý drží vytiahnutý. */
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
        int mode = PlumeClient.now.mode(), w = 150, h = 40, x = g.guiWidth() - w - 4, y = g.guiHeight() - h - 4;
        if (sk.realms.elite.client.AstralSky.mind()) return;
        if (mode >= 0) {
            away(g, mc, font, mode);
            return;
        }
        if (mc.player.isSpectator()) return;
        keys(g, font, y - 24);
        Might m = Might.of(PlumeClient.now.selected());
        int near = PlumeClient.wait(m.ordinal(), false), deep = PlumeClient.wait(m.ordinal(), true), accent = m.peacock() ? PlumeClient.BLUE : PlumeClient.MOTH, pulled = PlumeClient.now.pulled();
        S.panel(g, x, y - 20, x + w, y - 2, false);
        stock(g, font, "akuma", Integer.toString(PlumeClient.now.moths()), x + 5, y - 18, 20);
        stock(g, font, "noc", Integer.toString(PlumeClient.now.sleepers()), x + 42, y - 18, 20);
        if (pulled > 0) stock(g, font, "vytrhnutie", Component.translatable(Emotion.values()[pulled - 1].key()).getString(), x + 80, y - 18, 50);
        S.panel(g, x, y, x + w, y + h, near == 0 || deep == 0);
        PlumeClient.draw(g, m.icon, x + 4, y + 4, 32, near != 0 && deep != 0 ? 0x70FFFFFF : -1);
        row(g, font, m, false, near, x + 41, y + 5, w - 45, accent);
        row(g, font, m, true, deep, x + 41, y + 22, w - 45, accent);
    }

    /** Nad panelom moci: čo práve teraz spravia klávesy a na koho; pod nimi osem mocí s číslami a čakaním. */
    private static void keys(GuiGraphicsExtractor g, Font font, int bottom) {
        PlumeNetwork.Hints h = PlumeClient.hints;
        int right = g.guiWidth() - 4, y = bottom - 21, size = 16;
        for (int i = 0; i < Might.values().length; i++) {
            Might m = Might.values()[i];
            int x = right - (Might.values().length - i) * 19 + 1, wait = PlumeClient.wait(i, false);
            S.panel(g, x, y, x + 18, y + 18, PlumeClient.now.selected() == i);
            PlumeClient.draw(g, m.icon, x + 1, y + 1, size, wait > 0 ? 0x60FFFFFF : -1);
            String t = wait > 0 ? Integer.toString(wait) : Integer.toString(i + 1);
            g.text(font, t, x + 17 - font.width(t), y + 10, wait > 0 ? 0xFFF0C65A : 0xFFFFFFFF, true);
        }
        Component alt = Component.literal("ALT +");
        int aw = Ui.width(font, alt.getString());
        Ui.bold(g, font, alt, right - 8 * 19 - aw - 4, y + 5, aw + 6, PlumeClient.GOLD);
        y -= 15;
        if (Wings.warding(Minecraft.getInstance().player)) {
            // S otvoreným vejárom platia iné veci než inokedy.
            if (h.blows() > 0) y = line(g, font, right, y, Minecraft.getInstance().options.keyShift.getTranslatedKeyMessage(), tr("hint.burst", h.blows()));
            line(g, font, right, y, Minecraft.getInstance().options.keyAttack.getTranslatedKeyMessage(), tr("hint.blades"));
            return;
        }
        y = line(g, font, right, y, PlumeClient.SPEED.getTranslatedKeyMessage(), tr(h.fast() ? "hint.slow" : "hint.fast"));
        if (PlumeClient.now.mode() < 0 && (h.snap().startsWith("take") || h.by().endsWith(".devourer"))) y = line(g, font, right, y, tr("key.sneak", PlumeClient.DOOM.getTranslatedKeyMessage()), tr("hint.enter"));
        if (!h.doom().isEmpty()) y = line(g, font, right, y, PlumeClient.DOOM.getTranslatedKeyMessage(), tr("hint.doom." + h.doom(), name(h.doomed())));
        if (h.held() > 0) y = line(g, font, right, y, tr("key.sneak", PlumeClient.SNAP.getTranslatedKeyMessage()), tr("hint.free", h.held()));
        if (!h.hold().isEmpty()) y = line(g, font, right, y, tr("key.hold", PlumeClient.SNAP.getTranslatedKeyMessage()), tr("hint.hold." + h.hold()));
        if (!h.snap().isEmpty()) line(g, font, right, y, PlumeClient.SNAP.getTranslatedKeyMessage(), tr("hint.snap." + h.snap() + (h.snap().equals("order") && !h.on().isEmpty() ? ".on" : ""), name(h.by()), name(h.on())));
    }

    private static Component name(String key) { return sk.realms.economy.mind.Folk.name(key); }

    private static int line(GuiGraphicsExtractor g, Font font, int right, int y, Component key, Component text) {
        String k = key.getString().toUpperCase(java.util.Locale.ROOT);
        int tw = Math.min(190, Ui.width(font, text.getString())), kw = Ui.width(font, k) + 8, x = right - tw - kw - 10;
        S.panel(g, x, y, right, y + 13, false);
        Ui.bold(g, font, Component.literal(k), x + 4, y + 3, kw, PlumeClient.GOLD);
        Ui.text(g, font, text, x + kw + 4, y + 3, tw + 4, S.ink());
        return y - 15;
    }

    /** Jedna podoba moci: meno, čakanie a pod ním čiara, ktorá sa plní. */
    private static void row(GuiGraphicsExtractor g, Font font, Might m, boolean deep, int wait, int x, int y, int w, int accent) {
        String t = wait > 0 ? tr("might.wait", wait).getString() : "";
        int tw = t.isEmpty() ? 0 : Ui.width(font, t) + 4, full = Math.max(1, m.rest(deep));
        Ui.bold(g, font, tr("might." + m.key(deep)), x, y, w - tw, wait > 0 ? S.inkSoft() : 0xFFFFFFFF);
        if (tw > 0) Ui.text(g, font, Component.literal(t), x + w - tw + 4, y, tw, S.inkSoft());
        g.fill(x, y + 11, x + w, y + 12, S.ruleColor());
        g.fill(x, y + 11, x + w * Math.clamp(full - wait, 0, full) / full, y + 12, accent);
    }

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

    private static void stock(GuiGraphicsExtractor g, Font font, String icon, String text, int x, int y, int w) {
        PlumeClient.draw(g, icon, x, y, 14, -1);
        Ui.text(g, font, text, x + 18, y + 3, w, S.ink());
    }
}
