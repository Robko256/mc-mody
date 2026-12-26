package sk.realms.elite.reign;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.core.Reign;
import sk.realms.elite.core.Reign.Servant;
import sk.realms.elite.world.EliteService;

/** Spoločné nástroje mocí: znehybnenie, zabudnutie, účinky, obrazy a zvuky, a kto je pred nimi chránený. */
public final class Arcana {
    private static final Identifier HELD = Identifier.fromNamespaceAndPath(RealmsElite.MODID, "held");
    /** Znehybnené tvory a tik, keď povolí; premenlivé, do sveta sa neukladá. */
    private static final Map<LivingEntity, Integer> STILL = new HashMap<>();

    private Arcana() {
    }

    static void reset() {
        STILL.clear();
    }

    // ------------------------------------------------------------------ ľudia

    /** Vymaže z pamäti posledné dni a s nimi aj city, ktoré v nich vznikli. */
    static void forget(MinecraftServer server, UUID id, int days) {
        long from = Minds.day(server) - days;
        Mind m = Minds.edit(server, id);
        m.memories.removeIf(x -> x.day >= from);
        m.feelings.removeIf(f -> f.day >= from && !f.imposed);
        m.talked.values().removeIf(d -> d >= from);
    }

    // ------------------------------------------------------------------ telá

    static boolean protectedFrom(MinecraftServer server, LivingEntity e) { return e instanceof FormEntity || EliteService.order(server).seats.contains(e.getUUID().toString()) || Possession.husk(e); }

    static List<LivingEntity> around(ServerLevel level, Vec3 at, double r, @Nullable Entity not) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r, 6, r), e -> e != not && e.isAlive() && !e.isSpectator() && !(e instanceof ServerPlayer p && p.isCreative())
                && !protectedFrom(level.getServer(), e) && Folk.of(e) == null && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand) && !(e instanceof sk.realms.elite.world.InsectEntity));
    }

    static void effect(LivingEntity e, Holder<MobEffect> effect, int seconds, int level) { e.addEffect(new MobEffectInstance(effect, seconds * 20, level, false, true)); }

    /** Znehybní tvora alebo hráča; povolí samo, aj keď ten, kto ho drží, zmizne. */
    static void still(LivingEntity e, int seconds) {
        MinecraftServer server = e.level().getServer();
        if (server == null) return;
        hold(e, true);
        STILL.merge(e, server.getTickCount() + seconds * 20, Math::max);
    }

    static void unstill(LivingEntity e) { if (STILL.remove(e) != null) hold(e, false); }

    public static boolean held(Entity e) { return e instanceof LivingEntity l && STILL.containsKey(l); }

    private static void hold(LivingEntity e, boolean on) {
        for (Holder<Attribute> a : List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH, Attributes.FLYING_SPEED)) {
            var i = e.getAttribute(a);
            if (i == null) continue;
            i.removeModifier(HELD);
            if (on) i.addTransientModifier(new AttributeModifier(HELD, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    static void move(LivingEntity e, Vec3 to) {
        e.teleportTo(to.x, to.y, to.z);
        e.resetFallDistance();
    }

    static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        STILL.entrySet().removeIf(x -> {
            if (!x.getKey().isRemoved() && x.getValue() > now) return false;
            hold(x.getKey(), false);
            return true;
        });
    }

    // ------------------------------------------------------------------ obraz a zvuk

    static void ring(ServerLevel level, Vec3 at, int color, double r) {
        show(level, new PlumeNetwork.Glimpse(PlumeNetwork.Glimpse.RING, at.x, at.y + 0.1, at.z, (float) r, 0, 0, color, 1));
    }

    static void cloud(ServerLevel level, Vec3 at, int color, double r, int n) { burst(level, color, at.x, at.y + 1.2, at.z, n, r / 2); }

    /** Kŕdeľ môr, ktorý sa z miesta rozletí. Namiesto prachu: pár tvarov, ktoré sa hýbu, nie stovky bodiek (docs/elite/14). */
    static void burst(net.minecraft.world.level.Level level, int color, double x, double y, double z, int n, double spread) {
        if (level instanceof ServerLevel l) show(l, new PlumeNetwork.Glimpse(PlumeNetwork.Glimpse.MOTHS, x, y, z, (float) spread, 0, 0, color, Math.clamp(n / 6, 1, 10)));
    }

    /** Vlákno, ktoré z jedného miesta šľahne do druhého. */
    static void line(ServerLevel level, Vec3 a, Vec3 b, int color) { show(level, new PlumeNetwork.Glimpse(PlumeNetwork.Glimpse.THREAD, a.x, a.y, a.z, (float) (b.x - a.x), (float) (b.y - a.y), (float) (b.z - a.z), color, 1)); }

    /** Perá vejára: s nulovým smerom na všetky strany, inak vo vejári pred ním. */
    static void feathers(ServerLevel level, Vec3 at, Vec3 way, int n) { show(level, new PlumeNetwork.Glimpse(PlumeNetwork.Glimpse.FEATHERS, at.x, at.y, at.z, (float) way.x, (float) way.y, (float) way.z, ReignService.BLUE, n)); }

    private static void show(ServerLevel level, PlumeNetwork.Glimpse g) { for (ServerPlayer p : level.players()) if (p.distanceToSqr(g.x(), g.y(), g.z()) < 80 * 80) PlumeNetwork.send(p, g); }

    static void line(ServerLevel level, Vec3 a, Vec3 b, ParticleOptions p) {
        int n = (int) a.distanceTo(b) + 1;
        for (int i = 0; i <= n; i++) level.sendParticles(p, a.x + (b.x - a.x) * i / n, a.y + (b.y - a.y) * i / n + Math.sin(Math.PI * i / n), a.z + (b.z - a.z) * i / n, 1, 0.04, 0.04, 0.04, 0);
    }

    static void sound(ServerLevel level, Vec3 at, SoundEvent s, float volume, float pitch) { level.playSound(null, BlockPos.containing(at), s, SoundSource.PLAYERS, volume, pitch); }
}
