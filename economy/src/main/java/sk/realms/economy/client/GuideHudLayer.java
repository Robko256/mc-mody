package sk.realms.economy.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.net.GuideHud;

/**
 * Ďalší krok na obrazovke: malý lístok vľavo hore s jedným krokom sprievodcu, smerom a vzdialenosťou k miestu, kde sa robí,
 * a značka na tom mieste vo svete. Čo ukázať, určuje server ({@link sk.realms.economy.world.GuideTrack}).
 */
public final class GuideHudLayer {
    private static final int W = 152, PAD = 5, MARK = 0xFFFFD84A;
    private static @Nullable GuideHud now;
    private static String cheer = "";
    private static long cheerUntil;

    private GuideHudLayer() {
    }

    public static void accept(GuideHud h) {
        if (!h.finished().isEmpty()) {
            cheer = h.finished();
            cheerUntil = Util.getMillis() + 6000;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.4F));
        }
        now = h.chapter().isEmpty() && h.alert().isEmpty() ? null : h;
    }

    /** Podklad lístka: noc, cez ktorú trochu vidno svet. */
    private static final int CARD = 0xD0000000 | Ui.NIGHT;

    /** Pre snímky a testy: čo je práve na lístku. */
    public static @Nullable GuideHud now() { return now; }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.screen != null || mc.getDebugOverlay().showDebugScreen()) return;
        Font font = mc.font;
        int x = 4, y = 4;
        if (Util.getMillis() < cheerUntil) {
            g.fill(x, y, x + W, y + 14, CARD);
            g.fill(x, y, x + 2, y + 14, Ui.GREEN);
            Ui.bold(g, font, Component.translatable("realms_economy.guide.hud.done", Component.translatable(cheer)), x + PAD, y + 3, W - 2 * PAD, Ui.GREEN);
            y += 16;
        }
        GuideHud h = now;
        if (h == null) return;
        if (!h.alert().isEmpty()) {
            // Meno firmy a pod ním, čo horí a čo s tým: dlhé meno sa nesmie biť o miesto s radou.
            Component what = Component.translatable("realms_economy.hub.alert." + h.alert() + ".do");
            int rows = Math.min(2, font.split(Ui.in(Ui.BODY, what), W - 2 * PAD).size());
            g.fill(x, y, x + W, y + 16 + rows * Ui.LINE, CARD);
            g.fill(x, y, x + 2, y + 16 + rows * Ui.LINE, Ui.RED);
            Ui.bold(g, font, Component.literal(h.alertWho()), x + PAD, y + 3, W - 2 * PAD, Ui.RED);
            Ui.wrap(g, font, what, x + PAD, y + 14, W - 2 * PAD, Ui.INK, 2);
            y += 18 + rows * Ui.LINE;
        }
        if (h.chapter().isEmpty()) return;
        String key = h.chapter() + "." + h.step();
        Component where = I18n.exists(key + ".where") ? Component.translatable(key + ".where") : null;
        int lines = where == null ? 0 : Math.min(3, font.split(Ui.in(Ui.BODY, where), W - 2 * PAD).size());
        int height = 26 + lines * Ui.LINE + (h.placed() ? 13 : 0) + 11;
        g.fill(x, y, x + W, y + height, CARD);
        g.fill(x, y, x + 2, y + height, Ui.STAMP);
        Ui.label(g, font, Component.translatable("realms_economy.guide.hud.head", Component.translatable(h.chapter() + ".tab"), h.done() + 1, h.all()), x + PAD, y + 4, W - 2 * PAD, Ui.INK_SOFT);
        Ui.bold(g, font, Component.translatable(key), x + PAD, y + 14, W - 2 * PAD, Ui.INK);
        int at = y + 26;
        if (where != null) at += Ui.wrap(g, font, where, x + PAD, at, W - 2 * PAD, Ui.INK, 3);
        if (h.placed()) {
            compass(g, font, mc, h.pos(), x + PAD, at + 2);
            at += 13;
        }
        Ui.label(g, font, Component.translatable(h.open() ? "realms_economy.guide.hud.key.do" : "realms_economy.guide.hud.key", HubScreen.KEY.getTranslatedKeyMessage()), x + PAD, at + 1, W - 2 * PAD, Ui.STAMP);
    }

    /** Lišta smeru: značka je v strede, keď sa hráč pozerá na cieľ; vedľa vzdialenosť v blokoch. */
    private static void compass(GuiGraphicsExtractor g, Font font, Minecraft mc, BlockPos pos, int x, int y) {
        Vec3 d = Vec3.atCenterOf(pos).subtract(mc.player.position());
        float turn = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-d.x, d.z)) - mc.player.getYRot());
        int w = 84, mid = x + w / 2;
        g.fill(x, y + 3, x + w, y + 4, Ui.RULE);
        g.fill(mid, y + 1, mid + 1, y + 6, Ui.INK_SOFT);
        int at = mid + Math.round(Mth.clamp(turn / 90F, -1F, 1F) * (w / 2 - 2));
        g.fill(at - 2, y, at + 3, y + 7, Ui.STAMP);
        g.fill(at - 1, y + 1, at + 2, y + 6, Ui.BRASS_LIGHT);
        Ui.textRight(g, font, I18n.get("realms_economy.guide.hud.far", Math.round(d.horizontalDistance())), x + 152 - 2 * PAD, y, Ui.INK);
    }

    /** Značka na mieste kroku: obrys bloku a názov kroku nad ním, viditeľné cez steny. */
    static void extract(ExtractLevelRenderStateEvent e) {
        GuideHud h = now;
        Minecraft mc = Minecraft.getInstance();
        if (h == null || h.chapter().isEmpty() || !h.placed() || mc.player == null || mc.options.hideGui) return;
        Vec3 mid = Vec3.atCenterOf(h.pos());
        double far = mid.distanceTo(e.getCamera().position());
        if (far > 160) return;
        Gizmos.cuboid(new AABB(h.pos()).inflate(.04), GizmoStyle.strokeAndFill(MARK, 4F, 0x30FFD84A)).setAlwaysOnTop();
        float scale = (float) Math.max(.6, Math.min(6, far * .09));
        Gizmos.billboardText(I18n.get(h.chapter() + "." + h.step()), mid.add(0, .9 + scale * .5, 0), TextGizmo.Style.forColorAndCentered(0xFFFFF4DC).withScale(scale)).setAlwaysOnTop();
    }
}
