package sk.realms.elite.architect;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Holder;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.motion.Gesture;
import sk.realms.economy.motion.Motion;
import sk.realms.elite.architect.Architect.Command;
import sk.realms.elite.architect.Architect.Power;
import sk.realms.elite.architect.Architect.Refusal;
import sk.realms.elite.architect.ArchitectNetwork.Effect;
import sk.realms.elite.architect.ArchitectNetwork.Fx;
import sk.realms.elite.architect.ArchitectNetwork.Seen;
import sk.realms.elite.architect.ArchitectNetwork.Sight;
import sk.realms.elite.architect.ArchitectNetwork.Signs;

/**
 * Moci Architekta v teréne: vstup do hlavy, príkaz, úder, uspatie, štít a sen. Zastavená myseľ je len záznam na serveri, nič sa
 * neukladá do postavy, takže po reštarte alebo odpojení je každý hneď voľný.
 */
public final class Psyche {
    /** Najviac koľko ľudí naraz: príkaz, uspatie, mentálny zrak. */
    static final int ORDERED = 3, ASLEEP = 6, SEEN = 8;
    private static final int SIGHT = 30 * 20, SIGHT_RANGE = 20, STUN = 40, IMMUNE = 200, CROWD = 6, PUPPET = 20 * 20, NIGHTMARE = 10;
    private static final float BLOW = 5;
    /** Koho práve zožiera nočná mora a kto ju poslal. */
    private static final Map<UUID, UUID> HAUNTED = new HashMap<>();
    private static boolean gnawing;
    private static final List<Holder<MobEffect>> CLOUDS = List.of(MobEffects.DARKNESS, MobEffects.BLINDNESS, MobEffects.NAUSEA, MobEffects.MINING_FATIGUE);

    private enum State { ORDERED, ASLEEP, DAZED }

    private static final class Held {
        final LivingEntity who;
        final State state;
        final Command command;
        final int until;

        Held(LivingEntity who, State state, Command command, int until) {
            this.who = who;
            this.state = state;
            this.command = command;
            this.until = until;
        }

        boolean frozen() { return state != State.ORDERED || command == Command.STOP; }
    }

    private static final Map<Power, Integer> READY = new EnumMap<>(Power.class);
    private static final Map<UUID, Held> HELD = new HashMap<>();
    /** Hráč, ktorého práve zasiahol úder, je chvíľu odolný. */
    private static final Map<UUID, Integer> SAFE = new HashMap<>();
    private static int shieldUntil, sightUntil;
    private static boolean signed;

    private Psyche() {
    }

    static void reset() {
        READY.clear();
        HELD.clear();
        SAFE.clear();
        HAUNTED.clear();
        shieldUntil = sightUntil = 0;
        signed = false;
    }

    /** Pustí všetky mysle a zhasne štít. */
    static void stop(MinecraftServer server) {
        for (UUID id : new ArrayList<>(HELD.keySet())) free(id, false);
        shieldUntil = sightUntil = 0;
        signs(server);
    }

    static List<Integer> waits(ServerPlayer sp) {
        int now = sp.level().getServer().getTickCount();
        List<Integer> out = new ArrayList<>();
        for (Power p : Power.values()) out.add(sp.getAbilities().instabuild ? 0 : Math.max(0, READY.getOrDefault(p, 0) - now));
        return out;
    }

    static List<Integer> lasts(MinecraftServer server) {
        int now = server.getTickCount();
        List<Integer> out = new ArrayList<>();
        for (Power p : Power.values()) {
            State s = p == Power.ORDER ? State.ORDERED : p == Power.STRIKE ? State.DAZED : p == Power.SLEEP ? State.ASLEEP : null;
            int until = p == Power.SHIELD ? shieldUntil : p == Power.HEAD ? sightUntil : HELD.values().stream().filter(h -> h.state == s).mapToInt(h -> h.until).max().orElse(0);
            out.add(Math.max(0, until - now));
        }
        return out;
    }

    public static boolean shielded() { return shieldUntil > 0; }

