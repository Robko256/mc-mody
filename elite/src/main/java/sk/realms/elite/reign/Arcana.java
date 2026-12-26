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

    private static void show(ServerLevel level, int kind, double x, double y, double z, double dx, double dy, double dz, Act what, int n) {
        PlumeNetwork.Glimpse g = new PlumeNetwork.Glimpse(kind, x, y, z, (float) dx, (float) dy, (float) dz, what.ordinal(), n);
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(x, y, z) < 80 * 80) PlumeNetwork.send(p, g);
    }

    /** Vlna do kruhu: mory a perá letia nad zemou, kamene a ľad z nej vyrastú. */
    public static void ring(ServerLevel level, Vec3 at, Act what, double r) { show(level, PlumeNetwork.Glimpse.RING, at.x, at.y, at.z, r, 0, 0, what, 1); }

    /** Kŕdeľ, ktorý sa z miesta rozletí; ťažké veci vyletia a spadnú na zem. */
    public static void burst(net.minecraft.world.level.Level level, Act what, double x, double y, double z, int n, double spread) {
        if (!(level instanceof ServerLevel l)) return;
        // Ako hlboko pod výjavom je zem.
        int down = 0;
        BlockPos at = BlockPos.containing(x, y, z);
        while (down < 5 && l.getBlockState(at.below(down)).getCollisionShape(l, at.below(down)).isEmpty()) down++;
        show(l, PlumeNetwork.Glimpse.BURST, x, y, z, spread, Math.max(0.1, y - (at.getY() - down + 1) - 0.1), 0, what, Math.clamp(n, 1, 14));
    }

    /** Preletí z jedného miesta do druhého. */
    public static void fly(ServerLevel level, Vec3 a, Vec3 b, Act what) { show(level, PlumeNetwork.Glimpse.FLY, a.x, a.y, a.z, b.x - a.x, b.y - a.y, b.z - a.z, what, 1); }

    /** Vytrhnutý blok: celý vletí do papule, alebo odletí a dopadne na zem. */
    static void block(ServerLevel level, BlockPos at, net.minecraft.world.level.block.state.BlockState st, Vec3 way, boolean eaten) {
        PlumeNetwork.Glimpse g = new PlumeNetwork.Glimpse(PlumeNetwork.Glimpse.BLOCK, at.getX(), at.getY(), at.getZ(), (float) way.x, (float) way.y, (float) way.z, net.minecraft.world.level.block.Block.getId(st), eaten ? 0 : 1);
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(at.getX(), at.getY(), at.getZ()) < 96 * 96) PlumeNetwork.send(p, g);
    }

    /** Reťaz alebo niť napnutá medzi dvoma miestami. */
    public static void chain(ServerLevel level, Vec3 a, Vec3 b, Act what) { show(level, PlumeNetwork.Glimpse.CHAIN, a.x, a.y, a.z, b.x - a.x, b.y - a.y, b.z - a.z, what, 1); }

    /** Výjav na jednom mieste; {@code tilt} = náklon v stupňoch. */
    public static void play(ServerLevel level, Vec3 at, Act what, float yaw, double scale, float tilt) { show(level, PlumeNetwork.Glimpse.PLAY, at.x, at.y, at.z, yaw, scale, tilt, what, 1); }

    public static void play(ServerLevel level, Vec3 at, Act what) { play(level, at, what, level.getRandom().nextInt(360), 1, 0); }

    /** Perá vejára: s nulovým smerom na všetky strany, inak vo vejári pred ním. */
    public static void feathers(ServerLevel level, Vec3 at, Vec3 way, int n) { show(level, PlumeNetwork.Glimpse.FAN, at.x, at.y, at.z, way.x, way.y, way.z, Act.PERO, n); }

    static void sound(ServerLevel level, Vec3 at, SoundEvent s, float volume, float pitch) { level.playSound(null, BlockPos.containing(at), s, SoundSource.PLAYERS, volume, pitch); }
}
