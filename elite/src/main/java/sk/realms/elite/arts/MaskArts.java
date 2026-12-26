package sk.realms.elite.arts;

import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.arts.ArtsNetwork.Show;
import sk.realms.elite.phantom.Figment;
import sk.realms.elite.phantom.PhantomContent;

/** Prízrak: bodnutie zozadu, masky na cudzích tvárach, dvojník zo zrkadla a výmena miesta s vlastným dvojníkom. */
final class MaskArts {
    static final int MASKED = 240, STAYS = 100;

    private MaskArts() {
    }

    static @Nullable String use(ServerPlayer sp, Act a) {
        return switch (a) {
            case STRIKE -> stab(sp);
            case CROWD -> masks(sp);
            case FINISH -> mirror(sp);
            case DASH -> swap(sp);
        };
    }

    /** Dvojník ostane stáť na mieste {@code at}. */
    private static Figment figment(ServerPlayer sp, Vec3 at, float yaw, int ticks) {
        ServerLevel level = sp.level();
        Figment f = new Figment(PhantomContent.FIGMENT.get(), level);
        f.snapTo(at.x, at.y, at.z, yaw, 0);
        f.of(sp, Figment.STAND);
        f.until = level.getServer().getTickCount() + ticks;
        level.addFreshEntity(f);
        return f;
    }

    private static List<Figment> figments(ServerPlayer sp, double r) { return sp.level().getEntitiesOfClass(Figment.class, sp.getBoundingBox().inflate(r), f -> f.owner() == sp.getId() && f.kind() != Figment.BODY && f.isAlive()); }

    /** Bodne zozadu a na jeho mieste ostane dvojník, na ktorého sa všetci vrhnú. */
    private static @Nullable String stab(ServerPlayer sp) {
        LivingEntity e = Arts.aim(sp, 13);
        if (e == null) {
            Arts.move(sp, "prizrak_uder");
            return null;
        }
        Vec3 from = sp.position(), back = Vec3.directionFromRotation(0, e.getYRot()).scale(-1), away = e.position().subtract(from).multiply(1, 0, 1).normalize(), to = null;
        double off = 0.9 + e.getBbWidth() / 2;
        for (Vec3 d : new Vec3[]{back, away, new Vec3(-back.z, 0, back.x), new Vec3(back.z, 0, -back.x)}) if ((to = Arts.room(sp, e.position().add(d.scale(off)))) != null) break;
        if (to == null) to = from;
        Figment f = figment(sp, from, sp.getYRot(), STAYS);
        Vec3 d = e.position().subtract(to);
        Arts.jump(sp, to, (float) Math.toDegrees(Math.atan2(-d.x, d.z)), 5);
        Arts.move(sp, "prizrak_uder");
        Arts.sound(sp, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.9F, 1.3F);
        Arts.sound(e, SoundEvents.PLAYER_ATTACK_CRIT, 1, 0.8F);
        Arts.hurt(sp, e, 9);
        for (Mob m : sp.level().getEntitiesOfClass(Mob.class, sp.getBoundingBox().inflate(20), m -> m != f && (m == e || m.getTarget() == sp))) if (m.isAlive()) m.setTarget(f);
        return null;
    }

    /** Všetkým nasadí svoju masku: každý v každom vidí Prízraka a pobijú sa medzi sebou. */
    private static @Nullable String masks(ServerPlayer sp) {
        List<LivingEntity> all = Arts.near(sp, sp.position(), 11).stream().limit(14).toList();
        if (all.isEmpty()) return "nobody";
        Arts.move(sp, "prizrak_dav");
        Arts.sound(sp, SoundEvents.ILLUSIONER_CAST_SPELL, 1.2F, 0.7F);
        for (LivingEntity e : all) {
            if (e instanceof Mob m) Brawl.take(sp, m, Brawl.Mode.MASKED, MASKED);
            else e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0, false, false));
            Arts.fx(sp, Show.MASKED, e, e.position(), sp.position(), MASKED, 0);
        }
        return null;
    }

    /** Za cieľom vyrastie zrkadlo, vylezie z neho jeho dvojník a stiahne ho dnu. */
    private static @Nullable String mirror(ServerPlayer sp) {
        LivingEntity e = Arts.aim(sp, 16);
        if (e == null) return "no_target";
        Arts.move(sp, "prizrak_koniec");
        Arts.hold(e, 36);
        Vec3 way = e.position().subtract(sp.position()).multiply(1, 0, 1).normalize();
        Arts.fx(sp, Show.MIRROR, e, e.position(), way, 46, 0);
        Arts.sound(e, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.2F, 0.6F);
        Arts.run(sp, new Arts.Work() {
            @Override
            public boolean tick(int age) {
                if (age < 22) return e.isAlive();
                Arts.sound(e, SoundEvents.GLASS_BREAK, 1.2F, 0.6F);
                Arts.hurt(sp, e, 12 + Math.min(40, e.getMaxHealth() * 0.45F));
                return false;
            }
        });
        return null;
    }

    /** Vymení si miesto s dvojníkom, na ktorého sa pozerá; keď žiadneho nemá, pošle ho najprv pred seba. */
    private static @Nullable String swap(ServerPlayer sp) {
        Vec3 look = sp.getViewVector(1), eye = sp.getEyePosition(), from = sp.position();
        Figment f = figments(sp, 40).stream().filter(x -> x.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) > 0.5)
                .max(Comparator.comparingDouble(x -> x.getBoundingBox().getCenter().subtract(eye).normalize().dot(look))).orElse(null);
        Vec3 to = f == null ? null : f.position();
        for (double d = 12; to == null && d >= 2; d -= 1) if (sp.level().clip(new net.minecraft.world.level.ClipContext(eye, eye.add(look.scale(d)), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, sp)).getType() == net.minecraft.world.phys.HitResult.Type.MISS)
            to = Arts.room(sp, from.add(look.scale(d)));
        if (to == null) return "no_room";
        float yaw = sp.getYRot();
        if (f != null) f.snapTo(from.x, from.y, from.z, yaw, 0);
        else figment(sp, from, yaw, STAYS);
        Arts.jump(sp, to, yaw, sp.getXRot());
        Arts.move(sp, "prizrak_pohyb");
        Arts.sound(sp, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1, 1.1F);
        return null;
    }
}