    // ------------------------------------------------------------------ použitie

    public static Refusal select(ServerPlayer sp, int power) {
        if (!ArchitectService.is(sp)) return Refusal.NOT_YOURS;
        MinecraftServer server = sp.level().getServer();
        ArchitectService.architect(server).selected = Power.of(power);
        ArchitectService.dirty(server);
        ArchitectService.hud(sp);
        return Refusal.NONE;
    }

    /** Použije vybranú moc. So zakrádaním: hlava zapne mentálny zrak, príkaz sa prepne na ďalší, štít zhasne, sen otvorí okno. */
    public static Refusal use(ServerPlayer sp, boolean sneaking) {
        if (!ArchitectService.is(sp)) return Refusal.NOT_YOURS;
        if (!sp.isAlive() || sp.isSpectator()) return Refusal.NO_TARGET;
        MinecraftServer server = sp.level().getServer();
        Architect a = ArchitectService.architect(server);
        Power p = a.selected;
        int now = server.getTickCount();
        if (sneaking && p == Power.ORDER) {
            a.command = Command.of(a.command.ordinal() + 1);
            ArchitectService.say(sp, "command", net.minecraft.network.chat.Component.translatable("realms_elite.architect.command." + a.command.key()));
            return done(sp);
        }
        if (sneaking && p == Power.HEAD) {
            sightUntil = sightUntil > now ? 0 : now + SIGHT;
            return done(sp);
        }
        if (sneaking && p == Power.SHIELD && shieldUntil > now) {
            shieldUntil = 0;
            signs(server);
            return done(sp);
        }
        LivingEntity at = aim(sp, p.reach);
        if (p == Power.DREAM && (sneaking || at == null)) {
            ArchitectMenu.open(sp, ArchitectMenu.DREAMS);
            return Refusal.NONE;
        }
        if (!sp.getAbilities().instabuild && READY.getOrDefault(p, 0) > now) return ArchitectService.refuse(sp, Refusal.COOLDOWN);
        Refusal r = switch (p) {
            case HEAD -> enter(sp, at);
            case ORDER -> order(sp, at, a.command);
            case STRIKE -> strike(sp);
            case SLEEP -> sleep(sp, at);
            case SHIELD -> shield(sp);
            case DREAM -> dream(sp, at);
        };
        if (r != Refusal.NONE) return ArchitectService.refuse(sp, r);
        Motion.play(sp, switch (p) {
            case HEAD -> Gesture.SPANKY;
            case ORDER -> Gesture.POVEL;
            case STRIKE -> Gesture.ODTLAC;
            case SLEEP -> Gesture.USPI;
            case SHIELD -> Gesture.ZASTAV;
            case DREAM -> Gesture.TKAJ;
        });
        a.used |= 1 << p.ordinal();
        signs(server);
        if (!sp.getAbilities().instabuild) READY.put(p, now + p.wait * 20);
        return done(sp);
    }

    private static Refusal done(ServerPlayer sp) {
        ArchitectService.dirty(sp.level().getServer());
        ArchitectService.hud(sp);
        return Refusal.NONE;
    }

    static @Nullable LivingEntity aim(ServerPlayer sp, int reach) { return sk.realms.elite.judge.Edict.aim(sp, reach); }

    /** Prečo sa táto myseľ nedá osloviť; NONE = dá. */
    private static Refusal open(@Nullable LivingEntity at) {
        if (at == null) return Refusal.NO_TARGET;
        if (ArchitectService.founder(at)) return Refusal.FOUNDER;
        if (at instanceof ServerPlayer p) return p.isCreative() || p.isSpectator() || SAFE.getOrDefault(p.getUUID(), 0) > p.level().getServer().getTickCount() ? Refusal.PLAYER : Refusal.NONE;
        UUID id = ArchitectService.person(at);
        if (id != null) return ArchitectService.owned(at.level().getServer(), id) ? Refusal.OWNED : Refusal.NONE;
        return ArchitectService.instinct(at) < 0 ? Refusal.NO_MIND : Refusal.NONE;
    }

