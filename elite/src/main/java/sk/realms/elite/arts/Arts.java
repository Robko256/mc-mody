package sk.realms.elite.arts;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.motion.Motion;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.architect.ArchitectService;
import sk.realms.elite.arts.ArtsNetwork.Fx;
import sk.realms.elite.arts.ArtsNetwork.Show;
import sk.realms.elite.beast.BeastService;
import sk.realms.elite.beast.Kin;
import sk.realms.elite.dimen.DimenService;
import sk.realms.elite.judge.Edict;
import sk.realms.elite.judge.JudgeService;
import sk.realms.elite.necro.Bond;
import sk.realms.elite.necro.NecroService;
import sk.realms.elite.phantom.Figment;
import sk.realms.elite.phantom.PhantomService;
import sk.realms.elite.trial.Seat;
import sk.realms.elite.world.EliteService;

/**
 * Štyri činy členov Elity na jednom klávese. Platia na každého živého tvora vo svete, či je nainštalovaná Civilization, alebo nie.
 * Všetko dočasné žije len tu: po smrti, odpojení alebo vypnutí skončí a nič sa neukladá.
 */
public final class Arts {
    /** Koľko tikov po čine nezraní pád. */
    private static final int SOFT = 80;
    private static final String FLAGS = "realms_elite_arts";

    /** Rozbehnutý čin; vracia {@code false}, keď skončil sám. {@link #end} sa zavolá vždy. */
    interface Work {
        boolean tick(int age);

        default void end() { }
    }

    private record Live(ServerPlayer by, Work work, int start) {
    }

    private record Hold(LivingEntity who, int until) {
    }

    private static final Map<UUID, int[]> READY = new HashMap<>();
    private static final Map<UUID, Integer> SHOWN = new HashMap<>(), LANDING = new HashMap<>();
    private static final Map<UUID, Hold> HELD = new HashMap<>();
    private static final List<Live> LIVE = new ArrayList<>();
    /** Telá, ktoré klient práve rozoberá po svojom; hra ich už nemá nechať zmiznúť v obláčiku. */
    private static final Map<LivingEntity, Integer> FALLEN = new HashMap<>();
    /** Rana, ktorú vrátil sám čin, sa už znova nevracia. */
    static boolean quiet;

    private Arts() {
    }

    static void reset() {
        for (Live l : List.copyOf(LIVE)) l.work.end();
        READY.clear();
        SHOWN.clear();
        LANDING.clear();
        HELD.clear();
        LIVE.clear();
        FALLEN.clear();
        LawArts.reset();
        PackArts.reset();
        RiftArts.reset();
        Brawl.reset();
    }

    /** Skončí všetko, čo hráč rozbehol. */
    static void stop(ServerPlayer sp) {
        for (Iterator<Live> it = LIVE.iterator(); it.hasNext(); ) {
            Live l = it.next();
            if (l.by != sp) continue;
            it.remove();
            l.work.end();
        }
        RiftArts.stop(sp);
    }

    // ------------------------------------------------------------------ kto čo smie

    /** Za ktorého člena hráč práve koná; {@code null} = za žiadneho z týchto šiestich. */
    public static @Nullable Seat seat(ServerPlayer sp) {
        if (ArchitectService.is(sp)) return Seat.MIND_ARCHITECT;
        if (JudgeService.is(sp)) return Seat.JUDGE;
        if (PhantomService.is(sp)) return Seat.PHANTOM;
        if (NecroService.is(sp)) return Seat.NECROMANCER;
        if (BeastService.is(sp)) return Seat.PACK_LORD;
        return DimenService.is(sp) ? Seat.DIMENSIONIST : null;
    }

    public static boolean used(ServerPlayer sp, Act a) { return (sp.getPersistentData().getIntOr(FLAGS, 0) & 1 << a.ordinal()) != 0; }

    static int now(Entity e) { return e.level().getServer().getTickCount(); }

