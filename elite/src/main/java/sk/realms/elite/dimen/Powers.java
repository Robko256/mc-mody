package sk.realms.elite.dimen;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.motion.Gesture;
import sk.realms.economy.motion.Motion;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.dimen.Dimen.Power;
import sk.realms.elite.dimen.Dimen.Refusal;
import sk.realms.elite.dimen.DimenNetwork.Effect;
import sk.realms.elite.dimen.DimenNetwork.Fx;

/**
 * Vlastné moci Dimenzionistu; nepotrebuje na ne predmet. Všetko dočasné žije len tu, má koniec a pri odpojení, smrti
 * alebo vypnutí zmizne. Bloky sveta sa nikdy nemenia.
 */
public final class Powers {
    public static final ResourceKey<DamageType> RIFT = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(RealmsElite.MODID, "rift"));
    /** Ako dlho sa naťahuje rez a otvára brána; zásah to preruší. */
    static final int CUT_CHARGE = 20, GATE_CHARGE = 40, CRUSH_TICKS = 12, PIN_TICKS = 80;
    static final double CRUSH_RADIUS = 4, BLAST_RADIUS = 5, CAGE_RADIUS = 3, MAX_BOSS = 200;
    private static final Identifier SPACE = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "space");

    private record Charge(Power power, int until) {
    }

    private record Pull(ServerLevel level, Vec3 at, int until) {
    }

    private record Pin(LivingEntity who, int until) {
    }

    /** Klietka: kto bol vnútri pri zatvorení, von sa nedostane, kým trvá. */
    private record Cage(ServerLevel level, Vec3 at, int until, Set<UUID> held) {
    }

    private static final Map<Power, Integer> READY = new EnumMap<>(Power.class);
    private static final Set<LivingEntity> SLOWED = new HashSet<>();
    private static final List<Pin> PINS = new ArrayList<>();
    private static final Set<Integer> BENT = new HashSet<>();
    private static @Nullable Charge charge;
    private static @Nullable Pull pull;
    private static @Nullable Cage cage;
    private static @Nullable Entity grabbed;
    private static int distance, deflect, holding;

    private Powers() {
    }

    static void reset() {
        READY.clear();
        stop();
    }

    /** Ukončí všetko, čo práve beží (smrť, odpojenie, odovzdanie pozície). */
    static void stop() {
        for (LivingEntity e : SLOWED) free(e);
        for (Pin p : PINS) free(p.who);
        SLOWED.clear();
        PINS.clear();
        BENT.clear();
        charge = null;
        pull = null;
        cage = null;
        grabbed = null;
        distance = deflect = holding = 0;
    }

    static List<Integer> waits(MinecraftServer server) {
        List<Integer> out = new ArrayList<>();
        for (Power p : Power.values()) out.add(Math.max(0, READY.getOrDefault(p, 0) - server.getTickCount()));
        return out;
    }

    // ------------------------------------------------------------------ použitie

    public static Refusal select(ServerPlayer sp, int power) {
        if (!DimenService.is(sp)) return Refusal.NOT_YOURS;
        DimenService.dimen(sp.level().getServer()).selected = Power.of(power);
        DimenService.dirty(sp.level().getServer());
        DimenService.hud(sp);
        return Refusal.NONE;
    }

    /** Použije vybranú moc. Zakrádanie ju obráti: výbuch namiesto stlačenia, pribitie namiesto uchopenia, pritiahnutie namiesto výmeny. */
    public static Refusal use(ServerPlayer sp, boolean sneaking) {
        if (!DimenService.is(sp)) return Refusal.NOT_YOURS;
        if (!sp.isAlive() || sp.isSpectator()) return Refusal.BUSY;
        MinecraftServer server = sp.level().getServer();
        int now = server.getTickCount();
        Power p = DimenService.dimen(server).selected;
        if (p == Power.DIRECT && grabbed != null) {
            Motion.play(sp, Gesture.ODTLAC);
            return hurl(sp);
        }
        if (charge != null) return DimenService.refuse(sp, Refusal.BUSY);
        if (READY.getOrDefault(p, 0) > now) return DimenService.refuse(sp, Refusal.COOLDOWN);
        Refusal r = switch (p) {
            case BLINK -> blink(sp, sneaking);
            case DISTANCE -> stretch(sp, now);
            case FOLD -> fold(sp);
            case CUT -> charge(sp, p, CUT_CHARGE);
            case CRUSH -> sneaking ? blast(sp) : crush(sp, now);
            case DIRECT -> direct(sp, sneaking, now);
            case CAGE -> cage(sp, now);
            case GATE -> {
                Refusal c = Gates.check(sp);
                yield c == Refusal.NONE ? charge(sp, p, GATE_CHARGE) : c;
            }
        };
        if (r != Refusal.NONE) return DimenService.refuse(sp, r);
        Motion.play(sp, switch (p) {
            case BLINK, CUT -> Gesture.ROZMACH;
            case DISTANCE -> Gesture.ODTLAC;
            case FOLD -> Gesture.TKAJ;
            case DIRECT -> Gesture.PRITIAHNI;
            case CAGE -> Gesture.ZDVIH;
            case GATE -> Gesture.OTVOR;
            case CRUSH -> sneaking ? Gesture.ODTLAC : Gesture.ZOVRI;
        });
        if (p != Power.CUT && p != Power.GATE && !(p == Power.DIRECT && grabbed != null)) rest(sp, p);
        return r;
    }

    private static void rest(ServerPlayer sp, Power p) {
        MinecraftServer server = sp.level().getServer();
        if (!sp.getAbilities().instabuild) READY.put(p, server.getTickCount() + p.wait * 20);
        DimenService.dimen(server).used |= 1 << p.ordinal();
        DimenService.dirty(server);
        DimenService.hud(sp);
    }

    private static Refusal charge(ServerPlayer sp, Power p, int ticks) {
        charge = new Charge(p, sp.level().getServer().getTickCount() + ticks);
        fx(sp, Fx.on(Effect.CHARGE, sp, sp.position(), ticks));
        sound(sp, SoundEvents.BEACON_POWER_SELECT, 0.8F, p == Power.CUT ? 1.9F : 0.8F);
        return Refusal.NONE;
    }

    /** Zásah preruší naťahovanie rezu aj otváranie brány. */
    static void struck(ServerPlayer sp) {
        if (charge == null || !DimenService.is(sp)) return;
        charge = null;
        fx(sp, Fx.on(Effect.STOP, sp, sp.position(), 1));
        DimenService.say(sp, "broken");
        sound(sp, SoundEvents.GLASS_BREAK, 0.8F, 0.7F);
    }

    // ------------------------------------------------------------------ mierenie

    /** Koho sa moc smie dotknúť. */
    static boolean valid(ServerPlayer sp, @Nullable Entity e) {
        if (!(e instanceof LivingEntity l) || l == sp || !l.isAlive() || l instanceof ArmorStand || DimenService.untouchable(l)) return false;
        return !(l instanceof Player p) || !p.isCreative() && !p.isSpectator() && sp.canHarmPlayer(p);
    }

    private static BlockHitResult wall(ServerPlayer sp, double reach) {
        Vec3 eye = sp.getEyePosition();
        return sp.level().clip(new ClipContext(eye, eye.add(sp.getViewVector(1).scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
    }

    private static @Nullable Entity aimed(ServerPlayer sp, double reach, java.util.function.Predicate<Entity> test) {
        Vec3 eye = sp.getEyePosition(), end = wall(sp, reach).getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(sp.level(), sp, eye, end, new AABB(eye, end).inflate(1), test, 0.35F);
        return hit == null ? null : hit.getEntity();
    }

    private static boolean sees(ServerPlayer sp, Entity e) {
        return sp.level().clip(new ClipContext(sp.getEyePosition(), e.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp)).getType() == HitResult.Type.MISS;
    }

    private static boolean fits(ServerLevel level, Entity e, Vec3 at) { return level.isInWorldBounds(BlockPos.containing(at)) && level.noCollision(e, e.getDimensions(e.getPose()).makeBoundingBox(at)); }

    private static boolean anchored(ServerLevel level, Vec3 at) { return DimenService.anchored(level, at.x, at.y, at.z); }

    static boolean caged(Entity e) { return cage != null && cage.held.contains(e.getUUID()); }

    // ------------------------------------------------------------------ moci

    private static Refusal blink(ServerPlayer sp, boolean sneaking) {
        ServerLevel level = sp.level();
        Vec3 from = sp.position();
        if (anchored(level, from)) return Refusal.ANCHOR;
        // Spojenca vytiahne z boja aj vtedy, keď mu ublížiť nesmie.
        Entity target = aimed(sp, Power.BLINK.reach, e -> e instanceof LivingEntity l && l.isAlive() && !(l instanceof ArmorStand) && !e.isSpectator() && !e.isPassenger());
        if (target instanceof LivingEntity l && l.getMaxHealth() <= MAX_BOSS && !DimenService.untouchable(l) && (valid(sp, l) || sneaking && l instanceof Player)) {
            if (anchored(level, l.position())) return Refusal.ANCHOR;
            Vec3 there = l.position();
            if (sneaking) {
                Vec3 beside = from.add(Vec3.directionFromRotation(0, sp.getYRot()).scale(1.4));
                if (!fits(level, l, beside)) beside = from;
                l.teleportTo(beside.x, beside.y, beside.z);
                fx(sp, Fx.path(Effect.BLINK, sp, there, beside, 16));
            } else {
                if (!fits(level, sp, there) || !fits(level, l, from)) return Refusal.NO_ROOM;
                l.teleportTo(from.x, from.y, from.z);
                sp.teleportTo(there.x, there.y, there.z);
                fx(sp, Fx.path(Effect.BLINK, sp, from, there, 16));
                fx(sp, Fx.path(Effect.BLINK, sp, there, from, 16));
            }
            l.resetFallDistance();
            sp.resetFallDistance();
            sound(sp, SoundEvents.PLAYER_TELEPORT, 1, 0.8F);
            return Refusal.NONE;
        }
        BlockHitResult hit = wall(sp, Power.BLINK.reach);
        Vec3 look = sp.getViewVector(1), end = hit.getLocation();
        for (double back = hit.getType() == HitResult.Type.MISS ? 0 : 0.4; back < 3; back += 0.4) {
            for (double up : new double[]{-0.9, 0, 0.6, 1.05, -1.6}) {
                Vec3 at = end.subtract(look.scale(back)).add(0, up, 0);
                if (at.distanceToSqr(from) < 4 || !fits(level, sp, at)) continue;
                if (anchored(level, at)) return Refusal.ANCHOR;
                sp.stopRiding();
                sp.teleportTo(at.x, at.y, at.z);
                sp.resetFallDistance();
                fx(sp, Fx.path(Effect.BLINK, sp, from, at, 16));
                sound(sp, SoundEvents.PLAYER_TELEPORT, 0.9F, 1.3F);
                return Refusal.NONE;
            }
        }
        return Refusal.NO_ROOM;
    }

    private static Refusal stretch(ServerPlayer sp, int now) {
        distance = now + Power.DISTANCE.lasts * 20;
        fx(sp, Fx.on(Effect.FIELD, sp, sp.position(), Power.DISTANCE.lasts * 20));
        sound(sp, SoundEvents.BEACON_ACTIVATE, 1, 0.6F);
        return Refusal.NONE;
    }

    private static Refusal fold(ServerPlayer sp) {
        BlockHitResult hit = wall(sp, Power.FOLD.reach);
        if (hit.getType() == HitResult.Type.MISS) return Refusal.NO_TARGET;
        return Gates.fold(sp, hit.getBlockPos().relative(hit.getDirection()), Power.FOLD.lasts * 20);
    }

    private static void cut(ServerPlayer sp) {
        ServerLevel level = sp.level();
        Vec3 look = sp.getViewVector(1), eye = sp.getEyePosition();
        fx(sp, Fx.path(Effect.CUT, sp, eye, look, 14));
        sound(sp, SoundEvents.TRIDENT_RIPTIDE_3.value(), 1, 1.5F);
        int hit = 0;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(Power.CUT.reach), x -> valid(sp, x))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            if (to.length() > Power.CUT.reach || to.normalize().dot(look) < 0.62 || !sees(sp, e)) continue;
            if (e.hurtServer(level, level.damageSources().source(RIFT, sp), 9)) hit++;
            e.knockback(0.5, -look.x, -look.z);
        }
        // Rez pretne aj vlastnú klietku, ak ňou prechádza.
        if (cage != null && cage.level == level && cage.at.distanceTo(eye) < Power.CUT.reach && cage.at.subtract(eye).normalize().dot(look) > 0.62) shatter();
        DimenService.say(sp, hit == 0 ? "cut.missed" : "cut.hit", hit);
    }

    private static Refusal crush(ServerPlayer sp, int now) {
        Entity e = aimed(sp, Power.CRUSH.reach, x -> valid(sp, x));
        BlockHitResult hit = wall(sp, Power.CRUSH.reach);
        if (e == null && hit.getType() == HitResult.Type.MISS) return Refusal.NO_TARGET;
        Vec3 at = e != null ? e.getBoundingBox().getCenter() : hit.getLocation().add(0, 1, 0);
        pull = new Pull(sp.level(), at, now + CRUSH_TICKS);
        fx(sp, Fx.at(Effect.CRUSH, at, CRUSH_TICKS + 8));
        sound(sp, SoundEvents.WARDEN_SONIC_CHARGE, 0.8F, 1.6F);
        return Refusal.NONE;
    }

    private static Refusal blast(ServerPlayer sp) {
        ServerLevel level = sp.level();
        fx(sp, Fx.at(Effect.BLAST, sp.position().add(0, 0.9, 0), 14));
        sound(sp, SoundEvents.WARDEN_SONIC_BOOM, 0.7F, 1.4F);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(BLAST_RADIUS), x -> valid(sp, x) && x.distanceTo(sp) <= BLAST_RADIUS)) {
            e.hurtServer(level, level.damageSources().source(RIFT, sp), 3);
            Vec3 out = e.position().subtract(sp.position()).multiply(1, 0, 1);
            fling(e, (out.lengthSqr() < 0.01 ? sp.getViewVector(1).multiply(1, 0, 1) : out).normalize().scale(1.35).add(0, 0.45, 0));
        }
        for (Projectile a : level.getEntitiesOfClass(Projectile.class, sp.getBoundingBox().inflate(BLAST_RADIUS), a -> a.getOwner() != sp)) fling(a, a.getDeltaMovement().scale(-0.8));
        return Refusal.NONE;
    }

    private static Refusal direct(ServerPlayer sp, boolean sneaking, int now) {
        Entity e = aimed(sp, Power.DIRECT.reach, x -> valid(sp, x) || !sneaking && x instanceof ItemEntity);
        if (e instanceof LivingEntity l && l.getMaxHealth() > MAX_BOSS) return Refusal.NO_TARGET;
        if (e != null && sneaking) {
            LivingEntity l = (LivingEntity) e;
            PINS.add(new Pin(l, now + PIN_TICKS));
            slow(l, 1);
            fx(sp, Fx.on(Effect.PIN, l, l.position(), PIN_TICKS));
            sound(sp, SoundEvents.CHAIN_PLACE, 1, 0.5F);
        } else if (e != null) {
            grabbed = e;
            holding = now + Power.DIRECT.lasts * 20;
            fx(sp, Fx.on(Effect.HOLD, e, e.position(), Power.DIRECT.lasts * 20));
            sound(sp, SoundEvents.EVOKER_CAST_SPELL, 0.7F, 1.6F);
            DimenService.say(sp, "direct.held");
        } else {
            if (sneaking) return Refusal.NO_TARGET;
            deflect = now + Power.DIRECT.lasts * 20;
            BENT.clear();
            fx(sp, Fx.on(Effect.DEFLECT, sp, sp.position(), Power.DIRECT.lasts * 20));
            sound(sp, SoundEvents.EVOKER_PREPARE_WOLOLO, 0.7F, 1.6F);
            DimenService.say(sp, "direct.arrows");
        }
        return Refusal.NONE;
    }

    private static Refusal hurl(ServerPlayer sp) {
        Entity e = grabbed;
        grabbed = null;
        rest(sp, Power.DIRECT);
        if (e == null || !e.isAlive()) return Refusal.NONE;
        fx(sp, Fx.on(Effect.STOP, e, e.position(), 1));
        fling(e, sp.getViewVector(1).scale(e instanceof ItemEntity ? 1.2 : 1.9).add(0, 0.15, 0));
        sound(sp, SoundEvents.WIND_CHARGE_BURST.value(), 0.9F, 0.8F);
        return Refusal.NONE;
    }

    private static Refusal cage(ServerPlayer sp, int now) {
        Entity e = aimed(sp, Power.CAGE.reach, x -> valid(sp, x));
        if (e == null) return Refusal.NO_TARGET;
        ServerLevel level = sp.level();
        Vec3 at = e.position().add(0, CAGE_RADIUS - 0.6, 0);
        Set<UUID> held = new HashSet<>();
        for (LivingEntity l : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(CAGE_RADIUS), x -> valid(sp, x) && x.getMaxHealth() <= MAX_BOSS)) held.add(l.getUUID());
        if (held.isEmpty()) return Refusal.NO_TARGET;
        cage = new Cage(level, at, now + Power.CAGE.lasts * 20, held);
        fx(sp, Fx.at(Effect.CAGE, at, Power.CAGE.lasts * 20));
        sound(sp, SoundEvents.IRON_DOOR_CLOSE, 1, 0.5F);
        DimenService.say(sp, "cage.shut", held.size());
        return Refusal.NONE;
    }

    private static void shatter() {
        if (cage == null) return;
        DimenNetwork.around(cage.level, cage.at, Fx.at(Effect.STOP, cage.at, 1));
        cage.level.playSound(null, cage.at.x, cage.at.y, cage.at.z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1, 0.6F);
        cage = null;
    }

    // ------------------------------------------------------------------ chod

    static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        PINS.removeIf(p -> {
            boolean over = now >= p.until || !p.who.isAlive();
            if (over) free(p.who);
            else if (!p.who.onGround()) p.who.setDeltaMovement(0, Math.min(0, p.who.getDeltaMovement().y), 0);
            return over;
        });
        ServerPlayer sp = DimenService.player(server);
        if (sp == null) return;
        if (charge != null && now >= charge.until) {
            Power p = charge.power;
            charge = null;
            if (p == Power.CUT) cut(sp);
            Refusal r = p == Power.GATE ? Gates.build(sp) : Refusal.NONE;
            if (r == Refusal.NONE) rest(sp, p);
            else DimenService.refuse(sp, r);
        }
        if (pull != null) pull(sp, now);
        if (cage != null) guard(now);
        if (grabbed != null) carry(sp, now);
        if (deflect > now) bend(sp);
        if (distance > now) widen(sp);
        else if (!SLOWED.isEmpty()) {
            SLOWED.forEach(Powers::release);
            SLOWED.clear();
        }
    }

    private static void pull(ServerPlayer sp, int now) {
        Pull p = pull;
        boolean end = now >= p.until;
        for (Entity e : p.level.getEntities(sp, new AABB(p.at, p.at).inflate(CRUSH_RADIUS), x -> valid(sp, x) || x instanceof ItemEntity)) {
            Vec3 to = p.at.subtract(e.getBoundingBox().getCenter());
            if (to.length() > CRUSH_RADIUS) continue;
            if (end && e instanceof LivingEntity l) l.hurtServer(p.level, p.level.damageSources().source(RIFT, sp), 6);
            else fling(e, to.scale(0.32));
        }
        if (end) {
            p.level.playSound(null, p.at.x, p.at.y, p.at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.6F, 1.7F);
            pull = null;
        }
    }

    private static void guard(int now) {
        Cage c = cage;
        if (now >= c.until) {
            shatter();
            return;
        }
        for (Iterator<UUID> it = c.held.iterator(); it.hasNext(); ) {
            Entity e = c.level.getEntity(it.next());
            if (e == null || !e.isAlive()) {
                if (e != null) it.remove();
                continue;
            }
            Vec3 at = e.position();
            double m = CAGE_RADIUS - 0.45, x = Math.clamp(at.x, c.at.x - m, c.at.x + m), z = Math.clamp(at.z, c.at.z - m, c.at.z + m), y = Math.clamp(at.y, c.at.y - CAGE_RADIUS, c.at.y + CAGE_RADIUS - e.getBbHeight());
            if (at.distanceToSqr(x, y, z) < 0.0001) continue;
            // Zámok je pevný, ale nikoho nezatlačí do steny.
            Vec3 back = fits(c.level, e, new Vec3(x, y, z)) ? new Vec3(x, y, z) : new Vec3(c.at.x, c.at.y - CAGE_RADIUS + 0.6, c.at.z);
            e.teleportTo(back.x, back.y, back.z);
            e.setDeltaMovement(Vec3.ZERO);
        }
        if (c.held.isEmpty()) shatter();
    }

    private static void carry(ServerPlayer sp, int now) {
        Entity e = grabbed;
        if (!e.isAlive() || e.level() != sp.level() || e.distanceTo(sp) > Power.DIRECT.reach + 6) {
            grabbed = null;
            rest(sp, Power.DIRECT);
            return;
        }
        if (now >= holding) {
            grabbed = null;
            rest(sp, Power.DIRECT);
            fx(sp, Fx.on(Effect.STOP, e, e.position(), 1));
            return;
        }
        Vec3 want = sp.getEyePosition().add(sp.getViewVector(1).scale(4.5)).subtract(0, e.getBbHeight() / 2, 0), v = want.subtract(e.position()).scale(0.35);
        fling(e, v.length() > 1.2 ? v.normalize().scale(1.2) : v);
        e.resetFallDistance();
    }

    private static void bend(ServerPlayer sp) {
        for (Projectile a : sp.level().getEntitiesOfClass(Projectile.class, sp.getBoundingBox().inflate(7), a -> a.getOwner() != sp && !BENT.contains(a.getId()))) {
            Vec3 v = a.getDeltaMovement();
            if (v.lengthSqr() < 0.04 || v.dot(sp.getEyePosition().subtract(a.position())) < 0) continue;
            BENT.add(a.getId());
            a.setOwner(sp);
            fling(a, sp.getViewVector(1).scale(Math.max(1.2, v.length())));
            sound(sp, SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.4F);
        }
    }

    /** Priestor pred ním sa natiahne: kto ide k nemu, takmer sa nehýbe, strely padnú. */
    private static void widen(ServerPlayer sp) {
        Vec3 look = Vec3.directionFromRotation(0, sp.getYRot());
        Set<LivingEntity> now = new HashSet<>();
        for (Entity e : sp.level().getEntities(sp, sp.getBoundingBox().inflate(Power.DISTANCE.reach), x -> valid(sp, x) || x instanceof Projectile p && p.getOwner() != sp)) {
            Vec3 to = e.position().subtract(sp.position()).multiply(1, 0, 1);
            if (to.length() > Power.DISTANCE.reach || to.normalize().dot(look) < 0.35) continue;
            if (e instanceof Projectile) {
                Vec3 v = e.getDeltaMovement();
                if (v.dot(to) < 0) fling(e, v.multiply(0.55, 0.8, 0.55).add(0, -0.06, 0));
            } else if (e instanceof LivingEntity l) {
                now.add(l);
                if (SLOWED.add(l)) slow(l, 0.88);
            }
        }
        SLOWED.removeIf(l -> {
            if (now.contains(l) && l.isAlive()) return false;
            release(l);
            return true;
        });
    }

    // ------------------------------------------------------------------ pomôcky

    private static void slow(LivingEntity e, double by) {
        modify(e, Attributes.MOVEMENT_SPEED, -by);
        modify(e, Attributes.FLYING_SPEED, -by);
        modify(e, Attributes.JUMP_STRENGTH, -by);
    }

    private static void free(LivingEntity e) { slow(e, 0); }

    /** Koniec oddialenia; pribitého nepustí. */
    private static void release(LivingEntity e) { if (PINS.stream().noneMatch(p -> p.who == e)) free(e); }

    private static void modify(LivingEntity e, Holder<Attribute> attribute, double amount) {
        AttributeInstance a = e.getAttribute(attribute);
        if (a == null) return;
        a.removeModifier(SPACE);
        if (amount != 0) a.addOrUpdateTransientModifier(new AttributeModifier(SPACE, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    private static void fling(Entity e, Vec3 v) {
        e.setDeltaMovement(v);
        e.hurtMarked = true;
        e.needsSync = true;
    }

    private static void fx(ServerPlayer sp, Fx fx) { DimenNetwork.around(sp.level(), sp.position(), fx); }

    private static void sound(ServerPlayer sp, SoundEvent s, float volume, float pitch) { sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), s, SoundSource.PLAYERS, volume, pitch); }
}
