package sk.realms.elite.beast;

import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Štyri vlastné druhy: Pahrebník, Šepotka, Perorožec a Balvanec. Žijú voľne vo svete a stretne ich každý; druh sa pozná podľa typu bytosti.
 * Vo svorke im ciele odoberie {@link Pack}, tu je len ich vlastná povaha a jazda.
 */
public class Beast extends Animal implements com.geckolib.animatable.GeoEntity {
    /** Druhy v poradí okna; body, výška sedla a či lieta. */
    public enum Breed {
        PAHREBNIK(2, 0, false), SEPOTKA(1, 0, true), PEROROZEC(4, 2, true), BALVANEC(5, 1, false);

        public final int points, seats;
        public final boolean flies;

        Breed(int points, int seats, boolean flies) {
            this.points = points;
            this.seats = seats;
            this.flies = flies;
        }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    private static final EntityDataAccessor<Boolean> BOW = SynchedEntityData.defineId(Beast.class, EntityDataSerializers.BOOLEAN);
    private int bowed;

    public Beast(EntityType<? extends Beast> type, Level level) {
        super(type, level);
        if (breed() == Breed.SEPOTKA) moveControl = new FlyingMoveControl(this, 20, false);
    }

    public final Breed breed() { return BeastContent.breed(getType()); }

