package sk.realms.elite.phantom;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.motion.Gesture;
import sk.realms.economy.motion.Motion;
import sk.realms.economy.people.Person;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.phantom.Phantom.Face;
import sk.realms.elite.phantom.Phantom.Power;
import sk.realms.elite.phantom.Phantom.Refusal;
import sk.realms.elite.phantom.PhantomNetwork.Effect;
import sk.realms.elite.phantom.PhantomNetwork.Fx;

/**
 * Klamy Prízraka. Menia len to, čo je vidieť, a čo si o tom myslia príšery; bloky, zdravie ani veci sa nehýbu.
 * Všetko dočasné žije len tu a pri odpojení, smrti alebo vypnutí zmizne.
 */
public final class Guile {
    private static final int TOMORROW = -1;
    /** Príšery s väčším zdravím falošná armáda nevystraší. */
    private static final double BRAVE = 100;
    private static final double SCARE = 14, LURE = 24, CROWD = 48;

    private static final Map<Power, Integer> READY = new EnumMap<>(Power.class);
    private static final List<Figment> DECOYS = new ArrayList<>();
    private static final Map<UUID, Integer> SCARED = new HashMap<>();
    private static final Set<UUID> LEARNED = new HashSet<>();
    private static @Nullable Figment body;
    private static @Nullable FalseArmy army;
    private static @Nullable FalseWall wall;
    private static int hiddenUntil;
    /** Prízrak sa od toho, koho hrá, už vzdialil; odvtedy ho stretnutie prezradí. */
    private static boolean away;

    private Guile() {
    }

    static void reset() {
        READY.clear();
        stop();
    }

    /** Ukončí všetky preludy; tvár ostáva. */
    static void stop() {
        for (Figment f : List.copyOf(DECOYS)) f.vanish();
        DECOYS.clear();
        if (body != null) body.vanish();
        if (army != null) army.disband();
        if (wall != null) wall.fall();
        body = null;
        army = null;
        wall = null;
        SCARED.clear();
        LEARNED.clear();
        hiddenUntil = 0;
    }

    static boolean hidden() { return hiddenUntil > 0; }

    static List<Integer> waits(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        List<Integer> out = new ArrayList<>();
        for (Power p : Power.values()) out.add(!sp.getAbilities().instabuild && PhantomService.phantom(server).spent(p, EconomyService.day(server)) ? TOMORROW : Math.max(0, READY.getOrDefault(p, 0) - server.getTickCount()));
        return out;
    }

    /** Koľko tikov ešte klam trvá. */
    static List<Integer> lasts(MinecraftServer server) {
        int now = server.getTickCount();
        int[] until = new int[Power.values().length];
        DECOYS.stream().filter(f -> !f.isRemoved()).findAny().ifPresent(f -> until[Power.DECOYS.ordinal()] = f.until);
        if (wall != null && !wall.isRemoved()) until[Power.WALL.ordinal()] = wall.until;
        if (army != null && !army.isRemoved()) until[Power.ARMY.ordinal()] = army.until;
        until[Power.DEATH.ordinal()] = hiddenUntil;
        List<Integer> out = new ArrayList<>();
        for (int u : until) out.add(Math.max(0, u - now));
        return out;
    }

    // ------------------------------------------------------------------ použitie

    public static Refusal select(ServerPlayer sp, int power) {
        if (!PhantomService.is(sp)) return Refusal.NOT_YOURS;
        PhantomService.phantom(sp.level().getServer()).selected = Power.of(power);
        PhantomService.dirty(sp.level().getServer());
        PhantomService.hud(sp);
        return Refusal.NONE;
    }