    // ------------------------------------------------------------------ hlava a sen

    static Refusal enter(ServerPlayer sp, @Nullable LivingEntity at) {
        if (at == null) return Refusal.NO_TARGET;
        if (ArchitectService.founder(at)) return Refusal.FOUNDER;
        if (at instanceof ServerPlayer) return Refusal.PLAYER;
        // Tvor bez príbehu nemá čo čítať, jeho hlavu teda Architekt rovno obsadí a tvor bojuje zaňho.
        if (ArchitectService.person(at) == null) {
            Refusal r = open(at);
            if (r != Refusal.NONE) return r;
            if (ArchitectService.resistance(at) >= Architect.FIRM || !(at instanceof Mob m)) return Refusal.FIRM;
            sk.realms.elite.arts.Brawl.puppet(sp, m, PUPPET);
            ArchitectNetwork.around(sp.level(), at.position(), Fx.on(Effect.ENTER, at, sp, 50));
            sound(sp, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 0.7F, 0.7F);
            return Refusal.NONE;
        }
        // Čítať smie aj myseľ, ktorú drží niekto iný; meniť ju nie.
        UUID id = ArchitectService.person(at);
        if (id == null) return Refusal.NO_MIND;
        MinecraftServer server = sp.level().getServer();
        ArchitectService.architect(server).enter(id.toString());
        ArchitectNetwork.around(sp.level(), at.position(), Fx.on(Effect.ENTER, at, sp, 50));
        sound(sp, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 0.7F, 0.7F);
        ArchitectMenu.open(sp, ArchitectMenu.HEAD);
        return Refusal.NONE;
    }

    static Refusal dream(ServerPlayer sp, LivingEntity at) {
        Refusal r = open(at);
        if (r != Refusal.NONE) return r;
        UUID id = ArchitectService.person(at);
        if (id == null) {
            // Obyčajný tvor zaspí hneď a nočná mora ho zožiera zvnútra.
            int ticks = Architect.holds(NIGHTMARE, ArchitectService.resistance(at));
            if (ticks == 0 || !hold(at, State.ASLEEP, Command.STOP, ticks)) return Refusal.FIRM;
            HAUNTED.put(at.getUUID(), sp.getUUID());
            ArchitectNetwork.around(sp.level(), at.position(), Fx.on(Effect.DREAM, at, sp, ticks));
            sound(sp, SoundEvents.AMETHYST_BLOCK_CHIME, 1, 0.6F);
            return Refusal.NONE;
        }
        r = ArchitectService.lay(sp, id, Dream.of(ArchitectService.architect(sp.level().getServer()).draft));
        if (r != Refusal.NONE) return r;
        ArchitectNetwork.around(sp.level(), at.position(), Fx.on(Effect.DREAM, at, sp, 80));
        sound(sp, SoundEvents.AMETHYST_BLOCK_CHIME, 1, 0.6F);
        ArchitectService.say(sp, "dream.laid", at.getDisplayName());
        return r;
    }

    // ------------------------------------------------------------------ príkaz, úder, uspatie, štít

