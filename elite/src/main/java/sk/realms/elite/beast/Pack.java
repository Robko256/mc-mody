package sk.realms.elite.beast;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreathAirGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.beast.Beast.Breed;
import sk.realms.elite.beast.Beastlord.Command;
import sk.realms.elite.beast.Beastlord.Friend;
import sk.realms.elite.beast.Beastlord.Refusal;
import sk.realms.elite.beast.Beastlord.State;

/**
 * Telá svorky. Člen je skutočné zviera s putom {@link Kin}: doma je celé uložené v zázname, vo svete žije ďalej ono samo, takže má
 * vždy to isté meno, zdravie aj jazvy. O cieľoch sa rozhoduje raz za pol sekundy pre všetkých naraz.
 */
public final class Pack {
    private static final int THREAT = 24, POST = 16, FAR = 32, LOSE = 56;
    static final DustParticleOptions EMBER = new DustParticleOptions(0xFF7A22, 1.1F);
    private static final Map<Integer, Mob> LOADED = new HashMap<>();
    /** Na koho má svorka ísť a dokedy; votrelci na území k nim pribudnú sami. */
    private static final Map<LivingEntity, Integer> MARKED = new HashMap<>();
    private static @Nullable Vec3 post;
    private static boolean ordering;

    private Pack() {
    }

    static void reset() {
        LOADED.clear();
        MARKED.clear();
        post = null;
        ordering = false;
    }

    private static Beastlord lord(MinecraftServer server) { return BeastService.record(server); }

    public static @Nullable Mob body(int friend) { return LOADED.get(friend); }

    public static List<Mob> loaded() { return List.copyOf(LOADED.values()); }

    static boolean ordering() { return ordering; }

    private static int health(Mob m) { return Math.max(1, Math.round(m.getHealth() * 100 / m.getMaxHealth())); }

    // ------------------------------------------------------------------ puto

    /** Prijme divoké zviera. Netreba ho kŕmiť ani krotiť, len sa musí zmestiť. */
    public static Refusal take(ServerPlayer sp, Mob m) {
        MinecraftServer server = sp.level().getServer();
        Beastlord b = lord(server);
        if (Kin.of(m) != null) return Refusal.ALREADY;
        if (BeastService.owned(m)) return Refusal.OWNED;
        int points = BeastService.points(m.getType());
        if (points == 0) return Refusal.NOT_WILD;
        if (m.isVehicle() || m.isPassenger()) return Refusal.MOUNTED;
        Refusal r = b.room(points);
        if (r != Refusal.NONE) return r;
        String type = BeastService.id(m.getType());
        Friend f = b.join(type, name(b, type), points, EconomyService.day(server));
        m.setData(BeastContent.KIN, new Kin(sp.getUUID(), f.id, f.body));
        if (m instanceof AbstractHorse h) {
            h.setTamed(true);
            h.setOwner(sp);
        }
        LOADED.put(f.id, m);
        note(f, m);
        train(m);
        greet(m);
        BeastService.dirty(server);
        BeastService.hud(sp);
        return Refusal.NONE;
    }

    /** Mená dostávajú v poradí, vždy prvé voľné; kľúč prekladu, aby ho každý videl vo svojom jazyku. */
    private static String name(Beastlord b, String type) {
        for (int i = 0; ; i++) {
            String n = "#realms_elite.beast.name." + Math.floorMod(type.hashCode() + i, NAMES);
            if (i >= NAMES || b.pack.stream().noneMatch(f -> f.name.equals(n))) return n;
        }
    }

    static final int NAMES = 24;

    /** Pustí ho späť na slobodu aj s jeho pôvodnou povahou. */
    static Refusal release(ServerPlayer sp, Friend f) {
        MinecraftServer server = sp.level().getServer();
        Beastlord b = lord(server);
        Mob m = LOADED.remove(f.id);
        if (f.state == State.FIELD && m != null) {
            ServerLevel level = (ServerLevel) m.level();
            m.ejectPassengers();
            CompoundTag tag = save(m);
            Vec3 at = m.position();
            m.discard();
            Mob free = load(level, f, tag);
            if (free != null) loose(level, free, at);
        } else if (f.state == State.HOME) {
            CompoundTag tag = parse(f);
            Mob free = tag == null ? null : load(sp.level(), f, tag);
            if (free != null) loose(sp.level(), free, spot(sp, free, 0));
        }
        // Telo ďaleko vo svete sa uvoľní samo, keď sa jeho kus sveta načíta: záznam o ňom už nebude.
        b.leave(f, false);
        BeastService.dirty(server);
        BeastService.hud(sp);
        return Refusal.NONE;
    }