    /** Použije vybraný klam. Zakrádanie ho obráti: ďalšia tvár, dvojníci stoja na mieste, stena a armáda sa rozplynú. */
    public static Refusal use(ServerPlayer sp, boolean sneaking) {
        if (!PhantomService.is(sp)) return Refusal.NOT_YOURS;
        if (!sp.isAlive() || sp.isSpectator()) return Refusal.BUSY;
        MinecraftServer server = sp.level().getServer();
        Phantom ph = PhantomService.phantom(server);
        Power p = ph.selected;
        if (sneaking && p == Power.WALL && wall != null && !wall.isRemoved()) {
            wall.fall();
            return ended(sp);
        }
        if (sneaking && p == Power.ARMY && army != null && !army.isRemoved()) {
            army.disband();
            return ended(sp);
        }
        if (p == Power.FACE && !sneaking && ph.worn != 0) return unmask(sp, false);
        boolean free = sp.getAbilities().instabuild;
        if (!free && ph.spent(p, EconomyService.day(server))) return PhantomService.refuse(sp, Refusal.TOMORROW);
        if (READY.getOrDefault(p, 0) > server.getTickCount()) return PhantomService.refuse(sp, Refusal.COOLDOWN);
        Refusal r = switch (p) {
            case FACE -> wear(sp, sneaking ? ph.next() : ph.face(ph.chosen));
            case STEAL -> steal(sp);
            case DECOYS -> decoys(sp, sneaking);
            case WALL -> wall(sp);
            case ARMY -> army(sp);
            case DEATH -> death(sp);
        };
        if (r != Refusal.NONE) return PhantomService.refuse(sp, r);
        // Pri predstieranej smrti sa telo nesmie pohnúť.
        if (p != Power.DEATH) Motion.play(sp, switch (p) {
            case STEAL -> Gesture.PRITIAHNI;
            case DECOYS -> Gesture.OTVOR;
            case WALL -> Gesture.ZDVIH;
            case ARMY -> Gesture.POVEL;
            default -> Gesture.TVAR;
        });
        if (!free) {
            if (p.daily()) ph.spend(p, EconomyService.day(server));
            else READY.put(p, server.getTickCount() + p.wait * 20);
        }
        ph.used |= 1 << p.ordinal();
        PhantomService.dirty(server);
        PhantomService.hud(sp);
        return r;
    }