    /** Mysle okolo bodu, najbližšia prvá; len tie, ktoré sa naozaj dajú osloviť. */
    private static List<LivingEntity> crowd(ServerPlayer sp, LivingEntity from, double r) {
        return sp.level().getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(r), e -> e.isAlive() && e != sp && e.distanceToSqr(from) <= r * r && open(e) == Refusal.NONE)
                .stream().sorted(Comparator.comparingDouble(from::distanceToSqr)).toList();
    }

    /** Príkaz dostane ten, na koho sa pozerá, a dvaja, čo stoja pri ňom. Silný odpor príkaz skráti alebo odmietne. */
    static Refusal order(ServerPlayer sp, @Nullable LivingEntity at, Command c) {
        Refusal r = open(at);
        if (r != Refusal.NONE) return r;
        if (ArchitectService.resistance(at) >= Architect.FIRM) return Refusal.FIRM;
        int n = 0;
        for (LivingEntity e : crowd(sp, at, CROWD)) {
            int ticks = Architect.holds(Power.ORDER.lasts, ArchitectService.resistance(e));
            if (ticks == 0 || !hold(e, State.ORDERED, c, ticks)) continue;
            ArchitectNetwork.around(sp.level(), e.position(), Fx.on(Effect.ORDER, e, sp, 40));
            if (++n == ORDERED) break;
        }
        sound(sp, SoundEvents.ILLUSIONER_CAST_SPELL, 1, 0.6F);
        return n > 0 ? Refusal.NONE : Refusal.FIRM;
    }

    /** Zlomí sústredenie každému naokolo a tlak v hlave ho aj zraní; platí na hráča, zviera aj nemŕtveho. */
    static Refusal strike(ServerPlayer sp) {
        ServerLevel level = sp.level();
        int now = level.getServer().getTickCount(), r = Power.STRIKE.reach;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(r), x -> x != sp && x.isAlive() && x.distanceToSqr(sp) <= r * r)) {
            if (e instanceof ServerPlayer p) {
                if (ArchitectService.founder(p) || p.isCreative() || p.isSpectator() || !sp.canHarmPlayer(p) || SAFE.getOrDefault(p.getUUID(), 0) > now) continue;
                SAFE.put(p.getUUID(), now + IMMUNE);
                p.hurtServer(level, level.damageSources().indirectMagic(sp, sp), BLOW);
                p.stopUsingItem();
                p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, STUN, 3, false, false));
                p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, STUN, 4, false, false));
            } else if (e instanceof Mob m && sk.realms.elite.arts.Arts.prey(sp, m)) {
                m.hurtServer(level, level.damageSources().indirectMagic(sp, sp), BLOW);
                if (ArchitectService.resistance(m) < Architect.FIRM) hold(m, State.DAZED, Command.STOP, Power.STRIKE.lasts * 20);
            }
        }
        ArchitectNetwork.around(level, sp.position(), Fx.on(Effect.STRIKE, sp, sp, 30));
        sound(sp, SoundEvents.WARDEN_SONIC_BOOM, 0.6F, 1.5F);
        return Refusal.NONE;
    }

    static Refusal sleep(ServerPlayer sp, @Nullable LivingEntity at) {
        Refusal r = open(at);
        if (r != Refusal.NONE) return r;
        int n = 0;
        for (LivingEntity e : crowd(sp, at, CROWD)) {
            int ticks = Architect.holds(Power.SLEEP.lasts, ArchitectService.resistance(e));
            if (ticks == 0 || !hold(e, State.ASLEEP, Command.STOP, ticks)) continue;
            ArchitectNetwork.around(sp.level(), e.position(), Fx.on(Effect.SLEEP, e, sp, 40));
            if (++n == ASLEEP) break;
        }
        sound(sp, SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 0.5F);
        return n > 0 ? Refusal.NONE : Refusal.FIRM;
    }

    static Refusal shield(ServerPlayer sp) {
        shieldUntil = sp.level().getServer().getTickCount() + Power.SHIELD.lasts * 20;
        sound(sp, SoundEvents.BEACON_ACTIVATE, 0.8F, 1.3F);
        clear(sp);
        signs(sp.level().getServer());
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ zastavené mysle

    private static boolean hold(LivingEntity e, State s, Command c, int ticks) {
        if (e instanceof ServerPlayer p) {
            // Hráčovi server telo nezastaví, preto mu oťažejú nohy; chvíľu potom je odolný.
            int t = Math.min(ticks, 60);
            SAFE.put(p.getUUID(), p.level().getServer().getTickCount() + t + IMMUNE);
            p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, t, 6, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, t, 4, false, false));
            if (s == State.ASLEEP) p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, t, 0, false, false));
            return true;
        }
        Held old = HELD.get(e.getUUID());
        // Úder nezruší spánok ani príkaz, ktorý už drží.
        if (old != null && s == State.DAZED) return false;
        if (old != null) free(e.getUUID(), false);
        HELD.put(e.getUUID(), new Held(e, s, c, e.level().getServer().getTickCount() + ticks));
        if (e instanceof Mob m) {
            m.setTarget(null);
            m.getNavigation().stop();
            m.setAggressive(false);
        }
        e.setDeltaMovement(0, Math.min(0, e.getDeltaMovement().y), 0);
        if (s == State.ASLEEP) e.setPose(Pose.SLEEPING);
        return true;
    }

    private static void free(UUID id, boolean show) {
        Held h = HELD.remove(id);
        HAUNTED.remove(id);
        if (h == null || h.who.isRemoved()) return;
        if (h.state == State.ASLEEP) h.who.setPose(Pose.STANDING);
        if (show && h.who.level() instanceof ServerLevel l) ArchitectNetwork.around(l, h.who.position(), Fx.on(Effect.FREE, h.who, h.who, 24));
    }

    static boolean holds(Entity e) { return HELD.containsKey(e.getUUID()); }

    static boolean asleep(Entity e) { return HELD.get(e.getUUID()) instanceof Held h && h.state == State.ASLEEP; }

    /** Postava, ktorej myseľ stojí, tento tik nič nespraví. */
    static boolean frozen(Entity e) {
        if (HELD.isEmpty()) return false;
        Held h = HELD.get(e.getUUID());
        if (h == null || !h.frozen() || !h.who.isAlive() || h.who != e || !e.onGround()) return false;
        // Bez vlastného tiku by po prvej rane ostala nezraniteľná.
        if (e.invulnerableTime > 0) e.invulnerableTime--;
        if (h.who.hurtTime > 0) h.who.hurtTime--;
        return true;
    }

    /** Rana prebudí aj zlomí príkaz; po údere ostáva omráčený až do konca. */
    static void hurt(Entity e) {
        Held h = HELD.get(e.getUUID());
        if (h != null && h.state != State.DAZED && !gnawing) {
            free(e.getUUID(), true);
            signs(e.level().getServer());
        }
    }

    // ------------------------------------------------------------------ tik

    static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        boolean changed = false;
        for (Iterator<Held> it = new ArrayList<>(HELD.values()).iterator(); it.hasNext(); ) {
            Held h = it.next();
            if (h.who.isRemoved() || !h.who.isAlive()) HELD.remove(h.who.getUUID());
            else if (now >= h.until) free(h.who.getUUID(), h.state != State.DAZED);
            else {
                if (h.who instanceof Mob m) {
                    if (m.getTarget() != null) m.setTarget(null);
                    if (h.state == State.ORDERED && h.command == Command.LEAVE && now % 10 == 0) leave(server, m);
                }
                continue;
            }
            changed = true;
        }
        if (now % 20 == 0 && !HAUNTED.isEmpty()) {
            gnawing = true;
            for (Map.Entry<UUID, UUID> n : new ArrayList<>(HAUNTED.entrySet())) {
                Held h = HELD.get(n.getKey());
                ServerPlayer by = server.getPlayerList().getPlayer(n.getValue());
                if (h == null || by == null || !(h.who.level() instanceof ServerLevel l)) HAUNTED.remove(n.getKey());
                else h.who.hurtServer(l, l.damageSources().indirectMagic(by, by), 3);
            }
            gnawing = false;
        }
        ServerPlayer sp = now % 10 == 0 || changed ? ArchitectService.player(server) : null;
        if (now % 20 == 0) {
            ArchitectService.dawn(server);
            SAFE.values().removeIf(t -> t <= now);
        }
        if (shieldUntil > 0 && now >= shieldUntil) {
            shieldUntil = 0;
            changed = true;
        }
        if (sp == null) return;
        if (shieldUntil > 0) clear(sp);
        if (now % 10 == 0) look(sp, now);
        if (changed || signed && now % 20 == 0 || shieldUntil > 0 && now % 20 == 0) signs(server);
        if (changed) ArchitectService.hud(sp);
    }

    private static void leave(MinecraftServer server, Mob m) {
        ServerPlayer sp = ArchitectService.player(server);
        if (sp == null || sp.level() != m.level() || m.distanceToSqr(sp) > 32 * 32) return;
        if (m instanceof PathfinderMob p) {
            Vec3 to = DefaultRandomPos.getPosAway(p, 16, 5, sp.position());
            if (to != null && (p.getNavigation().isDone() || p.tickCount % 40 == 0)) p.getNavigation().moveTo(to.x, to.y, to.z, 1.2);
        }
    }

    /** V kruhu štítu sa rozplynie všetko, čo zahmlieva myseľ hráčov aj ľudí. */
    private static void clear(ServerPlayer sp) {
        int r = Power.SHIELD.reach;
        for (LivingEntity e : sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(r), x -> true))
            if (e.distanceToSqr(sp) <= r * r) for (Holder<MobEffect> c : CLOUDS) e.removeEffect(c);
    }

    /** Čo Architekt vníma: vždy toho, na koho sa pozerá, so zapnutým zrakom aj ostatných naokolo. */
    private static void look(ServerPlayer sp, int now) {
        LivingEntity aim = aim(sp, Power.ORDER.reach);
        if (aim != null && ArchitectService.resistance(aim) < 0) aim = null;
        List<LivingEntity> list = new ArrayList<>();
        if (aim != null) list.add(aim);
        if (sightUntil > now) for (LivingEntity e : sp.level().getEntitiesOfClass(LivingEntity.class, sp.getBoundingBox().inflate(SIGHT_RANGE), x -> x != sp && x.isAlive() && ArchitectService.resistance(x) >= 0)
                .stream().sorted(Comparator.comparingDouble(sp::distanceToSqr)).limit(SEEN).toList()) if (e != aim) list.add(e);
        List<Seen> out = new ArrayList<>();
        for (LivingEntity e : list) out.add(seen(e));
        ArchitectNetwork.send(sp, new Sight(aim == null ? -1 : 0, out));
    }

    private static Seen seen(LivingEntity e) {
        MinecraftServer server = e.level().getServer();
        UUID id = ArchitectService.person(e);
        Folk.Person p = id == null ? null : Folk.find(server, id);
        Mind.Feeling f = id == null ? null : Minds.of(server, id).strongest(Minds.day(server));
        String name = p == null ? "#" + e.getType().getDescriptionId() : p.name();
        return new Seen(e.getId(), name, f == null ? -1 : f.emotion.ordinal(), f == null ? 0 : (int) Math.round(f.at(Minds.day(server))), ArchitectService.resistance(e));
    }

    static void signs(MinecraftServer server) {
        ServerPlayer him = ArchitectService.player(server);
        boolean any = false;
        for (ServerPlayer to : server.getPlayerList().getPlayers()) {
            Map<Integer, Integer> on = new HashMap<>();
            for (Held h : HELD.values()) if (h.who.level() == to.level() && h.who.distanceToSqr(to) < 64 * 64)
                on.merge(h.who.getId(), h.state == State.ORDERED ? Signs.ORDERED : h.state == State.ASLEEP ? Signs.ASLEEP : Signs.DAZED, (x, y) -> x | y);
            if (him != null && shieldUntil > 0 && him.level() == to.level()) {
                on.merge(him.getId(), Signs.SHIELD, (x, y) -> x | y);
                if (to == him) for (LivingEntity e : him.level().getEntitiesOfClass(LivingEntity.class, him.getBoundingBox().inflate(Power.SHIELD.reach))) {
                    UUID id = ArchitectService.person(e);
                    if (id != null && ArchitectService.touched(server, id)) on.merge(e.getId(), Signs.TOUCHED, (x, y) -> x | y);
                }
            }
            any |= !on.isEmpty();
            if (signed || !on.isEmpty()) ArchitectNetwork.send(to, new Signs(on));
        }
        signed = any;
    }

    private static void sound(ServerPlayer sp, SoundEvent s, float volume, float pitch) { sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), s, SoundSource.PLAYERS, volume, pitch); }

    /** Zruší čakanie mocí (skúšky). */
    static void rested() { READY.clear(); }
}
