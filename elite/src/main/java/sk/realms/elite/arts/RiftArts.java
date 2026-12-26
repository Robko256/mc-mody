package sk.realms.elite.arts;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.arts.ArtsNetwork.Show;

/** Dimenzionista: rez na dve polovice, obrátený priestor, zloženie do kocky a tri skoky za sebou. */
final class RiftArts {
    static final int WARD = 200, FOLD = 22;
    private static final double JUMP = 8;
    /** Komu sa práve vracajú všetky rany a dokedy. */
    private static final Map<UUID, Integer> TURNED = new HashMap<>();

    private RiftArts() {
    }

    static void reset() { TURNED.clear(); }

    static void stop(ServerPlayer sp) { TURNED.remove(sp.getUUID()); }

    static @Nullable String use(ServerPlayer sp, Act a) {
        return switch (a) {
            case STRIKE -> slash(sp);
            case CROWD -> ward(sp);
            case FINISH -> fold(sp);
            case DASH -> jumps(sp);
        };
    }

    /** Rez priestorom: telo sa na chvíľu posunie na dve polovice. */
    private static @Nullable String slash(ServerPlayer sp) {
        LivingEntity e = Arts.aim(sp, 11);
        Arts.move(sp, "dimen_uder");
        Arts.sound(sp, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.6F, 1.7F);
        int tilt = sp.getRandom().nextInt(50) - 25;
        Arts.fx(sp, Show.SLASH, e, e == null ? sp.getEyePosition().add(sp.getViewVector(1).scale(4)) : e.position(), sp.getViewVector(1), 15, tilt);
        if (e != null) Arts.hurt(sp, e, 9);
        return null;
    }

    /** Pred každým útočníkom sa otvorí okno a jeho rana mu vyjde za chrbtom. */
    private static @Nullable String ward(ServerPlayer sp) {
        TURNED.put(sp.getUUID(), Arts.now(sp) + WARD);
        Arts.move(sp, "dimen_dav");
        Arts.fx(sp, Show.WARD, sp, sp.position(), sp.position(), WARD, 0);
        Arts.sound(sp, SoundEvents.BEACON_ACTIVATE, 1, 1.5F);
        return null;
    }

    static void incoming(LivingIncomingDamageEvent e, @Nullable Entity by) {
        if (!(e.getEntity() instanceof ServerPlayer sp) || !(by instanceof LivingEntity who) || who == sp || TURNED.getOrDefault(sp.getUUID(), 0) <= Arts.now(sp)) return;
        float back = Math.max(4, e.getAmount() * 1.5F);
        e.setCanceled(true);
        Vec3 d = sp.position().subtract(who.position()).multiply(1, 0, 1).normalize();
        Arts.fx(sp, Show.WINDOW, who, who.position(), d, 14, 0);
        Arts.sound(who, SoundEvents.ENDERMAN_TELEPORT, 0.7F, 1.6F);
        Arts.back(who, () -> { if (!Arts.hurt(sp, who, back)) Arts.push(who, d.scale(0.35).add(0, 0.2, 0)); });
    }

    /** Rozreže telo na plásty, zloží ho do kocky a tá priletí do dlane. Koho to nezabije, ten sa rozbalí späť. */
    private static @Nullable String fold(ServerPlayer sp) {
        LivingEntity e = Arts.aim(sp, 18);
        if (e == null) return "no_target";
        Arts.move(sp, "dimen_koniec");
        Arts.hold(e, FOLD + 14);
        Arts.fx(sp, Show.FOLD, e, e.position(), sp.position(), FOLD + 2, 0);
        Arts.sound(e, SoundEvents.BEACON_POWER_SELECT, 1, 1.7F);
        Arts.run(sp, new Arts.Work() {
            @Override
            public boolean tick(int age) {
                if (age < FOLD) return e.isAlive();
                Arts.sound(e, SoundEvents.ENDERMAN_TELEPORT, 1, 0.6F);
                if (!Arts.hurt(sp, e, 18 + Math.min(40, e.getMaxHealth() * 0.4F))) Arts.fx(sp, Show.UNFOLD, e, e.position(), sp.position(), 12, 0);
                return false;
            }
        });
        return null;
    }

    /** Tri skoky priestorom, každý tam, kam sa práve pozerá. */
    private static @Nullable String jumps(ServerPlayer sp) {
        Arts.move(sp, "dimen_pohyb");
        Arts.run(sp, new Arts.Work() {
            @Override
            public boolean tick(int age) {
                if (age % 5 == 0) {
                    Vec3 eye = sp.getEyePosition(), look = sp.getViewVector(1), from = sp.position(), to = null;
                    for (double d = JUMP; to == null && d >= 1.5; d -= 0.5)
                        if (sp.level().clip(new ClipContext(eye, eye.add(look.scale(d)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp)).getType() == HitResult.Type.MISS) to = Arts.room(sp, from.add(look.scale(d)));
                    if (to != null) {
                        Arts.fx(sp, Show.TRAIL, sp, from, to, 12, 0);
                        Arts.jump(sp, to, sp.getYRot(), sp.getXRot());
                        Arts.sound(sp, SoundEvents.ENDERMAN_TELEPORT, 0.8F, 1.3F + age * 0.04F);
                    }
                }
                sp.setDeltaMovement(Vec3.ZERO);
                sp.fallDistance = 0;
                Arts.soft(sp);
                return age < 10;
            }
        });
        return null;
    }
}
