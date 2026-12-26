package sk.realms.economy.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.casino.CasinoState;
import sk.realms.economy.content.CasinoBlock;
import sk.realms.economy.content.CasinoContent;
import sk.realms.economy.content.DareEntity;
import sk.realms.economy.content.DareEntity.Act;

/**
 * Dare ako postava: v kasíne sedí na tróne v ALL IN, cez deň hádže mincou, večer pije a provokuje, v noci je opitý a ráno vyspáva. Občas sa
 * prejde k baru alebo zatancuje pri kolese. Keď si ho zakladateľ zavolá, chodí za ním. Telo je len jedno a neukladá sa; pravdu má {@link CasinoState#dare}.
 */
public final class DareService {
    private static final int LINES = 12;
    private static @Nullable DareEntity body;
    private static @Nullable Vec3 throne;
    private static float throneYaw;
    private static List<Vec3> path = List.of();
    /** Čo spraví na konci cesty; {@code null} = sadne si. */
    private static @Nullable Act goal;
    private static int step, left, said;
    private static boolean seated = true, wish;
    /** Kedy naposledy reagoval na hru hráča a kedy ktorého hráča privítal. */
    private static long reacted = -1_000;
    private static final Map<UUID, Long> MET = new HashMap<>();

    private DareService() {
    }

    static void reset() {
        body = null;
        throne = null;
        path = List.of();
        goal = null;
        seated = true;
        left = said = 0;
        wish = false;
        reacted = -1_000;
        MET.clear();
    }

    public static void use(ServerPlayer p, DareEntity dare) {
        if (CasinoService.founder(p)) CasinoService.openOwner(p, true);
        else say(dare, "hello", 4);
    }

    /** Zmizne z miesta, kde je; na novom sa objaví sám. */
    static void vanish() {
        if (body != null && !body.isRemoved()) {
            puff(body);
            body.discard();
        }
        reset();
    }

    private static void puff(DareEntity d) {
        if (d.level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.WITCH, d.getX(), d.getY() + 1.2, d.getZ(), 40, .4, .8, .4, .1);
    }

    private static @Nullable DareEntity spawn(ServerLevel level, Vec3 at, float yaw, boolean still) {
        DareEntity d = CasinoContent.DARE.get().create(level, EntitySpawnReason.EVENT);
        if (d == null) return null;
        d.snapTo(at.x, at.y, at.z, yaw, 0);
        d.setYBodyRot(yaw);
        d.setYHeadRot(yaw);
        d.setNoAi(still);
        d.setNoGravity(still);
        d.setInvulnerable(true);
        d.setSilent(true);
        d.addTag(VenueSite.TAG);
        if (!level.addFreshEntity(d)) return null;
        puff(d);
        return d;
    }

    // ---------------------------------------------------------------- pri zakladateľovi

    static void tick(MinecraftServer server) {
        CasinoState s = CasinoService.state(server);
        if (s.dare == CasinoState.HOME) return;
        if (s.dare != CasinoState.WITH) {
            if (body != null) vanish();
            return;
        }
        ServerPlayer boss = s.founder.isEmpty() ? null : server.getPlayerList().getPlayer(UUID.fromString(s.founder));
        if (boss == null || boss.isSpectator()) {
            if (body != null) vanish();
            return;
        }
        if (body == null || body.isRemoved() || body.level() != boss.level() || body.distanceToSqr(boss) > 24 * 24) {
            if (boss.isPassenger() || !boss.onGround()) return;
            if (body != null) body.discard();
            Vec3 back = Vec3.directionFromRotation(0, boss.getYRot()).scale(-1.6);
            Vec3 at = boss.level().noCollision(CasinoContent.DARE.get().getDimensions().makeBoundingBox(boss.position().add(back))) ? boss.position().add(back) : boss.position();
            body = spawn(boss.level(), at, boss.getYRot(), false);
            if (body != null) body.act(Act.STOJI);
            return;
        }
        if (body.tickCount % 8 != 0) return;
        double far = body.distanceTo(boss);
        if (far > 3.5) body.getNavigation().moveTo(boss, far > 9 ? 1.5 : 1.1);
        else if (far < 2.5) body.getNavigation().stop();
        body.getLookControl().setLookAt(boss, 30, 30);
        if (said > 0) quiet(said - 8);
        if (body.getNavigation().isDone() && --left <= 0) {
            Act now = body.act();
            body.act(now == Act.STOJI ? Act.PRIPITOK : Act.STOJI);
            left = now == Act.STOJI ? Act.PRIPITOK.ticks / 8 : 60 + body.getRandom().nextInt(60);
            if (now == Act.STOJI) say(body, body.getRandom());
        } else if (!body.getNavigation().isDone() && body.act() != Act.STOJI) body.act(Act.STOJI);
    }

