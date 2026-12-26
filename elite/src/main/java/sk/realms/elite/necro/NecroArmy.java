package sk.realms.elite.necro;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.ZombieAttackGoal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.necro.Necro.Command;
import sk.realms.elite.necro.Necro.Kind;
import sk.realms.elite.necro.Necro.Refusal;
import sk.realms.elite.necro.Necro.State;
import sk.realms.elite.necro.Necro.Unit;

/**
 * Telá vojakov. Vojak je obyčajný vanilla nemŕtvy s putom {@link Bond}: nemá vlastné ciele, počúva len armádu.
 * O cieľoch sa rozhoduje raz za pol sekundy pre všetkých naraz, nie u každého vojaka zvlášť.
 */
public final class NecroArmy {
    private static final String BOUND = "realms_elite_bound";
    /** Ako ďaleko stráži, kde hľadá hrozby a kedy zaostalého pritiahne. */
    private static final int THREAT = 24, POST = 16, FAR = 28, LOSE = 56;
    private static final Map<Integer, Mob> LOADED = new HashMap<>();
    private static @Nullable LivingEntity marked;
    private static int markedUntil;
    private static @Nullable Vec3 post;
    /** Práve velí armáda: len vtedy smie vojak dostať cieľ. */
    private static boolean ordering;

    private NecroArmy() {
    }

    static void reset() {
        LOADED.clear();
        marked = null;
        post = null;
        ordering = false;
    }

    private static Necro necro(MinecraftServer server) { return NecroService.necro(server); }

    public static List<Mob> loaded() { return List.copyOf(LOADED.values()); }

    static boolean ordering() { return ordering; }

    static @Nullable LivingEntity marked() { return marked; }

    private static EntityType<? extends Mob> type(Kind k) {
        return switch (k) {
            case ZOMBIE -> EntityType.ZOMBIE;
            case SKELETON -> EntityType.SKELETON;
            case DROWNED -> EntityType.DROWNED;
            case SKELETON_HORSE -> EntityType.SKELETON_HORSE;
            case PHANTOM -> EntityType.PHANTOM;
            case WITHER_SKELETON -> EntityType.WITHER_SKELETON;
            case OTHER -> EntityType.ZOMBIE;
        };
    }

    /** Telo konkrétneho vojaka: vlk ostane vlkom, pavúk pavúkom. */
    private static Mob body(Unit u, ServerLevel level) {
        if (u.kind() == Kind.OTHER && EntityType.byString(u.type).map(t -> t.create(level, EntitySpawnReason.MOB_SUMMONED)).orElse(null) instanceof Mob m) return m;
        return type(u.kind()).create(level, EntitySpawnReason.MOB_SUMMONED);
    }

    // ------------------------------------------------------------------ privolanie a odvolanie

    /** Strop armády a stav servera: preťaženému serveru nepridá ďalšie telo. */
    static Refusal room(MinecraftServer server, Kind kind) {
        if (server.getAverageTickTimeNanos() / 1_000_000 >= NecroConfig.busy()) return Refusal.BUSY;
        return necro(server).room(kind, NecroConfig.personal(), NecroConfig.server(), 0);
    }

    public static Refusal send(ServerPlayer sp, Kind kind) {
        MinecraftServer server = sp.level().getServer();
        long time = EconomyService.time(server);
        Necro n = necro(server);
        n.rest(time);
        Unit u = n.ready(kind, time);
        if (u == null) return n.count(kind, State.RESTING) > 0 ? Refusal.RESTING : Refusal.EMPTY;
        Refusal r = room(server, kind);
        if (r != Refusal.NONE) return r;
        return embody(sp, u, spot(sp, kind, LOADED.size()), true) ? Refusal.NONE : Refusal.EMPTY;
    }

    public static Refusal back(ServerPlayer sp, Kind kind) {
        MinecraftServer server = sp.level().getServer();
        for (Unit u : necro(server).units)
            if (u.kind == kind.ordinal() && u.state == State.ACTIVE) {
                recall(server, u);
                NecroService.hud(sp);
                return Refusal.NONE;
            }
        return Refusal.EMPTY;
    }

    public static Refusal wake(ServerPlayer sp, Kind kind) {
        MinecraftServer server = sp.level().getServer();
        Refusal r = necro(server).wake(kind, EconomyService.time(server));
        if (r == Refusal.NONE) {
            NecroService.dirty(server);
            NecroService.hud(sp);
        }
        return r;
    }

