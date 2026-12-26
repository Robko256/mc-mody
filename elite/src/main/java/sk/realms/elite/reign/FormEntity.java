package sk.realms.elite.reign;

import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.people.Person;
import sk.realms.elite.core.Reign;

/**
 * Telo premeneného agenta alebo stvorenej bytosti. Pravdu má záznam {@link Reign.Servant}; telo sa do sveta neukladá a vznikne
 * znova, keď je pri ňom hráč. Rozkazy vykonáva {@link ReignService}, ktorý telu len určuje cieľ.
 */
public class FormEntity extends PathfinderMob implements Person {
    /** Vzhľad: agent = číslo totožnosti, bytosť = vzhľad človeka; prelud nesie vzhľad svojho pána. */
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(FormEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(FormEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FEMALE = SynchedEntityData.defineId(FormEntity.class, EntityDataSerializers.BOOLEAN);
    /** Kľačí po porážke. */
    private static final EntityDataAccessor<Boolean> DOWN = SynchedEntityData.defineId(FormEntity.class, EntityDataSerializers.BOOLEAN);
    /** Záznam, ku ktorému telo patrí; 0 = prelud alebo bublina, ktoré zaniknú samy. */
    int servant;
    int fades = -1;
    /** Pohyb, ktorým telo vedie Argos; {@code null} = žije po svojom. */
    private @Nullable Steer steer;

    /** Smer pohľadu, pohyb voči nemu (x doľava, z dopredu), skok a beh. */
    record Steer(float yaw, float pitch, net.minecraft.world.phys.Vec3 move, boolean jump, boolean run) {
        Steer turned(float yaw, float pitch) { return new Steer(yaw, pitch, move, jump, run); }
    }

    void steer(@Nullable Steer s) {
        steer = s;
        if (s == null) {
            setSpeed(0);
            zza = xxa = yya = 0;
        }
    }

    public boolean steered() { return steer != null; }

    net.minecraft.world.phys.Vec3 sight() { return steer == null ? getViewVector(1) : calculateViewVector(steer.pitch, steer.yaw); }

    @Override
    public void travel(net.minecraft.world.phys.Vec3 input) {
        Steer s = steer;
        if (s == null || level().isClientSide() || down()) {
            super.travel(input);
            return;
        }
        setYRot(s.yaw);
        setXRot(s.pitch);
        setYBodyRot(s.yaw);
        setYHeadRot(s.yaw);
        float speed = (float) getAttributeValue(Attributes.MOVEMENT_SPEED) * (s.run ? 1.35F : 1);
        setSpeed(speed);
        if (isNoGravity()) {
            var go = calculateViewVector(s.pitch, s.yaw).scale(s.move.z).add(calculateViewVector(0, s.yaw - 90).scale(s.move.x)).add(0, s.jump ? 0.8 : 0, 0);
            setDeltaMovement(getDeltaMovement().scale(0.8).add(go.scale(speed * 0.35)));
            super.travel(net.minecraft.world.phys.Vec3.ZERO);
            return;
        }
        if (s.jump && onGround()) jumpFromGround();
        super.travel(s.move);
    }

    public FormEntity(EntityType<? extends FormEntity> type, Level level) {
        super(type, level);
        getNavigation().setCanOpenDoors(true);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.34).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.STEP_HEIGHT, 1).add(Attributes.ARMOR, 6).add(Attributes.SAFE_FALL_DISTANCE, 12);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOOK, 0);
        builder.define(STAGE, 1);
        builder.define(FEMALE, false);
        builder.define(DOWN, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        // Kto lieta, ten dvere neotvára; hra taký cieľ lietajúcemu tvoru ani nedovolí.
        if (!flies()) goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.55) {
            @Override
            public boolean canUse() { return (peafowl() || ReignService.idle(FormEntity.this)) && super.canUse(); }
        });
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    public void show(int look, int stage) {
        entityData.set(LOOK, look);
        entityData.set(STAGE, stage);
    }

    /** Akuma zo ženy má ženskú podobu. */
    public void female(boolean on) { entityData.set(FEMALE, on); }

    public boolean female() { return entityData.get(FEMALE); }

    /** Drží sa vo vzduchu. */
    public boolean flies() { return false; }

    void down(boolean on) {
        entityData.set(DOWN, on);
        if (on) {
            setTarget(null);
            getNavigation().stop();
        }
    }

    /** Páv v záhrade viraria: nepatrí mu záznam, nič sa mu nestane. Vzhľad 1 = biely, +2 = roztiahnutý chvost. */
    public boolean peafowl() { return getType() == ReignContent.PEAFOWL.get(); }

    public boolean fanned() { return (look() & 2) != 0; }

    public void fan(boolean on) { entityData.set(LOOK, look() & 1 | (on ? 2 : 0)); }

    public boolean down() { return entityData.get(DOWN); }
    public int servant() { return servant; }
    @Override public int look() { return entityData.get(LOOK); }
    @Override public int stage() { return entityData.get(STAGE); }
    @Override public int age() { return sk.realms.economy.people.Life.typical(stage()); }

    /** Bublina má takmer nulové telo (nič neblokuje), hra by ju preto pár krokov ďalej prestala kresliť. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) { return distance < 128 * 128; }

    @Override
    protected boolean isImmobile() { return super.isImmobile() || down(); }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && fades >= 0 && fades-- == 0) {
            if (level() instanceof ServerLevel l) l.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, getX(), getY() + 0.8, getZ(), 12, 0.3, 0.6, 0.3, 0.02);
            discard();
        }
    }

    /** Nezomrie: porážku a stratu predmetu rieši záznam. Preludu sa ublížiť nedá, len zmizne. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, damage);
        if (servant == 0) {
            if (fades > 0 && this instanceof AkumaEntity) fades = 0;
            return false;
        }
        if (down()) return false;
        Reign.Servant s = ReignService.of(this);
        if (s != null && s.ruled()) {
            LivingEntity by = source.getEntity() instanceof LivingEntity l ? l : null;
            if (source.is(DamageTypeTags.IS_PROJECTILE)) Sentis.shot(level.getServer(), s, by);
            if (isRemoved() || Sentis.immune(level.getServer(), s, by)) return false;
        }
        if (damage >= getHealth()) {
            if (super.hurtServer(level, source, 0.01F)) ReignService.beaten(this, source.getEntity());
            return true;
        }
        boolean hit = super.hurtServer(level, source, damage);
        if (hit) ReignService.hit(this, source.getEntity());
        return hit;
    }

    @Override
    public boolean canAttack(LivingEntity target) { return super.canAttack(target) && !ReignService.friend(this, target); }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && peafowl()) {
            if (player instanceof ServerPlayer sp) sk.realms.elite.astral.Nursery.greet(sp, this);
            return InteractionResult.SUCCESS;
        }
        // Klient číslo záznamu nepozná, prelud ani bublina klik nepotrebujú.
        if (hand != InteractionHand.MAIN_HAND || servant == 0 && !level().isClientSide()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) ReignService.touch(sp, this);
        return InteractionResult.SUCCESS;
    }

    @Override protected Component getTypeName() { return Component.translatable("entity.realms_elite.form"); }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean canUsePortal(boolean ignorePassenger) { return false; }
    @Override protected @Nullable SoundEvent getHurtSound(DamageSource source) { return SoundEvents.PLAYER_HURT; }
    @Override protected @Nullable SoundEvent getDeathSound() { return null; }
}
