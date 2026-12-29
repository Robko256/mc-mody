package sk.realms.religion.content;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import sk.realms.religion.world.CultService;

/** Kukla s mŕtvym na reťazi v sieni zakladateľa. Pravda je v {@link sk.realms.religion.core.Inner.Cocoon}; telo sa neukladá. */
public class CocoonEntity extends Mob implements GeoEntity {
    /** Spí, dozrela, práve sa otvára; štvrtý stav nie je kukla, ale rám s hákmi, v ktorom čaká zradca. */
    public static final int SLEEPS = 0, RIPE = 1, OPEN = 2, RACK = 3;
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(CocoonEntity.class, EntityDataSerializers.INT);
    private static final RawAnimation HANG = RawAnimation.begin().thenLoop("stoj");
    private final AnimatableInstanceCache moves = GeckoLibUtil.createInstanceCache(this);

    public CocoonEntity(EntityType<? extends CocoonEntity> type, Level level) {
        super(type, level);
        setNoAi(true);
        setNoGravity(true);
        setSilent(true);
        setInvulnerable(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(STATE, SLEEPS);
    }

    public int state() { return entityData.get(STATE); }

    public void state(int state) { entityData.set(STATE, state); }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return moves; }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<CocoonEntity>("pohyb", 8, test -> {
            // Spiaca sa ledva hojdá, zrelá sebou myká a otvorená sa trhá.
            test.setControllerSpeed(state() == SLEEPS ? .5F : state() == RIPE ? 1.6F : 5);
            return test.setAndContinue(HANG);
        }));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) CultService.cocoons(sp, blockPosition());
        return InteractionResult.SUCCESS;
    }

    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean removeWhenFarAway(double distSqr) { return false; }
    @Override public boolean canUsePortal(boolean ignorePassenger) { return false; }
}