    /** Použije čin. Vráti dôvod odmietnutia alebo {@code null}, keď sa stal. */
    public static @Nullable String use(ServerPlayer sp, Act a) {
        Seat s = seat(sp);
        if (s == null || !sp.isAlive() || sp.isSpectator()) return "not_yours";
        int[] ready = READY.computeIfAbsent(sp.getUUID(), k -> new int[Act.values().length]);
        int now = now(sp);
        if (ready[a.ordinal()] > now) return "wait";
        String no = switch (s) {
            case MIND_ARCHITECT -> MindArts.use(sp, a);
            case JUDGE -> LawArts.use(sp, a);
            case PHANTOM -> MaskArts.use(sp, a);
            case NECROMANCER -> GraveArts.use(sp, a);
            case PACK_LORD -> PackArts.use(sp, a);
            case DIMENSIONIST -> RiftArts.use(sp, a);
            default -> "not_yours";
        };
        if (no != null) {
            sp.sendOverlayMessage(Component.translatable("realms_elite.arts.refusal." + no));
            return no;
        }
        ready[a.ordinal()] = now + (sp.getAbilities().instabuild && a != Act.STRIKE ? 10 : a.wait);
        if (a == Act.DASH) soft(sp);
        sp.getPersistentData().putInt(FLAGS, sp.getPersistentData().getIntOr(FLAGS, 0) | 1 << a.ordinal());
        hud(sp);
        return null;
    }

    static void hud(ServerPlayer sp) {
        Seat s = seat(sp);
        SHOWN.put(sp.getUUID(), s == null ? -1 : s.ordinal());
        List<Integer> waits = new ArrayList<>();
        int[] ready = READY.get(sp.getUUID());
        for (Act a : Act.values()) waits.add(ready == null ? 0 : Math.max(0, ready[a.ordinal()] - now(sp)));
        ArtsNetwork.send(sp, new ArtsNetwork.Hud(s == null ? -1 : s.ordinal(), waits));
    }

    // ------------------------------------------------------------------ ciele

    /** Koho sa čin smie dotknúť: každého živého okrem seba, Argosa, vlastných vojakov a zvierat a hráčov, ktorým server ublížiť nedovolí. */
    public static boolean prey(ServerPlayer sp, @Nullable Entity e) {
        if (!(e instanceof LivingEntity l) || l == sp || !l.isAlive() || l.isSpectator() || l instanceof ArmorStand || l instanceof Figment) return false;
        if (l instanceof Player p) return !p.isCreative() && !(p instanceof ServerPlayer x && EliteService.founder(x)) && sp.canHarmPlayer(p);
        Bond b = Bond.of(l);
        if (b != null && b.owner().equals(sp.getUUID())) return false;
        Kin k = Kin.of(l);
        if (k != null && k.owner().equals(sp.getUUID())) return false;
        if (Brawl.serves(l, sp)) return false;
        return !(l instanceof OwnableEntity o) || o.getOwnerReference() == null || !o.getOwnerReference().getUUID().equals(sp.getUUID());
    }

    /** Ten, na koho sa pozerá; keď mieri kúsok vedľa, vezme najbližšieho blízko stredu pohľadu. */
    static @Nullable LivingEntity aim(ServerPlayer sp, double reach) {
        LivingEntity at = Edict.aim(sp, (int) reach);
        if (prey(sp, at)) return at;
        Vec3 look = sp.getViewVector(1);
        LivingEntity best = null;
        double most = 0.8;
        for (LivingEntity e : near(sp, sp.position(), reach)) {
            Vec3 d = e.getBoundingBox().getCenter().subtract(sp.getEyePosition());
            double dot = d.normalize().dot(look) - d.length() * 0.004;
            if (dot > most && sp.hasLineOfSight(e)) {
                most = dot;
                best = e;
            }
        }
        return best;
    }