    private static void loose(ServerLevel level, Mob free, Vec3 at) {
        free.removeData(BeastContent.KIN);
        if (free instanceof AbstractHorse h) {
            h.setTamed(false);
            h.setOwner(null);
        }
        free.snapTo(at.x, at.y, at.z, free.getYRot(), 0);
        level.addFreshEntity(free);
    }

    private static void greet(Mob m) {
        if (m instanceof Beast x) x.bowFor(30);
        if (m.level() instanceof ServerLevel level) {
            level.sendParticles(EMBER, m.getX(), m.getY(0.6), m.getZ(), 26, m.getBbWidth() * 0.6, m.getBbHeight() * 0.4, m.getBbWidth() * 0.6, 0);
            level.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.WOLF_SOUNDS.values().iterator().next().adultSounds().ambientSound().value(), SoundSource.PLAYERS, 0.8F, 0.8F);
        }
    }

    // ------------------------------------------------------------------ domov a späť

    private static CompoundTag save(Mob m) {
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, m.registryAccess());
        m.saveWithoutId(out);
        return out.buildResult();
    }

    private static @Nullable CompoundTag parse(Friend f) {
        try {
            return TagParser.parseCompoundFully(f.saved);
        } catch (CommandSyntaxException e) {
            RealmsElite.LOGGER.warn("Vládca svorky: uložené zviera {} sa nedá prečítať", f.id, e);
            return null;
        }
    }

    private static @Nullable Mob load(ServerLevel level, Friend f, CompoundTag tag) {
        EntityType<?> type = EntityType.byString(f.type).orElse(null);
        if (type == null) return null;
        tag.remove("Passengers");
        return EntityType.create(type, TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag), level, EntitySpawnReason.LOAD).orElse(null) instanceof Mob m ? m : null;
    }

    /** Pošle ho domov: celé zviera sa uloží do záznamu a zo sveta odíde. */
    static Refusal send(MinecraftServer server, Friend f) {
        if (f.state != State.FIELD) return Refusal.HOME;
        Mob m = LOADED.get(f.id);
        if (m == null || !m.isAlive() || m.isRemoved()) return Refusal.FAR;
        m.ejectPassengers();
        m.stopRiding();
        aim(m, null);
        String saved = save(m).toString();
        LOADED.remove(f.id);
        lord(server).home(f, saved, health(m));
        if (m.level() instanceof ServerLevel level) leaves(level, m);
        m.discard();
        BeastService.dirty(server);
        return Refusal.NONE;
    }

    static int sendAll(MinecraftServer server) {
        int n = 0;
        for (Friend f : List.copyOf(lord(server).pack)) if (send(server, f) == Refusal.NONE) n++;
        MARKED.clear();
        return n;
    }

    private static void leaves(ServerLevel level, Mob m) {
        level.sendParticles(EMBER, m.getX(), m.getY(0.5), m.getZ(), 18, m.getBbWidth() * 0.5, m.getBbHeight() * 0.4, m.getBbWidth() * 0.5, 0);
        level.sendParticles(ParticleTypes.POOF, m.getX(), m.getY(0.4), m.getZ(), 6, 0.3, 0.3, 0.3, 0.01);
    }

    /** Privolá toho istého späť na miesto {@code at}. */
    static Refusal call(ServerPlayer sp, Friend f, @Nullable Vec3 at) {
        MinecraftServer server = sp.level().getServer();
        Beastlord b = lord(server);
        if (f.state != State.HOME) return LOADED.containsKey(f.id) ? Refusal.ALREADY : Refusal.FAR;
        if (b.points() + f.points > Beastlord.LIMIT) return Refusal.LIMIT;
        ServerLevel level = sp.level();
        CompoundTag tag = parse(f);
        Mob m = tag == null ? null : load(level, f, tag);
        if (m == null) return Refusal.UNKNOWN;
        int health = f.health;
        b.call(f);
        Vec3 v = at == null ? spot(sp, m, LOADED.size()) : at;
        m.snapTo(v.x, v.y, v.z, sp.getYRot(), 0);
        m.setYHeadRot(sp.getYRot());
        m.setYBodyRot(sp.getYRot());
        m.setDeltaMovement(Vec3.ZERO);
        m.setData(BeastContent.KIN, new Kin(sp.getUUID(), f.id, f.body));
        // Doma si odpočinul: zranenie sa zahojí, ale nie celé.
        m.setHealth(Math.max(m.getHealth(), m.getMaxHealth() * Math.min(100, health + 25) / 100F));
        if (!level.addFreshEntity(m)) {
            b.home(f, f.saved, health);
            return Refusal.UNKNOWN;
        }
        f.saved = "";
        note(f, m);
        leaves(level, m);
        BeastService.dirty(server);
        BeastService.hud(sp);
        return Refusal.NONE;
    }

    /** Prechod medzi svetmi: kto ide s Vládcom, prejde s ním; stráž ostane, kde je. */
    static void followAcross(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        MARKED.clear();
        if (lord(server).command != Command.FOLLOW) return;
        for (Friend f : List.copyOf(lord(server).pack)) if (send(server, f) == Refusal.NONE) call(sp, f, null);
    }

    /** Nový Vládca prevezme svorku, ktorá na pozíciu čakala. */
    static void adopted(MinecraftServer server, ServerPlayer sp) {
        for (Mob m : LOADED.values()) {
            Kin k = m.getData(BeastContent.KIN);
            m.setData(BeastContent.KIN, new Kin(sp.getUUID(), k.friend(), k.body()));
        }
    }

    // ------------------------------------------------------------------ telo vo svete

    /** Telo prichádza do sveta (nové alebo z uloženého kusa sveta). Vráti false, ak je to stará kópia. */
    static boolean joined(Mob m, Kin k, ServerLevel level) {
        MinecraftServer server = level.getServer();
        Beastlord b = lord(server);
        Friend f = b.friend(k.friend());
        if (f == null) {
            // Medzitým prepustený: ostane zvieraťom, len bez puta.
            m.removeData(BeastContent.KIN);
            return true;
        }
        if (!b.valid(k.friend(), k.body())) return false;
        if (b.id() != null && !b.id().equals(k.owner())) m.setData(BeastContent.KIN, new Kin(b.id(), k.friend(), k.body()));
        LOADED.put(f.id, m);
        train(m);
        return true;
    }

    /** Zviera vo svorke počúva len Vládcu: ostane mu boj, plávanie a zvedavosť, pribudne pochod. */
    private static void train(Mob m) {
        m.setPersistenceRequired();
        m.targetSelector.removeAllGoals(g -> true);
        m.goalSelector.removeAllGoals(g -> !(g instanceof MeleeAttackGoal || g instanceof FloatGoal || g instanceof BreathAirGoal || g instanceof LookAtPlayerGoal || g instanceof RandomLookAroundGoal));
        m.goalSelector.addGoal(1, new March(m));
        if (m instanceof PathfinderMob p) {
            boolean flies = m instanceof Beast x && x.breed() == Breed.SEPOTKA;
            Goal stroll = flies ? new WaterAvoidingRandomFlyingGoal(p, 0.8) {
                @Override
                public boolean canUse() { return roaming(m) && super.canUse(); }
            } : new WaterAvoidingRandomStrollGoal(p, 0.9) {
                @Override
                public boolean canUse() { return roaming(m) && super.canUse(); }
            };
            m.goalSelector.addGoal(6, stroll);
        }
    }

    private static boolean roaming(Mob m) { return m.level().getServer() != null && lord(m.level().getServer()).command == Command.FREE; }

    private static void note(Friend f, Mob m) {
        f.world = m.level().dimension().identifier().toString();
        f.x = m.getBlockX();
        f.y = m.getBlockY();
        f.z = m.getBlockZ();
        f.health = health(m);
    }

    /** Kus sveta sa ukladá alebo telo zmizlo inak než smrťou. */
    static void left(Mob m, Kin k) {
        if (!LOADED.remove(k.friend(), m) || !(m.level() instanceof ServerLevel level)) return;
        Friend f = lord(level.getServer()).friend(k.friend());
        if (f == null || f.state != State.FIELD || f.body != k.body()) return;
        note(f, m);
        // Zmazané iným modom alebo príkazom: zviera sa nestratí, vráti sa domov.
        if (m.getRemovalReason() == Entity.RemovalReason.DISCARDED) lord(level.getServer()).home(f, save(m).toString(), health(m));
        BeastService.dirty(level.getServer());
    }

    /** Smrť je navždy. */
    static void fell(Mob m, Kin k) {
        if (!(m.level() instanceof ServerLevel level)) return;
        LOADED.remove(k.friend(), m);
        MinecraftServer server = level.getServer();
        Beastlord b = lord(server);
        Friend f = b.friend(k.friend());
        if (f == null || f.body != k.body()) return;
        b.leave(f, true);
        BeastService.dirty(server);
        ServerPlayer sp = BeastService.player(server);
        if (sp != null) {
            sp.sendSystemMessage(net.minecraft.network.chat.Component.translatable("realms_elite.beast.fell", Folk.name(f.name), m.getType().getDescription()));
            BeastService.hud(sp);
        }
    }

    static void won(Mob m) {
        Kin k = Kin.of(m);
        Friend f = k == null || m.level().getServer() == null ? null : lord(m.level().getServer()).friend(k.friend());
        if (f != null) f.wins++;
    }

    static void rode(ServerPlayer sp) {
        Beastlord b = lord(sp.level().getServer());
        if (!b.is(sp.getUUID()) || b.rode) return;
        b.rode = true;
        BeastService.dirty(sp.level().getServer());
    }

    // ------------------------------------------------------------------ rozkazy a ciele

    static void ordered(ServerPlayer sp) {
        MARKED.clear();
        post = lord(sp.level().getServer()).command == Command.GUARD ? sp.position() : null;
        for (Mob m : LOADED.values()) {
            aim(m, null);
            m.getNavigation().stop();
        }
    }

    /** Koho svorka smie napadnúť: nikdy Vládcu, vlastných, Zakladateľa ani obyvateľov; hráča len tam, kde je povolený súboj. */
    static Refusal allowed(@Nullable ServerPlayer owner, LivingEntity t) {
        if (owner == null || t == owner || !t.isAlive() || BeastService.founder(t) || Kin.of(t) != null) return Refusal.NEVER;
        if (Folk.of(t) != null || t instanceof net.minecraft.world.entity.npc.villager.AbstractVillager) return Refusal.PEOPLE;
        if (t instanceof Mob m && BeastService.owned(m)) return Refusal.OWNED;
        return t instanceof Player p && (p.isCreative() || p.isSpectator() || !owner.canHarmPlayer(p)) ? Refusal.NEVER : Refusal.NONE;
    }

    static Refusal attack(ServerPlayer sp, LivingEntity t) {
        if (LOADED.isEmpty()) return Refusal.NO_ONE;
        Refusal r = allowed(sp, t);
        if (r != Refusal.NONE) return r;
        MARKED.clear();
        chase(sp, t, 1200);
        ServerLevel level = sp.level();
        level.sendParticles(EMBER, t.getX(), t.getY() + t.getBbHeight() + 0.4, t.getZ(), 12, 0.2, 0.1, 0.2, 0);
        return r;
    }

    /** Pribudne cieľ (votrelec na území, ten, koho Vládca práve udrel). */
    public static void chase(ServerPlayer sp, LivingEntity t, int ticks) {
        MARKED.put(t, sp.level().getServer().getTickCount() + ticks);
        assign(sp);
    }

    private static void aim(Mob m, @Nullable LivingEntity t) {
        if (m.getTarget() == t) return;
        ordering = true;
        try {
            m.setTarget(t);
        } finally {
            ordering = false;
        }
    }

    static void tick(ServerPlayer sp, int now) {
        if (LOADED.isEmpty()) return;
        if (now % 10 == 0) assign(sp);
        if (now % 20 == 0) gather(sp);
        if (now % 40 == 0) scout(sp, now);
        if (now % 100 == 0) for (var e : LOADED.entrySet()) {
            Mob m = e.getValue();
            if (m.getTarget() == null && m.getHealth() < m.getMaxHealth()) m.heal(1);
            Friend f = lord(sp.level().getServer()).friend(e.getKey());
            if (f != null) note(f, m);
        }
    }

    private static boolean weak(Mob m) { return health(m) <= Beastlord.WEAK; }

    private static void assign(ServerPlayer sp) {
        ServerLevel level = sp.level();
        MinecraftServer server = level.getServer();
        Command c = lord(server).command;
        MARKED.entrySet().removeIf(e -> e.getValue() < server.getTickCount() || e.getKey().isRemoved() || e.getKey().level() != level || allowed(sp, e.getKey()) != Refusal.NONE);
        List<LivingEntity> threats = new ArrayList<>(MARKED.keySet());
        Vec3 center = c == Command.GUARD && post != null ? post : sp.position();
        int range = c == Command.GUARD ? POST : THREAT;
        for (Mob e : level.getEntitiesOfClass(Mob.class, AABB.ofSize(center, range * 2, range * 1.5, range * 2), e -> e.isAlive() && Kin.of(e) == null)) {
            LivingEntity victim = e.getTarget();
            boolean attacks = victim == sp || victim != null && Kin.of(victim) != null, hostile = e instanceof Enemy && !(e instanceof NeutralMob) && !BeastService.beast(e);
            if ((attacks || c == Command.GUARD && hostile) && !threats.contains(e) && allowed(sp, e) == Refusal.NONE) threats.add(e);
        }
        LivingEntity by = sp.getLastHurtByMob();
        if (by != null && sp.tickCount - sp.getLastHurtByMobTimestamp() < 200 && !threats.contains(by) && by.level() == level && by.distanceToSqr(center) < THREAT * THREAT && allowed(sp, by) == Refusal.NONE) threats.add(by);
        Map<LivingEntity, Integer> busy = new HashMap<>();
        for (Mob m : LOADED.values()) {
            // Zvedavá Šepotka nebojuje a ťažko ranené zviera uteká k Vládcovi.
            boolean fights = m.level() == level && !weak(m) && m.getControllingPassenger() == null && m.getAttribute(Attributes.ATTACK_DAMAGE) != null && !(m instanceof AbstractHorse) && !(m instanceof Beast x && x.breed() == Breed.SEPOTKA);
            LivingEntity best = null;
            double cost = Double.MAX_VALUE;
            if (fights) for (LivingEntity t : threats) {
                double d = Math.sqrt(m.distanceToSqr(t)) + 4 * busy.getOrDefault(t, 0) - (m.getTarget() == t ? 3 : 0);
                if (d < cost) {
                    cost = d;
                    best = t;
                }
            }
            if (best != null) busy.merge(best, 1, Integer::sum);
            if (m.level() == level) aim(m, best);
        }
    }

    /** Zaostalých pritiahne; stráž a voľná svorka ostáva, kde je. */
    private static void gather(ServerPlayer sp) {
        if (lord(sp.level().getServer()).command != Command.FOLLOW) return;
        int i = 0;
        for (Mob m : LOADED.values()) {
            i++;
            if (m.level() != sp.level() || m.isVehicle() || m.isPassenger() || Wild.eyes() == m || !sp.onGround() && !sp.isPassenger() || m.distanceToSqr(sp) < (m.getTarget() != null ? LOSE * LOSE : FAR * FAR)) continue;
            Vec3 at = spot(sp, m, i);
            m.teleportTo(at.x, at.y, at.z);
            m.getNavigation().stop();
        }
    }

    private static int told;

    /** Šepotka letí vpredu, počúva a hlási, kto sa blíži. */
    private static void scout(ServerPlayer sp, int now) {
        if (now - told < 240 || LOADED.values().stream().noneMatch(m -> m instanceof Beast x && x.breed() == Breed.SEPOTKA && m.level() == sp.level() && m.distanceToSqr(sp) < 1600)) return;
        sp.level().getEntitiesOfClass(Mob.class, sp.getBoundingBox().inflate(36, 14, 36), e -> e.isAlive() && e instanceof Enemy && !BeastService.beast(e) && e.distanceToSqr(sp) > 100)
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(sp))).ifPresent(e -> {
                    told = now;
                    double dx = e.getX() - sp.getX(), dz = e.getZ() - sp.getZ();
                    String side = Math.abs(dx) > Math.abs(dz) ? dx > 0 ? "east" : "west" : dz > 0 ? "south" : "north";
                    BeastService.say(sp, "scout." + side, e.getType().getDescription(), (int) Math.sqrt(e.distanceToSqr(sp)));
                    sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.FOX_AGGRO, SoundSource.PLAYERS, 0.5F, 1.5F);
                });
    }

    /** Keď Vládca udrie z chrbta tvora, udrie s ním aj on. */
    static void together(ServerPlayer sp, LivingEntity t) {
        if (sp.getVehicle() instanceof Mob m && Kin.of(m) != null && m.getAttribute(Attributes.ATTACK_DAMAGE) != null && allowed(sp, t) == Refusal.NONE && m.distanceToSqr(t) < 25) {
            m.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            t.invulnerableTime = 0;
            m.doHurtTarget(sp.level(), t);
        }
    }

    // ------------------------------------------------------------------ miesto a pochod

    /** Voľné miesto pri Vládcovi, kam sa telo zmestí. */
    static Vec3 spot(ServerPlayer sp, Mob m, int index) {
        ServerLevel level = sp.level();
        EntityType<?> t = m.getType();
        boolean swims = t == EntityType.DOLPHIN;
        for (int i = 0; i < 40; i++) {
            Vec3 at = place(sp, index + i, m.getBbWidth());
            for (int dy = 2; dy >= -3; dy--) {
                BlockPos p = BlockPos.containing(at.x, sp.getY() + dy, at.z);
                Vec3 v = new Vec3(at.x, p.getY(), at.z);
                boolean wet = !level.getFluidState(p).isEmpty();
                if (wet == swims && (swims || !level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) && level.noCollision(t.getSpawnAABB(v.x, v.y, v.z))) return v;
            }
        }
        return sp.position();
    }

    /** Vejár za chrbtom; veľké zvieratá stoja ďalej od seba. */
    private static Vec3 place(ServerPlayer sp, int index, float width) {
        double yaw = Math.toRadians(sp.getYRot()), side = (index % 4 - 1.5) * (1.8 + width * 0.6), behind = 2.4 + width * 0.6 + index / 4 * 2.4;
        return new Vec3(sp.getX() - Math.cos(yaw) * side + Math.sin(yaw) * behind, sp.getY(), sp.getZ() - Math.sin(yaw) * side - Math.cos(yaw) * behind);
    }

    /** Lístie okolo brány alebo pod labou. */
    static void rustle(ServerLevel level, Vec3 at, int n) { level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ORANGE_TERRACOTTA.defaultBlockState()), at.x, at.y, at.z, n, 0.6, 0.5, 0.6, 0.04); }

    private static final class March extends Goal {
        private final Mob mob;
        private int recount;

        March(Mob mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        private @Nullable Vec3 want() {
            MinecraftServer server = mob.level().getServer();
            ServerPlayer sp = server == null ? null : BeastService.player(server);
            if (sp == null || sp.level() != mob.level() || mob.getTarget() != null || mob.isVehicle() || Wild.eyes() == mob) return null;
            Beastlord b = lord(server);
            Kin k = Kin.of(mob);
            if (k == null) return null;
            int index = 0;
            for (Friend f : b.pack) if (f.id < k.friend() && f.state == State.FIELD) index++;
            Vec3 scent = Wild.scent(sp, index);
            if (scent != null) return scent;
            if (weak(mob)) return place(sp, index, mob.getBbWidth());
            boolean whisper = mob instanceof Beast x && x.breed() == Breed.SEPOTKA;
            if (b.command == Command.GUARD && post != null) {
                double a = index * 2.4;
                return post.add(Math.cos(a) * 4, whisper ? 2.5 : 0, Math.sin(a) * 4);
            }
            if (b.command == Command.FREE) return mob.distanceToSqr(sp) > 28 * 28 ? sp.position() : null;
            // Šepotka letí pred Vládcom vo výške hlavy, ostatní idú za ním.
            return whisper ? sp.position().add(sp.getLookAngle().multiply(3.5, 0, 3.5)).add(index % 2 * 2 - 1, 2.4, 0) : place(sp, index, mob.getBbWidth());
        }

        @Override
        public boolean canUse() {
            if (mob instanceof Beast x && x.bowing()) return false;
            Vec3 at = want();
            return at != null && mob.distanceToSqr(at) > 12;
        }

        @Override
        public boolean canContinueToUse() {
            Vec3 at = want();
            return at != null && mob.distanceToSqr(at) > 2.5;
        }

        @Override
        public void start() { recount = 0; }

        @Override
        public void stop() { mob.getNavigation().stop(); }

        @Override
        public boolean requiresUpdateEveryTick() { return true; }

        @Override
        public void tick() {
            if (--recount > 0) return;
            recount = 10;
            Vec3 at = want();
            if (at == null) return;
            mob.getLookControl().setLookAt(at.x, at.y + 1, at.z);
            mob.getNavigation().moveTo(at.x, at.y, at.z, mob.distanceToSqr(at) > 100 ? 1.5 : 1.1);
        }
    }
}
