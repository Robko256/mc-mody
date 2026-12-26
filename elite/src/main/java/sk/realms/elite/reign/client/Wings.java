package sk.realms.elite.reign.client;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.client.Looks;
import sk.realms.elite.core.Reign;
import sk.realms.elite.reign.PlumeNetwork;

/** Pohyb, ktorý hra nemá: kĺzanie na plášti, let akumy a vedenie cudzieho tela. Klient počíta len vlastný pohyb, či smie, rozhoduje server. */
final class Wings {
    /** Rýchlosti v blokoch za tik. */
    private static final double FLY = 0.62, SLOW = 0.42, FAST = 1.35, SINK = 0.055;
    private static Vec3 speed = Vec3.ZERO;
    /** Super skok: hore a dopredu (bloky za tik). */
    private static final double LEAP = 1.75, AHEAD = 1.1;
    private static boolean jump, moving, crouch;
    private static int air, attack;
    private static @Nullable CameraType camera;

    private Wings() {
    }

    static void clear() {
        speed = Vec3.ZERO;
        jump = moving = false;
        air = attack = 0;
        camera = null;
    }

    private static int mode() { return PlumeClient.now == null ? -1 : PlumeClient.now.mode(); }

    /** Pred tikom hry, aby si hra kliknutia určené cudzím očiam nevzala. */
    static void before(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || PlumeClient.now == null || mc.isPaused()) return;
        int mode = mode();
        camera(mc, mode);
        if (mode == Reign.WATCH) {
            while (mc.options.keyAttack.consumeClick()) PlumeClient.send(PlumeNetwork.EYES, 0);
            while (mc.options.keyUse.consumeClick()) PlumeClient.send(PlumeNetwork.EYES, 1);
        } else if (mode == Reign.STEER) steer(mc, p);
        else if (mode == Reign.FLY) fly(mc, p);
        else {
            ward(mc, p);
            leap(mc, p);
            glide(mc, p);
        }
        crouch = mc.options.keyShift.isDown();
        jump = mc.options.keyJump.isDown();
    }

    static boolean warding(LocalPlayer p) { return p.isUsingItem() && p.getUseItem().is(sk.realms.elite.content.EliteContent.FAN.get()) && Looks.magic(p.getUUID()); }

    /** S otvoreným vejárom: ľavý klik vyšle perá, zakrádanie vráti všetko, čo kupola zadržala. */
    private static void ward(Minecraft mc, LocalPlayer p) {
        if (mc.screen != null || !warding(p)) return;
        // Hra kliknutia počas držania vejára zahadzuje.
        boolean hit = false;
        while (mc.options.keyAttack.consumeClick()) hit = true;
        if (hit) PlumeClient.send(PlumeNetwork.BLADES, 0);
        if (mc.options.keyShift.isDown() && !crouch && PlumeClient.hints.blows() > 0) {
            PlumeClient.send(PlumeNetwork.BURST, 0);
            // Držané tlačidlo by po odvete začalo iný úkon palice; treba ho stlačiť znova.
            mc.options.keyUse.setDown(false);
        }
    }

    /** Zakrádanie a skok naraz: vyletí vysoko a tam, kam ide; ďalšie stlačenie skoku roztvorí plášť. */
    private static void leap(Minecraft mc, LocalPlayer p) {
        if (mc.screen != null || jump || !mc.options.keyJump.isDown() || !mc.options.keyShift.isDown() || !p.onGround() || p.isPassenger() || p.getAbilities().flying || !Looks.magic(p.getUUID())) return;
        Vec3 way = mc.options.keyUp.isDown() ? Vec3.directionFromRotation(0, p.getYRot()).scale(AHEAD) : Vec3.ZERO;
        p.setDeltaMovement(way.x, LEAP, way.z);
        p.setOnGround(false);
        PlumeClient.send(PlumeNetwork.LEAP, 0);
    }

    /** V cudzom tele je vidieť celé telo: hráč vie, čím práve je. */
    private static void camera(Minecraft mc, int mode) {
        boolean far = mode == Reign.STEER || mode == Reign.FLY;
        if (far && camera == null) {
            camera = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        } else if (!far && camera != null) {
            mc.options.setCameraType(camera);
            camera = null;
        }
    }

    private static void steer(Minecraft mc, LocalPlayer p) {
        Options o = mc.options;
        while (o.keyAttack.consumeClick()) attack = 2;
        while (o.keyUse.consumeClick()) PlumeClient.send(PlumeNetwork.USE, 0);
        int keys = mc.screen != null ? 0 : bit(o.keyUp.isDown(), 1) | bit(o.keyDown.isDown(), 2) | bit(o.keyLeft.isDown(), 4) | bit(o.keyRight.isDown(), 8) | bit(o.keyJump.isDown(), 16) | bit(o.keySprint.isDown(), 32) | bit(attack > 0 || o.keyAttack.isDown(), 64);
        if (attack > 0) attack--;
        ClientPacketDistributor.sendToServer(new PlumeNetwork.Steer(p.getYRot(), p.getXRot(), keys));
    }

    private static int bit(boolean on, int value) { return on ? value : 0; }

    /** Akuma letí tam, kam sa pozerá; rozbieha sa a dobieha mäkko, ako vo vetre. */
    private static void fly(Minecraft mc, LocalPlayer p) {
        Options o = mc.options;
        double ahead = mc.screen != null ? 0 : bit(o.keyUp.isDown(), 1) - bit(o.keyDown.isDown(), 1), side = mc.screen != null ? 0 : bit(o.keyLeft.isDown(), 1) - bit(o.keyRight.isDown(), 1), up = mc.screen != null ? 0 : bit(o.keyJump.isDown(), 1) - bit(o.keyShift.isDown(), 1);
        Vec3 look = p.getViewVector(1), left = Vec3.directionFromRotation(0, p.getYRot() - 90);
        Vec3 want = look.scale(ahead * FLY * (o.keySprint.isDown() ? 1.5 : 1)).add(left.scale(side * FLY * 0.7)).add(0, up * FLY * 0.6, 0);
        speed = speed.lerp(want.add(0, Math.sin(p.tickCount * 0.45) * 0.02, 0), 0.16);
        // Hra pri lietaní zvislú rýchlosť každý tik uberá, preto sa nastavuje vždy znova.
        p.setDeltaMovement(speed);
    }

    /** Druhé stlačenie skoku vo vzduchu roztvorí plášť. Dopredu sa pláva rýchlejšie, keď sa pozerá dole; stúpať sa nedá. */
    private static void glide(Minecraft mc, LocalPlayer p) {
        boolean on = Visions.gliding(p.getId()), pressed = mc.screen == null && mc.options.keyJump.isDown() && !jump;
        air = p.onGround() || p.isInWater() || p.isPassenger() ? 0 : air + 1;
        if (air == 0 || p.getAbilities().flying || p.isFallFlying()) {
            moving = false;
            return;
        }
        if (pressed && (on || air > 3 && Looks.magic(p.getUUID()))) PlumeClient.send(PlumeNetwork.GLIDING, on ? 0 : 1);
        if (!on) {
            moving = false;
            return;
        }
        if (!moving) speed = p.getDeltaMovement();
        moving = true;
        double pitch = Mth.clamp(p.getXRot(), -30, 80) / 80;
        double run = pitch < 0 ? SLOW : Mth.lerp(Math.min(1, pitch * 1.3), 0.62, FAST);
        Vec3 way = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 want = new Vec3(way.x * run, -SINK - Math.max(0, pitch) * Math.max(0, pitch) * 1.1, way.z * run);
        speed = new Vec3(Mth.lerp(0.09, speed.x, want.x), Mth.lerp(speed.y < want.y ? 0.3 : 0.1, speed.y, want.y), Mth.lerp(0.09, speed.z, want.z));
        if (p.horizontalCollision) speed = speed.multiply(0.4, 1, 0.4);
        p.setDeltaMovement(speed);
        p.resetFallDistance();
    }

    /** Akuma je malá, preto by pri nej bola kamera nalepená; odstup má ako pri človeku a pri rýchlom lete trochu väčší. */
    static void distance(net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent e) {
        if (mode() == Reign.FLY) e.setDistance(3.4F + (float) Math.min(1.4, speed.length()));
    }

    /** Pri kĺzaní sa celé telo nakloní do zákruty a pri klesaní ide hlavou dole. */
    static void lean(net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre<?> e) {
        var s = e.getRenderState();
        float glide = Visions.glide(s.id, 0);
        e.getPoseStack().pushPose();
        if (glide <= 0) return;
        Vec3 way = Vec3.directionFromRotation(0, s.bodyRot), side = Vec3.directionFromRotation(0, s.bodyRot + 90);
        float dive = moving && Minecraft.getInstance().player != null && Minecraft.getInstance().player.getId() == s.id ? (float) Mth.clamp((-speed.y - SINK) * 0.55, 0, 0.5) : 0;
        e.getPoseStack().translate(0, 0.9, 0);
        e.getPoseStack().mulPose(new org.joml.Quaternionf().rotateAxis(Visions.bank(s.id) * glide * 1.3F, (float) way.x, 0, (float) way.z).rotateAxis(-dive * glide, (float) side.x, 0, (float) side.z));
        e.getPoseStack().translate(0, -0.9, 0);
    }

    static void level(net.neoforged.neoforge.client.event.RenderPlayerEvent.Post<?> e) { e.getPoseStack().popPose(); }

    /** Vedené telo príde zo servera o chvíľu neskôr; kamera preto počúva myš hneď. */
    static void angles(ViewportEvent.ComputeCameraAngles e) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        float part = (float) e.getPartialTick();
        if (mode() == Reign.STEER && Minecraft.getInstance().getCameraEntity() != p) {
            e.setYaw(p.getViewYRot(part));
            e.setPitch(p.getViewXRot(part));
        }
        if (mode() == Reign.FLY) e.setRoll(e.getRoll() + Visions.bank(p.getId()) * 14);
        float glide = Visions.glide(p.getId(), 0);
        if (glide <= 0) return;
        // V zákrute sa obzor nakloní.
        Vec3 way = Vec3.directionFromRotation(0, p.getYRot());
        e.setRoll(e.getRoll() + (float) Math.clamp((way.z * speed.x - way.x * speed.z) * 26, -14, 14) * glide);
    }
}
