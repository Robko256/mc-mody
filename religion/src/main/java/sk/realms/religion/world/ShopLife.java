package sk.realms.religion.world;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import sk.realms.economy.content.BuildingContent;
import sk.realms.economy.content.VenueVisitor;
import sk.realms.religion.content.CultContent;
import sk.realms.religion.content.Cultist;
import sk.realms.religion.core.Cult;
import sk.realms.religion.crypt.Crypt;
import sk.realms.religion.crypt.CryptPlan;
import sk.realms.religion.crypt.Shop;
import sk.realms.religion.crypt.ShopPlan;

/** Ľudia v krycom obchode: vpredu obyčajný predavač, za závesom biskup so strážcom. Pred cudzím sa biskup so strážcom rozplynie. */
public final class ShopLife {
    private static final int SEEN = 40;
    private static final Map<Integer, ShopLife> LIVES = new HashMap<>();
    private final Map<String, LivingEntity> bodies = new HashMap<>();
    private boolean inside, hidden;

    private ShopLife() {
    }

    static void reset() { LIVES.clear(); }

    private void clear() {
        bodies.values().forEach(LivingEntity::discard);
        bodies.clear();
    }

    /** Raz za sekundu. */
    public static void tick(MinecraftServer server, Cult c) { LIVES.computeIfAbsent(c.seat, x -> new ShopLife()).second(server, c); }

    private void second(MinecraftServer server, Cult c) {
        Cult.Site s = c.city;
        ServerLevel level = s == null || s.built < 1 ? null : Shop.level(server, s);
        Vec3 heart = level == null ? Vec3.ZERO : Crypt.pos(s, .5, 2, 7);
        if (level == null || level.players().stream().noneMatch(p -> p.distanceToSqr(heart) < SEEN * SEEN)) {
            clear();
            inside = hidden = false;
            return;
        }
        ServerPlayer god = CultService.god(server, c), stranger = null;
        for (ServerPlayer p : level.players()) if (p != god && !CultService.god(p) && !p.isSpectator() && Shop.back(s, level, p.position())) stranger = p;
        boolean here = god != null && god.level() == level && Shop.back(s, level, god.position()), hide = stranger != null && !here;
        if (hide && !hidden) {
            String who = stranger.getGameProfile().name();
            c.report(c.day, "stranger.shop", who);
            CultService.dirty(server);
            if (god != null) CultService.say(god, "report.stranger.shop", who);
            for (LivingEntity b : bodies.values()) if (b instanceof Cultist) level.sendParticles(ParticleTypes.SMOKE, b.getX(), b.getY() + 1, b.getZ(), 25, .3, .6, .3, .01);
            level.playSound(null, stranger.blockPosition(), CultContent.WINGS.get(), SoundSource.AMBIENT, 1, .8F);
        }
        hidden = hide;
        if (here && !inside && c.seated()) CultService.say(god, "voice.bishop");
        inside = here;
        Set<String> now = new HashSet<>();
        for (Cult.Member m : c.members) {
            CryptPlan.Stand at = m.silent || c.busy(m.id) ? null : Shop.stand(c, m);
            boolean seller = at == ShopPlan.SELLER;
            if (at == null || hide && !seller) continue;
            LivingEntity b;
            if (seller) {
                b = CryptLife.body(bodies, level, "c" + m.id, () -> BuildingContent.VISITOR.get().create(level, EntitySpawnReason.EVENT));
                if (b instanceof VenueVisitor v) v.person = m.uuid();
            } else b = CryptLife.cultist(bodies, level, c, "c", m);
            if (b == null) continue;
            now.add("c" + m.id);
            CryptLife.stand(b, s, at, here && !seller ? god.position() : null);
            if (here && b instanceof Cultist x) x.greet(Math.sqrt(x.distanceToSqr(god)));
        }
        bodies.entrySet().removeIf(e -> {
            if (now.contains(e.getKey())) return false;
            e.getValue().discard();
            return true;
        });
    }
}
