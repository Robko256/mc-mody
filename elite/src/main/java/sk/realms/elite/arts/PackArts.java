package sk.realms.elite.arts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.arts.ArtsNetwork.Show;
import sk.realms.elite.beast.Pack;

/** Vládca svorky: tri seky pazúrmi, rev, spoločný skok a beh po štyroch. */
final class PackArts {
    static final int RUN = 120, LEAP = 10;
    private static final Identifier FAST = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "arts_run");
    /** Koľký sek práve nasleduje a dokedy naň nadviaže. */
    private static final Map<UUID, int[]> COMBO = new HashMap<>();

    private PackArts() {
    }

    static void reset() { COMBO.clear(); }

    static @Nullable String use(ServerPlayer sp, Act a) {
        return switch (a) {
            case STRIKE -> claws(sp);
            case CROWD -> roar(sp);
            case FINISH -> leap(sp);
            case DASH -> run(sp);
        };
    }

    /** Tri seky za sebou, tretí najsilnejší; každý ho posunie k cieľu. */
    private static @Nullable String claws(ServerPlayer sp) {
        int now = Arts.now(sp);
        int[] c = COMBO.computeIfAbsent(sp.getUUID(), k -> new int[2]);
        int step = now < c[1] ? c[0] : 0;
        c[0] = (step + 1) % 3;
        c[1] = now + 26;
        Arts.move(sp, "svorka_uder" + (step + 1));
        LivingEntity at = Arts.aim(sp, 7);
        if (at != null && at.distanceToSqr(sp) > 6) Arts.push(sp, at.position().subtract(sp.position()).normalize().scale(0.75).add(0, 0.12, 0));
        Arts.fx(sp, Show.CLAWS, sp, sp.position(), sp.getViewVector(1), 9, step);
        Arts.sound(sp, SoundEvents.PLAYER_ATTACK_STRONG, 1, step == 2 ? 0.6F : 0.9F + step * 0.1F);
        for (LivingEntity e : Arts.cone(sp, 4.5, 120)) if (!Arts.hurt(sp, e, step == 2 ? 9 : 6)) {
            Vec3 d = e.position().subtract(sp.position()).normalize();
            Arts.push(e, d.scale(step == 2 ? 0.8 : 0.15).add(0, step == 2 ? 0.4 : 0.1, 0));
        }
        return null;
    }

    /** Rev odhodí všetkých naokolo a svorka vyrazí na najbližšieho. */
    private static @Nullable String roar(ServerPlayer sp) {
        Arts.move(sp, "svorka_dav");
        Arts.fx(sp, Show.ROAR, sp, sp.position(), sp.getViewVector(1), 26, 0);
        Arts.sound(sp, SoundEvents.RAVAGER_ROAR, 2, 0.8F);
        List<LivingEntity> all = Arts.near(sp, sp.position(), 13);
        for (LivingEntity e : all) {
            Vec3 d = e.position().subtract(sp.position()).multiply(1, 0, 1);
            double far = d.length();
            Arts.loose(e);
            if (Arts.hurt(sp, e, 5)) continue;
            Arts.push(e, (far < 0.1 ? sp.getViewVector(1) : d.normalize()).scale(1.9 - far * 0.07).add(0, 0.55, 0));
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 1, false, false));
            e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1, false, false));
        }
        all.stream().filter(LivingEntity::isAlive).findFirst().ifPresent(e -> Pack.chase(sp, e, 400));
        return null;
    }

    /** On aj svorka skočia na cieľ, každý z inej strany. */
    private static @Nullable String leap(ServerPlayer sp) {
        LivingEntity e = Arts.aim(sp, 22);
        if (e == null) return "no_target";
        List<Mob> pack = new ArrayList<>();
        for (Mob m : Pack.loaded()) if (m.isAlive() && m.level() == sp.level() && !m.isVehicle() && m.distanceToSqr(e) < 32 * 32 && pack.size() < 8) pack.add(m);
        Arts.move(sp, "svorka_koniec");
        Arts.hold(e, LEAP + 6);
        Arts.sound(sp, SoundEvents.WOLF_SOUNDS.values().iterator().next().adultSounds().growlSound().value(), 1.6F, 0.7F);
        Map<LivingEntity, Vec3> from = new HashMap<>(), to = new HashMap<>();
        double turn = Math.atan2(sp.getZ() - e.getZ(), sp.getX() - e.getX());
        List<LivingEntity> all = new ArrayList<>();
        all.add(sp);
        all.addAll(pack);
        for (int i = 0; i < all.size(); i++) {
            double a = turn + i * Math.PI * 2 / all.size(), r = 1.1 + e.getBbWidth() / 2;
            from.put(all.get(i), all.get(i).position());
            to.put(all.get(i), e.position().add(Math.cos(a) * r, 0.1, Math.sin(a) * r));
        }
        Arts.run(sp, new Arts.Work() {
            @Override
            public boolean tick(int age) {
                if (age < LEAP) {
                    for (LivingEntity x : all) if (x.isAlive()) {
                        // Oblúk: každý tik mieri na bod, kde má byť v tom ďalšom.
                        double k = (age + 1.0) / LEAP;
                        Vec3 next = from.get(x).lerp(to.get(x), k).add(0, Math.sin(k * Math.PI) * 2.2, 0);
                        Arts.push(x, next.subtract(x.position()));
                    }
                    Arts.soft(sp);
                    return e.isAlive();
                }
                for (LivingEntity x : all) if (x.isAlive()) Arts.push(x, Vec3.ZERO);
                Arts.fx(sp, Show.CLAWS, e, e.position(), sp.getViewVector(1), 12, 3);
                Arts.sound(e, SoundEvents.PLAYER_ATTACK_CRIT, 1.4F, 0.6F);
                Arts.hurt(sp, e, Math.min(60, 24 + 4 * pack.size()));
                if (e.isAlive()) Pack.chase(sp, e, 400);
                return false;
            }
        });
        return null;
    }

    private static void add(ServerPlayer sp, Holder<Attribute> a, double amount, AttributeModifier.Operation op) {
        var i = sp.getAttribute(a);
        if (i != null) i.addOrUpdateTransientModifier(new AttributeModifier(FAST, amount, op));
    }

    /** Beží po štyroch a skáče cez údolia. */
    private static @Nullable String run(ServerPlayer sp) {
        Vec3 look = sp.getViewVector(1).multiply(1, 0, 1).normalize();
        Arts.push(sp, look.scale(1.75).add(0, 0.62, 0));
        Arts.move(sp, "svorka_pohyb");
        Arts.fx(sp, Show.RUN, sp, sp.position(), look, RUN, 0);
        Arts.sound(sp, SoundEvents.GOAT_LONG_JUMP, 1, 0.7F);
        add(sp, Attributes.MOVEMENT_SPEED, 0.7, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        add(sp, Attributes.JUMP_STRENGTH, 0.28, AttributeModifier.Operation.ADD_VALUE);
        add(sp, Attributes.STEP_HEIGHT, 0.6, AttributeModifier.Operation.ADD_VALUE);
        Arts.run(sp, new Arts.Work() {
            @Override
            public boolean tick(int age) {
                Arts.soft(sp);
                return age < RUN;
            }

            @Override
            public void end() { for (Holder<Attribute> a : List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH, Attributes.STEP_HEIGHT)) if (sp.getAttribute(a) != null) sp.getAttribute(a).removeModifier(FAST); }
        });
        return null;
    }
}