    /** Všetky ciele okolo miesta, najbližší prvý. */
    static List<LivingEntity> near(ServerPlayer sp, Vec3 at, double r) {
        return sp.level().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(r), e -> prey(sp, e) && e.distanceToSqr(at) <= r * r).stream().sorted(Comparator.comparingDouble(e -> e.distanceToSqr(at))).toList();
    }

    /** Ciele v oblúku pred hráčom. */
    static List<LivingEntity> cone(ServerPlayer sp, double reach, double degrees) {
        Vec3 look = sp.getViewVector(1).multiply(1, 0, 1).normalize();
        double least = Math.cos(Math.toRadians(degrees / 2));
        return near(sp, sp.position(), reach + 1).stream().filter(e -> {
            Vec3 d = e.position().subtract(sp.position()).multiply(1, 0, 1);
            return d.length() - e.getBbWidth() / 2 <= reach && (d.lengthSqr() < 1 || d.normalize().dot(look) >= least) && sp.hasLineOfSight(e);
        }).toList();
    }

    // ------------------------------------------------------------------ rany

    /** Zraní cieľ; kto zomrie, toho telo zanikne spôsobom tohto člena. Vráti {@code true}, keď zomrel. */
    static boolean hurt(ServerPlayer sp, LivingEntity e, float damage) {
        if (!e.isAlive()) return false;
        e.invulnerableTime = 0;
        boolean was = quiet;
        quiet = true;
        try {
            e.hurtServer(sp.level(), sp.level().damageSources().playerAttack(sp), damage);
        } finally {
            quiet = was;
        }
        if (e.isAlive()) return false;
        HELD.remove(e.getUUID());
        Seat s = seat(sp);
        fx(sp, Show.DIE, e, e.position(), sp.position(), 22, s == null ? 0 : s.ordinal());
        if (e instanceof Mob && e.getMaxHealth() < 150) FALLEN.put(e, now(e) + 3);
        return true;
    }

    /** Zastaví telo na mieste. Hráčovi len oťažejú nohy. */
    static void hold(LivingEntity e, int ticks) {
        if (e instanceof ServerPlayer p) {
            p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 6, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 3, false, false));
            return;
        }
        if (e instanceof Mob m) {
            m.setTarget(null);
            m.getNavigation().stop();
        }
        e.setDeltaMovement(Vec3.ZERO);
        HELD.put(e.getUUID(), new Hold(e, now(e) + ticks));
    }

    static void loose(LivingEntity e) { HELD.remove(e.getUUID()); }

    public static boolean held(Entity e) { return HELD.containsKey(e.getUUID()); }

    static boolean frozen(Entity e) {
        if (HELD.isEmpty() || !(HELD.get(e.getUUID()) instanceof Hold h) || h.who != e || !h.who.isAlive()) return false;
        if (e.invulnerableTime > 0) e.invulnerableTime--;
        if (h.who.hurtTime > 0) h.who.hurtTime--;
        return true;
    }

    /** Rozbehne telo danou rýchlosťou; platí aj na hráča. */
    static void push(Entity e, Vec3 v) {
        // Kto stojí so zastavenou mysľou, musí sa najprv odlepiť od zeme.
        if (v.y > 0 && e.onGround()) {
            e.setOnGround(false);
            if (!(e instanceof Player)) e.setPos(e.getX(), e.getY() + 0.05, e.getZ());
        }
        e.setDeltaMovement(v);
        e.hurtMarked = true;
        e.fallDistance = 0;
    }

    static void soft(ServerPlayer sp) { LANDING.put(sp.getUUID(), now(sp) + SOFT); }

    static boolean landsSoftly(Entity e) { return LANDING.getOrDefault(e.getUUID(), 0) > now(e); }

    /** Voľné miesto pre telo čo najbližšie k {@code to}; skúša kúsok vyššie a nižšie. */
    static @Nullable Vec3 room(Entity e, Vec3 to) {
        for (double up : new double[]{0, 0.6, 1.05, -0.6, -1.05, 2, -2}) {
            Vec3 at = to.add(0, up, 0);
            if (e.level().noBlockCollision(e, e.getDimensions(e.getPose()).makeBoundingBox(at))) return at;
        }
        return null;
    }

    /** Pevná zem pod miestom, najviac {@code deep} blokov nižšie. */
    static Vec3 ground(ServerLevel level, Vec3 at, int deep) {
        var from = at.add(0, 1.2, 0);
        var hit = level.clip(new net.minecraft.world.level.ClipContext(from, from.add(0, -deep - 1.2, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? at : hit.getLocation();
    }

    static void jump(ServerPlayer sp, Vec3 to, float yaw, float pitch) {
        sp.teleportTo(sp.level(), to.x, to.y, to.z, java.util.Set.of(), yaw, pitch, false);
        sp.fallDistance = 0;
    }

    // ------------------------------------------------------------------ obraz a zvuk

    static void run(ServerPlayer sp, Work w) { LIVE.add(new Live(sp, w, now(sp))); }

    static void move(ServerPlayer sp, String name) { Motion.play(sp, Identifier.fromNamespaceAndPath(RealmsElite.MODID, name)); }

    static void fx(ServerPlayer sp, Show show, @Nullable Entity on, Vec3 at, Vec3 to, int ticks, int arg) { fx(sp, show, on, at, to, ticks, arg, List.of()); }

    static void fx(ServerPlayer sp, Show show, @Nullable Entity on, Vec3 at, Vec3 to, int ticks, int arg, List<Integer> more) {
        ArtsNetwork.around(sp.level(), at, new Fx(show.ordinal(), sp.getId(), on == null ? 0 : on.getId(), at, to, ticks, arg, more));
    }

    static void sound(Entity at, SoundEvent s, float volume, float pitch) { at.level().playSound(null, at.getX(), at.getY(), at.getZ(), s, SoundSource.PLAYERS, volume, pitch); }

    // ------------------------------------------------------------------ chod

    static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        HELD.values().removeIf(h -> now >= h.until || h.who.isRemoved() || !h.who.isAlive());
        for (Live l : List.copyOf(LIVE)) {
            boolean goes = !l.by.isRemoved() && l.by.isAlive() && l.work.tick(now - l.start);
            if (!goes && LIVE.remove(l)) l.work.end();
        }
        for (Iterator<Map.Entry<LivingEntity, Integer>> it = FALLEN.entrySet().iterator(); it.hasNext(); ) {
            var f = it.next();
            if (now < f.getValue()) continue;
            it.remove();
            if (!f.getKey().isAlive() && !f.getKey().isRemoved()) f.getKey().discard();
        }
        Brawl.tick(server, now);
        if (now % 10 != 0) return;
        LANDING.values().removeIf(t -> t <= now);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            Seat s = seat(p);
            if (SHOWN.getOrDefault(p.getUUID(), -1) == (s == null ? -1 : s.ordinal())) continue;
            stop(p);
            hud(p);
        }
    }

    /** Zruší čakanie všetkých činov (skúšky a snímky). */
    public static void rested(ServerPlayer sp) { READY.remove(sp.getUUID()); }

    /** Znak z kociek nad tvorom alebo miestom; pre staršie moci členov, ktoré nejdú cez čin. */
    public static void emblem(ServerLevel level, ArtsNetwork.Emblem what, @Nullable Entity on, Vec3 at, boolean breaks) {
        ArtsNetwork.around(level, at, new Fx(Show.EMBLEM.ordinal(), 0, on == null ? 0 : on.getId(), at, at, breaks ? 26 : 22, what.ordinal() + (breaks ? 100 : 0), List.of()));
    }

    /** Vlna v zemi vo farbe člena. */
    public static void wave(ServerLevel level, Vec3 at, int radius, int color) { ArtsNetwork.around(level, at, new Fx(Show.WAVE.ordinal(), 0, 0, at, at, 12 + radius * 2, radius, List.of(color))); }

    /** Telo odíde po kusoch, ako keď pod rukou tohto člena zomrie. Volá sa tesne pred odstránením tvora. */
    public static void leave(LivingEntity e, Seat seat) {
        if (e.level() instanceof ServerLevel level) ArtsNetwork.around(level, e.position(), new Fx(Show.DIE.ordinal(), 0, e.getId(), e.position(), e.position(), 22, seat.ordinal(), List.of()));
    }

    /**
     * Rana späť útočníkovi. Vybuchujúci creeper je počas vlastného výbuchu už mŕtvy, hoci má životy, a zranenie by zhodilo hru;
     * dostane ju až v ďalšom tiku, ak ešte existuje.
     */
    public static void back(LivingEntity by, Runnable blow) {
        if (!(by instanceof net.minecraft.world.entity.monster.Creeper c && c.getSwelling(1) >= 1) || !(by.level() instanceof ServerLevel level)) blow.run();
        else level.getServer().schedule(new net.minecraft.server.TickTask(level.getServer().getTickCount(), () -> { if (by.isAlive()) blow.run(); }));
    }
}