    /** Dá vojakovi telo na mieste {@code at}. */
    static boolean embody(ServerPlayer sp, Unit u, Vec3 at, boolean rise) {
        ServerLevel level = sp.level();
        MinecraftServer server = level.getServer();
        Mob m = body(u, level);
        if (m == null) return false;
        Necro n = necro(server);
        int body = n.field(u, EconomyService.time(server));
        m.snapTo(at.x, at.y, at.z, sp.getYRot(), 0);
        m.setYHeadRot(sp.getYRot());
        m.setYBodyRot(sp.getYRot());
        m.setData(NecroContent.BOND, new Bond(sp.getUUID(), u.id, body, n.color, rise ? level.getGameTime() : level.getGameTime() - Bond.RISE));
        if (m instanceof AbstractHorse h) {
            h.setTamed(true);
            h.setOwner(sp);
        }
        NecroSavedData.get(server).takeGear(u.id).forEach(m::setItemSlot);
        arm(m);
        m.setHealth(Math.max(1, m.getMaxHealth() * u.health / 100F));
        if (!level.addFreshEntity(m)) {
            NecroSavedData.get(server).putGear(u.id, strip(m));
            n.recall(u, u.health, true, EconomyService.time(server));
            return false;
        }
        if (rise) {
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(BlockPos.containing(at.x, at.y - 0.5, at.z))), at.x, at.y + 0.1, at.z, 24, 0.35, 0.05, 0.35, 0.05);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ZOMBIE_VILLAGER_CONVERTED, SoundSource.PLAYERS, 0.35F, 0.6F);
        }
        NecroService.dirty(server);
        NecroService.hud(sp);
        return true;
    }

    /** Kostlivec má bez vlastnej zbrane viazaný luk, wither kostlivec kamenný meč. Viazaná zbraň nikdy nevypadne. */
    private static void arm(Mob m) {
        if (!m.getMainHandItem().isEmpty()) return;
        ItemStack s = m.getType() == EntityType.SKELETON ? new ItemStack(Items.BOW) : m.getType() == EntityType.WITHER_SKELETON ? new ItemStack(Items.STONE_SWORD) : ItemStack.EMPTY;
        if (s.isEmpty()) return;
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(BOUND, true);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        s.set(DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE);
        m.setItemSlot(EquipmentSlot.MAINHAND, s);
    }

    static boolean bound(ItemStack s) {
        CustomData d = s.get(DataComponents.CUSTOM_DATA);
        return d != null && d.copyTag().getBooleanOr(BOUND, false);
    }

    /** Zoberie telu všetku výzbroj (viazaná zbraň zanikne). */
    static Map<EquipmentSlot, ItemStack> strip(Mob m) {
        Map<EquipmentSlot, ItemStack> worn = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack s = m.getItemBySlot(slot);
            if (s.isEmpty()) continue;
            if (!bound(s)) worn.put(slot, s.copy());
            m.setItemSlot(slot, ItemStack.EMPTY);
        }
        return worn;
    }

    static void recall(ServerPlayer sp, int unit) {
        Unit u = necro(sp.level().getServer()).unit(unit);
        if (u != null) recall(sp.level().getServer(), u);
        NecroService.hud(sp);
    }

    private static int health(Mob m) { return Math.round(m.getHealth() * 100 / m.getMaxHealth()); }

    private static void recall(MinecraftServer server, Unit u) {
        if (u.state != State.ACTIVE) return;
        Mob m = LOADED.remove(u.id);
        boolean here = m != null && m.isAlive() && !m.isRemoved();
        necro(server).recall(u, here ? health(m) : u.health, here, EconomyService.time(server));
        if (here) {
            NecroSavedData.get(server).putGear(u.id, strip(m));
            if (m.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.SCULK_SOUL, m.getX(), m.getY(0.5), m.getZ(), 6, 0.25, 0.4, 0.25, 0.02);
                level.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.8F, 0.7F);
            }
            m.ejectPassengers();
            m.discard();
        }
        NecroService.dirty(server);
    }

    public static Refusal recallAll(MinecraftServer server) {
        Refusal r = Refusal.EMPTY;
        for (Unit u : necro(server).units)
            if (u.state == State.ACTIVE) {
                recall(server, u);
                r = Refusal.NONE;
            }
        marked = null;
        ServerPlayer sp = NecroService.player(server);
        if (sp != null) NecroService.hud(sp);
        return r;
    }

    /** Prechod medzi svetmi: kto ide s Nekromantom, vstane pri ňom; stráž sa vráti do Podsvetia. */
    static void followAcross(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Necro n = necro(server);
        List<Unit> out = new ArrayList<>();
        for (Unit u : n.units) if (u.state == State.ACTIVE) out.add(u);
        recallAll(server);
        if (n.command != Command.FOLLOW && n.command != Command.DEFEND) return;
        for (int i = 0; i < out.size(); i++) embody(sp, out.get(i), spot(sp, out.get(i).kind(), i), true);
    }

    static void paint(MinecraftServer server) {
        int color = necro(server).color;
        for (Mob m : LOADED.values()) m.setData(NecroContent.BOND, m.getData(NecroContent.BOND).painted(color));
    }

    // ------------------------------------------------------------------ telo vo svete

    /** Telo prichádza do sveta (nové alebo z uloženého kusa sveta). Vráti false, ak tam už nepatrí. */
    static boolean joined(Mob m, Bond b, ServerLevel level) {
        MinecraftServer server = level.getServer();
        Necro n = necro(server);
        Unit u = n.unit(b.unit());
        if (u == null || u.state != State.ACTIVE || u.body != b.body()) {
            // Staré telo: ak bolo pri odvolaní mimo načítaného sveta, vráti výzbroj. Inak je to kópia a zaniká aj s ňou.
            if (u != null && n.found(u, b.body())) {
                Map<EquipmentSlot, ItemStack> worn = strip(m);
                NecroSavedData data = NecroSavedData.get(server);
                Map<EquipmentSlot, ItemStack> kept = new EnumMap<>(EquipmentSlot.class);
                if (u.state == State.ACTIVE) worn.values().forEach(s -> drop(level, m, s));
                else {
                    kept.putAll(data.takeGear(u.id));
                    worn.forEach((slot, s) -> {
                        if (kept.putIfAbsent(slot, s) != null) drop(level, m, s);
                    });
                    data.putGear(u.id, kept);
                }
                data.setDirty();
            }
            return false;
        }
        LOADED.put(u.id, m);
        tame(m);
        return true;
    }

    private static void drop(ServerLevel level, Entity at, ItemStack s) {
        net.minecraft.world.entity.item.ItemEntity e = new net.minecraft.world.entity.item.ItemEntity(level, at.getX(), at.getY() + 0.5, at.getZ(), s);
        // Kus sveta sa práve načítava, predmet preto pribudne až po ňom.
        level.getServer().schedule(level.getServer().wrapRunnable(() -> level.addFreshEntity(e)));
    }

    /** Vezme telu vlastnú vôľu: žiadne ciele, útek pred slnkom ani zber predmetov, len boj a pohyb s armádou. */
    private static void tame(Mob m) {
        m.setPersistenceRequired();
        m.setCanPickUpLoot(false);
        for (EquipmentSlot s : EquipmentSlot.values()) m.setDropChance(s, 0);
        AttributeInstance calls = m.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
        if (calls != null) calls.setBaseValue(0);
        AttributeInstance sight = m.getAttribute(Attributes.FOLLOW_RANGE);
        if (sight != null) sight.setBaseValue(40);
        m.targetSelector.removeAllGoals(g -> true);
        if (m instanceof Phantom) return;
        m.goalSelector.removeAllGoals(g -> !(g instanceof MeleeAttackGoal || g instanceof RangedBowAttackGoal<?> || g instanceof RangedAttackGoal || g instanceof FloatGoal || g instanceof LookAtPlayerGoal || g instanceof RandomLookAroundGoal));
        if (m instanceof Drowned d) {
            // Obyčajný utopenec cez deň na súši neútočí; vojak áno.
            m.goalSelector.removeAllGoals(g -> g instanceof ZombieAttackGoal);
            m.goalSelector.addGoal(3, new ZombieAttackGoal(d, 1.1, false));
        }
        if (m instanceof PathfinderMob p) {
            // Krava ani creeper sa biť nevedia; vojak sa naučí.
            if (m.goalSelector.getAvailableGoals().stream().noneMatch(g -> g.getGoal() instanceof MeleeAttackGoal || g.getGoal() instanceof RangedBowAttackGoal<?> || g.getGoal() instanceof RangedAttackGoal)) m.goalSelector.addGoal(2, new Maul(p));
            m.goalSelector.addGoal(5, new March(m));
            m.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(p, 0.9) {
                @Override
                public boolean canUse() { return roaming(m) && super.canUse(); }
            });
        }
    }

    private static boolean roaming(Mob m) { return m.level().getServer() != null && necro(m.level().getServer()).command == Command.FREE; }

    /** Telo zmizlo bez smrti (iný mod, príkaz): vojak sa vráti do zálohy aj s výzbrojou. */
    static void left(Mob m, Bond b) {
        if (!LOADED.remove(b.unit(), m) || !(m.level() instanceof ServerLevel level) || m.getRemovalReason() != Entity.RemovalReason.DISCARDED) return;
        MinecraftServer server = level.getServer();
        Unit u = necro(server).unit(b.unit());
        if (u == null || u.state != State.ACTIVE) return;
        NecroSavedData.get(server).putGear(u.id, strip(m));
        necro(server).recall(u, health(m), true, EconomyService.time(server));
        NecroService.dirty(server);
    }

    /** Vojak padol: výzbroj vypadne raz, on odpočíva herný deň. */
    static void fell(Mob m, Bond b) {
        if (!(m.level() instanceof ServerLevel level)) return;
        LOADED.remove(b.unit(), m);
        MinecraftServer server = level.getServer();
        for (ItemStack s : strip(m).values()) m.spawnAtLocation(level, s);
        Unit u = necro(server).unit(b.unit());
        if (u == null || u.state != State.ACTIVE || u.body != b.body()) return;
        necro(server).fell(u, EconomyService.time(server));
        NecroService.dirty(server);
        ServerPlayer sp = NecroService.player(server);
        if (sp != null) {
            NecroService.say(sp, "fell", m.getType().getDescription());
            NecroService.hud(sp);
        }
    }

    // ------------------------------------------------------------------ výzbroj

    /** Klik Nekromanta na vojaka: predmet si oblečie, prázdna ruka v zakrádaní výzbroj vezme. Vráti, či sa niečo stalo. */
    static boolean equip(ServerPlayer sp, Mob m, ItemStack held) {
        if (held.isEmpty()) {
            if (!sp.isShiftKeyDown()) return false;
            Map<EquipmentSlot, ItemStack> worn = strip(m);
            for (ItemStack s : worn.values()) if (!sp.getInventory().add(s)) sp.drop(s, false);
            arm(m);
            return !worn.isEmpty();
        }
        EquipmentSlot slot = m.getEquipmentSlotForItem(held);
        boolean weapon = slot == EquipmentSlot.MAINHAND && (held.has(DataComponents.WEAPON) || held.is(Items.BOW) || held.is(Items.TRIDENT));
        if (!weapon && (slot == EquipmentSlot.MAINHAND || !m.isEquippableInSlot(held, slot)) || held.is(NecroContent.SCYTHE.get())) return false;
        if (m instanceof Phantom || m instanceof AbstractHorse && slot != EquipmentSlot.SADDLE) return false;
        ItemStack old = m.getItemBySlot(slot).copy();
        m.setItemSlot(slot, held.copyWithCount(1));
        m.setDropChance(slot, 0);
        held.consume(1, sp);
        if (!old.isEmpty() && !bound(old) && !sp.getInventory().add(old)) sp.drop(old, false);
        sp.level().playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS, 1, 0.8F);
        return true;
    }

    // ------------------------------------------------------------------ rozkazy a ciele

    /** Nový rozkaz: stráž drží miesto, kde Nekromant práve stojí. Rozkaz k útoku tým končí. */
    static void ordered(ServerPlayer sp) {
        marked = null;
        post = necro(sp.level().getServer()).command == Command.GUARD ? sp.position() : null;
        for (Mob m : LOADED.values()) {
            aim(m, null);
            m.getNavigation().stop();
        }
    }

    public static boolean attack(ServerPlayer sp, LivingEntity target) {
        if (!allowed(sp, target)) {
            NecroService.say(sp, "attack.never");
            return false;
        }
        if (LOADED.isEmpty()) {
            NecroService.say(sp, "attack.empty");
            return false;
        }
        marked = target;
        markedUntil = sp.level().getServer().getTickCount() + 1200;
        Necro n = necro(sp.level().getServer());
        n.commanded = true;
        NecroService.dirty(sp.level().getServer());
        assign(sp);
        NecroService.say(sp, "attack.said", target.getDisplayName());
        sp.level().sendParticles(ParticleTypes.SCULK_SOUL, target.getX(), target.getY() + target.getBbHeight() + 0.3, target.getZ(), 5, 0.2, 0.1, 0.2, 0.01);
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.WITHER_SKELETON_AMBIENT, SoundSource.PLAYERS, 0.7F, 0.6F);
        return true;
    }

    /** Koho armáda smie napadnúť: nikdy Nekromanta, vlastných ani zakladateľa a hráča len tam, kde je povolený súboj. */
    static boolean allowed(@Nullable ServerPlayer owner, LivingEntity target) {
        if (owner == null || target == owner || !target.isAlive() || NecroService.untouchable(target)) return false;
        Bond b = Bond.of(target);
        if (b != null && b.owner().equals(owner.getUUID())) return false;
        return !(target instanceof Player p) || !p.isCreative() && !p.isSpectator() && owner.canHarmPlayer(p);
    }

    private static void aim(Mob m, @Nullable LivingEntity target) {
        if (m.getTarget() == target) return;
        ordering = true;
        try {
            m.setTarget(target);
        } finally {
            ordering = false;
        }
    }

    static boolean rising(Mob m, Bond b) { return m.level().getGameTime() - b.born() < Bond.RISE; }

    static void tick(ServerPlayer sp, int now) {
        if (LOADED.isEmpty()) return;
        ServerLevel level = sp.level();
        for (Mob m : LOADED.values()) {
            // V blízkosti Nekromanta slnko nepáli; ďaleko od neho áno.
            if (m.getRemainingFireTicks() > 0 && m.level() == level && !m.isInLava() && level.isBrightOutside() && m.distanceToSqr(sp) < 256 && level.canSeeSky(m.blockPosition())) m.clearFire();
        }
        if (now % 10 == 0) assign(sp);
        if (now % 20 == 0) gather(sp);
    }

    private static boolean hostile(LivingEntity e) { return e instanceof Enemy && !(e instanceof NeutralMob); }

    /** Zoznam hrozieb sa zostaví raz a vojaci si ho rozdelia: každý ide na najbližšiu, obsadené sú „ďalej“. */
    private static void assign(ServerPlayer sp) {
        ServerLevel level = sp.level();
        Necro n = necro(level.getServer());
        if (marked != null && (!allowed(sp, marked) || marked.isRemoved() || marked.level() != level || marked.distanceToSqr(sp) > LOSE * LOSE || level.getServer().getTickCount() > markedUntil)) marked = null;
        List<LivingEntity> threats = new ArrayList<>();
        if (marked != null) threats.add(marked);
        else if (n.command != Command.FOLLOW) {
            Vec3 center = n.command == Command.GUARD && post != null ? post : sp.position();
            int range = n.command == Command.GUARD ? POST : THREAT;
            boolean hunt = n.command == Command.GUARD || n.command == Command.FREE;
            for (Mob e : level.getEntitiesOfClass(Mob.class, AABB.ofSize(center, range * 2, range * 1.5, range * 2), e -> e.isAlive() && Bond.of(e) == null)) {
                LivingEntity victim = e.getTarget();
                boolean attacks = victim == sp || victim != null && Bond.of(victim) != null && victim instanceof Mob u && u.getTarget() != e;
                if ((attacks || hunt && hostile(e)) && allowed(sp, e)) threats.add(e);
            }
            LivingEntity by = sp.getLastHurtByMob();
            if (by != null && sp.tickCount - sp.getLastHurtByMobTimestamp() < 200 && !threats.contains(by) && by.level() == level && by.distanceToSqr(center) < THREAT * THREAT && allowed(sp, by)) threats.add(by);
        }
        Map<LivingEntity, Integer> busy = new HashMap<>();
        for (Mob m : LOADED.values()) {
            if (m.level() != level || m instanceof AbstractHorse || rising(m, m.getData(NecroContent.BOND))) continue;
            LivingEntity best = null;
            double bestCost = Double.MAX_VALUE;
            for (LivingEntity t : threats) {
                double cost = Math.sqrt(m.distanceToSqr(t)) + 4 * busy.getOrDefault(t, 0) - (m.getTarget() == t ? 3 : 0);
                if (cost < bestCost) {
                    bestCost = cost;
                    best = t;
                }
            }
            if (best != null) busy.merge(best, 1, Integer::sum);
            aim(m, best);
        }
    }

    /** Zaostalých pritiahne a prízrakom ukáže, nad čím majú krúžiť. */
    private static void gather(ServerPlayer sp) {
        ServerLevel level = sp.level();
        Command c = necro(level.getServer()).command;
        int i = 0;
        for (Mob m : LOADED.values()) {
            i++;
            if (m.level() != level) continue;
            if (m instanceof Phantom p && p.getTarget() == null) p.anchorPoint = BlockPos.containing(c == Command.GUARD && post != null ? post : sp.position()).above(12);
            if (c == Command.GUARD || m.isVehicle() || m.isPassenger() || m.distanceToSqr(sp) < (m instanceof Phantom || m.getTarget() != null ? LOSE * LOSE : FAR * FAR)) continue;
            Vec3 at = spot(sp, Necro.Kind.of(unitKind(level.getServer(), m)), i);
            m.teleportTo(at.x, at.y, at.z);
            m.getNavigation().stop();
        }
    }

    private static int unitKind(MinecraftServer server, Mob m) {
        Unit u = necro(server).unit(m.getData(NecroContent.BOND).unit());
        return u == null ? 0 : u.kind;
    }

    /** Voľné miesto za Nekromantom: najprv po rade v zástupe, potom hocikde okolo. */
    private static Vec3 spot(ServerPlayer sp, Kind kind, int index) {
        ServerLevel level = sp.level();
        if (kind == Kind.PHANTOM) return sp.position().add(0, 6, 0);
        EntityType<?> t = type(kind);
        for (int i = 0; i < 30; i++) {
            Vec3 at = place(sp, index + i);
            for (int dy = 2; dy >= -3; dy--) {
                BlockPos p = BlockPos.containing(at.x, sp.getY() + dy, at.z);
                Vec3 v = new Vec3(at.x, p.getY(), at.z);
                if (!level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty() && level.noCollision(t.getSpawnAABB(v.x, v.y, v.z)) && level.getFluidState(p).isEmpty()) return v;
            }
        }
        return sp.position();
    }

    /** Miesto v zástupe: rady po piatich za chrbtom. */
    private static Vec3 place(ServerPlayer sp, int index) {
        double yaw = Math.toRadians(sp.getYRot()), side = (index % 5 - 2) * 1.7, behind = 2.6 + index / 5 * 1.7;
        return new Vec3(sp.getX() - Math.cos(yaw) * side + Math.sin(yaw) * behind, sp.getY(), sp.getZ() - Math.sin(yaw) * side - Math.cos(yaw) * behind);
    }

    /** Útok tela, ktoré v živote bojovať nevedelo. */
    private static final class Maul extends MeleeAttackGoal {
        Maul(PathfinderMob mob) { super(mob, 1.25, true); }

        @Override
        protected void checkAndPerformAttack(LivingEntity target) {
            if (!canPerformAttack(target) || !(mob.level() instanceof ServerLevel level)) return;
            resetAttackCooldown();
            mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            target.hurtServer(level, level.damageSources().mobAttack(mob), sk.realms.elite.arts.Brawl.strength(mob));
        }
    }

    /** Pochod: vojak bez cieľa drží miesto v zástupe alebo na stráži. */
    private static final class March extends Goal {
        private final Mob mob;
        private int recount;

        March(Mob mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        private @Nullable Vec3 want() {
            MinecraftServer server = mob.level().getServer();
            ServerPlayer sp = server == null ? null : NecroService.player(server);
            if (sp == null || sp.level() != mob.level() || mob.getTarget() != null || mob.isVehicle()) return null;
            Command c = necro(server).command;
            List<Integer> order = new ArrayList<>(LOADED.keySet());
            order.sort(Comparator.naturalOrder());
            int index = Math.max(0, order.indexOf(mob.getData(NecroContent.BOND).unit()));
            if (c == Command.GUARD && post != null) {
                double a = index * Math.PI * 2 / Math.max(1, order.size());
                return post.add(Math.cos(a) * 3.5, 0, Math.sin(a) * 3.5);
            }
            return c == Command.FREE ? mob.distanceToSqr(sp) > 18 * 18 ? sp.position() : null : place(sp, index);
        }

        @Override
        public boolean canUse() {
            if (rising(mob, mob.getData(NecroContent.BOND))) return false;
            Vec3 at = want();
            return at != null && mob.distanceToSqr(at) > 9;
        }

        @Override
        public boolean canContinueToUse() {
            Vec3 at = want();
            return at != null && mob.distanceToSqr(at) > 1.5;
        }

        @Override
        public void start() { recount = 0; }

        @Override
        public void stop() { mob.getNavigation().stop(); }

        @Override
        public void tick() {
            if (--recount > 0) return;
            recount = 5;
            Vec3 at = want();
            if (at != null) mob.getNavigation().moveTo(at.x, at.y, at.z, mob.distanceToSqr(at) > 100 ? 1.5 : 1.15);
        }
    }
}