    public static AttributeSupplier.Builder attributes(Breed b) {
        AttributeSupplier.Builder a = Animal.createAnimalAttributes().add(Attributes.FOLLOW_RANGE, 32).add(Attributes.FLYING_SPEED, b == Breed.PEROROZEC ? 0.06 : 0.55).add(Attributes.STEP_HEIGHT, b.seats > 0 ? 1.1 : 0.6);
        return switch (b) {
            case PAHREBNIK -> a.add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.ATTACK_DAMAGE, 5);
            case SEPOTKA -> a.add(Attributes.MAX_HEALTH, 8).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.ATTACK_DAMAGE, 1);
            case PEROROZEC -> a.add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.ATTACK_DAMAGE, 6);
            case BALVANEC -> a.add(Attributes.MAX_HEALTH, 70).add(Attributes.MOVEMENT_SPEED, 0.23).add(Attributes.ATTACK_DAMAGE, 9).add(Attributes.ARMOR, 12).add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.ATTACK_KNOCKBACK, 1.2);
        };
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BOW, false);
    }

    // ------------------------------------------------------------------ pohyb (tools/art/motion/tvory.py)

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("stoj"), WALK = RawAnimation.begin().thenLoop("chod"), RUN = RawAnimation.begin().thenLoop("beh"), FLY = RawAnimation.begin().thenLoop("let"),
            BOWING = RawAnimation.begin().thenLoop("poklona"), ATTACK = RawAnimation.begin().thenPlay("utok");
    /** Dokedy (vek bytosti) beží na obrazovke pohyb útoku. */
    private int strike;
    private final AnimatableInstanceCache moves = GeckoLibUtil.createInstanceCache(this);

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return moves; }

    /** Chôdza ide tak rýchlo, ako tvor naozaj kráča; útok má prednosť pred všetkým ostatným. */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<Beast>("pohyb", 5, test -> {
            float speed = walkAnimation.speed();
            boolean air = breed().flies && !onGround() && !isInWater();
            RawAnimation a = bowing() ? BOWING : air ? FLY : speed > 0.75F ? RUN : speed > 0.06F ? WALK : IDLE;
            test.setControllerSpeed(a == WALK ? Mth.clamp(speed * 1.9F, 0.5F, 1.5F) : a == RUN ? Mth.clamp(speed, 0.8F, 1.4F) : 1);
            return test.setAndContinue(a);
        }), new AnimationController<Beast>("utok", 2, test -> {
            if (swinging && swingTime <= 1 && tickCount >= strike) {
                test.controller().reset();
                strike = tickCount + (breed() == Breed.BALVANEC ? 16 : 11);
            }
            return tickCount < strike ? test.setAndContinue(ATTACK) : PlayState.STOP;
        }));
    }

    // ------------------------------------------------------------------ povaha vo voľnej prírode

    @Override
    protected void registerGoals() {
        Breed b = breed();
        goalSelector.addGoal(0, new FloatGoal(this));
        boolean shy = b == Breed.SEPOTKA || b == Breed.PEROROZEC;
        if (shy) {
            goalSelector.addGoal(1, new PanicGoal(this, 1.6));
            goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Player.class, p -> !BeastService.lord(p), b == Breed.SEPOTKA ? 9 : 12, 1.2, 1.5, p -> !p.isSpectator()));
        } else targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        // Plachí v prírode nebojujú; útok majú pripravený pre svorku.
        goalSelector.addGoal(2, new MeleeAttackGoal(this, b == Breed.BALVANEC ? 1.35 : 1.25, true));
        goalSelector.addGoal(6, b == Breed.SEPOTKA ? new WaterAvoidingRandomFlyingGoal(this, 0.8) : new WaterAvoidingRandomStrollGoal(this, 0.85));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        if (breed() != Breed.SEPOTKA) return super.createNavigation(level);
        FlyingPathNavigation n = new FlyingPathNavigation(this, level);
        n.setCanOpenDoors(false);
        n.setCanFloat(true);
        return n;
    }

    /** Ako iné zvieratá: na zemi, kde je svetlo; Pahrebníkovi stačí pevná zem aj v noci. */
    public static boolean canSpawn(EntityType<Beast> type, LevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random) {
        return EntitySpawnReason.ignoresLightRequirements(reason) || level.getBlockState(pos.below()).isSolidRender() && level.getFluidState(pos).isEmpty();
    }

    @Override
    public int getMaxSpawnClusterSize() { return breed() == Breed.PAHREBNIK ? 4 : 2; }

    @Override
    public boolean isFood(ItemStack stack) { return false; }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return null; }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && breed() == Breed.PAHREBNIK) target.igniteForSeconds(4);
        if (hit && breed() == Breed.BALVANEC) level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ATTACK, getSoundSource(), 0.8F, 0.8F);
        return hit;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        // Letiaci tvor sa o strom nezabije.
        return !(breed().flies && source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)) && super.hurtServer(level, source, amount);
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) { return !breed().flies && super.causeFallDamage(distance, multiplier, source); }

    @Override
    protected void checkFallDamage(double y, boolean ground, BlockState state, BlockPos pos) {
        if (!breed().flies) super.checkFallDamage(y, ground, state, pos);
    }

    // ------------------------------------------------------------------ poklona

    /** Zastane a skloní hlavu. */
    public void bowFor(int ticks) {
        bowed = ticks;
        entityData.set(BOW, true);
        getNavigation().stop();
    }

    public boolean bowing() { return entityData.get(BOW); }

    @Override
    public void aiStep() {
        super.aiStep();
        updateSwingTime();
        if (!level().isClientSide()) {
            if (bowed > 0 && --bowed == 0) entityData.set(BOW, false);
            if (bowed > 0) getNavigation().stop();
            // Bez jazdca Perorožec nepadá, len sa znesie.
            if (breed().flies && !onGround() && !isVehicle() && getDeltaMovement().y < 0) setDeltaMovement(getDeltaMovement().multiply(1, 0.6, 1));
            return;
        }
        if (breed() == Breed.PAHREBNIK && random.nextInt(5) == 0) {
            double a = Math.toRadians(yBodyRot);
            level().addParticle(random.nextInt(3) == 0 ? ParticleTypes.SMOKE : ParticleTypes.SMALL_FLAME, getX() + Math.sin(a) * 0.95 + random.nextGaussian() * 0.06, getY() + 0.65, getZ() - Math.cos(a) * 0.95 + random.nextGaussian() * 0.06, 0, 0.015, 0);
        }
    }

    // ------------------------------------------------------------------ jazda

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (breed().seats > 0 && player.getItemInHand(hand).isEmpty() && !player.isShiftKeyDown() && getPassengers().size() < breed().seats && (mine(player) || isVehicle())) {
            if (!level().isClientSide()) {
                player.startRiding(this);
                if (player instanceof net.minecraft.server.level.ServerPlayer sp) Pack.rode(sp);
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    private boolean mine(@Nullable Entity e) {
        Kin k = Kin.of(this);
        return k != null && e != null && k.owner().equals(e.getUUID());
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) { return getPassengers().size() < Math.max(1, breed().seats); }

    @Override
    public @Nullable LivingEntity getControllingPassenger() { return getFirstPassenger() instanceof Player p && mine(p) ? p : super.getControllingPassenger(); }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, net.minecraft.world.entity.EntityDimensions size, float scale) {
        int i = Math.max(0, getPassengers().indexOf(passenger));
        // Druhý jazdec Perorožca sedí za prvým.
        return new Vec3(0, (breed() == Breed.PEROROZEC ? 1.42 : 1.72) * scale, (breed() == Breed.PEROROZEC ? 0.18 - i * 0.62 : 0.1) * scale).yRot(-yBodyRot * Mth.DEG_TO_RAD);
    }

    @Override
    protected Vec3 getRiddenInput(Player rider, Vec3 input) {
        float side = rider.xxa * 0.5F, ahead = rider.zza < 0 ? rider.zza * 0.3F : rider.zza;
        if (breed() != Breed.PEROROZEC) return new Vec3(side, 0, ahead);
        // Vo vzduchu letí tam, kam sa jazdec pozerá; medzerník stúpa.
        boolean air = !onGround() || rider.isJumping();
        if (!air) return new Vec3(side, 0, ahead);
        double pitch = Math.toRadians(rider.getXRot());
        return new Vec3(side, (rider.isJumping() ? 0.7 : 0) - Math.sin(pitch) * ahead, Math.cos(pitch) * ahead);
    }

    @Override
    protected float getRiddenSpeed(Player rider) { return (float) getAttributeValue(Attributes.MOVEMENT_SPEED) * (breed() == Breed.BALVANEC ? 0.75F : 0.85F); }

    @Override
    protected void tickRidden(Player rider, Vec3 input) {
        super.tickRidden(rider, input);
        float turn = getYRot() + Mth.wrapDegrees(rider.getYRot() - getYRot()) * 0.35F;
        setRot(turn, rider.getXRot() * 0.5F);
        yRotO = yBodyRot = yHeadRot = turn;
        if (breed() == Breed.PEROROZEC && input.y > 0.1 && onGround()) setDeltaMovement(getDeltaMovement().add(0, 0.42, 0));
    }

    @Override
    public void travel(Vec3 input) {
        if (breed() == Breed.PEROROZEC && getControllingPassenger() != null && !onGround() && !isInWater()) {
            float s = (float) getAttributeValue(Attributes.FLYING_SPEED);
            travelFlying(input, s, s, s);
        } else super.travel(input);
    }

    // ------------------------------------------------------------------ hlas

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return switch (breed()) {
            case PAHREBNIK -> SoundEvents.FOX_SNIFF;
            case SEPOTKA -> SoundEvents.FOX_AMBIENT;
            case PEROROZEC -> SoundEvents.LLAMA_AMBIENT;
            case BALVANEC -> SoundEvents.POLAR_BEAR_AMBIENT;
        };
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return switch (breed()) {
            case PAHREBNIK, SEPOTKA -> SoundEvents.FOX_HURT;
            case PEROROZEC -> SoundEvents.LLAMA_HURT;
            case BALVANEC -> SoundEvents.POLAR_BEAR_HURT;
        };
    }

    @Override
    protected SoundEvent getDeathSound() {
        return switch (breed()) {
            case PAHREBNIK, SEPOTKA -> SoundEvents.FOX_DEATH;
            case PEROROZEC -> SoundEvents.LLAMA_DEATH;
            case BALVANEC -> SoundEvents.POLAR_BEAR_DEATH;
        };
    }

    @Override
    public float getVoicePitch() { return super.getVoicePitch() * (breed() == Breed.BALVANEC ? 0.7F : breed() == Breed.SEPOTKA ? 1.35F : 0.85F); }
}
