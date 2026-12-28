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
import sk.realms.elite.arts.client.ArtsHud;
import sk.realms.elite.necro.Bond;
import sk.realms.elite.necro.Necro;
import sk.realms.elite.necro.NecroContent;
import sk.realms.elite.necro.NecroNetwork;
import sk.realms.elite.necro.NecroService;

/** Kosa alebo holá ruka: krátke pravé tlačidlo koná, podržané otvorí koleso rozkazov. Pri zameriavači sa ukáže, čo sa stane. */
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
            public void icon(GuiGraphicsExtractor g, int i, int x, int y, int size, int tint) { WheelScreen.sign(g, i, x, y, size, tint); }

            @Override
            public void use(int i, boolean sneaking) { send(i < Necro.Command.values().length ? NecroNetwork.Action.COMMAND : NecroNetwork.Action.RECALL, i < Necro.Command.values().length ? i : 0); }

            @Override
            public void wheel(Minecraft mc) {
                if (now != null) mc.setScreen(new WheelScreen(now, sk.realms.elite.dimen.client.DimenClient.KEY));
            }
        });
    }

    private static boolean scythe(LocalPlayer p) { return p.getMainHandItem().is(NecroContent.SCYTHE.get()); }

    /** Duše aj armáda počúvajú Nekromanta, nie Kosu: stačí holá ruka. */
    static boolean wielding() {
        LocalPlayer p = Minecraft.getInstance().player;
        return now != null && p != null && (scythe(p) || p.getMainHandItem().isEmpty());
    }

    /** Holou rukou ostáva kliknutie na bytosť na dosah obyčajným kliknutím (obchod, rozhovor); s Kosou je všetko povel. */
    private static boolean plain(LocalPlayer p) {
        return !scythe(p) && Souls.aimed(p) == null && (target(p) == null || Minecraft.getInstance().hitResult instanceof EntityHitResult hit && (Bond.of(hit.getEntity()) == null || !p.isShiftKeyDown()));
    }

    static void send(NecroNetwork.Action action, int number) { ClientPacketDistributor.sendToServer(NecroNetwork.Request.of(-1, action, number)); }

    /** Pravé tlačidlo patrí Kose, okrem kliku na blok (dvere, truhlica) bez duše pred ňou. */
    static void press(InputEvent.InteractionKeyMappingTriggered e) {
        if (!e.isUseItem() || !wielding()) return;
        Minecraft mc = Minecraft.getInstance();
        if (plain(mc.player)) return;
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
        if (mc.options.hideGui || mc.screen != null || now == null || mc.player == null || mc.player.isSpectator() || mc.getDebugOverlay().showDebugScreen()) return;
        NecroNetwork.Hud h = now;
        Skin s = skin(h.color());
        Font font = mc.font;
        ArtsHud.note(g, font, tr("hud.line", h.souls(), h.points(), h.limit(), tr("command." + Necro.Command.values()[h.command()].name().toLowerCase(java.util.Locale.ROOT))), s.ink());
        if (wielding()) hint(g, font, mc.player);
    }

    private static void hint(GuiGraphicsExtractor g, Font font, LocalPlayer p) {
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
            else if (now.points() > 0 && !plain(p)) a = tr("hint.attack", t.getDisplayName());
            else return;
        }
        String use = Component.translatable("realms_elite.key.click").getString();
        int row = ArtsHud.hint(g, font, 2, use, a);
        if (b != null) ArtsHud.hint(g, font, row, Component.translatable("realms_elite.key.click.sneak").getString(), b);
    }

    static Skin skin(int color) { return color == 0 ? Skin.GRAVE_RED : Skin.GRAVE_TEAL; }
}