    // ---------------------------------------------------------------- v kasíne

    /** Volá sa každý tik, keď je pri kasíne hráč. */
    static void home(ServerLevel level, VenueData.Site site, VenueWalk walk) {
        if (!CasinoService.dare(level.getServer())) return;
        if (body == null || body.isRemoved() || body.level() != level) {
            if (!find(level, site)) return;
            path = List.of();
            seated = true;
            body = spawn(level, throne, throneYaw, true);
            left = 20;
            return;
        }
        if (said > 0) quiet(said - 1);
        RandomSource r = body.getRandom();
        int m = VenueAccess.minute(level), drunk = m < 6 * 60 || m >= 22 * 60 ? 2 : m >= 17 * 60 ? 1 : 0;
        boolean asleep = m >= 6 * 60 && m < 9 * 60;
        if (!path.isEmpty()) {
            walk(level, drunk);
            return;
        }
        effects(level, r);
        if (body.tickCount % 2 == 0) watch(level);
        if (wish && seated) {
            wish = false;
            if (go(level, walk, Act.TANEC)) return;
        }
        if (--left > 0) return;
        Act now = body.act();
        if (seated) {
            if (now.ticks > 0 || asleep) {
                rest(asleep ? Act.SPI : drunk == 2 ? Act.OPITY : Act.SEDI, 50 + r.nextInt(90));
                return;
            }
            if (now == Act.SPI) {
                once(level, Act.PIJE);
                return;
            }
            int roll = r.nextInt(100);
            if (roll < 14 && go(level, walk, r.nextInt(3) == 0 ? Act.PRIPITOK : Act.TANEC)) return;
            if (roll < 40) say(body, r);
            once(level, drunk == 0 ? pick(r, Act.MINCA, Act.MINCA, Act.PIJE, Act.VYZVA) : drunk == 1 ? pick(r, Act.PIJE, Act.PIJE, Act.SMIECH, Act.VYZVA, Act.MINCA, Act.OSLAVA) : pick(r, Act.PIJE, Act.PIJE, Act.SMIECH, Act.OSLAVA));
        } else {
            // Dotancoval alebo dopil: ide si sadnúť.
            List<Vec3> back = new ArrayList<>(route.reversed());
            back.add(throne);
            start(back, null);
        }
    }

    private static Act pick(RandomSource r, Act... of) { return of[r.nextInt(of.length)]; }

    private static void rest(Act a, int ticks) {
        body.act(a);
        left = ticks;
    }

    private static void once(ServerLevel level, Act a) {
        body.act(a);
        left = a.ticks;
        SoundEvent sound = switch (a) {
            case PIJE, PRIPITOK -> SoundEvents.GENERIC_DRINK.value();
            case SMIECH, REHOT -> SoundEvents.WITCH_CELEBRATE;
            case MINCA -> SoundEvents.EXPERIENCE_ORB_PICKUP;
            case OSLAVA -> SoundEvents.PLAYER_LEVELUP;
            default -> null;
        };
        if (sound != null) CasinoShow.later(level, a == Act.PIJE ? 24 : 6, () -> { if (body != null) level.playSound(null, body.blockPosition(), sound, SoundSource.NEUTRAL, .7F, a == Act.SMIECH || a == Act.REHOT ? .75F : .9F); });
    }

    /** Niekto pri ňom veľa vyhral. */
    static void cheer(ServerLevel level) { if (body != null && seated && path.isEmpty() && body.act() != Act.SPI) once(level, Act.OSLAVA); }

