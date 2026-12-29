package sk.realms.civilization.world;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.MindEvent;
import sk.realms.economy.mind.Harm;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.server.level.ServerPlayer;

/**
 * Telo obyvateľa vo svete. Všetky údaje (meno, vek, domov) sú v {@link Citizen}; entita nesie len odkaz.
 * Cez deň sa prechádza po území, večer ide domov do svojej postele a spí. Nedá sa zabiť bežným útokom
 * (strata zakladateľa by v prvom míľniku osadu zničila); ak predsa zanikne, telo sa obnoví pri radnici.
 */
public class CitizenEntity extends PathfinderMob implements com.geckolib.animatable.GeoEntity, sk.realms.economy.people.Person {
    private static final EntityDataAccessor<Integer> SKIN = SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.INT);
    /** Práca (bity 0–4), vekový stupeň (5–6) a sedenie na lavičke (7). */
    private static final EntityDataAccessor<Integer> LOOKS = SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.INT);
    /** Vek tela v rokoch. */
    private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.INT);
    /** Značka nad hlavou svedka alebo stráže ({@link LawService}). */
    private static final EntityDataAccessor<Integer> MARK = SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.INT);
    /** Čo práve hovorí ({@code Say}) a odev podľa životnej cesty; prázdne = mlčí, chodí ako jeho povolanie. */
    private static final EntityDataAccessor<String> SAID = SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.STRING), GARB = SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.STRING);
    private static final int SITTING = 1 << 7;
    /** Po toľkých tickoch neúspešnej cesty domov sa obyvateľ bezpečne presunie k vlastnej posteli. */
    static final int HOME_TIMEOUT = 20 * 40;

    private UUID citizenId;
    private UUID settlementId;

    public CitizenEntity(EntityType<? extends CitizenEntity> type, Level level) {
        super(type, level);
        getNavigation().setCanOpenDoors(true);
        setPersistenceRequired();
    }

    /** Ako ďaleko si človek vie naplánovať cestu po meste. */
    private static final float WAY = 112;

    /** Človek po pultoch, stoloch a peciach nechodí, hoci by si tak skrátil cestu. */
    @Override
    protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
        var way = new net.minecraft.world.entity.ai.navigation.GroundPathNavigation(this, level) {
            @Override
            protected net.minecraft.world.level.pathfinder.PathFinder createPathFinder(int maxVisitedNodes) {
                nodeEvaluator = new net.minecraft.world.level.pathfinder.WalkNodeEvaluator() {
                    @Override
                    public net.minecraft.world.level.pathfinder.PathType getPathType(net.minecraft.world.level.pathfinder.PathfindingContext context, int x, int y, int z) {
                        var t = super.getPathType(context, x, y, z);
                        return t == net.minecraft.world.level.pathfinder.PathType.WALKABLE && Chores.furniture(context.getBlockState(new BlockPos(x, y - 1, z))) ? net.minecraft.world.level.pathfinder.PathType.BLOCKED : t;
                    }
                };
                return new net.minecraft.world.level.pathfinder.PathFinder(nodeEvaluator, maxVisitedNodes);
            }
        };
        // Z námestia do záhrad pri hradbách je ďalej, než tvor bežne dovidí: bez toho by ostal stáť v prvej slepej uličke.
        way.setRequiredPathLength(WAY);
        return way;
    }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.FOLLOW_RANGE, 48.0).add(Attributes.SCALE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ACT, 0);
        builder.define(SAID, "");
        builder.define(GARB, "");
        builder.define(MARK, 0);
        builder.define(SKIN, 0);
        builder.define(LOOKS, 0);
        builder.define(AGE, 28);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(0, new WitnessGoal(this));
        goalSelector.addGoal(0, new ArrestGoal(this));
        goalSelector.addGoal(0, new VisitGoal(this));
        goalSelector.addGoal(0, new TaleGoal(this));
        goalSelector.addGoal(1, new BackOffGoal(this));
        goalSelector.addGoal(1, new GoHomeGoal(this));
        goalSelector.addGoal(2, new OpenDoorGoal(this, true));
        goalSelector.addGoal(2, new GuardGoal(this));
        goalSelector.addGoal(3, new BuildGoal(this));
        goalSelector.addGoal(3, new DutyGoal(this));
        goalSelector.addGoal(4, new RoadGoal(this));
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 0.6));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.5));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    public void bind(Citizen citizen, Settlement settlement) {
        this.citizenId = citizen.id();
        this.settlementId = settlement.id();
        refresh(citizen);
        setCustomNameVisible(false);
        setHomeTo(settlement.center(), settlement.radius());
    }

    /** Zosúladí vzhľad so záznamom: meno po sobáši, práca, vek a vzrast. */
    public void refresh(Citizen c) {
        // Iný mod mu môže dať cudziu tvár (Idol v Elite).
        var face = level().getServer() == null ? null : sk.realms.economy.mind.Folk.face(level().getServer(), c.id());
        entityData.set(SKIN, face == null ? c.skin() : face.look());
        // Vek podľa hodín osád, nie podľa záznamu z poslednej dávky: po načítaní sveta by telo na chvíľu omladlo.
        if (level() instanceof ServerLevel sl) c.grow(CivilizationService.time(sl.getServer()));
        entityData.set(AGE, c.bodyAge());
        var fate = level().getServer() == null ? null : LivesService.fate(level().getServer(), c.id());
        entityData.set(GARB, fate == null ? "" : fate.garb);
        entityData.set(LOOKS, c.job().ordinal() | (sitting() ? SITTING : 0));
        if (getCustomName() == null || !getCustomName().getString().equals(c.fullName())) setCustomName(Component.literal(c.fullName()));
        // Rast je tu, aby malé dieťa malo aj malé telo; vlastnú výšku človeka pridá vykreslenie (Life.tall).
        double size = sk.realms.economy.people.Life.growth(c.bodyAge());
        var attribute = getAttribute(Attributes.SCALE);
        if (attribute != null && Math.abs(attribute.getBaseValue() - size) > 0.001) {
            attribute.setBaseValue(size);
            refreshDimensions();
        }
    }

    public int job() { return entityData.get(LOOKS) & 31; }
    @Override public int age() { return entityData.get(AGE); }
    public boolean sitting() { return (entityData.get(LOOKS) & SITTING) != 0; }
    public void sit(boolean on) { entityData.set(LOOKS, entityData.get(LOOKS) & ~SITTING | (on ? SITTING : 0)); }

    @Override public String said() { return entityData.get(SAID); }

    private int quiet;

    /** Čo práve robí (pre testy a snímky). */
    /** Len kontrola a snímky: kam práve ide za svojím denným programom. */
    public String goal() { return goalSelector.getAvailableGoals().stream().map(g -> g.getGoal()).filter(DutyGoal.class::isInstance).map(g -> ((DutyGoal) g).target == null ? "-" : ((DutyGoal) g).target.toShortString()).findFirst().orElse("-"); }
    public String doing() { return goalSelector.getAvailableGoals().stream().map(g -> g.getGoal()).filter(DutyGoal.class::isInstance).map(g -> String.valueOf(((DutyGoal) g).task)).findFirst().orElse(""); }

    /** Povie vetu, ktorú hráč zblízka vidí nad jeho hlavou. */
    public void say(String packed, int ticks) {
        entityData.set(SAID, packed);
        quiet = tickCount + ticks;
    }

    @Override public int mark() { return entityData.get(MARK); }
    void mark(int mark) { entityData.set(MARK, mark); }

    /** Len klient: posledné gesto a vek bytosti, keď sa začalo. */
    private sk.realms.economy.content.@org.jspecify.annotations.Nullable Gesture gesture;
    private int gestureAt;

    @Override
    public void handleEntityEvent(byte id) {
        var g = sk.realms.economy.content.Gesture.of(id);
        if (g == null) {
            super.handleEntityEvent(id);
            return;
        }
        gesture = g;
        gestureAt = tickCount;
    }

    @Override public sk.realms.economy.content.@org.jspecify.annotations.Nullable Gesture gesture() { return gesture; }
    @Override public int gestureAt() { return gestureAt; }

    /** Koho si naposledy všimol na ulici. */
    private final sk.realms.economy.mind.Reactions.Seen seen = new sk.realms.economy.mind.Reactions.Seen();

    /** Reakcie na okoloidúceho hráča a rada, keď mu hráč siaha do vrecka. */
    private void street(ServerLevel level) {
        if (citizenId == null || isSleeping() || act() != sk.realms.civilization.core.Act.NONE) return;
        for (var p : level.players()) {
            if (p.tickCount % 10 >= 5 || !LawService.reaching(p, this)) continue;
            Vec3 way = getBoundingBox().getCenter().subtract(p.getEyePosition());
            if (p.getLookAngle().dot(way.normalize()) > .9) p.sendOverlayMessage(Component.translatable("realms_civilization.law.reach", LawService.notice(p, this)));
        }
        if (mark() == 0 && !sitting()) {
            var k = sk.realms.economy.mind.Reactions.look(level, this, citizenId, seen);
            if (k != sk.realms.economy.mind.Reactions.Kind.NONE) {
                var near = level.getNearestPlayer(this, 8);
                if (near instanceof net.minecraft.server.level.ServerPlayer sp) say(sk.realms.economy.mind.PersonTalk.hello(sk.realms.economy.mind.Minds.of(level.getServer(), citizenId), citizenId, sk.realms.economy.mind.Minds.guise(sp).id(), sk.realms.economy.mind.Minds.day(level.getServer())), 60);
            }
        }
    }

    /** Čo postava v paláci práve predvádza. */
    public sk.realms.civilization.core.Act act() { return sk.realms.civilization.core.Act.values()[Math.floorMod(entityData.get(ACT), sk.realms.civilization.core.Act.values().length)]; }
    void act(sk.realms.civilization.core.Act a) { if (act() != a) entityData.set(ACT, a.ordinal()); }

    private final com.geckolib.animatable.instance.AnimatableInstanceCache moves = com.geckolib.util.GeckoLibUtil.createInstanceCache(this);

    @Override
    public com.geckolib.animatable.instance.AnimatableInstanceCache getAnimatableInstanceCache() { return moves; }

    /** Pohyb sa volí podľa {@link #act()}; medzi dvoma pohybmi postava plynule prejde za štyri desatiny sekundy. */
    @Override
    public void registerControllers(com.geckolib.animatable.manager.AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new com.geckolib.animation.AnimationController<CitizenEntity>("act", 8, test -> {
            sk.realms.civilization.core.Act a = act();
            if (a == sk.realms.civilization.core.Act.NONE) return com.geckolib.animation.object.PlayState.STOP;
            return test.setAndContinue(a.animation());
        }));
    }

    /** Miesto v paláci na dnešný večer, alebo {@code null}. */
    private sk.realms.civilization.core.House.Spot den() {
        if (settlementId == null || !(level() instanceof ServerLevel sl)) return null;
        var state = CivilizationService.state(sl.getServer());
        Settlement s = state.settlement(settlementId);
        return s == null ? null : HouseService.spot(state, s, citizenId);
    }

    /** Noc alebo choroba: ostáva v posteli. */
    boolean resting() {
        if (den() != null) return false;
        if (job() == Job.GUARD.ordinal()) return guardRests();
        if (level() instanceof ServerLevel sl && LivesService.prowling(sl, citizen())) return false;
        if (level().isDarkOutside()) return true;
        Citizen c = citizen();
        return c != null && c.laid() && c.bed() != null;
    }

    /** Nočná stráž spí cez deň, denná v noci. */
    private boolean guardRests() {
        Citizen c = citizen();
        if (c == null || c.laid()) return c != null && c.bed() != null;
        Site post = c.work() == null ? null : CivilizationService.state(((ServerLevel) level()).getServer()).site(c.work());
        return post != null ? !TownService.onDuty(post, c, WorkService.clock((ServerLevel) level()) >= WorkService.NIGHT) : level().isDarkOutside();
    }

    public UUID citizenId() { return citizenId; }
    public UUID settlementId() { return settlementId; }
    @Override public int look() { return skin(); }
    @Override public String garb() { return !entityData.get(GARB).isEmpty() ? entityData.get(GARB) : Job.values()[Math.floorMod(job(), Job.values().length)].key(); }
    public int skin() { return entityData.get(SKIN); }

    /** Presun na bezpečné miesto pred vchodom stavby (zaseknutý staviteľ, blok pod nohami). */
    public void toEntrance(Site site) {
        Blueprint plan = Blueprint.get(site.plan());
        if (plan == null) return;
        BlockPos at = plan.entrance(site.origin(), site.facing());
        var box = plan.box(site.origin(), site.facing());
        while (box.isInside(at)) at = at.relative(site.facing());
        at = level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.relative(site.facing()));
        getNavigation().stop();
        teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
    }

    /** Po ceste sa chodí rýchlejšie: po chodníku o 10 %, po dlažbe o 25 %. */
    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (tickCount % 200 == 0 && getHealth() < getMaxHealth()) heal(1);
        if (tickCount % 5 == 0) street(level);
        if (!said().isEmpty() && tickCount > quiet) entityData.set(SAID, "");
        if (tickCount % 10 != 0) return;
        var ground = getBlockStateOn();
        double speed = !sk.realms.civilization.build.RoadService.surface(ground) ? 0.5 : ground.is(net.minecraft.world.level.block.Blocks.DIRT_PATH) || ground.is(net.minecraft.world.level.block.Blocks.GRAVEL) || ground.is(net.minecraft.world.level.block.Blocks.COARSE_DIRT) ? 0.55 : 0.625;
        var attribute = getAttribute(Attributes.MOVEMENT_SPEED);
        if (attribute.getBaseValue() != speed) attribute.setBaseValue(speed);
    }

    private void hold(ItemStack stack) {
        if (!ItemStack.isSameItem(getMainHandItem(), stack)) setItemSlot(EquipmentSlot.MAINHAND, stack);
    }

    Citizen citizen() {
        if (citizenId == null || !(level() instanceof ServerLevel sl)) return null;
        return CivilizationService.state(sl.getServer()).person(citizenId);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("realms_citizen", UUIDUtil.CODEC, citizenId);
        output.storeNullable("realms_settlement", UUIDUtil.CODEC, settlementId);
        output.putInt("realms_skin", skin());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        citizenId = input.read("realms_citizen", UUIDUtil.CODEC).orElse(null);
        settlementId = input.read("realms_settlement", UUIDUtil.CODEC).orElse(null);
        entityData.set(SKIN, input.getIntOr("realms_skin", 0));
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, damage);
        if (!Harm.meant(source)) return false;
        if (source.getEntity() instanceof ServerPlayer p) LawService.struck(p, this);
        // Deťom sa neublíži.
        Citizen c = citizen();
        if (c == null || c.child()) return false;
        if (isSleeping()) stopSleeping();
        return super.hurtServer(level, source, damage);
    }

    /** Kto zomrie cudzou rukou, zomrie naozaj: rodina smúti, osada ho pochová a na jeho miesto nevyrastie nové telo. */
    @Override
    public void die(DamageSource source) {
        boolean was = dead;
        super.die(source);
        if (was || !dead || !(level() instanceof ServerLevel level) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !Harm.meant(source)) return;
        Citizen c = citizen();
        if (c == null) return;
        if (source.getEntity() instanceof ServerPlayer p) LawService.slain(p, this);
        // Telo ešte dopadne na zem, preto už nepatrí záznamu, ktorý sa ruší.
        c.setBody(null);
        Minds.end(level.getServer(), c.id(), MindEvent.Kind.KILLED);
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.VILLAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.VILLAGER_DEATH; }

    /** Obyvateľ neopúšťa Svet portálom (telo v inej dimenzii by osada nevedela nájsť ani obnoviť). */
    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel sl && citizenId != null) {
            CivilizationService.bodyLost(sl.getServer(), citizenId, getUUID());
        }
        super.remove(reason);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level() instanceof ServerLevel sl) {
            Citizen c = citizen();
            if (player instanceof net.minecraft.server.level.ServerPlayer thief && LawService.errand(citizenId) == null && LawService.reaching(thief, this)) {
                LawService.pocket(thief, this);
                return InteractionResult.SUCCESS_SERVER;
            }
            // Najprv človek: pozdraví a dá sa s ním hovoriť. Práca a bývanie sú o jeden klik ďalej (PersonMenu.addBook).
            if (c != null && !(player instanceof net.minecraft.server.level.ServerPlayer sp && (sk.realms.economy.menu.PersonMenu.open(sp, c.id()) || CivilizationService.openCitizen(sp, c)))) {
                long time = CivilizationService.time(sl.getServer());
                Component home = c.home() == null
                        ? Component.translatable("realms_civilization.citizen.no_home")
                        : Component.translatable("realms_civilization.citizen.home", c.home().getX(), c.home().getY(), c.home().getZ());
                player.sendSystemMessage(Component.translatable("realms_civilization.citizen.info", c.fullName(), c.age(time),
                        Component.translatable(c.job() == Job.NONE ? c.role().translationKey(c.female()) : c.job().translationKey(c.female())), home));
            }
        }
        return InteractionResult.SUCCESS;
    }

    /** Spiaci obyvateľ leží v posteli: AI (prechádzky, pohľady) beží až po prebudení. */
    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || isSleeping();
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && isSleeping() && level().isBrightOutside() && !(tickCount % 20 != 0 || resting())) stopSleeping();
        else if (isSleeping() && tickCount % 100 == 0 && level() instanceof ServerLevel sl && LivesService.prowling(sl, citizen())) stopSleeping();
    }

    /** Svedok: zľakne sa, beží za strážou a hráč ho môže zastaviť rozhovorom. Kto sa s hráčom práve rozpráva, neodchádza. */
    static final class WitnessGoal extends Goal {
        private final CitizenEntity mob;
        private int ticks;

        WitnessGoal(CitizenEntity mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() { return mob.citizenId != null && !mob.isSleeping() && (LawService.errand(mob.citizenId) != null || !mob.sitting() && mob.act() == sk.realms.civilization.core.Act.NONE && LawService.talking(mob) != null); }

        @Override
        public boolean requiresUpdateEveryTick() { return true; }

        @Override
        public void start() {
            ticks = 0;
            mob.getNavigation().stop();
            mob.hold(ItemStack.EMPTY);
        }

        @Override
        public void tick() {
            ticks++;
            var p = LawService.talking(mob);
            if (p != null) {
                mob.getNavigation().stop();
                mob.getLookControl().setLookAt(p, 30, 30);
                return;
            }
            if (ticks % 10 != 0) return;
            BlockPos to = LawService.refuge(mob);
            if (to != null && mob.blockPosition().distSqr(to) > 6) mob.getNavigation().moveTo(to.getX() + .5, to.getY(), to.getZ() + .5, 1.05);
        }

        @Override
        public void stop() { mob.getNavigation().stop(); }
    }

    /** Stráž, ktorá spoznala hľadaného, ide po ňom; keď niekto len počul krik, ide sa pozrieť na miesto. */
    static final class ArrestGoal extends Goal {
        private final CitizenEntity mob;
        private net.minecraft.server.level.ServerPlayer prey;
        private BlockPos alarm;

        ArrestGoal(CitizenEntity mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private boolean find() {
            if (mob.citizenId == null || mob.job() != Job.GUARD.ordinal() || mob.isSleeping() || LawService.errand(mob.citizenId) != null) return false;
            prey = LawService.hunt(mob);
            alarm = prey == null ? LawService.alarm(mob) : null;
            return prey != null || alarm != null;
        }

        @Override
        public boolean canUse() { return mob.tickCount % 10 == mob.getId() % 10 && find(); }

        @Override
        public boolean canContinueToUse() { return find(); }

        @Override
        public void start() { mob.hold(new ItemStack(net.minecraft.world.item.Items.IRON_SWORD)); }

        @Override
        public void tick() {
            if (prey != null) {
                mob.getLookControl().setLookAt(prey, 40, 30);
                if (mob.distanceToSqr(prey) < 5) mob.getNavigation().stop();
                else mob.getNavigation().moveTo(prey, 1.15);
            } else if (alarm != null) {
                if (mob.blockPosition().distSqr(alarm) > 9) mob.getNavigation().moveTo(alarm.getX() + .5, alarm.getY(), alarm.getZ() + .5, .95);
                else mob.getLookControl().setLookAt(mob.getX() + Math.cos(mob.tickCount / 14.0) * 4, mob.getEyeY(), mob.getZ() + Math.sin(mob.tickCount / 14.0) * 4);
            }
        }

        @Override
        public void stop() {
            prey = null;
            mob.getNavigation().stop();
            mob.hold(ItemStack.EMPTY);
        }
    }

    /** Kto sa vrátil kvôli hráčovi, ide rovno za ním a s ním najviac dvaja ďalší. */
    static final class VisitGoal extends Goal {
        private final CitizenEntity mob;
        private net.minecraft.server.level.ServerPlayer to;

        VisitGoal(CitizenEntity mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            to = mob.isSleeping() ? null : LivesService.visiting(mob);
            if (to == null && !mob.isSleeping()) to = TaleService.visiting(mob);
            return to != null;
        }

        @Override
        public boolean requiresUpdateEveryTick() { return true; }

        @Override
        public void start() {
            mob.sit(false);
            mob.hold(ItemStack.EMPTY);
        }

        @Override
        public void tick() {
            mob.getLookControl().setLookAt(to, 40, 30);
            if (mob.distanceToSqr(to) < 9) {
                mob.getNavigation().stop();
                if (!TaleService.arrived(mob, to)) LivesService.arrived(mob, to);
            } else if (mob.tickCount % 10 == 0) mob.getNavigation().moveTo(to, .8);
        }

        @Override
        public void stop() { mob.getNavigation().stop(); }
    }

    /** Človek z príbehu drží svoje miesto v ňom ({@link TaleService}): sedí pri stole, čaká pred izbou, stojí pri hrobe. */
    static final class TaleGoal extends Goal {
        /** Po toľkých tikoch neúspešnej cesty sa na miesto postaví sám. */
        private static final int STUCK = 300;
        private final CitizenEntity mob;
        private TaleService.Post post;
        private int ticks;

        TaleGoal(CitizenEntity mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            post = mob.isSleeping() || mob.resting() ? null : TaleService.post(mob);
            return post != null;
        }

        @Override
        public boolean canContinueToUse() {
            BlockPos was = post == null ? null : post.at();
            if (!canUse()) return false;
            if (!post.at().equals(was)) start();
            return true;
        }

        @Override
        public boolean requiresUpdateEveryTick() { return true; }

        @Override
        public void start() {
            ticks = 0;
            mob.hold(ItemStack.EMPTY);
        }

        @Override
        public void tick() {
            Vec3 at = Vec3.atBottomCenterOf(post.at());
            if (mob.sitting() && (!post.sit() || mob.position().distanceToSqr(at) > 1)) {
                mob.sit(false);
                mob.snapTo(mob.getX(), Math.floor(mob.getY()), mob.getZ(), mob.getYRot(), 0);
            }
            boolean there = mob.sitting() || mob.position().distanceToSqr(at) < (post.sit() ? 3.2 : .8);
            if (!there && ticks++ > STUCK) {
                mob.teleportTo(at.x, at.y, at.z);
                there = true;
            }
            if (!there) {
                if (ticks % 10 == 1) mob.getNavigation().moveTo(at.x, at.y, at.z, .7);
                return;
            }
            ticks = 0;
            mob.getNavigation().stop();
            var near = mob.level().getNearestPlayer(mob, 5);
            if (post.sit()) {
                float yaw = (float) Math.toDegrees(Math.atan2(-(post.look().getX() - post.at().getX()), post.look().getZ() - post.at().getZ()));
                mob.sit(true);
                mob.setDeltaMovement(Vec3.ZERO);
                mob.snapTo(at.x, at.y + .5, at.z, yaw, 0);
                mob.setYBodyRot(yaw);
            }
            if (near != null) mob.getLookControl().setLookAt(near, 30, 30);
            else if (post.look() != null) mob.getLookControl().setLookAt(Vec3.atCenterOf(post.look()));
        }

        @Override
        public void stop() {
            if (mob.sitting()) {
                mob.sit(false);
                mob.snapTo(mob.getX(), Math.floor(mob.getY()), mob.getZ(), mob.getYRot(), 0);
            }
            mob.getNavigation().stop();
        }
    }

    /** Kto sa hráča bojí, na chvíľu od neho cúvne. */
    static final class BackOffGoal extends Goal {
        private final CitizenEntity mob;

        BackOffGoal(CitizenEntity mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() { return mob.seen.from != null && mob.seen.until > mob.level().getGameTime() && !mob.sitting() && !mob.isSleeping(); }

        @Override
        public void start() {
            Vec3 to = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(mob, 7, 4, mob.seen.from.position());
            if (to != null) mob.getNavigation().moveTo(to.x, to.y, to.z, .8);
        }

        @Override
        public void stop() {
            mob.seen.from = null;
            mob.getNavigation().stop();
        }
    }

    /** Domov na noc: dôjde k vlastnej posteli a ľahne si. Ak sa tam dlho nevie dostať, presunie sa k nej bezpečne. */
    static final class GoHomeGoal extends Goal {
        private final CitizenEntity mob;
        private BlockPos bed;
        private int ticks;

        GoHomeGoal(CitizenEntity mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        private BlockPos homeBed() {
            Citizen c = mob.citizen();
            BlockPos at = c == null ? null : c.bed();
            if (at == null) return null;
            BlockState state = mob.level().getBlockState(at);
            if (!(state.getBlock() instanceof BedBlock) || state.getValue(BedBlock.PART) != BedPart.HEAD) return null;
            if (state.getValue(BedBlock.OCCUPIED) && !at.equals(mob.getSleepingPos().orElse(null))) return null;
            return at;
        }

        @Override
        public boolean canUse() {
            if (mob.isSleeping() || !mob.resting()) return false;
            bed = homeBed();
            return bed != null;
        }

        @Override
        public boolean canContinueToUse() {
            return mob.resting() && bed != null && !mob.isSleeping();
        }

        @Override
        public void start() {
            ticks = 0;
            mob.getNavigation().moveTo(bed.getX() + 0.5, bed.getY(), bed.getZ() + 0.5, 0.6);
        }

        @Override
        public void tick() {
            ticks++;
            if (mob.blockPosition().distSqr(bed) <= 4.0) {
                mob.getNavigation().stop();
                mob.startSleeping(bed);
                return;
            }
            if (ticks % 40 == 0 && mob.getNavigation().isDone()) {
                mob.getNavigation().moveTo(bed.getX() + 0.5, bed.getY(), bed.getZ() + 0.5, 0.6);
            }
            if (ticks > HOME_TIMEOUT) {
                // Zaseknutý obyvateľ nesmie zablokovať osadu: presun k vlastnej posteli (nie do neznámeho miesta).
                mob.getNavigation().stop();
                mob.startSleeping(bed);
            }
        }

        @Override
        public void stop() {
            mob.getNavigation().stop();
        }
    }

    /** Voľný staviteľ kladie cestu: drží sa pri práve kladenom políčku. Samotnú prácu počíta RoadService. */
    static final class RoadGoal extends Goal {
        private final CitizenEntity mob;
        private int ticks;

        RoadGoal(CitizenEntity mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private BlockPos work() {
            Citizen c = mob.citizen();
            if (c == null || c.job() != Job.BUILDER || c.site != null || mob.level().isDarkOutside()) return null;
            var s = CivilizationService.state(((ServerLevel) mob.level()).getServer()).settlement(c.settlement());
            return s == null ? null : sk.realms.civilization.build.RoadService.work(s);
        }

        @Override
        public boolean canUse() { return !mob.isSleeping() && work() != null; }

        @Override
        public boolean canContinueToUse() { return canUse(); }

        @Override
        public void tick() {
            BlockPos at = work();
            if (at == null) return;
            ticks++;
            mob.getLookControl().setLookAt(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5);
            if (mob.blockPosition().distSqr(at) < 12) {
                mob.getNavigation().stop();
                mob.hold(new ItemStack(net.minecraft.world.item.Items.IRON_SHOVEL));
                if (ticks % 4 == 0) mob.swing(InteractionHand.MAIN_HAND);
            } else if (mob.getNavigation().isDone() || ticks % 20 == 0) {
                mob.getNavigation().moveTo(at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 0.7);
            }
        }

        @Override
        public void stop() {
            mob.getNavigation().stop();
            mob.hold(ItemStack.EMPTY);
        }
    }

    /** Strážnik v službe zaútočí na nestvoru v okolí a osadu pri tom neopustí. */
    static final class GuardGoal extends Goal {
        private static final int SIGHT = 18;
        private final CitizenEntity mob;
        private net.minecraft.world.entity.monster.Monster enemy;
        private int cooldown;
        /** Ako dlho (tiky) prenasleduje, kým to vzdá; nestvora, ku ktorej sa naposledy nedostal. */
        private static final int PATIENCE = 200;
        private int chase, lost = -1;

        GuardGoal(CitizenEntity mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private boolean fits(net.minecraft.world.entity.monster.Monster m) {
            Citizen c = mob.citizen();
            var s = c == null ? null : CivilizationService.state(((ServerLevel) mob.level()).getServer()).settlement(c.settlement());
            return s != null && m.isAlive() && s.contains(m.blockPosition()) && m.distanceToSqr(mob) < (SIGHT + 6) * (SIGHT + 6);
        }

        @Override
        public boolean canUse() {
            if (mob.job() != Job.GUARD.ordinal() || mob.tickCount % 10 != mob.getId() % 10 || mob.isSleeping() || mob.resting()) return false;
            enemy = null;
            for (var m : mob.level().getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, mob.getBoundingBox().inflate(SIGHT, 6, SIGHT))) {
                // Nestvora v jaskyni pod mestom alebo za múrom ho neodláka od tej, ku ktorej sa dostane.
                if (fits(m) && m.getId() != lost && mob.hasLineOfSight(m) && (enemy == null || m.distanceToSqr(mob) < enemy.distanceToSqr(mob))) enemy = m;
            }
            chase = 0;
            return enemy != null;
        }

        @Override
        public boolean canContinueToUse() { return enemy != null && fits(enemy) && !mob.resting(); }

        @Override
        public boolean requiresUpdateEveryTick() { return true; }

        @Override
        public void start() { mob.hold(new ItemStack(net.minecraft.world.item.Items.IRON_SWORD)); }

        @Override
        public void tick() {
            cooldown--;
            mob.getLookControl().setLookAt(enemy, 30, 30);
            if (mob.distanceToSqr(enemy) > 5) {
                if (++chase > PATIENCE) {                              // nedá sa k nej prísť: nechá ju tak
                    lost = enemy.getId();
                    enemy = null;
                    return;
                }
                if (mob.getNavigation().isDone() || mob.tickCount % 10 == 0) mob.getNavigation().moveTo(enemy, 0.95);
                return;
            }
            mob.getNavigation().stop();
            chase = 0;
            if (cooldown > 0) return;
            cooldown = 16;
            mob.swing(InteractionHand.MAIN_HAND);
            Citizen c = mob.citizen();
            ServerLevel level = (ServerLevel) mob.level();
            enemy.hurtServer(level, mob.damageSources().mobAttack(mob), 6 + (c == null ? 0 : c.skill(Job.GUARD) / 25F));
            enemy.knockback(0.4, mob.getX() - enemy.getX(), mob.getZ() - enemy.getZ());
            if (!enemy.isAlive()) TownService.repelled(level, mob.settlementId());
        }

        @Override
        public void stop() {
            enemy = null;
            mob.getNavigation().stop();
            mob.hold(ItemStack.EMPTY);
        }
    }

    /**
     * Staviteľ na stavbe: chodí popri práve kladenom bloku, drží jeho materiál a zaháňa sa kladivom; občas si odskočí do
     * skladu po ďalší náklad. Koľko sa postaví, počíta BuildService, pohyb je obraz práce.
     */
    static final class BuildGoal extends Goal {
        private static final int LOAD_TICKS = 20 * 45;
        private final CitizenEntity mob;
        private int ticks;
        private int stuck;
        private long shown;
        private BlockPos store;

        BuildGoal(CitizenEntity mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private Site site() {
            Citizen c = mob.citizen();
            if (c == null || c.job() != Job.BUILDER || c.site == null || mob.level().isDarkOutside()) return null;
            Site s = CivilizationService.state(((ServerLevel) mob.level()).getServer()).site(c.site);
            return s == null || s.done() ? null : s;
        }

        @Override
        public boolean canUse() { return !mob.isSleeping() && site() != null; }

        @Override
        public boolean canContinueToUse() { return canUse(); }

        @Override
        public boolean requiresUpdateEveryTick() { return true; }

        @Override
        public void start() {
            ticks = mob.getRandom().nextInt(LOAD_TICKS / 2);
            stuck = 0;
            store = null;
        }

        @Override
        public void tick() {
            Site site = site();
            if (site == null) return;
            ticks++;
            Blueprint plan = Blueprint.get(site.plan());
            BoundingBox box = plan.box(site.origin(), site.facing());
            boolean near = AABB.of(box).inflate(6).contains(mob.position());
            if (store == null && ticks % LOAD_TICKS == 0 && site.state() == Site.State.BUILDING && near) {
                Citizen c = mob.citizen();
                var s = CivilizationService.state(((ServerLevel) mob.level()).getServer()).settlement(c.settlement());
                store = s.warehouses().stream().filter(w -> w.distSqr(site.origin()) < 40 * 40).findFirst().orElse(null);
                stuck = 0;
            }
            if (store != null) {
                walk(store, 3);
                if (mob.blockPosition().distSqr(store) < 9 || stuck > 20 * 15) {
                    store = null;
                    stuck = 0;
                }
                return;
            }
            BlockPos focus = site.focus == null || !box.isInside(site.focus) ? plan.entrance(site.origin(), site.facing()) : site.focus;
            double dx = mob.getX() - focus.getX() - 0.5, dz = mob.getZ() - focus.getZ() - 0.5;
            if (near && dx * dx + dz * dz < 25) {
                stuck = 0;
                if (dx * dx + dz * dz < 9) mob.getNavigation().stop();
            } else {
                walk(focus, near ? 4 : 2);
                if (!near && stuck > 20 * 30) {
                    mob.toEntrance(site);
                    stuck = 0;
                }
            }
            mob.getLookControl().setLookAt(focus.getX() + 0.5, focus.getY() + 0.5, focus.getZ() + 0.5);
            if (site.held != null && !site.held.isAir()) mob.hold(new ItemStack(site.held.getBlock()));
            if (near && site.worked != shown && ticks % 6 == 0) {
                shown = site.worked;
                mob.swing(InteractionHand.MAIN_HAND);
            }
        }

        private void walk(BlockPos to, int reach) {
            stuck++;
            if (mob.getNavigation().isDone() || ticks % 40 == 0) {
                var path = mob.getNavigation().createPath(to, reach);
                if (path != null) mob.getNavigation().moveTo(path, 0.7);
            }
        }

        @Override
        public void stop() {
            mob.getNavigation().stop();
            mob.hold(ItemStack.EMPTY);
        }
    }

    /**
     * Denný program: práca na pozemku či v budove, obed v kuchyni, večer krčma. Kam a kedy, určuje {@code CivilizationService.placeFor};
     * koľko sa urobí, počíta {@code WorkService} a pohyb je len obraz práce.
     */
    static final class DutyGoal extends Goal {
        private final CitizenEntity mob;
        private int ticks, stuck;
        private long shown;
        /** {@code post} je pult či políčko, {@code target} miesto, kde pri ňom stojí. */
        private BlockPos target, post, stood;
        private Site work;
        /** S kým je na večernej prechádzke: stoja pri sebe a pozerajú na seba. */
        private @org.jspecify.annotations.Nullable CitizenEntity mate;
        private boolean hearts;
        /** Práve robený úkon: koľko tikov ešte trvá, koľký je v poradí a kedy k nemu človek vykročil. */
        private Chores.@org.jspecify.annotations.Nullable Task task;
        private int left, count, since;
        /** Na miesto sa nedá dôjsť, robí odtiaľto. */
        private boolean here;
        /** Čo nesie kuriér. */
        private ItemStack load = ItemStack.EMPTY;

        DutyGoal(CitizenEntity mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private boolean find() {
            target = null;
            work = null;
            Citizen c = mob.citizen();
            if (c == null || mob.isSleeping() || (c.job() == Job.GUARD || mob.den() != null ? mob.resting() : mob.level().isDarkOutside() && !LivesService.prowling((ServerLevel) mob.level(), c))) return false;
            ServerLevel level = (ServerLevel) mob.level();
            var state = CivilizationService.state(level.getServer());
            Settlement s = state.settlement(c.settlement());
            if (s == null) return false;
            int clock = WorkService.clock(level);
            BlockPos now = CivilizationService.placeFor(state, s, c, false, clock);
            Settlement.Trip trip = s.trips.get(c.id());
            load = trip == null || trip.item() == null ? ItemStack.EMPTY : trip.item().create();
            Settlement.Gathering g = s.gatherings.peekFirst();
            int seat = g != null && g.at.equals(now) ? g.people.indexOf(c.id()) : -1;
            boolean walk = WorkService.evening(clock) && now != null && now.equals(FamilyService.stroll(s, c));
            // Priatelia a zaľúbení stoja pri sebe rovnako ako pár na prechádzke.
            java.util.UUID with = walk ? c.partner : now == null || seat >= 0 ? null : LivesService.company(state, s, c, clock);
            if (with != null && !walk && !now.equals(LivesService.together(state, s, c, clock))) with = null;
            java.util.UUID pal = with;
            hearts = walk;
            if (pal != null) seat = c.id().compareTo(pal) < 0 ? 0 : 1;
            mate = pal != null ? level.getEntitiesOfClass(CitizenEntity.class, mob.getBoundingBox().inflate(5)).stream().filter(o -> pal.equals(o.citizenId())).findFirst().orElse(null) : null;
            if (now != null && (!now.equals(post) || stood == null)) stood = seat < 0 ? stand(level, now) : pal != null ? beside(level, now, seat, c.id().hashCode() ^ pal.hashCode()) : around(level, now, seat);
            post = now;
            target = now == null ? null : stood;
            if (target != null && c.work() != null && !WorkService.lunch(clock)) work = state.site(c.work());
            boolean chores = work != null && trip == null && Chores.has(work.kind()) && now.equals(CivilizationService.workSpot(work, c));
            if (!chores) task = null;
            else {
                if (task == null || left <= 0) {
                    task = Chores.next(level, work, mob, count++, task);
                    left = task == null ? 0 : task.ticks();
                    since = ticks;
                    here = false;
                }
                if (task != null) {
                    target = task.stand();
                    stood = null;                                       // po práci si miesto nájde nanovo
                }
            }
            return target != null;
        }

        /** Pri pulte sa ľudia rozostúpia po miestnosti, nestoja všetci na jednom mieste. Mimo pultu ostáva miesto, ako je. */
        private BlockPos stand(ServerLevel level, BlockPos at) {
            if (level.getBlockState(at).getCollisionShape(level, at).isEmpty()) return at;
            if (LeisureService.seat(level.getBlockState(at))) return at.above();                    // sedadlo v aréne: treba naň vyjsť
            List<BlockPos> free = free(level, at);
            return free.isEmpty() ? at : free.get(Math.floorMod(mob.getUUID().hashCode(), free.size()));
        }

        /** Voľné miesta do troch blokov, odkiaľ na cieľ vidno. */
        private List<BlockPos> free(ServerLevel level, BlockPos at) {
            List<BlockPos> free = new ArrayList<>();
            Vec3 from = Vec3.atBottomCenterOf(at).add(0, 1.4, 0);
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-3, -1, -3), at.offset(3, 0, 3))) {
                if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty() || !level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) continue;
                if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) continue;
                Vec3 to = Vec3.atBottomCenterOf(p).add(0, 1.4, 0);
                if (level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getType() == HitResult.Type.MISS) free.add(p.immutable());
            }
            return free;
        }

        /** Pár na prechádzke: dve voľné miesta hneď vedľa seba, každý pár má svoje. */
        private BlockPos beside(ServerLevel level, BlockPos at, int seat, int pair) {
            List<BlockPos> free = free(level, at);
            if (free.isEmpty()) return at;
            BlockPos first = free.get(Math.floorMod(pair, free.size()));
            return seat == 0 ? first : free.stream().filter(p -> !p.equals(first)).min(java.util.Comparator.comparingDouble(p -> p.distSqr(first))).orElse(first);
        }

        /** Zhromaždenie: prví dvaja stoja v strede, ostatní v kruhu okolo nich, každý na svojom mieste. */
        private BlockPos around(ServerLevel level, BlockPos at, int seat) {
            List<BlockPos> free = new ArrayList<>();
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-4, -1, -4), at.offset(4, 1, 4))) {
                double d = p.distSqr(at);
                if (d > 18 || seat >= 2 && d < 4 || (p.getX() + p.getZ() & 1) != 0 && seat >= 2) continue;
                if (level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                        && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) free.add(p.immutable());
            }
            free.sort(java.util.Comparator.comparingDouble(p -> p.distSqr(at)));
            return free.isEmpty() ? at : free.get(Math.min(seat < 2 ? seat : seat - 2, free.size() - 1));
        }

        @Override
        public boolean canUse() { return mob.tickCount % 10 == mob.getId() % 10 && find(); }

        @Override
        public boolean canContinueToUse() { return mob.tickCount % 20 != 0 ? target != null && !mob.isSleeping() : find(); }

        @Override
        public boolean requiresUpdateEveryTick() { return true; }

        @Override
        public void start() { stuck = 0; }

        /**
         * Večer v paláci: postava stojí či sedí na svojom mieste a predvádza, čo jej patrí. Tanečník na pódiu sa nesnaží
         * dôjsť po svojich: keď je v budove a nie je na mieste, postaví sa naň.
         */
        private boolean palace() {
            var spot = mob.den();
            if (spot == null) {
                mob.act(sk.realms.civilization.core.Act.NONE);
                return false;
            }
            ServerLevel level = (ServerLevel) mob.level();
            BlockPos at = spot.at();
            double dx = mob.getX() - at.getX() - 0.5, dz = mob.getZ() - at.getZ() - 0.5, d = dx * dx + dz * dz;
            // Pódium je vyššie než podlaha; kto by ostal zapadnutý v doske, postaví sa na ňu.
            double top = Math.max(0, level.getBlockState(at).getCollisionShape(level, at).max(Direction.Axis.Y)), foot = at.getY() + (spot.seat() ? Math.min(0.5, top) : top);
            boolean there = d < 0.35 && mob.getY() > foot - 0.1 && mob.getY() < at.getY() + 1.2;
            if (!there) {
                mob.act(sk.realms.civilization.core.Act.NONE);
                stuck++;
                if (d < 3 || stuck > 20 * 20 || !level.getBlockState(at).getCollisionShape(level, at).isEmpty() && d < 40) {
                    mob.getNavigation().stop();
                    mob.snapTo(at.getX() + 0.5, foot, at.getZ() + 0.5);
                    stuck = 0;
                } else if (mob.getNavigation().isDone() && ticks % 10 == 0) mob.getNavigation().moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.65);
                return true;
            }
            mob.getNavigation().stop();
            mob.setDeltaMovement(0, Math.min(0, mob.getDeltaMovement().y), 0);
            mob.sit(spot.seat());
            float yaw = (float) (Math.atan2(spot.face().getZ() - at.getZ(), spot.face().getX() - at.getX()) * 180 / Math.PI) - 90;
            mob.setYRot(yaw);
            mob.setYBodyRot(yaw);
            mob.setYHeadRot(yaw);
            if (ticks % 10 == 0) {
                var state = CivilizationService.state(level.getServer());
                mob.act(HouseService.act(state, state.settlement(mob.settlementId), mob.citizenId, level.getGameTime()));
                mob.hold(switch (mob.act()) {
                    case DRINK, POUR -> new ItemStack(sk.realms.civilization.content.CivContent.WINE.get());
                    case WRITE -> new ItemStack(net.minecraft.world.item.Items.FEATHER);
                    default -> ItemStack.EMPTY;
                });
            }
            return true;
        }

        /** Lavička: dosadne si a pozerá smerom, ktorým je otočená. */
        private boolean bench() {
            BlockState b = mob.level().getBlockState(post);
            if (work == null && LeisureService.seat(b)) return stands(b);
            if (!b.is(sk.realms.civilization.content.CivContent.STREET_BENCH.get())) return false;
            if (mob.sitting()) return true;
            if (mob.blockPosition().distSqr(post) > 5) return false;
            mob.getNavigation().stop();
            mob.sit(true);
            mob.setDeltaMovement(Vec3.ZERO);
            float yaw = b.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING).toYRot();
            mob.snapTo(post.getX() + 0.5, post.getY() + 0.5, post.getZ() + 0.5, yaw, 0);
            mob.setYBodyRot(yaw);
            mob.setYHeadRot(yaw);
            mob.hold(ItemStack.EMPTY);
            return true;
        }

        /** Divák v aréne: sadne si na stupeň hľadiska tvárou k piesku. */
        private boolean stands(BlockState b) {
            if (mob.sitting()) return true;
            if (mob.blockPosition().distSqr(post) > 5) return false;
            mob.getNavigation().stop();
            mob.sit(true);
            mob.setDeltaMovement(Vec3.ZERO);
            Direction front = b.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING).getOpposite();
            mob.snapTo(post.getX() + 0.5 + front.getStepX() * 0.2, post.getY() + 0.5, post.getZ() + 0.5 + front.getStepZ() * 0.2, front.toYRot(), 0);
            mob.setYBodyRot(front.toYRot());
            mob.setYHeadRot(front.toYRot());
            mob.hold(ItemStack.EMPTY);
            return true;
        }

        /** Gladiátor stojí tvárou k súperovi; na hrách sa striedajú údery, pri výcviku menej často a potichu. */
        private void fight() {
            mob.hold(new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
            ServerLevel level = (ServerLevel) mob.level();
            java.util.UUID rival = LeisureService.rival(work, mob.citizenId);
            CitizenEntity foe = rival == null ? null : level.getEntitiesOfClass(CitizenEntity.class, mob.getBoundingBox().inflate(4)).stream().filter(o -> rival.equals(o.citizenId())).findFirst().orElse(null);
            if (foe == null) return;
            mob.getLookControl().setLookAt(foe);
            boolean games = WorkService.evening(WorkService.clock(level));
            int beat = games ? 24 : 60, turn = mob.citizenId.compareTo(rival) < 0 ? 0 : beat / 2;
            if (level.getGameTime() % beat != turn) return;
            mob.swing(InteractionHand.MAIN_HAND);
            if (!games) return;
            level.playSound(null, mob.blockPosition(), net.minecraft.sounds.SoundEvents.SHIELD_BLOCK.value(), net.minecraft.sounds.SoundSource.NEUTRAL, 0.5F, 0.9F + mob.getRandom().nextFloat() * 0.3F);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, foe.getX(), foe.getY() + 1.2, foe.getZ(), 4, 0.2, 0.3, 0.2, 0.1);
        }

        /** Dôjde k miestu a robí tam, čo k nemu patrí; keď skončí alebo sa tam nedostane, pokračuje ďalším úkonom. */
        private void chore() {
            mob.sit(false);
            ServerLevel level = (ServerLevel) mob.level();
            BlockPos to = task.stand();
            double dx = mob.getX() - to.getX() - .5, dz = mob.getZ() - to.getZ() - .5, d = dx * dx + dz * dz;
            if (!here && (d > 1.3 || Math.abs(mob.getY() - to.getY()) > .7)) {
                mob.hold(task.carry() == null ? ItemStack.EMPTY : new ItemStack(task.carry()));
                if (mob.getNavigation().isDone() && ticks % 8 == 0) {
                    var path = mob.getNavigation().createPath(to, 0);
                    // Ohrada bez prístupu: zviera nakŕmi cez plot, z miesta, kam sa najbližšie dostane.
                    if (path != null && !task.station() && !path.canReach() && d < 100 && path.getEndNode() != null && path.getEndNode().asBlockPos().distSqr(mob.blockPosition()) < 3) here = true;
                    else if (path != null) mob.getNavigation().moveTo(path, 0.65);
                }
                // Ďalšia cesta trvá dlhšie; keď sa ani tak nedostane na miesto, skúsi iné, a z domu si ho dovedie ku vchodu.
                if (ticks - since > (d > 400 ? 1200 : 360)) {
                    if (task.station()) Chores.drop(work, task);
                    if (++stuck >= 3) {
                        mob.toEntrance(work);
                        stuck = 0;
                    }
                    left = 0;
                    if (!find()) target = null;
                }
                return;
            }
            stuck = 0;
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(task.at().getX() + .5, task.at().getY() + .3, task.at().getZ() + .5, 40, 40);
            float yaw = (float) (Math.atan2(task.at().getZ() + .5 - mob.getZ(), task.at().getX() + .5 - mob.getX()) * 180 / Math.PI) - 90;
            if (!task.at().equals(mob.blockPosition())) mob.setYRot(net.minecraft.util.Mth.approachDegrees(mob.getYRot(), yaw, 25));
            mob.hold(task.tool() == null ? ItemStack.EMPTY : new ItemStack(task.tool()));
            int beat = task.move().ticks, at = task.ticks() - left;
            if (at % beat == 0 && left >= beat / 2) task.move().play(mob);
            // Zvuk padne s úderom, nie s rozmachom.
            if (at % beat == beat * 6 / 10 && task.sound() != null) {
                level.playSound(null, mob.blockPosition(), task.sound(), net.minecraft.sounds.SoundSource.NEUTRAL, task.volume(), 0.85F + mob.getRandom().nextFloat() * 0.3F);
                if (task.water()) level.sendParticles(net.minecraft.core.particles.ParticleTypes.SPLASH, task.at().getX() + .5, task.at().getY() + .4, task.at().getZ() + .5, 14, .3, .1, .3, 0);
            }
            if (--left <= 0 && !find()) target = null;
        }

        @Override
        public void tick() {
            if (target == null) return;
            ticks++;
            if (palace()) return;
            if (task != null) {
                chore();
                return;
            }
            if (mate == null && bench()) return;
            mob.sit(false);
            double dx = mob.getX() - target.getX() - 0.5, dz = mob.getZ() - target.getZ() - 0.5, d = dx * dx + dz * dz;
            if (d < 9) {
                stuck = 0;
                if (d < 0.6 || d < 5 && target.equals(post)) mob.getNavigation().stop();
                else if (mob.getNavigation().isDone() && ticks % 40 == 0) mob.getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 0.65);
                if (mate != null && mate.isAlive()) {
                    mob.getLookControl().setLookAt(mate);
                    if (hearts && ticks % 160 == 0) ((ServerLevel) mob.level()).sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, mob.getX(), mob.getEyeY() + 0.5, mob.getZ(), 1, 0.15, 0.05, 0.15, 0);
                } else if (work == null && target.equals(post)) {
                    // Pred obchodom sa ľudia rozprávajú medzi sebou, nehľadia do zeme.
                    if (ticks % 20 == 0) mob.level().getEntitiesOfClass(CitizenEntity.class, mob.getBoundingBox().inflate(4), o -> o != mob).stream().findFirst().ifPresent(o -> mob.getLookControl().setLookAt(o));
                } else mob.getLookControl().setLookAt(post.getX() + 0.5, post.getY() + 0.5, post.getZ() + 0.5);
            } else {
                stuck++;
                if (mob.getNavigation().isDone() && ticks % 10 == 0 || ticks % 60 == 0) {
                    var path = mob.getNavigation().createPath(target, 1);
                    if (path != null) mob.getNavigation().moveTo(path, 0.65);
                }
                if (work != null && stuck > 20 * 40) {
                    mob.toEntrance(work);
                    stuck = 0;
                }
            }
            if (work == null || work.kind() == null) {
                mob.hold(ItemStack.EMPTY);
                return;
            }
            if (work.kind() == sk.realms.civilization.build.Blueprint.Kind.WAREHOUSE) {
                mob.hold(load);
                return;
            }
            if (work.kind() == sk.realms.civilization.build.Blueprint.Kind.ARENA) {
                fight();
                return;
            }
            mob.hold(new ItemStack(switch (work.kind()) {
                case FARM -> net.minecraft.world.item.Items.IRON_HOE;
                case FORESTER -> net.minecraft.world.item.Items.IRON_AXE;
                case KITCHEN -> net.minecraft.world.item.Items.BOWL;
                case SAWMILL -> net.minecraft.world.item.Items.IRON_AXE;
                case SMITHY -> net.minecraft.world.item.Items.IRON_INGOT;
                case MASONRY, MINE -> net.minecraft.world.item.Items.IRON_PICKAXE;
                case BAKERY -> net.minecraft.world.item.Items.BREAD;
                case SCHOOL -> net.minecraft.world.item.Items.BOOK;
                case GUARDHOUSE -> net.minecraft.world.item.Items.IRON_SWORD;
                case BUILDER -> net.minecraft.world.item.Items.IRON_AXE;
                case INFIRMARY -> net.minecraft.world.item.Items.HONEY_BOTTLE;
                case HERBARY -> net.minecraft.world.item.Items.FERN;
                default -> sk.realms.civilization.content.CivContent.BEER.get();
            }));
            long last = work.workplace().worked;
            // Drevorubač a roľník sa zaháňajú priebežne, kým sa na pracovisku robí.
            boolean busy = work.workplace().status == sk.realms.civilization.core.Workplace.Status.WORKING;
            if (d < 9 && (last != shown && ticks % 6 == 0 || busy && ticks % 24 == 0)) {
                shown = last;
                mob.swing(InteractionHand.MAIN_HAND);
            }
        }

        @Override
        public void stop() {
            target = null;
            task = null;
            mob.sit(false);
            mob.act(sk.realms.civilization.core.Act.NONE);
            mob.getNavigation().stop();
            mob.hold(ItemStack.EMPTY);
        }
    }
}
