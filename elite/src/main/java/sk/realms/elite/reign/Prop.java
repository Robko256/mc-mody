package sk.realms.elite.reign;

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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Vec alebo výjav amoka: kufor nájomníka, pierko v bruchu, lusknutie Red Moona a vymazanie. Výjav sa prehrá raz a zmizne. */
public class Prop extends Entity implements GeoEntity {
    public static final int SUITCASE = 0, FEATHER = 1, SNAP = 2, ERASE = 3;
    private static final String[] MODELS = {"kufor", "pierko", "red_moon_lusk", "red_moon_zmazanie"};
    private static final int[] LIVES = {0, 0, 72, 112};
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(Prop.class, EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("pokoj"), ONCE = RawAnimation.begin().thenPlayAndHold("moc");
    private final AnimatableInstanceCache moves = GeckoLibUtil.createInstanceCache(this);
    int owner;

    public Prop(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder data) { data.define(KIND, 0); }

    public int kind() { return Math.floorMod(entityData.get(KIND), MODELS.length); }
    void kind(int k) { entityData.set(KIND, k); }
    public String model() { return MODELS[kind()]; }

    @Override public void tick() { if (!level().isClientSide() && LIVES[kind()] > 0 && tickCount > LIVES[kind()]) discard(); }
    @Override public boolean isPickable() { return kind() <= FEATHER; }
    @Override public boolean canBeHitByProjectile() { return false; }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 160 * 160; }

    /** Kufor sa dá aj vykopnúť. */
    @Override
    public boolean skipAttackInteraction(Entity source) {
        if (source instanceof ServerPlayer sp) Sentis.prop(sp, this);
        return true;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) Sentis.prop(sp, this);
        return InteractionResult.SUCCESS;
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return moves; }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) { controllers.add(new AnimationController<Prop>("pohyb", 0, test -> test.setAndContinue(kind() >= SNAP ? ONCE : IDLE))); }
    @Override protected void readAdditionalSaveData(ValueInput input) { }
    @Override protected void addAdditionalSaveData(ValueOutput output) { }
}
