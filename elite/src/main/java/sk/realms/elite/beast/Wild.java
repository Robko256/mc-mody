package sk.realms.elite.beast;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.motion.Gesture;
import sk.realms.economy.motion.Motion;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.beast.Beastlord.Aspect;
import sk.realms.elite.beast.Beastlord.Border;
import sk.realms.elite.beast.Beastlord.Command;
import sk.realms.elite.beast.Beastlord.Friend;
import sk.realms.elite.beast.Beastlord.Power;
import sk.realms.elite.beast.Beastlord.Refusal;
import sk.realms.elite.beast.Beastlord.State;
import sk.realms.elite.beast.BeastNetwork.Effect;
import sk.realms.elite.beast.BeastNetwork.Fx;
import sk.realms.elite.beast.BeastNetwork.Print;

/** Osem mocí Vládcu v teréne: Alfa, puto, rozkaz, oči svorky, stopa, aspekt, hranica divočiny a brána z parohov. */
public final class Wild {
    /** Stopy sa pamätajú jeden herný deň, najviac toľkoto spolu; jedna pribudne po {@code STEP} blokoch. */
    private static final int MEMORY = 24000, PRINTS = 6000, SHOWN = 160, SCENT = 96;
    private static final double STEP = 1.6;

    private record Track(UUID who, String name, String world, double x, double y, double z, float yaw, int at) {
    }

    private static final Map<Power, Integer> READY = new EnumMap<>(Power.class);
    private static final Deque<Track> TRACKS = new ArrayDeque<>();
    private static final Map<UUID, Vec3> LAST = new HashMap<>();
    /** Votrelec na území → kedy naposledy dostal varovanie. */
    private static final Map<UUID, Integer> WARNED = new HashMap<>();
    /** Nočné videnie dostal od zvieraťa, nie z lektvaru. */
    private static boolean night;
    private static final Deque<Integer> CALLED = new ArrayDeque<>();
    private static @Nullable Mob eyes;
    private static @Nullable Aspect worn;
    private static @Nullable UUID hunted;
    private static @Nullable Vec3 gate;
    private static float gateYaw;
    private static int eyesUntil, wornUntil, huntUntil, gateUntil, steered;
    private static float yaw, pitch;
    private static boolean ahead;

    private Wild() {
    }

    static void reset() {
        READY.clear();
        TRACKS.clear();
        LAST.clear();
        WARNED.clear();
        CALLED.clear();
        eyes = null;
        worn = null;
        hunted = null;
        gate = null;
    }

    private static Beastlord lord(MinecraftServer server) { return BeastService.record(server); }

    static @Nullable Aspect worn() { return worn; }

    static @Nullable Mob eyes() { return eyes; }

    static List<Integer> waits(ServerPlayer sp) {
        int now = sp.level().getServer().getTickCount();
        List<Integer> out = new ArrayList<>();
        for (Power p : Power.values()) out.add(Math.max(0, READY.getOrDefault(p, 0) - now));
        return out;
    }

    static List<Integer> lasts(MinecraftServer server) {
        int now = server.getTickCount();
        List<Integer> out = new ArrayList<>();
        Border b = lord(server).border;
        for (Power p : Power.values()) out.add(Math.max(0, switch (p) {
            case EYES -> eyes == null ? 0 : eyesUntil - now;
            case ASPECT -> worn == null ? 0 : wornUntil - now;
            case TRAIL -> hunted == null ? 0 : huntUntil - now;
            case GATE -> gate == null ? 0 : gateUntil - now;
            case BORDER -> b == null ? 0 : (int) (b.until - EconomyService.time(server));
            default -> 0;
        }));
        return out;
    }

    /** Skončí všetko, čo práve beží (odpojenie, smrť, uvoľnenie pozície). Územie ostáva. */
    static void stop(MinecraftServer server) {
        ServerPlayer sp = BeastService.player(server);
        see(sp, null);
        if (worn != null) drop(sp);
        hunt(sp, null, 0);
        CALLED.clear();
        gate = null;
    }

    public static Refusal select(ServerPlayer sp, int number) {
        MinecraftServer server = sp.level().getServer();
        lord(server).selected = Power.of(number);
        BeastService.dirty(server);
        BeastService.hud(sp);
        return Refusal.NONE;
    }

