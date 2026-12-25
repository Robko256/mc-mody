package sk.realms.religion.world;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import sk.realms.economy.content.BuildingContent;
import sk.realms.economy.content.VenueVisitor;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.content.Cultist;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.CultData;
import sk.realms.religion.crypt.Crypt;
import sk.realms.religion.crypt.CryptPlan;

/** Ľudia v krypte: telá stoja len vtedy, keď je nablízku hráč, a neukladajú sa. Pred zakladateľom všetci pokľaknú. */
public final class CryptLife {
    private static final int SEEN = 48;
    private static final Map<String, LivingEntity> BODIES = new HashMap<>();

    private CryptLife() {
    }

    static void reset() { BODIES.clear(); }

    public static void tick(MinecraftServer server) {
        Cult c = CultData.get(server).cult();
        Cult.Site s = c.site;
        ServerLevel level = s == null || s.built < 1 ? null : Crypt.level(server, s);
        Vec3 heart = s == null ? Vec3.ZERO : Crypt.pos(s, .5, CryptPlan.FLOOR + 1, 24.5);
        if (level == null || level.players().stream().noneMatch(p -> p.distanceToSqr(heart) < SEEN * SEEN) || !level.isLoaded(net.minecraft.core.BlockPos.containing(heart))) {
            clear();
            return;
        }
        ServerPlayer god = CultService.god(server);
        boolean kneel = god != null && god.level() == level && Crypt.inside(s, level, god.position());
        Map<String, Boolean> now = new HashMap<>();
        List<CryptPlan.Stand> places = Crypt.stands(s);
        for (int i = 0; i < c.members.size() && i < places.size(); i++) {
            Cult.Member m = c.members.get(i);
            if (m.silent) continue;
            Cultist b = (Cultist) body(level, "m" + m.id, () -> CultContent.CULTIST.get().create(level, EntitySpawnReason.EVENT));
            if (b == null) continue;
            b.person = m.uuid();
            b.role(m.rank.ordinal());
            if (b.kneels() != kneel && kneel && i == 0) level.playSound(null, b.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.NEUTRAL, 1, .5F);
            b.kneel(kneel);
            stand(b, s, places.get(i), god != null && kneel && i == 0 ? god.position() : null);
            now.put("m" + m.id, true);
        }
        for (int i = 0; i < c.subjects.size(); i++) {
            Cult.Subject x = c.subjects.get(i);
            VenueVisitor b = (VenueVisitor) body(level, "s" + x.id, () -> BuildingContent.VISITOR.get().create(level, EntitySpawnReason.EVENT));
            if (b == null) continue;
            b.person = x.uuid();
            stand(b, s, CryptPlan.subject(s.built, i), null);
            if (x.ripe()) level.sendParticles(ParticleTypes.WITCH, b.getX(), b.getY() + 1.6, b.getZ(), 2, .3, .3, .3, 0);
            now.put("s" + x.id, true);
        }
        BODIES.entrySet().removeIf(e -> {
            if (now.containsKey(e.getKey())) return false;
            e.getValue().discard();
            return true;
        });
    }

    private static void clear() {
        if (BODIES.isEmpty()) return;
        BODIES.values().forEach(LivingEntity::discard);
        BODIES.clear();
    }

    private static @org.jspecify.annotations.Nullable LivingEntity body(ServerLevel level, String key, java.util.function.Supplier<? extends net.minecraft.world.entity.Mob> make) {
        LivingEntity old = BODIES.get(key);
        if (old != null && !old.isRemoved() && old.level() == level) return old;
        net.minecraft.world.entity.Mob b = make.get();
        if (b == null) return null;
        // Tvár človeka je vždy tá istá, lebo ju určuje jeho ID.
        b.setUUID(UUID.nameUUIDFromBytes(("realms_religion:" + key).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        b.setNoAi(true);
        b.setNoGravity(true);
        b.setSilent(true);
        b.setInvulnerable(true);
        b.snapTo(0, 0, 0);
        BODIES.put(key, b);
        return b;
    }

    private static void stand(LivingEntity b, Cult.Site s, CryptPlan.Stand at, @org.jspecify.annotations.Nullable Vec3 look) {
        Vec3 p = Crypt.pos(s, at.x(), at.y(), at.z());
        float yaw = Crypt.yaw(s) + (at.look() > 0 ? 0 : at.look() < 0 ? 180 : at.x() < 0 ? -90 : 90);
        if (look != null && look.distanceToSqr(p) > 1) yaw = (float) Math.toDegrees(Math.atan2(p.x - look.x, look.z - p.z));
        b.snapTo(p.x, p.y, p.z, yaw, 0);
        b.setYHeadRot(yaw);
        b.setYBodyRot(yaw);
        if (!b.isAddedToLevel()) ((ServerLevel) b.level()).addFreshEntity(b);
    }

    /** Obrad: zvon, mory zo svetla a plameň nad oltárom. */
    static void rite(MinecraftServer server) {
        Cult.Site s = CultData.get(server).cult().site;
        ServerLevel level = s == null ? null : Crypt.level(server, s);
        if (level == null) return;
        Vec3 at = Crypt.pos(s, .5, CryptPlan.FLOOR + 3, s.built > 1 ? 31.5 : 20.5);
        level.playSound(null, net.minecraft.core.BlockPos.containing(at), SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 2, .7F);
        level.sendParticles(ParticleTypes.WITCH, at.x, at.y, at.z, 80, 1.6, 1.2, 1.6, .1);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 30, .8, .3, .8, .03);
    }
}
