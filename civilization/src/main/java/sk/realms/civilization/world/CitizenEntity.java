package sk.realms.civilization.world;

import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Settlement;

/**
 * Telo obyvateľa vo svete. Všetky údaje (meno, vek, domov) sú v {@link Citizen}; entita nesie len odkaz.
 * Cez deň sa prechádza po území, večer ide domov do svojej postele a spí. Nedá sa zabiť bežným útokom
 * (strata zakladateľa by v prvom míľniku osadu zničila); ak predsa zanikne, telo sa obnoví pri radnici.
 */
public class CitizenEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> SKIN = SynchedEntityData.defineId(CitizenEntity.class, EntityDataSerializers.INT);
    /** Po toľkých tickoch neúspešnej cesty domov sa obyvateľ bezpečne presunie k vlastnej posteli. */
    static final int HOME_TIMEOUT = 20 * 40;

    private UUID citizenId;
    private UUID settlementId;

    public CitizenEntity(EntityType<? extends CitizenEntity> type, Level level) {
        super(type, level);
        getNavigation().setCanOpenDoors(true);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SKIN, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new GoHomeGoal(this));
        goalSelector.addGoal(2, new OpenDoorGoal(this, true));
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 0.6));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.5));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    public void bind(Citizen citizen, Settlement settlement) {
        this.citizenId = citizen.id();
        this.settlementId = settlement.id();
        this.entityData.set(SKIN, citizen.skin());
        setCustomName(Component.literal(citizen.fullName()));
        setCustomNameVisible(false);
        setHomeTo(settlement.center(), settlement.radius());
    }

    public UUID citizenId() { return citizenId; }
    public UUID settlementId() { return settlementId; }
    public int skin() { return entityData.get(SKIN); }

    Citizen citizen() {
        if (citizenId == null || !(level() instanceof ServerLevel sl)) return null;
        return CivilizationService.state(sl.getServer()).citizen(citizenId);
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
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        return super.hurtServer(level, source, damage);
    }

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
            if (c != null) {
                long time = sl.getGameTime();
                Component home = c.home() == null
                        ? Component.translatable("realms_civilization.citizen.no_home")
                        : Component.translatable("realms_civilization.citizen.home", c.home().getX(), c.home().getY(), c.home().getZ());
                player.sendSystemMessage(Component.translatable("realms_civilization.citizen.info", c.fullName(), c.age(time),
                        Component.translatable(c.role().translationKey(c.female())), home));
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
        if (!level().isClientSide() && isSleeping() && level().isBrightOutside()) stopSleeping();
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
            if (c == null || c.home() == null) return null;
            BlockState state = mob.level().getBlockState(c.home());
            if (!(state.getBlock() instanceof BedBlock) || state.getValue(BedBlock.PART) != BedPart.HEAD) return null;
            if (state.getValue(BedBlock.OCCUPIED) && !c.home().equals(mob.getSleepingPos().orElse(null))) return null;
            return c.home();
        }

        @Override
        public boolean canUse() {
            if (!mob.level().isDarkOutside() || mob.isSleeping()) return false;
            bed = homeBed();
            return bed != null;
        }

        @Override
        public boolean canContinueToUse() {
            return mob.level().isDarkOutside() && bed != null && !mob.isSleeping();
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
}