    /** Videl, ako hráč dohral: výhru mu zapije alebo oslávi, prehru vysmeje. */
    static void saw(ServerPlayer p, boolean won, int times) {
        if (body == null || body.isRemoved() || body.level() != p.level() || body.distanceTo(p) > 26 || !path.isEmpty() || body.act() == Act.SPI) return;
        long now = p.level().getGameTime();
        if (now - reacted < 80) return;
        reacted = now;
        boolean stands = !seated || CasinoService.state(p.level().getServer()).dare == CasinoState.WITH;
        if (stands) {
            body.getNavigation().stop();
            face(p, 1);
        }
        Act a = stands ? won ? Act.PRIPITOK : Act.REHOT : won ? times >= 5 ? Act.OSLAVA : Act.PIJE : Act.SMIECH;
        once(p.level(), a);
        if (CasinoService.state(p.level().getServer()).dare == CasinoState.WITH) left = a.ticks / 8;
        say(body, won ? "win" : "lose", 4);
    }

    /** Hlavou sleduje najbližšieho hráča; kto k nemu príde po chvíli, toho privíta. */
    private static void watch(ServerLevel level) {
        Act a = body.act();
        ServerPlayer p = !a.looks ? null : level.players().stream().filter(q -> !q.isSpectator() && q.distanceToSqr(body) < 12 * 12).min(java.util.Comparator.comparingDouble(q -> q.distanceToSqr(body))).orElse(null);
        if (p == null) {
            body.setYHeadRot(Mth.rotLerp(.2F, body.getYHeadRot(), body.yBodyRot));
            body.setXRot(Mth.lerp(.2F, body.getXRot(), 0));
            return;
        }
        face(p, .3F);
        long now = level.getGameTime();
        if (a != Act.SEDI || p.distanceToSqr(body) > 7 * 7 || now - MET.getOrDefault(p.getUUID(), -9_000L) < 2_400) return;
        MET.put(p.getUUID(), now);
        once(level, Act.VYZVA);
        if (CasinoService.founder(p)) say(body, "boss", 3);
        else say(body, "hello", 4);
    }

