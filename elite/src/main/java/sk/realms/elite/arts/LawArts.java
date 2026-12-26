package sk.realms.elite.arts;

import java.util.HashMap;
import java.util.List;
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

/** Sudca: reťaz, tribunál na kolenách, rozsudok z neba a let na reťazi. */
final class LawArts {
    static final int KNEEL = 80, FREED = 200, IMPACT = 14;
    private static final double CHAIN = 18, COURT = 11, RING = 5, FLIGHT = 34;
    /** Koľko komu Sudcovi ublížil a dokedy naňho platí tribunál. */
    private static final Map<UUID, Float> GUILT = new HashMap<>();
    private static final Map<UUID, Integer> CONVICTED = new HashMap<>();

    private LawArts() {
    }

    static void reset() {
        GUILT.clear();
        CONVICTED.clear();
    }

    static @Nullable String use(ServerPlayer sp, Act a) {
        return switch (a) {
            case STRIKE -> chain(sp);
            case CROWD -> court(sp);
            case FINISH -> verdict(sp);
            case DASH -> swing(sp);
        };
    }

    /** Švihne reťazou a pritiahne cieľ až k sebe. */
    private static @Nullable String chain(ServerPlayer sp) {
        LivingEntity e = Arts.aim(sp, CHAIN);
        Arts.move(sp, "sudca_uder");
        Arts.sound(sp, SoundEvents.CHAIN_PLACE, 1.2F, 0.7F);
        Vec3 end = e == null ? sp.getEyePosition().add(sp.getViewVector(1).scale(8)) : e.getBoundingBox().getCenter();
        Arts.fx(sp, Show.CHAIN, e, sp.position(), end, 12, 0);
        if (e == null) return null;
        Arts.run(sp, new Arts.Work() {
            @Override
            public boolean tick(int age) {
                if (age < 3) return true;
                if (!e.isAlive() || Arts.hurt(sp, e, 6)) return false;
                Vec3 d = sp.position().subtract(e.position());
                double far = d.length();
                Arts.loose(e);
                if (far > 2.2) Arts.push(e, d.normalize().scale(Math.min(2.4, 0.08 + far * 0.13)).add(0, 0.28, 0));
                Arts.sound(e, SoundEvents.CHAIN_BREAK, 1, 0.8F);
                return false;
            }
        });
        return null;
    }

