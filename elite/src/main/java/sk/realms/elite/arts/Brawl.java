package sk.realms.elite.arts;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.arts.ArtsNetwork.Show;

/**
 * Tvory, ktoré práve nekonajú za seba: bábky bojujú za svojho pána, maskovaní medzi sebou a zablúdení len bezcieľne chodia.
 * Funguje na každého moba vrátane zvierat, ktoré v živote útočiť nevedeli.
 */
public final class Brawl {
    enum Mode { PUPPET, MASKED, LOST }

    private static final class Soul {
        final Mob who;
        final UUID owner;
        final Mode mode;
        final int until;
        @Nullable LivingEntity foe;
        int ready;

        Soul(Mob who, UUID owner, Mode mode, int until) {
            this.who = who;
            this.owner = owner;
            this.mode = mode;
            this.until = until;
        }
    }

    private static final double SIGHT = 20;
    private static final Map<UUID, Soul> ALL = new HashMap<>();
    /** Cieľ smie dostať len odtiaľto. */
    private static boolean ordering;

    private Brawl() {
    }

    static void reset() { ALL.clear(); }

    /** Tvor bojuje za hráča. */
    public static void puppet(ServerPlayer sp, Mob m, int ticks) {
        take(sp, m, Mode.PUPPET, ticks);
        Arts.fx(sp, Show.THREADS, m, m.position(), sp.position(), ticks, 0);
    }

    static void take(ServerPlayer sp, Mob m, Mode mode, int ticks) {
        ALL.put(m.getUUID(), new Soul(m, sp.getUUID(), mode, Arts.now(m) + ticks));
        m.setTarget(null);
        m.setLastHurtByMob(null);
        m.getNavigation().stop();
    }

    static boolean serves(LivingEntity e, ServerPlayer sp) { return ALL.get(e.getUUID()) instanceof Soul s && s.mode == Mode.PUPPET && s.owner.equals(sp.getUUID()); }

    /** Bije sa preto, lebo ho k tomu člen Elity prinútil. */
    public static boolean fights(LivingEntity e) { return ALL.containsKey(e.getUUID()); }

    static @Nullable Mode mode(LivingEntity e) { return ALL.get(e.getUUID()) instanceof Soul s ? s.mode : null; }

    /** Akou silou tvor bije; kto útok nemá, bije trojkou. */
    public static float strength(Mob m) { return m.getAttribute(Attributes.ATTACK_DAMAGE) == null ? 3 : Math.max(3, (float) m.getAttributeValue(Attributes.ATTACK_DAMAGE)); }

    /** Smie si tvor sám vybrať tento cieľ? */
    static boolean refuses(LivingEntity e, @Nullable LivingEntity target) { return target != null && !ordering && ALL.containsKey(e.getUUID()); }

    static void tick(MinecraftServer server, int now) {
        if (ALL.isEmpty() || now % 5 != 0) return;
        ALL.values().removeIf(s -> {
            boolean over = now >= s.until || !s.who.isAlive() || s.who.isRemoved();
            if (over && s.who.isAlive()) s.who.setTarget(null);
            return over;
        });
        for (Soul s : java.util.List.copyOf(ALL.values())) {
            ServerPlayer sp = server.getPlayerList().getPlayer(s.owner);
            if (sp == null || !(s.who.level() instanceof ServerLevel level) || Arts.held(s.who)) continue;
            if (s.mode == Mode.LOST) {
                wander(s.who, now);
                continue;
            }
            if (s.foe == null || !s.foe.isAlive() || s.foe.isRemoved() || now % 20 == 0) s.foe = foe(s, sp, level);
            if (s.foe == null) {
                if (s.who.getTarget() != null) s.who.setTarget(null);
                if (s.mode == Mode.PUPPET && s.who.level() == sp.level() && s.who.distanceToSqr(sp) > 16) s.who.getNavigation().moveTo(sp, 1.2);
                continue;
            }
            fight(s, level, now);
        }
    }

    private static @Nullable LivingEntity foe(Soul s, ServerPlayer sp, ServerLevel level) {
        LivingEntity best = null;
        double least = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, s.who.getBoundingBox().inflate(SIGHT, 8, SIGHT), x -> x != s.who && x.isAlive())) {
            Mode m = mode(e);
            boolean good = s.mode == Mode.MASKED ? m == Mode.MASKED : Arts.prey(sp, e) && (e instanceof Enemy || e instanceof Mob x && x.getTarget() == sp || sp.getLastHurtByMob() == e || sp.getLastHurtMob() == e);
            double d = e.distanceToSqr(s.who);
            if (good && d < least) {
                least = d;
                best = e;
            }
        }
        return best;
    }

    private static void fight(Soul s, ServerLevel level, int now) {
        Mob m = s.who;
        LivingEntity foe = s.foe;
        m.getLookControl().setLookAt(foe);
        // Creeper by pri vlastnom cieli vybuchol a zničil okolie; biť však môže.
        if (!(m instanceof Creeper) && m.getTarget() != foe) {
            ordering = true;
            m.setTarget(foe);
            ordering = false;
        }
        double reach = (m.getBbWidth() + foe.getBbWidth()) / 2 + 1.1;
        if (m.distanceToSqr(foe) > reach * reach) {
            if (m.getNavigation().isDone() || now % 20 == 0) m.getNavigation().moveTo(foe, 1.3);
            return;
        }
        if (now < s.ready) return;
        s.ready = now + 20;
        m.swing(InteractionHand.MAIN_HAND);
        foe.hurtServer(level, level.damageSources().mobAttack(m), strength(m));
        // Kto dostal ranu, nech sa v tom istom chaose bráni útočníkovi, nie členovi Elity.
        if (foe instanceof Mob x && !(x instanceof Creeper) && !ALL.containsKey(x.getUUID())) x.setTarget(m);
    }

    private static void wander(Mob m, int now) {
        if (m.getTarget() != null) m.setTarget(null);
        if (!(m instanceof PathfinderMob p) || !p.getNavigation().isDone() && now % 40 != 0) return;
        Vec3 to = DefaultRandomPos.getPos(p, 7, 2);
        if (to != null) p.getNavigation().moveTo(to.x, to.y, to.z, 1);
    }
}
