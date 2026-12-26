package sk.realms.elite.arts;

import java.util.ArrayList;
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

/** Architekt mysle: hod myšlienkou, bludisko zo zeme, rozobratá myseľ a schody pod nohami. */
final class MindArts {
    static final int MAZE = 160, PUPPET = 20 * 20;
    private static final double GRASP = 16, HURL = 14, HIGH = 4.2;

    private MindArts() {
    }

    static @Nullable String use(ServerPlayer sp, Act a) {
        return switch (a) {
            case STRIKE -> hurl(sp);
            case CROWD -> maze(sp);
            case FINISH -> open(sp);
            case DASH -> stairs(sp);
        };
    }

    /** Myšlienkou zdvihne tvora a hodí ho do ďalšieho; keď iný nie je, tak tam, kam sa pozerá. */
    private static @Nullable String hurl(ServerPlayer sp) {
        LivingEntity e = Arts.aim(sp, GRASP);
        Arts.move(sp, "architekt_uder");
        if (e == null) return null;
        Arts.fx(sp, Show.LIFT, e, e.position(), sp.position(), 26, 0);
        Arts.sound(sp, SoundEvents.ILLUSIONER_CAST_SPELL, 0.8F, 1.4F);
        Arts.loose(e);
        Arts.run(sp, new Arts.Work() {
            private Vec3 way = sp.getViewVector(1);
            private @Nullable LivingEntity to;

            @Override
            public boolean tick(int age) {
                if (!e.isAlive() || e.isRemoved()) return false;
                if (age < 7) {
                    Arts.push(e, new Vec3(0, 0.34 - age * 0.02, 0));
                    return true;
                }
                if (age == 7) {
                    to = Arts.near(sp, e.position(), HURL).stream().filter(x -> x != e).findFirst().orElse(null);
                    way = sp.getViewVector(1).multiply(1, 0.3, 1).normalize();
                    Arts.sound(e, SoundEvents.BREEZE_SHOOT, 1, 0.8F);
                }
                if (to != null && to.isAlive()) way = to.getBoundingBox().getCenter().subtract(e.getBoundingBox().getCenter()).normalize();
                for (LivingEntity x : sp.level().getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(0.45), x -> x != e && Arts.prey(sp, x))) {
                    crash(e);
                    Arts.hurt(sp, x, 7);
                    x.push(way.x * 0.6, 0.25, way.z * 0.6);
                    x.hurtMarked = true;
                    return false;
                }
                if (age > 9 && (e.horizontalCollision || e.onGround() || e.verticalCollision)) {
                    crash(e);
                    return false;
                }
                Arts.push(e, way.scale(1.35));
                return age < 26;
            }

            private void crash(LivingEntity who) {
                Arts.sound(who, SoundEvents.GENERIC_BIG_FALL, 1, 0.8F);
                who.setDeltaMovement(way.scale(0.15));
                who.hurtMarked = true;
                Arts.hurt(sp, who, 7);
            }
        });
        return null;
    }

    /** Zo zeme vyrastú tri kruhy múrov s jedným priechodom, všetci naokolo zablúdia a Architekt sa vznesie nad ne. Nakoniec sa zrútia dnu. */
    private static @Nullable String maze(ServerPlayer sp) {
        ServerLevel level = sp.level();
        Vec3 mid = Arts.ground(level, sp.position(), 12);
        List<MazeWall> walls = new ArrayList<>();
        for (int ring = 1; ring <= 3; ring++) {
            int r = ring * 3, gap = sp.getRandom().nextInt(ring * 8), n = 0;
            for (int side = 0; side < 4; side++) for (int k = 0; k < ring * 2; k++) {
                if (n++ == gap) continue;
                double along = -r + 1.5 + k * 3;
                boolean x = side < 2;
                Vec3 at = mid.add(x ? along : side == 2 ? -r : r, 0, x ? side == 0 ? -r : r : along);
                MazeWall w = new MazeWall(ArtsContent.MAZE_WALL.get(), level);
                w.build(sp, Arts.ground(level, at.add(0, 2, 0), 6), x, ring * 3);
                level.addFreshEntity(w);
                walls.add(w);
            }
        }
        Arts.move(sp, "architekt_dav");
        Arts.sound(sp, SoundEvents.PISTON_EXTEND, 1.6F, 0.5F);
        Arts.sound(sp, SoundEvents.DEEPSLATE_PLACE, 1.6F, 0.5F);
        for (LivingEntity e : Arts.near(sp, mid, 11)) {
            if (e instanceof Mob m) Brawl.take(sp, m, Brawl.Mode.LOST, MAZE);
            else e.addEffect(new MobEffectInstance(MobEffects.NAUSEA, MAZE, 0, false, false));
        }
        boolean flew = sp.getAbilities().flying;
        Arts.run(sp, new Arts.Work() {
            @Override
            public boolean tick(int age) {
                // Vznáša sa nad múrmi, kým hlavy pod ním blúdia; pohybovať sa môže.
                double gap = mid.y + HIGH - sp.getY();
                if (!flew) {
                    Vec3 v = sp.getDeltaMovement();
                    if (age % 2 == 0) sp.addEffect(new MobEffectInstance(gap > 0.25 ? MobEffects.LEVITATION : MobEffects.SLOW_FALLING, 6, gap > 1.5 ? 9 : 1, false, false, false));
                    if (gap <= 0.25) sp.removeEffect(MobEffects.LEVITATION);
                    sp.fallDistance = 0;
                }
                if (age == MAZE - 8) for (MazeWall w : walls) w.topple();
                if (age < MAZE) return true;
                for (LivingEntity e : Arts.near(sp, mid, 10.5)) Arts.hurt(sp, e, 9);
                Arts.sound(sp, SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 0.6F);
                return false;
            }

            @Override
            public void end() {
                for (MazeWall w : walls) w.discard();
                if (!flew) {
                    sp.removeEffect(MobEffects.LEVITATION);
                    Arts.soft(sp);
                }
            }
        });
        return null;
    }

    /** Hlava cieľa sa otvorí na kocky. Koho to nezabije, ten ešte chvíľu bojuje za Architekta. */
    private static @Nullable String open(ServerPlayer sp) {
        LivingEntity e = Arts.aim(sp, GRASP);
        if (e == null) return "no_target";
        Arts.move(sp, "architekt_koniec");
        Arts.hold(e, 34);
        Arts.fx(sp, Show.MIND, e, e.position(), sp.position(), 34, 0);
        Arts.sound(e, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1, 0.6F);
        Arts.run(sp, new Arts.Work() {
            @Override
            public boolean tick(int age) {
                if (!e.isAlive()) return false;
                if (age < 20) return true;
                Arts.sound(e, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.2F, 0.6F);
                if (!Arts.hurt(sp, e, 8 + Math.min(40, e.getMaxHealth() * 0.4F)) && e instanceof Mob m && m.getMaxHealth() < 150) Brawl.puppet(sp, m, PUPPET);
                return false;
            }
        });
        return null;
    }

    /** Schody sa mu skladajú pod nohami a vynesú ho tam, kam sa pozerá. */
    private static @Nullable String stairs(ServerPlayer sp) {
        Vec3 look = sp.getViewVector(1), v = new Vec3(look.x, Math.max(0.3, look.y), look.z).normalize().scale(0.72);
        Arts.move(sp, "architekt_pohyb");
        Arts.fx(sp, Show.STEPS, sp, sp.position(), v, 46, 0);
        Arts.run(sp, new Arts.Work() {
            @Override
            public boolean tick(int age) {
                Arts.push(sp, v);
                if (age % 3 == 0) Arts.sound(sp, SoundEvents.AMETHYST_BLOCK_STEP, 0.7F, 0.8F + age * 0.05F);
                Arts.soft(sp);
                return age < 12;
            }
        });
        return null;
    }
}
