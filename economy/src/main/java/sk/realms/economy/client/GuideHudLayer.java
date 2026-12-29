package sk.realms.economy.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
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
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.client.ui.Ui;
import sk.realms.economy.net.GuideHud;
import sk.realms.economy.net.PurseHud;

/**
 * Úzky pás hore: vľavo jeden krok sprievodcu so smerom a vzdialenosťou k miestu, kde sa robí, vpravo stále peniaze hráča;
 * značka na tom mieste vo svete. Čo ukázať, určuje server ({@link sk.realms.economy.world.GuideTrack}).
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

    /** Podklad pásu: noc, cez ktorú trochu vidno svet. */
    private static final int CARD = 0xD0000000 | Ui.NIGHT;
    /** Výška pásu hore; o toľko sa posunú ikony účinkov a pás bossa. */
    private static final int BAR = 18;
    /** Ako dlho po zmene kroku je pod pásom aj veta, kde a čo. */
    private static final long SHOW = 15_000;
    private static @Nullable PurseHud purse;
    private static String shown = "";
    private static long shownUntil;
    private static boolean moved;

    public static void purse(PurseHud p) { purse = p; }

    /** Pre snímky a testy: čo je práve na páse. */
    public static @Nullable GuideHud now() { return now; }

    private static final java.util.List<java.util.function.BooleanSupplier> QUIET = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Kde má pás a sprievodca mlčať (iný svet, výjav); pridáva iný mod. */
    public static void quiet(java.util.function.BooleanSupplier where) { QUIET.add(where); }

    private static boolean visible(Minecraft mc) { return mc.player != null && QUIET.stream().noneMatch(java.util.function.BooleanSupplier::getAsBoolean) && !mc.options.hideGui && mc.screen == null && !mc.getDebugOverlay().showDebugScreen(); }

    /** Ikony účinkov a pás bossa sú tiež hore, preto sa posunú pod pás. */
    static void makeRoom(RenderGuiLayerEvent.Pre e) {
        if (e.isCanceled() || !e.getName().equals(VanillaGuiLayers.EFFECTS) && !e.getName().equals(VanillaGuiLayers.BOSS_OVERLAY) || !visible(Minecraft.getInstance())) return;
        moved = true;
        e.getGuiGraphics().pose().pushMatrix();
        e.getGuiGraphics().pose().translate(0, BAR);
    }

    static void giveBack(RenderGuiLayerEvent.Post e) {
        if (!moved || !e.getName().equals(VanillaGuiLayers.EFFECTS) && !e.getName().equals(VanillaGuiLayers.BOSS_OVERLAY)) return;
        moved = false;
        e.getGuiGraphics().pose().popMatrix();
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!visible(mc)) return;
        Font font = mc.font;
        GuideHud h = now;
        boolean step = h != null && !h.chapter().isEmpty(), done = Util.getMillis() < cheerUntil;
        int right = purse == null ? g.guiWidth() : g.guiWidth() - purseWidth(font) - 14;
        if (step || done) {
            g.fill(0, 0, g.guiWidth(), BAR - 1, CARD);
            g.fill(0, BAR - 1, g.guiWidth(), BAR, 0x40000000 | Ui.STAMP & 0xFFFFFF);
        } else if (purse != null) g.fill(right, 0, g.guiWidth(), BAR - 1, CARD);
        if (purse != null) purse(g, font, g.guiWidth() - 8);
        int y = BAR + 3;
        if (done) {
            Ui.bold(g, font, Component.translatable("realms_economy.guide.hud.done", Component.translatable(cheer)), 8, 5, right - 12, Ui.STAMP);
        } else if (step) {
            String key = h.chapter() + "." + h.step();
            if (!key.equals(shown)) {
                shown = key;
                shownUntil = Util.getMillis() + SHOW;
            }
            g.blit(BOOK, 6, 2, 19, 15, 0, 1, 0, 1);
            int x = 24;
            String name = I18n.get(key), far = h.placed() ? far(mc, h.pos()) : "";
            int room = right - x - (far.isEmpty() ? 0 : Ui.width(font, far) + 8), w = Math.min(room, Ui.width(font, name, Ui.BOLD));
            Ui.tight(g, font, name, x, 5, room, Ui.INK, Ui.BOLD);
            x += w + 8;
            if (!far.isEmpty()) {
                Ui.text(g, font, far, x, 5, right - x, Ui.STAMP);
                x += Ui.width(font, far) + 12;
            }
            x = key(g, font, HubScreen.KEY_DONE, "realms_economy.guide.hud.mark", x, right);
            key(g, font, HubScreen.KEY_HIDE, "realms_economy.guide.hud.hide", x, right);
            // Nový hráč vidí, kde a čo, stále; inak len chvíľu po zmene kroku.
            boolean fresh = h.chapter().equals("realms_economy.guide.start") || Util.getMillis() < shownUntil;
            if (fresh && I18n.exists(key + ".where")) {
                Component where = Component.translatable(key + ".where");
                int lines = Math.min(3, font.split(Ui.in(Ui.BODY, where), W - 2 * PAD).size()), height = 6 + lines * Ui.LINE + 11;
                g.fill(0, y, W, y + height, CARD);
                g.fill(0, y, 2, y + height, Ui.STAMP);
                Ui.wrap(g, font, where, 2 + PAD, y + 4, W - 2 * PAD, Ui.INK, 3);
                Ui.text(g, font, Component.translatable(h.open() ? "realms_economy.guide.hud.key.do" : "realms_economy.guide.hud.key", HubScreen.KEY.getTranslatedKeyMessage()), 2 + PAD, y + 4 + lines * Ui.LINE, W - 2 * PAD, Ui.STAMP);
                y += height + 3;
            }
        }
        if (h == null || h.alert().isEmpty()) return;
        // Meno firmy a pod ním, čo horí a čo s tým: dlhé meno sa nesmie biť o miesto s radou.
        Component what = Component.translatable("realms_economy.hub.alert." + h.alert() + ".do");
        int rows = Math.min(2, font.split(Ui.in(Ui.BODY, what), W - 2 * PAD).size());
        g.fill(0, y, W, y + 16 + rows * Ui.LINE, CARD);
        g.fill(0, y, 2, y + 16 + rows * Ui.LINE, Ui.RED);
        Ui.bold(g, font, Component.literal(h.alertWho()), 2 + PAD, y + 3, W - 2 * PAD, Ui.RED);
        Ui.wrap(g, font, what, 2 + PAD, y + 14, W - 2 * PAD, Ui.INK, 2);
    }

    private static final Identifier BOOK = HubPages.item(RealmsEconomy.MODID, "guide"), NOTE = HubPages.item(RealmsEconomy.MODID, "banknote_100");

    private static String today() { return purse.today() == 0 ? "" : LedgerScreen.signed(purse.today()); }

    private static int purseWidth(Font font) {
        String day = today();
        return Ui.width(font, CounterScreen.money(purse.balance()), Ui.BOLD) + 18 + (day.isEmpty() ? 0 : Ui.width(font, day) + 7);
    }

    /** Účet stále na očiach, vľavo od neho dnešná zmena. */
    private static void purse(GuiGraphicsExtractor g, Font font, int right) {
        String all = CounterScreen.money(purse.balance()), day = today();
        int w = Ui.width(font, all, Ui.BOLD);
        Ui.boldRight(g, font, all, right, 5, purse.balance() < 0 ? Ui.RED : Ui.INK);
        g.blit(NOTE, right - w - 17, 2, right - w - 3, 16, 0, 1, 0, 1);
        if (!day.isEmpty()) Ui.textRight(g, font, day, right - w - 21, 5, purse.today() < 0 ? Ui.RED : Ui.STAMP);
    }

    /** Kláves ako malé tlačidlo a za ním slovo; keď niet miesta, nekreslí sa. Vráti ďalšie x. */
    private static int key(GuiGraphicsExtractor g, Font font, KeyMapping key, String what, int x, int right) {
        if (key.isUnbound()) return x;
        String k = key.getTranslatedKeyMessage().getString(), t = I18n.get(what);
        int w = Ui.width(font, k, Ui.BOLD) + 6, end = x + w + 3 + Ui.width(font, t);
        if (end > right) return x;
        g.fill(x, 3, x + w, 14, 0x40FFFFFF);
        Ui.bold(g, font, Component.literal(k), x + 3, 5, w, Ui.INK);
        Ui.text(g, font, t, x + w + 3, 5, right - x, Ui.INK_SOFT);
        return end + 8;
    }

    /** Len štyri smery: šikmé šípky písmo Inter nemá a kreslil sa namiesto nich prázdny rámček. */
    private static final String[] TURNS = {"↑", "→", "↓", "←"};

    /** Smer voči pohľadu hráča a vzdialenosť v blokoch. */
    private static String far(Minecraft mc, BlockPos pos) {
        Vec3 d = Vec3.atCenterOf(pos).subtract(mc.player.position());
        float turn = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-d.x, d.z)) - mc.player.getYRot());
        return TURNS[Math.floorMod(Math.round(turn / 90F), 4)] + " " + I18n.get("realms_economy.guide.hud.far", Math.round(d.horizontalDistance()));
    }

    /** Značka na mieste kroku: obrys bloku a názov kroku nad ním, viditeľné cez steny. */
    static void extract(ExtractLevelRenderStateEvent e) {
        GuideHud h = now;
        Minecraft mc = Minecraft.getInstance();
        if (h == null || h.chapter().isEmpty() || !h.placed() || mc.player == null || mc.options.hideGui) return;
        Vec3 mid = Vec3.atCenterOf(h.pos());
        double far = mid.distanceTo(e.getCamera().position());
        if (far > 160) return;
        Gizmos.cuboid(new AABB(h.pos()).inflate(.04), far < 5 ? GizmoStyle.stroke(MARK, 2F) : GizmoStyle.strokeAndFill(MARK, 4F, 0x30FFD84A)).setAlwaysOnTop();
        // Zblízka by názov zakryl človeka, o ktorého ide; krok je napísaný hore.
        if (far < 5) return;
        float scale = (float) Math.max(.6, Math.min(6, far * .09));
        Gizmos.billboardText(I18n.get(h.chapter() + "." + h.step()), mid.add(0, .9 + scale * .5, 0), TextGizmo.Style.forColorAndCentered(0xFFFFF4DC).withScale(scale)).setAlwaysOnTop();
    }
}
