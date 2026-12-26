package sk.realms.elite.reign;

import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.world.EliteService;

/** Argos v boji a v pohybe: perá z vejára, odveta kupoly, super skok a rýchlosť (docs/elite/14). O všetkom rozhoduje server. */
public final class Prowess {
    /** Perá: dosah, rana a prestávka v tikoch. */
    private static final int REACH = 16, CUT = 10, BLADE_REST = 30;
    /** Odveta: polomer, najmenšia a najväčšia rana; po toľkých zadržaných ranách príde sama, v obkľúčení skôr. */
    private static final int WIDE = 10, LEAST = 8, MOST = 40, FULL = 5, CROWD = 3;
    /** Ako dlho sa po odvete kupola neotvorí (tiky). */
    private static final int SHUT = 40;
    private static final Identifier SWIFT = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "swift");
    private static int bladed = -BLADE_REST, blows;
    private static float stored;
    private static boolean fast, leaping;
    private static int leapt;

    private Prowess() {
    }

    static void reset() {
        bladed = -BLADE_REST;
        blows = 0;
        stored = 0;
        fast = leaping = false;
    }

    static int blows() { return blows; }

    static boolean fast() { return fast; }

    private static boolean able(ServerPlayer sp) { return EliteService.acting(sp) && EliteService.magic(sp) && !Possession.away(sp); }

    /** Kto je nepriateľ: príšera, kto po ňom ide, hráč alebo ten, koho sám udrel. Dobytok a ľudí okolo odveta nechá tak. */
    private static boolean foe(ServerPlayer sp, LivingEntity e) {
        if (e == sp || !e.isAlive() || e.isSpectator() || Arcana.protectedFrom(sp.level().getServer(), e)) return false;
        if (e instanceof Mob m && Beasts.of(m) == Beasts.Mood.LOYAL) return false;
        return e instanceof Enemy || e instanceof ServerPlayer || e instanceof Mob m && m.getTarget() == sp || sp.getLastHurtMob() == e || sp.getLastHurtByMob() == e;
    }

    private static void strike(ServerPlayer sp, LivingEntity e, float damage, double push) {
        e.invulnerableTime = 0;
        e.hurtServer(sp.level(), sp.level().damageSources().playerAttack(sp), damage);
        Vec3 away = e.position().subtract(sp.position()).multiply(1, 0, 1).normalize();
        e.push(away.x * push, 0.35 + push * 0.12, away.z * push);
        e.hurtMarked = true;
    }

    /** Ľavý klik s otvoreným vejárom: perá vyletia pred neho a každého, koho zasiahnu, odhodia. */
    public static void blades(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        int now = server.getTickCount();
        if (!able(sp) || !Plumes.warding(sp) || now >= bladed && now - bladed < BLADE_REST) return;
        bladed = now;
        Vec3 eye = sp.getEyePosition(), look = sp.getViewVector(1);
        for (LivingEntity e : sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(REACH), x -> x != sp && x.isAlive() && !x.isSpectator() && !Arcana.protectedFrom(server, x) && !(x instanceof sk.realms.elite.world.InsectEntity))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            if (to.length() <= REACH && to.normalize().dot(look) > 0.6 && sp.hasLineOfSight(e)) strike(sp, e, CUT, 0.9);
        }
        Arcana.feathers(sp.level(), eye.add(look.scale(0.8)).subtract(0, 0.3, 0), look, 11);
        Arcana.sound(sp.level(), sp.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.3F, 0.7F);
        Arcana.sound(sp.level(), sp.position(), SoundEvents.TRIDENT_THROW.value(), 1, 1.3F);
    }

    /** Kupola zadržala ranu. Keď je plná alebo ho obkľúčili, vráti sa všetko naraz. */
    static void caught(ServerPlayer sp, float damage) {
        blows++;
        stored += damage;
        if (blows >= FULL || blows >= 2 && around(sp, 5) >= CROWD) burst(sp);
    }

    private static int around(ServerPlayer sp, double r) { return sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(r), e -> foe(sp, e)).size(); }

    /** Odveta: všetko, čo kupola zadržala, sa vráti každému nepriateľovi okolo a odhodí ho, aby mal Argos kadiaľ odísť. */
    public static void burst(ServerPlayer sp) {
        if (!able(sp) || !Plumes.warding(sp) || blows == 0) return;
        float damage = Math.clamp(stored * 1.5F, LEAST, MOST);
        blows = 0;
        stored = 0;
        for (LivingEntity e : sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(WIDE), x -> foe(sp, x) && x.distanceToSqr(sp) < WIDE * WIDE)) strike(sp, e, damage, 1.7);
        Arcana.ring(sp.level(), sp.position(), ReignService.BLUE, WIDE);
        Arcana.ring(sp.level(), sp.position().add(0, 0.9, 0), 0x7FB4FF, WIDE * 0.7);
        Arcana.feathers(sp.level(), sp.position().add(0, 1.1, 0), Vec3.ZERO, 20);
        Arcana.sound(sp.level(), sp.position(), SoundEvents.ENDER_DRAGON_FLAP, 1.4F, 1.2F);
        Arcana.sound(sp.level(), sp.position(), SoundEvents.TRIDENT_RETURN, 1.4F, 0.8F);
        sp.getCooldowns().addCooldown(sp.getUseItem(), SHUT);
        sp.stopUsingItem();
    }

    /** Super skok: hybe sa klient, server vie, že pád z neho nebolí. */
    public static void leap(ServerPlayer sp) {
        if (!able(sp) || sp.isPassenger()) return;
        leaping = true;
        leapt = sp.level().getServer().getTickCount();
        Arcana.ring(sp.level(), sp.position(), 0x8A3FF0, 3.5);
        Arcana.sound(sp.level(), sp.position(), SoundEvents.ENDER_DRAGON_FLAP, 0.8F, 1.6F);
    }

    /** Zapne alebo vypne rýchlosť. */
    public static void speed(ServerPlayer sp) {
        if (!able(sp)) {
            Plumes.say(sp, sk.realms.elite.core.Reign.Refusal.MAGIC);
            return;
        }
        fast = !fast;
        swift(sp, fast);
        if (fast) Arcana.burst(sp.level(), 0xB57BFF, sp.getX(), sp.getY() + 0.8, sp.getZ(), 30, 0.4);
        Arcana.sound(sp.level(), sp.position(), SoundEvents.BAT_TAKEOFF, 0.8F, fast ? 1.6F : 0.9F);
        Plumes.say(sp, fast ? "speed.on" : "speed.off");
    }

    private static void swift(ServerPlayer sp, boolean on) {
        modify(sp, Attributes.MOVEMENT_SPEED, on ? 1.5 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        // Pri takej rýchlosti by zastal na každom schode.
        modify(sp, Attributes.STEP_HEIGHT, on ? 0.6 : 0, AttributeModifier.Operation.ADD_VALUE);
    }

    private static void modify(ServerPlayer sp, net.minecraft.core.Holder<Attribute> what, double by, AttributeModifier.Operation how) {
        var a = sp.getAttribute(what);
        if (a == null) return;
        a.removeModifier(SWIFT);
        if (by > 0) a.addTransientModifier(new AttributeModifier(SWIFT, by, how));
    }

    static void tick(ServerPlayer sp) {
        int now = sp.level().getServer().getTickCount();
        if (!Plumes.warding(sp) && blows > 0 && now % 100 == 0) {
            // Zavretá kupola silu pomaly stráca.
            stored -= stored / blows;
            blows--;
        }
        if (leaping) {
            sp.resetFallDistance();
            sp.connection.resetFlyingTicks();
            if (now - leapt > 10 && (sp.onGround() || sp.isInWater()) || now - leapt > 400) leaping = false;
        }
        if (!fast) return;
        if (!able(sp)) {
            fast = false;
            swift(sp, false);
        } else {
            // Nové telo po smrti alebo zmene sveta zmenu nemá.
            var a = sp.getAttribute(Attributes.MOVEMENT_SPEED);
            if (a != null && a.getModifier(SWIFT) == null) swift(sp, true);
            if (now % 8 == 0 && sp.isSprinting()) Arcana.burst(sp.level(), 0x9A52FF, sp.getX(), sp.getY() + 0.7, sp.getZ(), 6, 0.2);
        }
    }
}
