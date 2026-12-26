package sk.realms.elite.necro.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.client.ui.Skin;
import sk.realms.economy.client.ui.Ui;
import sk.realms.elite.necro.Bond;
import sk.realms.elite.necro.Necro;
import sk.realms.elite.necro.NecroContent;
import sk.realms.elite.necro.NecroNetwork;
import sk.realms.elite.necro.NecroService;

/** Kosa v ruke: krátke pravé tlačidlo koná, podržané otvorí koleso rozkazov. Pod zameriavačom sa ukáže, čo sa stane. */
final class ScytheHud {
    private static final int HOLD = 6;
    static NecroNetwork.@Nullable Hud now;
    private static int held = -1;

    private ScytheHud() {
    }

    static void accept(NecroNetwork.Hud h) { now = h.command() < 0 ? null : h; }

    static void clear() {
        now = null;
        held = -1;
    }

    private static Component tr(String key, Object... args) { return Component.translatable("realms_elite.necro." + key, args); }

    /** Rozkazy a návrat do Podsvetia na spoločných klávesoch členov. */
    static void side() {
        sk.realms.elite.arts.client.ArtsClient.side(sk.realms.elite.trial.Seat.NECROMANCER, new sk.realms.elite.arts.client.ArtsClient.Side() {
            @Override public Skin skin() { return now == null ? Skin.GRAVE_RED : ScytheHud.skin(now.color()); }
            @Override public int powers() { return Necro.Command.values().length + 1; }
            @Override public java.util.function.IntUnaryOperator rest() { return i -> 0; }
            @Override public java.util.function.IntUnaryOperator lasts() { return i -> 0; }
            @Override public Component name(int i) { return tr(WheelScreen.NAMES[i]); }

            @Override
            public void icon(GuiGraphicsExtractor g, int i, int x, int y, int size, int tint) { g.item(WheelScreen.ICONS[i], x, y); }

            @Override
            public void use(int i, boolean sneaking) { send(i < Necro.Command.values().length ? NecroNetwork.Action.COMMAND : NecroNetwork.Action.RECALL, i < Necro.Command.values().length ? i : 0); }

            @Override
            public void wheel(Minecraft mc) {
                if (now != null) mc.setScreen(new WheelScreen(now, sk.realms.elite.dimen.client.DimenClient.KEY));
            }
        });
    }

    static boolean wielding() {
        LocalPlayer p = Minecraft.getInstance().player;
        return now != null && p != null && p.getMainHandItem().is(NecroContent.SCYTHE.get());
    }

    static void send(NecroNetwork.Action action, int number) { ClientPacketDistributor.sendToServer(NecroNetwork.Request.of(-1, action, number)); }

    /** Pravé tlačidlo patrí Kose, okrem kliku na blok (dvere, truhlica) bez duše pred ňou. */
    static void press(InputEvent.InteractionKeyMappingTriggered e) {
        if (!e.isUseItem() || !wielding()) return;
        Minecraft mc = Minecraft.getInstance();
        boolean block = mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK && Souls.aimed(mc.player) == null;
        if (held < 0) held = 0;
        if (block) return;
        e.setSwingHand(false);
        e.setCanceled(true);
    }

    static void tick() {
        if (held < 0) return;
        Minecraft mc = Minecraft.getInstance();
        KeyMapping use = mc.options.keyUse;
        if (mc.screen != null || !wielding()) {
            held = -1;
            return;
        }
        if (!use.isDown()) {
            held = -1;
            mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            send(mc.player.isShiftKeyDown() ? NecroNetwork.Action.SNEAK_CLICK : NecroNetwork.Action.CLICK, 0);
        } else if (++held >= HOLD) {
            held = -1;
            mc.setScreen(new WheelScreen(now, use));
        }
    }

    private static @Nullable LivingEntity target(LocalPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getViewVector(1);
        HitResult wall = p.pick(NecroService.COMMAND_REACH, 1, false);
        Vec3 end = wall.getType() == HitResult.Type.MISS ? eye.add(look.scale(NecroService.COMMAND_REACH)) : wall.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(p.level(), p, eye, end, new AABB(eye, end).inflate(1), e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator(), 0.3F);
        Entity e = hit == null ? null : hit.getEntity();
        return e instanceof LivingEntity l ? l : null;
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.screen != null && !(mc.screen instanceof WheelScreen) || !wielding() || mc.getDebugOverlay().showDebugScreen()) return;
        NecroNetwork.Hud h = now;
        Skin s = skin(h.color());
        Font font = mc.font;
        int w = sk.realms.elite.arts.client.ArtsHud.width(), x = sk.realms.elite.arts.client.ArtsHud.left(g), y = sk.realms.elite.arts.client.ArtsHud.top(g) - 48;
        s.panel(g, x, y, x + w, y + 46, true);
        Ui.bold(g, font, tr("hud.souls", h.souls()), x + 8, y + 5, w - 40, s.ink());
        for (int i = 0; i < Necro.CAGE; i++) Skin.diamond(g, x + w - 30 + i * 11, y + 9, 3, i < h.cage() ? 0xFFE9C46A : s.ruleColor(), i < h.cage() ? 0xFFFFF3CE : s.inkOff());
        Ui.text(g, font, tr("hud.army", h.points(), h.limit()), x + 8, y + 17, w - 14, s.inkSoft());
        g.fill(x + 8, y + 28, x + w - 7, y + 31, s.ruleColor());
        g.fill(x + 8, y + 28, x + 8 + (w - 15) * Math.min(h.points(), h.limit()) / Math.max(1, h.limit()), y + 31, s.accent());
        Ui.label(g, font, tr("command." + Necro.Command.values()[h.command()].name().toLowerCase(java.util.Locale.ROOT)), x + 8, y + 34, w - 14, s.accent());
        if (mc.screen == null) hint(g, font, mc.player, s);
    }

    private static void hint(GuiGraphicsExtractor g, Font font, LocalPlayer p, Skin s) {
        Component a = null, b = null;
        Souls.Body soul = Souls.aimed(p);
        if (soul != null) {
            a = tr(soul.rare ? "hint.rare" : "hint.take");
            if (soul.kind != null && !soul.rare) b = tr("hint.raise", tr("kind." + soul.kind.key()));
        } else {
            LivingEntity t = target(p);
            if (t == null) return;
            Bond bond = Bond.of(t);
            if (bond != null && bond.owner().equals(p.getUUID())) a = tr("hint.recall");
            else if (now.points() > 0) a = tr("hint.attack", t.getDisplayName());
            else return;
        }
        int y = g.guiHeight() / 2 + 14;
        line(g, font, a, y, s);
        if (b != null) line(g, font, b, y + 13, s);
    }

    private static void line(GuiGraphicsExtractor g, Font font, Component c, int y, Skin s) {
        String t = c.getString();
        int w = Ui.width(font, t), x = (g.guiWidth() - w) / 2;
        g.fill(x - 4, y - 2, x + w + 4, y + 10, 0xB0100B0E);
        g.fill(x - 4, y - 2, x - 3, y + 10, s.accent());
        Ui.text(g, font, t, x, y, w + 4, s.ink());
    }

    static Skin skin(int color) { return color == 0 ? Skin.GRAVE_RED : Skin.GRAVE_TEAL; }
}