    private static void face(ServerPlayer p, float how) {
        Vec3 to = p.getEyePosition().subtract(body.position().add(0, 2, 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
        if (!seated) body.setYBodyRot(Mth.rotLerp(how, body.yBodyRot, yaw));
        body.setYHeadRot(Mth.rotLerp(how, body.getYHeadRot(), body.yBodyRot + Mth.clamp(Mth.wrapDegrees(yaw - body.yBodyRot), -65, 65)));
        body.setXRot(Mth.lerp(how, body.getXRot(), Mth.clamp(pitch, -30, 30)));
    }

    /** Pri najbližšej príležitosti sa prejde ku kolesu a zatancuje (snímky a videá). */
    public static void stroll() { wish = true; }

    /** Hneď zahrá daný pohyb na tróne (snímky a videá). */
    public static void perform(Act a) {
        if (body == null || !(body.level() instanceof ServerLevel l)) return;
        path = List.of();
        if (throne != null) {
            body.setPos(throne);
            turn(throneYaw);
        }
        seated = true;
        if (a.ticks > 0) once(l, a);
        else rest(a, 200);
    }

    private static void effects(ServerLevel level, RandomSource r) {
        Act a = body.act();
        if (a == Act.TANEC && body.tickCount % 7 == 0) level.sendParticles(ParticleTypes.NOTE, body.getX(), body.getY() + 2.6, body.getZ(), 1, .5, .2, .5, 1);
        if (a == Act.MINCA && body.tickCount % 6 == 0) level.sendParticles(ParticleTypes.WAX_ON, body.getX(), body.getY() + 2.2, body.getZ(), 1, .3, .3, .3, 0);
        if (a == Act.OPITY && r.nextInt(14) == 0) level.sendParticles(ParticleTypes.BUBBLE_POP, body.getX(), body.getY() + 2.3, body.getZ(), 2, .25, .15, .25, .02);
        if (body.tickCount % 12 == 0) level.sendParticles(ParticleTypes.WITCH, body.getX(), body.getY() + .4, body.getZ(), 1, .7, .3, .7, 0);
    }

    // ---------------------------------------------------------------- prechádzka

    private static List<Vec3> route = List.of();
    private static Vec3 wheel = Vec3.ZERO;

    /** Vstane a prejde sa: k baru na prípitok alebo ku kolesu tancovať. */
    private static boolean go(ServerLevel level, VenueWalk walk, Act then) {
        BlockPos from = near(walk, throne, 3);
        List<VenueWalk.Spot> to = walk.spots.stream().filter(q -> q.game() != null && q.cell().getY() < throne.y + 2 && level.getBlockState(q.game()).getBlock() instanceof CasinoBlock b && b.piece == CasinoBlock.Piece.WHEEL).toList();
        if (from == null || to.isEmpty()) return false;
        // Tancuje na strane pri tróne, tvárou ku kolesu, aby ho bolo vidieť z celej sály.
        VenueWalk.Spot spot = to.stream().sorted(java.util.Comparator.comparingDouble(q -> q.cell().distToCenterSqr(throne))).skip(body.getRandom().nextInt(Math.min(3, to.size()))).findFirst().orElseThrow();
        List<Vec3> way = walk.between(from, spot.cell());
        if (way.isEmpty()) return false;
        route = way;
        wheel = Vec3.atCenterOf(spot.game());
        start(way, then);
        return true;
    }

    private static @Nullable BlockPos near(VenueWalk walk, Vec3 at, int max) {
        BlockPos c = BlockPos.containing(at), best = null;
        for (BlockPos q : BlockPos.betweenClosed(c.offset(-max, -1, -max), c.offset(max, 1, max))) if (walk.reaches(q) && (best == null || q.distSqr(c) < best.distSqr(c))) best = q.immutable();
        return best;
    }

    private static void start(List<Vec3> way, @Nullable Act then) {
        path = way;
        goal = then;
        step = 0;
        seated = false;
    }

    private static void walk(ServerLevel level, int drunk) {
        body.act(drunk == 2 ? Act.TACA_SA : Act.IDE);
        double speed = drunk == 2 ? .065 : .1;
        Vec3 to = path.get(step), from = body.position(), way = to.subtract(from);
        double flat = way.horizontalDistance();
        if (flat > speed) {
            body.setPos(from.add(way.scale(speed / flat)));
            turn(Mth.rotLerp(.25F, body.getYRot(), (float) Math.toDegrees(Math.atan2(-way.x, way.z))));
            return;
        }
        body.setPos(to);
        if (++step < path.size()) return;
        path = List.of();
        if (goal == null) {
            seated = true;
            turn(throneYaw);
            rest(drunk == 2 ? Act.OPITY : Act.SEDI, 40);
            return;
        }
        turn((float) Math.toDegrees(Math.atan2(body.getX() - wheel.x, wheel.z - body.getZ())));
        if (goal.ticks > 0) once(level, goal);
        else rest(goal, 160 + body.getRandom().nextInt(120));
    }

    private static void turn(float yaw) {
        body.setYRot(yaw);
        body.setYBodyRot(yaw);
        body.setYHeadRot(yaw);
    }

    /** Miesto na tróne podľa plánu stavby. */
    private static boolean find(ServerLevel level, VenueData.Site site) {
        VenuePlan plan = VenuePlan.get(site.venue);
        for (int i = 0; i < plan.pos.length; i++) {
            if (!(plan.state[i].getBlock() instanceof CasinoBlock b) || b.piece != CasinoBlock.Piece.THRONE || b.part(plan.state[i]) != b.piece.core()) continue;
            Direction face = VenuePlan.turn(site.facing).rotate(plan.state[i].getValue(CasinoBlock.FACING));
            throne = Vec3.atBottomCenterOf(site.origin.offset(plan.pos[i].rotate(VenuePlan.turn(site.facing)))).add(face.getUnitVec3().scale(.62));
            throneYaw = face.toYRot();
            return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- reč

    private static void say(DareEntity d, RandomSource r) { say(d, "says", LINES); }

    /** Povie jednu z viet daného druhu; druhy a ich počty sú v prekladoch {@code casino.dare.*}. */
    private static void say(DareEntity d, String kind, int of) {
        d.setCustomName(Component.translatable("realms_economy.casino.dare." + kind + "." + d.getRandom().nextInt(of)));
        d.setCustomNameVisible(true);
        said = 90;
    }

    private static void quiet(int now) {
        said = now;
        if (now > 0 || body == null) return;
        body.setCustomNameVisible(false);
        body.setCustomName(null);
    }
}