    public static Refusal use(ServerPlayer sp, boolean sneaking) {
        MinecraftServer server = sp.level().getServer();
        Beastlord b = lord(server);
        Power p = b.selected;
        int now = server.getTickCount();
        boolean ends = p == Power.EYES && eyes != null || p == Power.ASPECT && worn != null || p == Power.TRAIL && hunted != null || p == Power.BORDER && b.border != null;
        if (!ends && !(p == Power.ASPECT && sneaking) && !sp.getAbilities().instabuild && READY.getOrDefault(p, 0) > now) return BeastService.refuse(sp, Refusal.COOLDOWN);
        boolean rest = !ends;
        Refusal r = switch (p) {
            case ALPHA -> alpha(sp);
            case BOND -> bond(sp, sneaking);
            case ORDER -> order(sp, sneaking);
            case EYES -> eyes(sp);
            case TRAIL -> trail(sp);
            case ASPECT -> {
                rest &= !sneaking;
                yield aspect(sp, sneaking);
            }
            case BORDER -> border(sp, sneaking);
            case GATE -> gate(sp, sneaking);
        };
        if (r != Refusal.NONE) return BeastService.refuse(sp, r);
        // Premena má vlastný pohyb (client/Metamorph).
        if (p != Power.ALPHA && p != Power.ASPECT) Motion.play(sp, switch (p) {
            case BOND -> Gesture.PRIVOLAJ;
            case EYES -> Gesture.SPANKY;
            case TRAIL -> Gesture.KLAK;
            case BORDER -> Gesture.UDER;
            case GATE -> Gesture.OTVOR;
            default -> Gesture.POVEL;
        });
        if (rest && p.wait > 0) READY.put(p, now + (p.wait + (p == Power.GATE ? 0 : p.lasts)) * 20);
        b.used |= 1 << p.ordinal();
        BeastService.dirty(server);
        BeastService.hud(sp);
        return r;
    }

    private static @Nullable LivingEntity aimed(ServerPlayer sp, int reach) {
        Vec3 eye = sp.getEyePosition(), to = eye.add(sp.getLookAngle().scale(reach));
        HitResult wall = sp.level().clip(new ClipContext(eye, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, sp));
        if (wall.getType() != HitResult.Type.MISS) to = wall.getLocation();
        var hit = ProjectileUtil.getEntityHitResult(sp.level(), sp, eye, to, sp.getBoundingBox().expandTowards(to.subtract(eye)).inflate(1), e -> e instanceof LivingEntity && !e.isSpectator() && e != sp.getVehicle() && e.isAlive(), 0.45F);
        return hit == null ? null : (LivingEntity) hit.getEntity();
    }

    // ------------------------------------------------------------------ Alfa a aspekty

    /** Premena s revom: divoká zver do 24 blokov zastane, skloní hlavu a prestane sa hnevať. */
    private static Refusal alpha(ServerPlayer sp) {
        Beastlord b = lord(sp.level().getServer());
        if (worn != null) drop(sp);
        b.alpha = !b.alpha;
        changed(sp);
        if (b.alpha) roar(sp);
        return Refusal.NONE;
    }

    static void changed(ServerPlayer sp) {
        BeastService.strength(sp);
        sk.realms.elite.net.EliteNetwork.shift(sp);
        BeastService.show(sp);
    }

