package sk.realms.economy.mind;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.content.Gesture;

/**
 * Ako sa človek na ulici zachová, keď okolo prejde hráč: kto ho má rád, zakýva, kto sa bojí, cúvne, kto sa hnevá, pohrozí päsťou.
 * Rozhoduje len myseľ človeka ({@link Minds}); nič sa neukladá a jeden človek reaguje na jedného hráča najviac raz za minútu.
 */
public final class Reactions {
    public enum Kind { NONE, WAVE, FEAR, ANGER }

    /** Od akej sily strachu a hnevu voči hráčovi je to vidieť. */
    public static final int AFRAID = 30, ANGRY = 35;
    private static final double RANGE = 7;
    private static final int PAUSE = 1_200;

    /** Kedy (herný čas) smie tento človek reagovať na hráča znova. Drží ho telo. */
    public static final class Seen {
        private final Map<UUID, Long> next = new HashMap<>();
        /** Pred kým práve cúva a dokedy. */
        public @Nullable ServerPlayer from;
        public long until;
    }

    private Reactions() {
    }

    /** Čo by človek spravil; {@code armed} = hráč drží zbraň. */
    public static Kind kind(Mind m, UUID id, String me, boolean armed, long day) {
        int fear = m.level(Emotion.FEAR, me, day), anger = Math.max(m.level(Emotion.ANGER, me, day), m.level(Emotion.REVENGE, me, day));
        if (armed && m.trait(id, Trait.COURAGE) < 45 && m.tie(me).trust < PersonTalk.OPEN) fear = Math.max(fear, AFRAID);
        if (fear >= AFRAID && fear >= anger - (50 - m.trait(id, Trait.COURAGE)) / 2) return Kind.FEAR;
        if (anger >= ANGRY) return Kind.ANGER;
        return m.tie(me).trust >= PersonTalk.OPEN || m.tie(me).affection >= PersonTalk.OPEN ? Kind.WAVE : Kind.NONE;
    }

    public static boolean armed(LivingEntity p) {
        ItemStack s = p.getMainHandItem();
        return s.is(ItemTags.SWORDS) || s.is(ItemTags.AXES) || s.is(ItemTags.SPEARS);
    }

    /** Volá telo človeka párkrát za sekundu. Vráti, čo práve spravil. */
    public static Kind look(ServerLevel level, LivingEntity body, UUID id, Seen seen) {
        ServerPlayer near = null;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.isInvisible() || p.distanceToSqr(body) > RANGE * RANGE) continue;
            if (near == null || p.distanceToSqr(body) < near.distanceToSqr(body)) near = p;
        }
        long now = level.getGameTime();
        if (near == null || seen.next.getOrDefault(near.getUUID(), 0L) > now || !body.hasLineOfSight(near)) return Kind.NONE;
        Kind k = kind(Minds.of(level.getServer(), id), id, Minds.guise(near).id(), armed(near), Minds.day(level.getServer()));
        if (k == Kind.NONE) return k;
        if (seen.next.size() > 16) seen.next.values().removeIf(t -> t < now);
        seen.next.put(near.getUUID(), now + PAUSE + body.getRandom().nextInt(PAUSE / 2));
        float yaw = (float) Math.toDegrees(Math.atan2(body.getX() - near.getX(), near.getZ() - body.getZ()));
        body.setYHeadRot(yaw);
        if (k == Kind.FEAR) {
            seen.from = near;
            seen.until = now + 60;
        }
        act(level, body, k == Kind.WAVE ? Gesture.WAVE : k == Kind.FEAR ? Gesture.COWER : Gesture.FIST, k == Kind.WAVE ? SoundEvents.VILLAGER_YES : SoundEvents.VILLAGER_NO);
        return k;
    }

    /** Gesto so zvukom; hlas je pri každom človeku trochu iný. */
    public static void act(ServerLevel level, LivingEntity body, Gesture g, @Nullable SoundEvent voice) {
        g.play(body);
        if (voice != null) level.playSound(null, body.blockPosition(), voice, SoundSource.NEUTRAL, .7F, .85F + Math.floorMod(body.getUUID().hashCode(), 40) / 100F);
    }
}
