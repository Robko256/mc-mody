package sk.realms.elite.reign;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.core.Akuma;

/**
 * Telo akumu s vlastnou kostrou a pohybmi (tools/art/elite/akumy): pokoj, chôdza, moc a veľká moc. Mach hlavnej ruky pustí moc, mach
 * druhej veľkú. Nočný páv nosí Argosa a s ním vie aj lietať.
 */
public class AkumaEntity extends FormEntity implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("pokoj"), WALK = RawAnimation.begin().thenLoop("chod"), FLY = RawAnimation.begin().thenLoop("let"),
            POWER = RawAnimation.begin().thenPlay("moc"), GRAND = RawAnimation.begin().thenPlay("velka");
    private final AnimatableInstanceCache moves = GeckoLibUtil.createInstanceCache(this);
    public final Akuma kind;

    public AkumaEntity(EntityType<? extends FormEntity> type, Level level, Akuma kind) {
        super(type, level);
        this.kind = kind;
        if (flies()) moveControl = new FlyingMoveControl(this, 20, true);
    }

    /** Konštruktor predka sa pýta skôr, než je druh zapísaný. */
    private Akuma kind() { return kind != null ? kind : ReignContent.akuma(getType()); }

    @Override public boolean flies() { return kind() == Akuma.INSOMNIA || kind() == Akuma.ECHO; }

    @Override
    protected PathNavigation createNavigation(Level level) {
        if (!flies()) return super.createNavigation(level);
        FlyingPathNavigation n = new FlyingPathNavigation(this, level);
        n.setCanFloat(true);
        return n;
    }

    /** Meno modelu; ženy majú vlastný. */
    public String model() { return kind.model() + (kind.gendered() && female() ? "_b" : ""); }

    /** Hyde vystúpil z Jekylla a zúri. */
    private boolean raging() { return kind == Akuma.HYDE && look() == 1; }

    @Override
    public void swing(InteractionHand hand, boolean self) {
        super.swing(hand, self);
        // Rozmach príde ku každému ako bežný úder; pohyb si pustí klient sám, bez vlastnej správy.
        if (level().isClientSide()) triggerAnim("moc", hand == InteractionHand.OFF_HAND && kind.human() ? "velka" : "moc");
    }

    // ------------------------------------------------------------------ jazda na pávovi

    @Override public boolean shouldBeSaved() { return false; }

    /** Páv uložený s jazdcom je po návrate do sveta bez záznamu; zmizne a nové telo mu dá {@link ReignService}. */
    @Override
    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput input) {
        super.readAdditionalSaveData(input);
        fades = 0;
    }

    private boolean ridden() { return kind == Akuma.PAV && getFirstPassenger() instanceof Player; }

    @Override public @Nullable LivingEntity getControllingPassenger() { return ridden() ? (Player) getFirstPassenger() : super.getControllingPassenger(); }

    @Override
    protected Vec3 getRiddenInput(Player rider, Vec3 self) {
        float ahead = 0, up = 0;
        if (rider.zza != 0) {
            float back = rider.zza < 0 ? -0.5F : 1;
            ahead = Mth.cos(rider.getXRot() * Mth.DEG_TO_RAD) * back;
            up = -Mth.sin(rider.getXRot() * Mth.DEG_TO_RAD) * back;
        }
        if (rider.isJumping()) up += 0.6F;
        return new Vec3(rider.xxa, up, ahead);
    }

    @Override
    protected void tickRidden(Player rider, Vec3 input) {
        super.tickRidden(rider, input);
        float yaw = getYRot() + Mth.wrapDegrees(rider.getYRot() - getYRot()) * 0.18F;
        setRot(yaw, rider.getXRot() * 0.4F);
        yRotO = yBodyRot = yHeadRot = yaw;
        resetFallDistance();
    }

    @Override protected float getRiddenSpeed(Player rider) { return 0.13F; }

    @Override
    public void travel(Vec3 input) {
        if (ridden()) travelFlying(input, 0.05F, 0.05F, getSpeed());
        else super.travel(input);
    }

    @Override public boolean causeFallDamage(double distance, float factor, net.minecraft.world.damagesource.DamageSource source) { return kind != Akuma.PAV && !flies() && super.causeFallDamage(distance, factor, source); }

    // ------------------------------------------------------------------ pohyb

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return moves; }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<AkumaEntity>("pohyb", 5, test -> {
            boolean moving = walkAnimation.speed() > 0.06F && !down();
            if (kind == Akuma.PAV && !onGround() && !down()) return test.setAndContinue(FLY);
            return test.setAndContinue(moving || flies() && !onGround() ? WALK : raging() ? GRAND : IDLE);
        }), new AnimationController<AkumaEntity>("moc", 3, test -> PlayState.STOP).triggerableAnim("moc", POWER).triggerableAnim("velka", GRAND));
    }
}