    static int roar(ServerPlayer sp) {
        ServerLevel level = sp.level();
        level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.4F, 0.75F);
        BeastNetwork.around(level, sp.position(), Fx.at(Effect.ROAR, sp, 24));
        int n = 0;
        for (Mob m : level.getEntitiesOfClass(Mob.class, sp.getBoundingBox().inflate(Power.ALPHA.reach), BeastService::beast)) {
            m.setTarget(null);
            m.getNavigation().stop();
            m.lookAt(sp, 360, 60);
            m.getLookControl().setLookAt(sp);
            if (m instanceof Beast x) x.bowFor(60);
            n++;
        }
        return n;
    }

    private static Refusal aspect(ServerPlayer sp, boolean sneaking) {
        MinecraftServer server = sp.level().getServer();
        Beastlord b = lord(server);
        if (sneaking) {
            // V zakrádaní prejde na ďalší, ktorý má od koho vziať.
            for (int i = 1; i <= Aspect.values().length; i++) {
                Aspect a = Aspect.of(b.aspect.ordinal() + i);
                if (!BeastService.has(server, a)) continue;
                b.aspect = a;
                BeastService.say(sp, "aspect.chosen", net.minecraft.network.chat.Component.translatable("realms_elite.beast.aspect." + a.key()));
                return Refusal.NONE;
            }
            return Refusal.NO_BEAST;
        }
        if (worn != null) {
            drop(sp);
            changed(sp);
            return Refusal.NONE;
        }
        if (!BeastService.has(server, b.aspect)) return Refusal.NO_BEAST;
        worn = b.aspect;
        wornUntil = server.getTickCount() + Power.ASPECT.lasts * 20;
        b.alpha = true;
        changed(sp);
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), worn == Aspect.WINGS ? SoundEvents.ENDER_DRAGON_FLAP : worn == Aspect.STONE ? SoundEvents.IRON_GOLEM_REPAIR : worn == Aspect.DEEP ? SoundEvents.PLAYER_SPLASH_HIGH_SPEED : SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1, 0.8F);
        return Refusal.NONE;
    }

    /** Aspekt pominie; kto bol práve vo vzduchu, sa znesie na zem. */
    private static void drop(@Nullable ServerPlayer sp) {
        Aspect was = worn;
        worn = null;
        if (sp == null) return;
        sk.realms.elite.net.EliteNetwork.shift(sp);
        if (was == Aspect.WINGS && !sp.onGround()) sp.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, true, false));
        if (was == Aspect.EMBER) sp.removeEffect(MobEffects.FIRE_RESISTANCE);
        BeastService.strength(sp);
        BeastService.show(sp);
    }

    // ------------------------------------------------------------------ puto a rozkaz

    private static Refusal bond(ServerPlayer sp, boolean sneaking) {
        MinecraftServer server = sp.level().getServer();
        LivingEntity t = aimed(sp, Power.BOND.reach);
        if (!(t instanceof Mob m)) return t == null ? Refusal.NO_TARGET : Refusal.PEOPLE;
        Kin k = Kin.of(m);
        Friend f = k == null ? null : lord(server).friend(k.friend());
        if (f != null) {
            if (!sneaking) return Refusal.ALREADY;
            Refusal r = Pack.send(server, f);
            if (r == Refusal.NONE) BeastService.say(sp, "sent", Folk.name(f.name));
            return r;
        }
        if (Folk.of(m) != null) return Refusal.PEOPLE;
        Refusal r = Pack.take(sp, m);
        if (r == Refusal.NONE) BeastService.say(sp, "joined", Folk.name(lord(server).pack.getLast().name), m.getType().getDescription());
        return r;
    }

    private static Refusal order(ServerPlayer sp, boolean sneaking) {
        MinecraftServer server = sp.level().getServer();
        Beastlord b = lord(server);
        LivingEntity t = sneaking ? null : aimed(sp, Power.ORDER.reach);
        if (t != null && Kin.of(t) == null) {
            Refusal r = Pack.attack(sp, t);
            if (r == Refusal.NONE) BeastService.say(sp, "attack", t.getDisplayName());
            return r;
        }
        command(sp, Command.of(b.command.ordinal() + 1));
        return Refusal.NONE;
    }

    static void command(ServerPlayer sp, Command c) {
        MinecraftServer server = sp.level().getServer();
        lord(server).command = c;
        Pack.ordered(sp);
        BeastService.dirty(server);
        BeastService.say(sp, "command.said", net.minecraft.network.chat.Component.translatable("realms_elite.beast.command." + c.key()));
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(0).value(), SoundSource.PLAYERS, 0.35F, 1.3F);
    }

    // ------------------------------------------------------------------ oči svorky

    /** Pozerá sa očami jedného člena: toho, na koho mieri, inak Šepotky alebo najbližšieho. Jeho telo zatiaľ stojí. */
    private static Refusal eyes(ServerPlayer sp) {
        if (eyes != null) {
            see(sp, null);
            return Refusal.NONE;
        }
        LivingEntity t = aimed(sp, Power.EYES.reach);
        Mob m = t instanceof Mob x && Kin.of(x) != null ? x : Pack.loaded().stream().filter(x -> x.level() == sp.level() && !x.isVehicle() && x.distanceToSqr(sp) < Power.EYES.reach * Power.EYES.reach)
                .min(Comparator.<Mob>comparingInt(x -> x instanceof Beast b && b.breed() == Beast.Breed.SEPOTKA ? 0 : 1).thenComparingDouble(x -> x.distanceToSqr(sp))).orElse(null);
        if (m == null) return Refusal.NO_ONE;
        see(sp, m);
        return Refusal.NONE;
    }

    private static void see(@Nullable ServerPlayer sp, @Nullable Mob m) {
        if (eyes == m) return;
        boolean before = eyes != null;
        eyes = m;
        ahead = false;
        if (sp == null) return;
        // Zviera vidí v tme; vlastný lektvar nočného videnia mu to nezruší.
        if (m != null && !sp.hasEffect(MobEffects.NIGHT_VISION)) night = sp.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, Power.EYES.lasts * 20 + 240, 0, true, false, false));
        else if (m == null && before && night) {
            sp.removeEffect(MobEffects.NIGHT_VISION);
            night = false;
        }
        int now = sp.level().getServer().getTickCount();
        eyesUntil = now + Power.EYES.lasts * 20;
        BeastNetwork.send(sp, new BeastNetwork.Sight(m == null ? 0 : m.getId()));
        if (m != null) {
            yaw = m.getYRot();
            pitch = 0;
            steered = now;
            sp.level().playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.FOX_SNIFF, SoundSource.PLAYERS, 0.7F, 0.9F);
        }
        BeastService.hud(sp);
    }

    /** Kam sa má zviera pozerať a či má ísť dopredu; posiela ho klient, kým sa pozerá jeho očami. */
    static void steer(ServerPlayer sp, int packed) {
        if (eyes == null) return;
        yaw = Mth.wrapDegrees((packed & 0x3FF) * 360F / 1024);
        pitch = Mth.clamp((packed >> 10 & 0xFF) - 90, -80, 80);
        ahead = (packed >> 18 & 1) != 0;
        steered = sp.level().getServer().getTickCount();
    }

    private static void look(ServerPlayer sp, int now) {
        Mob m = eyes;
        if (m == null) return;
        // Zranenie Vládcu alebo zvieraťa ho hneď vráti späť.
        if (!m.isAlive() || m.isRemoved() || m.level() != sp.level() || now > eyesUntil || sp.hurtTime > 0 || m.distanceToSqr(sp) > 96 * 96) {
            see(sp, null);
            return;
        }
        m.setYRot(yaw);
        m.setYHeadRot(yaw);
        m.setYBodyRot(yaw);
        m.setXRot(pitch);
        if (now - steered > 20) ahead = false;
        boolean flies = m instanceof Beast b && b.breed() == Beast.Breed.SEPOTKA;
        Vec3 dir = Vec3.directionFromRotation(flies ? pitch : 0, yaw), next = m.position().add(dir.scale(4));
        if (ahead && next.distanceToSqr(sp.position()) < Power.EYES.reach * Power.EYES.reach) {
            if (now % 5 == 0) m.getNavigation().stop();
            m.getMoveControl().setWantedPosition(next.x, next.y, next.z, flies ? 1.1 : 1.3);
        } else {
            m.getNavigation().stop();
            // Šepotka sa pri pozeraní udrží vo vzduchu na mieste.
            if (flies && !m.onGround()) m.setDeltaMovement(m.getDeltaMovement().multiply(0.6, 0, 0.6));
        }
    }

    // ------------------------------------------------------------------ stopa

    private static void remember(MinecraftServer server, int now) {
        while (!TRACKS.isEmpty() && (now - TRACKS.peekFirst().at > MEMORY || TRACKS.size() > PRINTS)) TRACKS.pollFirst();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (!p.isSpectator() && !BeastService.is(p)) step(p, p.getUUID(), p.getName().getString(), now);
        ServerPlayer sp = BeastService.player(server);
        if (sp == null) return;
        for (LivingEntity e : sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(48, 24, 48), e -> !(e instanceof ServerPlayer))) {
            UUID id = Folk.of(e);
            if (id == null) continue;
            Folk.Person p = LAST.containsKey(id) ? null : Folk.find(server, id);
            step(e, id, p == null ? "" : p.name(), now);
        }
    }

    /** Stopa ostane len na suchej zemi: vo vode, v ohni a vo vzduchu sa pach stratí. */
    private static void step(LivingEntity e, UUID id, String name, int now) {
        Vec3 at = e.position(), last = LAST.get(id);
        if (last != null && last.distanceToSqr(at) < STEP * STEP) return;
        LAST.put(id, at);
        if (!e.onGround() || e.isPassenger() || e.isInWater() || e.isOnFire()) return;
        if (name.isEmpty()) name = TRACKS.stream().filter(t -> t.who.equals(id) && !t.name.isEmpty()).map(Track::name).findFirst().orElse("");
        TRACKS.addLast(new Track(id, name, e.level().dimension().identifier().toString(), at.x, at.y, at.z, last == null ? e.getYRot() : (float) Math.toDegrees(Math.atan2(-(at.x - last.x), at.z - last.z)), now));
    }

    /** Pre snímky a testy: niekto práve prešiel touto cestou. */
    static void walked(ServerLevel level, LivingEntity who, List<Vec3> path) {
        int now = level.getServer().getTickCount();
        for (int i = 0; i < path.size(); i++) {
            Vec3 a = path.get(Math.max(0, i - 1)), b = path.get(i);
            TRACKS.addLast(new Track(who.getUUID(), who.getName().getString(), level.dimension().identifier().toString(), b.x, b.y, b.z, (float) Math.toDegrees(Math.atan2(-(b.x - a.x), b.z - a.z)), now - (path.size() - i) * 20));
        }
    }

    private static Refusal trail(ServerPlayer sp) {
        if (hunted != null) {
            hunt(sp, null, 0);
            return Refusal.NONE;
        }
        String world = sp.level().dimension().identifier().toString();
        // Najprv tá, na ktorú sa pozerá, inak najbližšia.
        Vec3 look = sp.getEyePosition().add(sp.getLookAngle().scale(3));
        Track t = TRACKS.stream().filter(x -> x.world.equals(world) && sp.distanceToSqr(x.x, x.y, x.z) < Power.TRAIL.reach * Power.TRAIL.reach)
                .min(Comparator.comparingDouble(x -> look.distanceToSqr(x.x, x.y, x.z))).orElse(null);
        if (t == null) return Refusal.NO_TRAIL;
        hunt(sp, t.who, sp.level().getServer().getTickCount() + Power.TRAIL.lasts * 20);
        BeastService.say(sp, "trail", Folk.name(t.name), ago(sp.level().getServer().getTickCount() - t.at));
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.SNIFFER_SNIFFING, SoundSource.PLAYERS, 0.8F, 1);
        return Refusal.NONE;
    }

    private static net.minecraft.network.chat.Component ago(int ticks) { return net.minecraft.network.chat.Component.translatable(ticks < 1200 ? "realms_elite.beast.trail.now" : "realms_elite.beast.trail.ago", ticks / 1000); }

    private static void hunt(@Nullable ServerPlayer sp, @Nullable UUID who, int until) {
        if (hunted == null && who == null) return;
        hunted = who;
        huntUntil = until;
        if (sp != null) prints(sp);
    }

    private static void prints(ServerPlayer sp) {
        List<Print> out = new ArrayList<>();
        String world = sp.level().dimension().identifier().toString();
        int now = sp.level().getServer().getTickCount();
        if (hunted != null) for (var it = TRACKS.descendingIterator(); it.hasNext() && out.size() < SHOWN; ) {
            Track t = it.next();
            if (t.who.equals(hunted) && t.world.equals(world) && sp.distanceToSqr(t.x, t.y, t.z) < SCENT * SCENT) out.add(new Print((float) t.x, (float) t.y, (float) t.z, t.yaw, Math.min(100, (now - t.at) * 100 / MEMORY)));
        }
        BeastNetwork.send(sp, new BeastNetwork.Prints(out));
    }

    /** Kam po stope beží {@code index}-tý člen svorky: pár krokov pred Vládcom, vždy smerom k tomu, koho hľadajú. */
    static @Nullable Vec3 scent(ServerPlayer sp, int index) {
        if (hunted == null) return null;
        String world = sp.level().dimension().identifier().toString();
        Track near = null;
        for (Track t : TRACKS) if (t.who.equals(hunted) && t.world.equals(world) && (near == null || sp.distanceToSqr(t.x, t.y, t.z) <= sp.distanceToSqr(near.x, near.y, near.z))) near = t;
        if (near == null || sp.distanceToSqr(near.x, near.y, near.z) > SCENT * SCENT) return null;
        Track goal = near;
        int steps = 5 - index % 3;
        for (Track t : TRACKS) if (t.who.equals(hunted) && t.world.equals(world) && t.at > goal.at && steps-- > 0) goal = t;
        return new Vec3(goal.x, goal.y, goal.z);
    }

    // ------------------------------------------------------------------ hranica divočiny

    private static Refusal border(ServerPlayer sp, boolean sneaking) {
        MinecraftServer server = sp.level().getServer();
        Beastlord b = lord(server);
        long now = EconomyService.time(server);
        if (b.border != null && sneaking && aimed(sp, 12) instanceof ServerPlayer guest) {
            String id = guest.getUUID().toString();
            boolean in = !b.border.guests.remove(id) && b.border.guests.add(id);
            BeastService.say(sp, in ? "border.guest" : "border.unguest", guest.getDisplayName());
            return Refusal.NONE;
        }
        if (b.border != null) {
            b.border = null;
            BeastService.say(sp, "border.gone");
            border(server);
            return Refusal.NONE;
        }
        BlockPos at = sp.blockPosition();
        if (town(server, at)) return Refusal.TOWN;
        Border n = new Border();
        n.world = sp.level().dimension().identifier().toString();
        n.x = at.getX();
        n.y = at.getY();
        n.z = at.getZ();
        n.until = now + Beastlord.BORDER_LASTS;
        b.border = n;
        BeastService.say(sp, "border.set");
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1, 0.6F);
        border(server);
        return Refusal.NONE;
    }

    /** V meste a pri domoch ľudí divočina hranicu nemá. */
    private static boolean town(MinecraftServer server, BlockPos at) { return Folk.all(server).values().stream().anyMatch(p -> p.home() != null && p.home().closerThan(at, Beastlord.TOWN)); }

    /** Pošle územie všetkým, aby bolo vidieť, kam sa nemá chodiť s pílou. */
    static void border(MinecraftServer server) { for (ServerPlayer p : server.getPlayerList().getPlayers()) border(p); }

    static void border(ServerPlayer p) {
        Border b = lord(p.level().getServer()).border;
        BeastNetwork.send(p, b == null ? new BeastNetwork.Edge("", BlockPos.ZERO) : new BeastNetwork.Edge(b.world, new BlockPos(b.x, b.y, b.z)));
    }

    /** Niekto na území rúbe alebo loví bez dovolenia: najprv varovanie, potom ho zver vyženie. */
    static void trespass(ServerPlayer p, Vec3 at) {
        MinecraftServer server = p.level().getServer();
        Beastlord b = lord(server);
        Border n = b.border;
        if (n == null || b.is(p.getUUID()) || p.isCreative() || p.isSpectator() || BeastService.founder(p) || n.guests.contains(p.getUUID().toString())
                || !n.holds(p.level().dimension().identifier().toString(), at.x, at.y, at.z, EconomyService.time(server))) return;
        int now = server.getTickCount();
        Integer before = WARNED.get(p.getUUID());
        if (before == null || now - before > 1200) {
            WARNED.put(p.getUUID(), now);
            p.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("realms_elite.beast.border.warn"));
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.POLAR_BEAR_WARNING, SoundSource.HOSTILE, 1, 0.8F);
            return;
        }
        if (now - before < 60) return;
        ServerPlayer sp = BeastService.player(server);
        if (sp == null || Pack.allowed(sp, p) != Refusal.NONE) return;
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32), m -> BeastService.beast(m) && Kin.of(m) == null && m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) != null)) m.setTarget(p);
        if (sp.level() == p.level()) Pack.chase(sp, p, 600);
    }

    // ------------------------------------------------------------------ brána z parohov

    /** Bránou prídu tí, čo sú doma, po jednom; v zakrádaní ňou celá svorka odíde. */
    private static Refusal gate(ServerPlayer sp, boolean sneaking) {
        MinecraftServer server = sp.level().getServer();
        Beastlord b = lord(server);
        if (sneaking) {
            if (b.count(State.FIELD) == 0) return Refusal.NO_ONE;
            open(sp);
            return Pack.sendAll(server) > 0 ? Refusal.NONE : Refusal.FAR;
        }
        CALLED.clear();
        int free = Beastlord.LIMIT - b.points();
        for (Friend f : b.pack) if (f.state == State.HOME && f.points <= free) {
            CALLED.add(f.id);
            free -= f.points;
        }
        if (CALLED.isEmpty()) return b.count(State.HOME) > 0 ? Refusal.LIMIT : Refusal.NO_ONE;
        open(sp);
        return Refusal.NONE;
    }

    /** Postaví bránu pred Vládcu. Je to len obraz, žiadny blok nezmení. */
    private static void open(ServerPlayer sp) {
        ServerLevel level = sp.level();
        gateYaw = sp.getYRot();
        Vec3 at = sp.position().add(Vec3.directionFromRotation(0, gateYaw).scale(5));
        BlockPos p = BlockPos.containing(at.x, sp.getY() + 3, at.z);
        for (int i = 0; i < 8 && level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty(); i++) p = p.below();
        gate = new Vec3(at.x, p.getY(), at.z);
        gateUntil = level.getServer().getTickCount() + Power.GATE.lasts * 20;
        BeastNetwork.around(level, gate, new Fx(Effect.GATE.ordinal(), 0, gate, Power.GATE.lasts * 20, gateYaw));
        level.playSound(null, gate.x, gate.y, gate.z, SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.35F, 1.6F);
        level.playSound(null, gate.x, gate.y, gate.z, SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(3).value(), SoundSource.PLAYERS, 0.9F, 0.8F);
    }

    // ------------------------------------------------------------------ plynutie

    static void tick(MinecraftServer server) {
        Beastlord b = lord(server);
        if (b.id() == null) return;
        int now = server.getTickCount();
        if (now % 5 == 0) remember(server, now);
        if (b.border != null && now % 100 == 0 && EconomyService.time(server) >= b.border.until) {
            b.border = null;
            BeastService.dirty(server);
            border(server);
        }
        ServerPlayer sp = BeastService.player(server);
        if (sp == null) return;
        Pack.tick(sp, now);
        look(sp, now);
        if (worn != null) weakness(sp, now);
        if (hunted != null && now > huntUntil) hunt(sp, null, 0);
        else if (hunted != null && now % 40 == 0) prints(sp);
        if (gate != null && now > gateUntil) gate = null;
        if (gate != null && !CALLED.isEmpty() && gateUntil - now < Power.GATE.lasts * 20 - 24 && now % 9 == 0) {
            Friend f = b.friend(CALLED.poll());
            if (f != null) Pack.call(sp, f, wide(sp, f));
        }
    }

    /** Miesto v bráne; kto sa do nej nezmestí alebo potrebuje vodu, príde vedľa. */
    private static @Nullable Vec3 wide(ServerPlayer sp, Friend f) {
        if (gate == null || f.type.equals("minecraft:dolphin")) return null;
        var type = net.minecraft.world.entity.EntityType.byString(f.type).orElse(null);
        return type != null && sp.level().noCollision(type.getSpawnAABB(gate.x, gate.y, gate.z)) ? gate : null;
    }

    /** Kým nesie silu zvieraťa, má aj jeho slabinu; po troch minútach pominie. */
    private static void weakness(ServerPlayer sp, int now) {
        if (now > wornUntil) {
            drop(sp);
            changed(sp);
            BeastService.hud(sp);
            return;
        }
        if (worn == Aspect.EMBER && now % 20 == 0 && sp.isInWaterOrRain()) {
            sp.hurtServer(sp.level(), sp.damageSources().drown(), 2);
            sp.level().sendParticles(ParticleTypes.CLOUD, sp.getX(), sp.getY() + 1.4, sp.getZ(), 10, 0.4, 0.6, 0.4, 0.02);
        }
        if (worn == Aspect.EMBER && now % 3 == 0) sp.level().sendParticles(ParticleTypes.FLAME, sp.getX(), sp.getY() + 1.3, sp.getZ(), 1, 0.5, 0.5, 0.5, 0.01);
    }
}