    /** Reťaze stiahnu všetkých do kruhu na kolená. Kto po uvoľnení udrie, dostane svoju ranu sám. */
    private static @Nullable String court(ServerPlayer sp) {
        List<LivingEntity> all = Arts.near(sp, sp.position(), COURT).stream().limit(16).toList();
        if (all.isEmpty()) return "nobody";
        Arts.move(sp, "sudca_dav");
        Arts.sound(sp, SoundEvents.BELL_BLOCK, 2.5F, 0.5F);
        Vec3 mid = sp.position();
        Map<LivingEntity, Vec3[]> ways = new HashMap<>();
        int now = Arts.now(sp);
        double turn = Math.toRadians(sp.getYRot() + 90);
        for (int i = 0; i < all.size(); i++) {
            LivingEntity e = all.get(i);
            double a = turn + i * Math.PI * 2 / all.size();
            Vec3 to = Arts.room(e, Arts.ground(sp.level(), mid.add(Math.cos(a) * RING, 0, Math.sin(a) * RING), 3));
            Arts.hold(e, KNEEL);
            CONVICTED.put(e.getUUID(), now + KNEEL + FREED);
            if (to != null && !(e instanceof ServerPlayer)) ways.put(e, new Vec3[]{e.position(), to});
            Arts.fx(sp, Show.KNEEL, e, e.position(), mid, KNEEL, i);
        }
        Arts.run(sp, new Arts.Work() {
            @Override
            public boolean tick(int age) {
                float k = Math.min(1, (age + 1) / 8F);
                ways.forEach((e, w) -> {
                    if (!e.isAlive()) return;
                    Vec3 at = w[0].lerp(w[1], k);
                    e.setPos(at.x, at.y, at.z);
                    e.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, mid.add(0, 1, 0));
                    e.setYBodyRot(e.getYRot());
                });
                if (age % 3 == 0) Arts.sound(sp, SoundEvents.CHAIN_PLACE, 1, 0.6F + age * 0.04F);
                return k < 1;
            }
        });
        return null;
    }

    /** Kladivo z neba: čím viac mu cieľ ublížil, tým ťažšie. */
    private static @Nullable String verdict(ServerPlayer sp) {
        LivingEntity e = Arts.aim(sp, 20);
        if (e == null) return "no_target";
        float guilt = GUILT.getOrDefault(e.getUUID(), 0F);
        Arts.move(sp, "sudca_koniec");
        Arts.hold(e, IMPACT + 6);
        Arts.fx(sp, Show.HAMMER, e, e.position(), sp.position(), 34, Math.round(Math.min(10, guilt)));
        Arts.sound(sp, SoundEvents.TRIDENT_THUNDER.value(), 0.5F, 1.3F);
        Arts.run(sp, new Arts.Work() {
            @Override
            public boolean tick(int age) {
                if (age < IMPACT) return e.isAlive();
                Arts.sound(e, SoundEvents.ANVIL_LAND, 1.2F, 0.5F);
                Arts.sound(e, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4F, 0.8F);
                Vec3 at = e.position();
                Arts.hurt(sp, e, Math.min(60, 26 + guilt * 2));
                GUILT.remove(e.getUUID());
                for (LivingEntity x : Arts.near(sp, at, 3.2)) if (x != e) {
                    Arts.hurt(sp, x, 5);
                    Vec3 off = x.position().subtract(at).normalize();
                    Arts.push(x, off.scale(0.6).add(0, 0.4, 0));
                }
                return false;
            }
        });
        return null;
    }

    /** Reťaz sa zachytí tam, kam sa pozerá, a vystrelí ho za sebou. */
    private static @Nullable String swing(ServerPlayer sp) {
        Vec3 eye = sp.getEyePosition(), look = sp.getViewVector(1);
        HitResult hit = sp.level().clip(new ClipContext(eye, eye.add(look.scale(FLIGHT)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
        Vec3 end = hit.getType() == HitResult.Type.MISS ? eye.add(look.scale(20)) : hit.getLocation();
        Arts.move(sp, "sudca_pohyb");
        Arts.fx(sp, Show.CHAIN, null, sp.position(), end, 16, 1);
        Arts.sound(sp, SoundEvents.CHAIN_PLACE, 1.4F, 0.6F);
        Arts.run(sp, new Arts.Work() {
            @Override
            public boolean tick(int age) {
                if (age < 3) return true;
                Vec3 d = end.subtract(sp.getEyePosition());
                double far = d.length();
                Arts.push(sp, d.normalize().scale(Math.min(3, 0.45 + far * 0.13)).add(0, 0.24, 0));
                Arts.soft(sp);
                Arts.sound(sp, SoundEvents.BREEZE_JUMP, 0.8F, 1);
                return false;
            }
        });
        return null;
    }

    // ------------------------------------------------------------------ vina

    /** Kto Sudcu zraní, toho vina rastie. */
    static void wronged(LivingEntity by, float damage) { GUILT.merge(by.getUUID(), damage, Float::sum); }

    static void incoming(LivingIncomingDamageEvent e, @Nullable Entity by) {
        if (!(by instanceof LivingEntity who) || who == e.getEntity() || !(who.level() instanceof net.minecraft.server.level.ServerLevel level) || CONVICTED.getOrDefault(who.getUUID(), 0) <= Arts.now(who)) return;
        float back = e.getAmount() * 1.5F + 3;
        e.setCanceled(true);
        who.invulnerableTime = 0;
        Arts.quiet = true;
        Arts.back(who, () -> who.hurtServer(level, level.damageSources().magic(), back));
        Arts.quiet = false;
        Arts.sound(who, SoundEvents.CHAIN_HIT, 1.2F, 0.6F);
    }
}