    private static Refusal ended(ServerPlayer sp) {
        PhantomService.hud(sp);
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ tvár

    static Refusal wear(ServerPlayer sp, @Nullable Face f) {
        if (f == null) return Refusal.NO_FACE;
        MinecraftServer server = sp.level().getServer();
        Phantom ph = PhantomService.phantom(server);
        ph.worn = ph.chosen = f.id;
        away = false;
        PhantomService.dirty(server);
        fx(sp, Fx.on(Effect.DON, sp, 30));
        sound(sp, SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.7F, 0.8F);
        PhantomService.show(sp);
        PhantomService.say(sp, "worn", Folk.name(f.name));
        return Refusal.NONE;
    }

    /** Nasadenie z okna: platí to isté čakanie ako pri moci. */
    static Refusal ready(ServerPlayer sp, Face f) {
        MinecraftServer server = sp.level().getServer();
        if (READY.getOrDefault(Power.FACE, 0) > server.getTickCount()) return Refusal.COOLDOWN;
        PhantomService.phantom(server).used |= 1 << Power.FACE.ordinal();
        return wear(sp, f);
    }

    /** Zloží tvár. {@code torn} = strhol ju zásah alebo stretnutie s pravým, vtedy treba počkať ({@link Phantom#torn}). */
    static Refusal unmask(ServerPlayer sp, boolean torn) {
        MinecraftServer server = sp.level().getServer();
        Phantom ph = PhantomService.phantom(server);
        Face had = ph.worn();
        if (had == null) return Refusal.NO_FACE;
        ph.worn = 0;
        READY.put(Power.FACE, server.getTickCount() + (sp.getAbilities().instabuild ? 0 : (torn ? ph.torn() : Power.FACE.wait) * 20));
        PhantomService.dirty(server);
        fx(sp, Fx.on(Effect.DROP, sp, 30));
        sound(sp, torn ? SoundEvents.GLASS_BREAK : SoundEvents.ILLUSIONER_MIRROR_MOVE, 0.7F, torn ? 0.8F : 1.2F);
        PhantomService.show(sp);
        PhantomService.hud(sp);
        if (torn) sk.realms.elite.api.EliteApi.torn(server, had.name);
        return Refusal.NONE;
    }

    private static Refusal steal(ServerPlayer sp) {
        Vec3 eye = sp.getEyePosition(), end = eye.add(sp.getViewVector(1).scale(Power.STEAL.reach));
        end = sp.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp)).getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(sp.level(), sp, eye, end, new AABB(eye, end).inflate(1), e -> e instanceof LivingEntity && e.isAlive() && e != sp && !e.isSpectator(), 0.35F);
        if (hit == null) return Refusal.NO_TARGET;
        return steal(sp, hit.getEntity());
    }

    static Refusal steal(ServerPlayer sp, Entity of) {
        Refusal r = copy(sp.level().getServer(), of);
        return r != Refusal.NONE ? r : wear(sp, PhantomService.phantom(sp.level().getServer()).face(PhantomService.phantom(sp.level().getServer()).chosen));
    }

    /** Uloží podobu človeka do siene zrkadiel a vyberie ju. */
    static Refusal copy(MinecraftServer server, Entity of) {
        if (of instanceof Player) return Refusal.PLAYER;
        int look, stage;
        String garb;
        if (of instanceof Person p) {
            look = p.look();
            stage = p.stage();
            garb = p.garb();
        } else if (of instanceof Villager v) {
            look = Person.lookOf(v.getUUID());
            stage = v.isBaby() ? 0 : 1;
            // Obyčajný dedinčan nie je človek REALMS, jeho tvár sa kreslí jeho vlastným modelom.
            garb = Phantom.VILLAGER + v.getVillagerData().profession().unwrapKey().map(k -> k.identifier().toString()).orElse("minecraft:none") + "|" + v.getVillagerData().type().unwrapKey().map(k -> k.identifier().toString()).orElse("minecraft:plains");
        } else return Refusal.NO_TARGET;
        if (stage == 0) return Refusal.CHILD;
        UUID person = Folk.of(of);
        Folk.Person known = person == null ? null : Folk.find(server, person);
        String name = of.getCustomName() != null ? of.getCustomName().getString() : known != null ? known.name() : "#" + of.getType().getDescriptionId();
        Face f = PhantomService.phantom(server).steal(of.getUUID().toString(), (person == null ? of.getUUID() : person).toString(), name, look, stage, garb);
        if (f == null) return Refusal.FULL;
        PhantomService.dirty(server);
        return Refusal.NONE;
    }

    /** Stojí tu ten pravý? Dva rovnaké ľudia vedľa seba klam prezradia. */
    private static void meet(ServerPlayer sp) {
        Face f = PhantomService.phantom(sp.level().getServer()).worn();
        if (f == null || !f.stolen()) return;
        Entity real = sp.level().getEntity(UUID.fromString(f.real));
        double far = real == null ? Double.MAX_VALUE : real.distanceToSqr(sp);
        if (far > 20 * 20) away = true;
        else if (away && far < 8 * 8 && sees(real, sp.getEyePosition())) {
            PhantomService.say(sp, "met", Folk.name(f.name));
            unmask(sp, true);
        }
    }

    // ------------------------------------------------------------------ preludy

    private static Refusal decoys(ServerPlayer sp, boolean still) {
        for (Figment f : List.copyOf(DECOYS)) f.vanish();
        DECOYS.clear();
        ServerLevel level = sp.level();
        for (int i = 0; i < 3; i++) {
            double a = Math.toRadians(sp.getYRot() + 90 * (i + 1));
            Vec3 to = sp.position().add(-Math.sin(a) * 1.3, 0, Math.cos(a) * 1.3);
            Figment f = new Figment(PhantomContent.FIGMENT.get(), level);
            if (!level.noCollision(f, f.getDimensions(f.getPose()).makeBoundingBox(to))) to = sp.position();
            f.snapTo(to.x, to.y, to.z, still ? sp.getYRot() : sp.getYRot() + 90 * (i + 1), 0);
            f.of(sp, still ? Figment.STAND : Figment.RUN);
            f.until = level.getServer().getTickCount() + Power.DECOYS.lasts * 20;
            level.addFreshEntity(f);
            DECOYS.add(f);
            fx(sp, Fx.at(Effect.PUFF, to, 20));
        }
        lure(sp);
        sound(sp, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 0.9F, 1);
        return Refusal.NONE;
    }

    /** Kto šiel po Prízrakovi, vyberie si namiesto neho najbližšieho dvojníka. */
    private static void lure(ServerPlayer sp) {
        DECOYS.removeIf(Entity::isRemoved);
        if (DECOYS.isEmpty()) return;
        for (Mob m : hunters(sp, LURE)) {
            Figment best = null;
            for (Figment f : DECOYS) if (best == null || f.distanceToSqr(m) < best.distanceToSqr(m)) best = f;
            m.setTarget(best);
            PhantomService.phantom(sp.level().getServer()).fooled++;
        }
    }

    private static List<Mob> hunters(ServerPlayer sp, double r) { return sp.level().getEntitiesOfClass(Mob.class, sp.getBoundingBox().inflate(r), m -> m.getTarget() == sp); }

    private static Refusal wall(ServerPlayer sp) {
        ServerLevel level = sp.level();
        Vec3 eye = sp.getEyePosition(), look = sp.getViewVector(1).multiply(1, 0, 1);
        if (look.lengthSqr() < 1e-4) return Refusal.NO_TARGET;
        look = look.normalize();
        HitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(5)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
        double far = hit.getType() == HitResult.Type.MISS ? 4 : Math.max(1.5, hit.getLocation().distanceTo(eye) - 0.6);
        BlockPos at = FalseWall.ground(level, BlockPos.containing(sp.position().add(look.scale(far)).add(0, 0.1, 0)));
        // Priechod pred hráčom má prednosť, aby stena splynula s múrom okolo neho.
        for (int d = 1; d <= Power.WALL.reach - 2; d++) {
            BlockPos p = sp.blockPosition().relative(sp.getDirection(), d);
            if (level.getBlockState(p).isSolidRender()) break;
            if (!FalseWall.framed(level, p, FalseWall.alongX(sp.getDirection()))) continue;
            at = FalseWall.ground(level, p);
            break;
        }
        FalseWall w = new FalseWall(PhantomContent.WALL.get(), level);
        if (w.fill(sp, at, FalseWall.alongX(sp.getDirection())) == 0) return Refusal.NO_ROOM;
        if (wall != null) wall.fall();
        w.until = level.getServer().getTickCount() + Power.WALL.lasts * 20;
        level.addFreshEntity(w);
        wall = w;
        for (Mob m : hunters(sp, CROWD)) if (blocked(m, sp)) forget(m);
        sound(sp, SoundEvents.ILLUSIONER_CAST_SPELL, 0.8F, 0.7F);
        return Refusal.NONE;
    }

    private static boolean blocked(Mob m, LivingEntity to) { return wall != null && !wall.isRemoved() && wall.level() == m.level() && wall.between(m.getEyePosition(), to.getEyePosition()); }

    private static Refusal army(ServerPlayer sp) {
        ServerLevel level = sp.level();
        if (army != null) army.disband();
        LEARNED.clear();
        FalseArmy a = new FalseArmy(PhantomContent.ARMY.get(), level);
        a.snapTo(sp.getX(), sp.getY(), sp.getZ(), 0, 0);
        a.of(sp);
        a.until = level.getServer().getTickCount() + Power.ARMY.lasts * 20;
        level.addFreshEntity(a);
        army = a;
        fx(sp, Fx.at(Effect.FOG, sp.position(), 50));
        sound(sp, SoundEvents.RAID_HORN.value(), 20, 0.8F);
        return Refusal.NONE;
    }

    /** Kto armáde uverí, prestane útočiť a ustúpi. */
    static void scare(ServerLevel level, ServerPlayer owner, FalseArmy a) {
        double t = Math.toRadians(a.facing()), ahead = Math.min(a.age(0), FalseArmy.MARCH) * 0.09;
        Vec3 mid = a.position().add(-Math.sin(t) * ahead, 0, Math.cos(t) * ahead);
        int now = level.getServer().getTickCount();
        for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(mid, mid).inflate(SCARE, 8, SCARE), m -> m instanceof Enemy && m.getMaxHealth() <= BRAVE && !LEARNED.contains(m.getUUID()))) {
            if (SCARED.put(m.getUUID(), now + 60) == null) PhantomService.fooled(level.getServer());
            forget(m);
            Vec3 off = m.position().subtract(mid).multiply(1, 0, 1);
            Vec3 to = m.position().add((off.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : off.normalize()).scale(10));
            m.getNavigation().moveTo(to.x, to.y, to.z, 1.3);
        }
    }

    static void learned(Entity who) {
        LEARNED.add(who.getUUID());
        SCARED.remove(who.getUUID());
    }

    private static Refusal death(ServerPlayer sp) {
        ServerLevel level = sp.level();
        if (body != null) body.vanish();
        Figment f = new Figment(PhantomContent.FIGMENT.get(), level);
        f.snapTo(sp.getX(), sp.getY(), sp.getZ(), sp.getYRot(), 0);
        f.of(sp, Figment.BODY);
        f.until = level.getServer().getTickCount() + Power.DEATH.lasts * 20;
        level.addFreshEntity(f);
        body = f;
        hiddenUntil = f.until;
        for (Mob m : hunters(sp, CROWD)) {
            forget(m);
            PhantomService.fooled(level.getServer());
        }
        PhantomService.show(sp);
        sound(sp, SoundEvents.PLAYER_DEATH, 1, 1);
        return Refusal.NONE;
    }

    /** Útok neviditeľného prezradí. */
    static void reveal(ServerPlayer sp) {
        if (hiddenUntil == 0) return;
        hiddenUntil = 0;
        fx(sp, Fx.at(Effect.PUFF, sp.position(), 24));
        PhantomService.show(sp);
        PhantomService.hud(sp);
    }

    private static void forget(Mob m) {
        m.setTarget(null);
        m.getNavigation().stop();
        m.setLastHurtByMob(null);
    }

    // ------------------------------------------------------------------ beh

    static void tick(MinecraftServer server) {
        ServerPlayer sp = PhantomService.player(server);
        if (sp == null) return;
        int now = server.getTickCount();
        if (hiddenUntil > 0 && now >= hiddenUntil) reveal(sp);
        if (now % 10 == 0) meet(sp);
        if (now % 20 == 0) {
            lure(sp);
            SCARED.values().removeIf(t -> t < now);
        }
    }

    /** Smie si táto príšera Prízraka všimnúť? */
    static boolean unseen(Mob m, ServerPlayer sp) {
        return hidden() || SCARED.getOrDefault(m.getUUID(), 0) > sp.level().getServer().getTickCount() || blocked(m, sp);
    }

    private static boolean sees(Entity a, Vec3 to) {
        return a.level().clip(new ClipContext(a.getEyePosition(), to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, a)).getType() == HitResult.Type.MISS;
    }

    private static void fx(ServerPlayer sp, Fx fx) { PhantomNetwork.around(sp.level(), sp.position(), fx); }

    private static void sound(ServerPlayer sp, SoundEvent s, float volume, float pitch) { sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), s, SoundSource.PLAYERS, volume, pitch); }

    static void whisper(ServerLevel level, Vec3 at) { level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.25F, 0.6F); }
}
