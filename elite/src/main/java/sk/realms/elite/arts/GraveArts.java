package sk.realms.elite.arts;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.arts.ArtsNetwork.Show;
import sk.realms.elite.necro.NecroArmy;
import sk.realms.elite.necro.NecroService;

/** Nekromant: sek, po ktorom padlí hneď vstanú, ruky z hrobu, Kolos z vojakov a cesta pod zemou. */
final class GraveArts {
    static final int GRIP = 120, FIST = 28;

    private GraveArts() {
    }

    static @Nullable String use(ServerPlayer sp, Act a) {
        return switch (a) {
            case STRIKE -> sweep(sp);
            case CROWD -> hands(sp);
            case FINISH -> colossus(sp);
            case DASH -> under(sp);
        };
    }

    private static boolean kill(ServerPlayer sp, LivingEntity e, float damage) {
        if (!Arts.hurt(sp, e, damage)) return false;
        if (NecroService.reap(sp, e)) Arts.sound(e, SoundEvents.SOUL_ESCAPE.value(), 1.2F, 0.7F);
        return true;
    }

    /** Široký sek: kto ním padne, hneď vstane ako vojak, nech to bol ktokoľvek. */
    private static @Nullable String sweep(ServerPlayer sp) {
        Arts.move(sp, "necro_uder");
        Arts.fx(sp, Show.SWEEP, sp, sp.position(), sp.getViewVector(1), 11, 0);
        Arts.sound(sp, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 0.6F);
        for (LivingEntity e : Arts.cone(sp, 5, 140)) {
            if (kill(sp, e, 9)) continue;
            Vec3 d = e.position().subtract(sp.position()).normalize();
            Arts.push(e, d.scale(0.35).add(0, 0.2, 0));
        }
        return null;
    }

    /** Kostené ruky chytia každého naokolo a držia ho pre armádu. */
    private static @Nullable String hands(ServerPlayer sp) {
        List<LivingEntity> all = Arts.near(sp, sp.position(), 11).stream().limit(16).toList();
        if (all.isEmpty()) return "nobody";
        Arts.move(sp, "necro_dav");
        Arts.sound(sp, SoundEvents.SKELETON_AMBIENT, 1.4F, 0.5F);
        Arts.sound(sp, SoundEvents.ROOTED_DIRT_BREAK, 1.6F, 0.5F);
        for (LivingEntity e : all) {
            Arts.hold(e, GRIP);
            Arts.fx(sp, Show.HANDS, e, e.position(), sp.position(), GRIP, 0);
        }
        if (!NecroArmy.loaded().isEmpty()) NecroArmy.attack(sp, all.getFirst());
        Arts.run(sp, new Arts.Work() {
            @Override
            public boolean tick(int age) {
                if (age % 20 == 10) for (LivingEntity e : all) if (e.isAlive() && e.level() == sp.level()) kill(sp, e, 2);
                return age < GRIP;
            }
        });
        return null;
    }

    /** Vojaci sa zložia do obra, ten udrie päsťou a rozpadne sa späť na armádu. Bez armády ho postavia kosti zo zeme, je však slabší. */
    private static @Nullable String colossus(ServerPlayer sp) {
        LivingEntity e = Arts.aim(sp, 18);
        if (e == null) return "no_target";
        List<Mob> army = new ArrayList<>();
        for (Mob m : NecroArmy.loaded()) if (m.isAlive() && m.level() == sp.level() && m.distanceToSqr(sp) < 32 * 32 && army.size() < 12) army.add(m);
        Vec3 to = e.position().subtract(sp.position()).multiply(1, 0, 1);
        // Blízky cieľ udrie Kolos zboku, inak by vyrástol na mieste, kde stojí Nekromant.
        Vec3 way = to.length() < 7 ? new Vec3(-to.z, 0, to.x).normalize().scale(0.94).add(to.normalize().scale(-0.34)) : to.normalize(), at = Arts.ground(sp.level(), e.position().subtract(way.scale(4.2)), 6);
        List<Integer> ids = new ArrayList<>();
        for (Mob m : army) {
            ids.add(m.getId());
            Arts.hold(m, 62);
        }
        Arts.hold(e, FIST + 8);
        Arts.move(sp, "necro_koniec");
        Arts.fx(sp, Show.COLOSSUS, e, at, way, 64, army.size(), ids);
        Arts.sound(sp, SoundEvents.WITHER_SKELETON_AMBIENT, 1.6F, 0.4F);
        Arts.run(sp, new Arts.Work() {
            @Override
            public boolean tick(int age) {
                if (age % 6 == 0 && age < 24) Arts.sound(sp, SoundEvents.BONE_BLOCK_PLACE, 1.4F, 0.5F + age * 0.02F);
                if (age < FIST) return e.isAlive();
                Arts.sound(e, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.6F, 0.5F);
                Vec3 hit = e.position();
                float dmg = 26 + 3 * army.size();
                kill(sp, e, dmg);
                for (LivingEntity x : Arts.near(sp, hit, 3.6)) if (x != e && !kill(sp, x, dmg / 2)) Arts.push(x, x.position().subtract(hit).normalize().scale(0.7).add(0, 0.5, 0));
                return false;
            }
        });
        return null;
    }

    /** Prepadne sa do zeme a vstane pri vojakovi, na ktorého sa pozerá; bez vojaka o desať krokov ďalej. */
    private static @Nullable String under(ServerPlayer sp) {
        Vec3 eye = sp.getEyePosition(), look = sp.getViewVector(1);
        Mob m = NecroArmy.loaded().stream().filter(x -> x.isAlive() && x.level() == sp.level() && x.distanceToSqr(sp) < 64 * 64 && x.distanceToSqr(sp) > 9 && x.position().subtract(sp.position()).normalize().dot(look) > 0.4)
                .max(Comparator.comparingDouble(x -> x.getBoundingBox().getCenter().subtract(eye).normalize().dot(look))).orElse(null);
        Vec3 to = m == null ? null : Arts.room(sp, m.position().subtract(look.multiply(1, 0, 1).normalize().scale(1.1)));
        Vec3 flat = look.multiply(1, 0, 1).normalize();
        for (double d = 11; to == null && d >= 2; d -= 1) {
            Vec3 g = Arts.ground(sp.level(), sp.position().add(flat.scale(d)).add(0, 2, 0), 8);
            to = Arts.room(sp, g);
        }
        if (to == null) return "no_room";
        Vec3 end = to;
        Arts.move(sp, "necro_pohyb");
        Arts.fx(sp, Show.SINK, sp, sp.position(), end, 22, 0);
        Arts.sound(sp, SoundEvents.ROOTED_DIRT_BREAK, 1.2F, 0.6F);
        Arts.run(sp, new Arts.Work() {
            @Override
            public boolean tick(int age) {
                if (age < 9) {
                    Arts.push(sp, Vec3.ZERO);
                    return true;
                }
                Arts.jump(sp, end, sp.getYRot(), sp.getXRot());
                Arts.sound(sp, SoundEvents.ROOTED_DIRT_PLACE, 1.2F, 0.6F);
                return false;
            }
        });
        return null;
    }
}
