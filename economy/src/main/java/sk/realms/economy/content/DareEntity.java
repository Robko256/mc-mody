package sk.realms.economy.content;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import sk.realms.economy.world.DareService;

/** Telo Dareho (docs/economy/59). Čo robí, určuje {@link DareService}; bytosť len ukazuje práve hraný pohyb. Neukladá sa, zraniť sa nedá. */
public class DareEntity extends PathfinderMob implements GeoEntity {
    /** Pohyby z {@code tools/art/kasino/dare.mjs}; {@code ticks} = dĺžka jednorazového, 0 = opakuje sa. */
    public enum Act {
        SEDI(0, true), PIJE(80, false), SMIECH(72, false), MINCA(68, false), VYZVA(60, true), OSLAVA(56, false), OPITY(0, false), SPI(0, false), STOJI(0, true), IDE(0, true), TACA_SA(0, false), PRIPITOK(68, false), TANEC(0, false), REHOT(60, false);

        public final int ticks;
        /** Hlava pritom sleduje hráča. */
        public final boolean looks;
        private final RawAnimation play;

        Act(int ticks, boolean looks) {
            this.ticks = ticks;
            this.looks = looks;
            String name = name().toLowerCase(java.util.Locale.ROOT);
            play = ticks > 0 ? RawAnimation.begin().thenPlayAndHold(name) : RawAnimation.begin().thenLoop(name);
        }
    }

    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(DareEntity.class, EntityDataSerializers.INT);
    private final AnimatableInstanceCache moves = GeckoLibUtil.createInstanceCache(this);

    public DareEntity(EntityType<? extends DareEntity> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder attributes() { return createMobAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.MOVEMENT_SPEED, .3).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.FOLLOW_RANGE, 48); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ACT, Act.SEDI.ordinal());
    }

    public Act act() { return Act.values()[Math.floorMod(entityData.get(ACT), Act.values().length)]; }

    public void act(Act a) { entityData.set(ACT, a.ordinal()); }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return moves; }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<DareEntity>("telo", 7, test -> {
            Act a = act();
            // Keď ide so zakladateľom, krok sa riadi skutočnou rýchlosťou.
            if (a == Act.STOJI && walkAnimation.speed() > .08F) a = Act.IDE;
            return test.setAndContinue(a.play);
        }));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer p) DareService.use(p, this);
        return InteractionResult.SUCCESS;
    }

    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }
}
