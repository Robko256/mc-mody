package sk.realms.civilization.world;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.content.CivContent;

/**
 * Holub na námestí alebo hus pri statku. Len oživuje osadu: neukladá sa, nič nepustí a nedá sa zraniť.
 * Kedy a kde vtáky sú, určuje {@link BirdService}; model, textúry a pohyby robí tools/art/civ/vtaky.py.
 */
public class BirdEntity extends PathfinderMob implements GeoEntity {
    public enum Kind {
        PIGEON("grey", "white", "brown"), GOOSE("white", "grey");

        public final String[] skins;

        Kind(String... skins) { this.skins = skins; }

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** Čo práve robí: chodí alebo stojí, zobe, letí, hus syčí. */
    public enum Act { GROUND, PECK, FLY, HISS }

    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(BirdEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(BirdEntity.class, EntityDataSerializers.INT);
    private static final int AWAY = 60, FED = 400;
    private static final double CALM = 6.25;

    BlockPos home = BlockPos.ZERO;
    /** Kam prilieta; {@code null} pri lete = odlieta preč. */
    private @Nullable Vec3 landing;
    private Vec3 away = Vec3.ZERO;
    private int until, next, fed, hissed;
    private @Nullable Player feeder;

    public BirdEntity(EntityType<? extends BirdEntity> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 4).add(Attributes.MOVEMENT_SPEED, 0.16).add(Attributes.FOLLOW_RANGE, 16);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOOK, 0);
        builder.define(ACT, 0);
    }

    public Kind kind() { return Kind.values()[Math.min(entityData.get(LOOK) >> 4, Kind.values().length - 1)]; }

    public String skin() { return kind().key() + "_" + kind().skins[(entityData.get(LOOK) & 15) % kind().skins.length]; }

    public Act act() { return Act.values()[entityData.get(ACT)]; }

    private void act(Act a, int ticks) {
        entityData.set(ACT, a.ordinal());
        until = tickCount + ticks;
        setNoGravity(a == Act.FLY);
        if (a != Act.GROUND) getNavigation().stop();
    }

    /** Nový vták osady: holub priletí z výšky, hus už na zemi je. */
    public void settle(Kind kind, int skin, BlockPos home, BlockPos at) {
        entityData.set(LOOK, kind.ordinal() << 4 | skin);
        this.home = home;
        Vec3 ground = Vec3.atBottomCenterOf(at);
        float turn = random.nextFloat() * 360;
        if (kind == Kind.GOOSE) snapTo(ground.x, ground.y, ground.z, turn, 0);
        else {
            Vec3 from = ground.add(Mth.sin(turn * Mth.DEG_TO_RAD) * 9, 7, Mth.cos(turn * Mth.DEG_TO_RAD) * 9);
            snapTo(from.x, from.y, from.z, turn, 0);
            landing = ground;
            act(Act.FLY, 160);
        }
    }

    @Override
    protected void registerGoals() { goalSelector.addGoal(0, new FloatGoal(this)); }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level)) return;
        switch (act()) {
            case FLY -> fly();
            case PECK, HISS -> {
                if (tickCount >= until) act(Act.GROUND, 0);
                else if (act() == Act.PECK && kind() == Kind.PIGEON) startle(level);
            }
            case GROUND -> {
                if (!startle(level) && tickCount >= next) wander(level);
            }
        }
    }

    private void fly() {
        Vec3 way = landing == null ? away : landing.subtract(position());
        if (landing != null && (way.lengthSqr() < 0.2 || onGround() && tickCount > 20)) {
            landing = null;
            setDeltaMovement(Vec3.ZERO);
            act(Act.GROUND, 0);
            next = tickCount + 10 + random.nextInt(30);
            return;
        }
        if (tickCount >= until) {
            discard();
            return;
        }
        Vec3 v = landing == null ? way : way.normalize().scale(Math.min(0.32, 0.08 + way.length() * 0.08));
        setDeltaMovement(getDeltaMovement().scale(0.6).add(v.scale(0.4)));
        float yaw = (float) (Mth.atan2(v.z, v.x) * Mth.RAD_TO_DEG) - 90;
        setYRot(Mth.rotLerp(0.3F, getYRot(), yaw));
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
    }

    /** Odplaší sa pred človekom, ktorý ide priblízko; pred zakrádajúcim sa nie. Hus sa postaví na odpor. */
    private boolean startle(ServerLevel level) {
        if (tickCount < fed) return false;
        Player p = level.getNearestPlayer(getX(), getY(), getZ(), 5, x -> !x.isSpectator() && !((Player) x).isCrouching());
        if (p == null) return false;
        double d = p.distanceToSqr(this);
        if (d > (p.isSprinting() ? 25 : CALM)) return false;
        if (kind() == Kind.PIGEON) {
            // Vyplašený holub zoberie so sebou aj ostatných okolo.
            for (BirdEntity b : level.getEntitiesOfClass(BirdEntity.class, getBoundingBox().inflate(4), b -> b.kind() == Kind.PIGEON && b.act() != Act.FLY)) b.leave(p.position());
            return true;
        }
        if (tickCount < hissed) return false;
        hissed = tickCount + 140;
        act(Act.HISS, 40);
        Vec3 to = p.position().subtract(position());
        setYRot((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90);
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
        playSound(CivContent.HONK.get(), 0.8F, 0.95F + random.nextFloat() * 0.1F);
        return true;
    }

    /** Odletí šikmo hore od miesta, ktorého sa zľakol. */
    public void leave(Vec3 from) {
        if (act() == Act.FLY && landing == null) return;
        Vec3 out = position().subtract(from).multiply(1, 0, 1);
        out = out.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : out.normalize();
        away = out.yRot((random.nextFloat() - 0.5F) * 1.2F).scale(0.3).add(0, 0.24 + random.nextFloat() * 0.06, 0);
        landing = null;
        act(Act.FLY, AWAY);
        playSound(SoundEvents.PARROT_FLY, 0.7F, 0.8F + random.nextFloat() * 0.3F);
    }

    private void wander(ServerLevel level) {
        next = tickCount + 40 + random.nextInt(70);
        if (tickCount < fed && feeder != null && feeder.level() == level) {
            if (distanceToSqr(feeder) > 5) {
                Vec3 near = feeder.position().add(random.nextFloat() * 2.4 - 1.2, 0, random.nextFloat() * 2.4 - 1.2);
                getNavigation().moveTo(near.x, near.y, near.z, 1.5);
                next = tickCount + 15;
            } else act(Act.PECK, 48);
            return;
        }
        int roll = random.nextInt(10);
        if (roll < 4) act(Act.PECK, 48);
        else if (roll < 8) {
            BlockPos to = BirdService.ground(level, home, random);
            if (to != null) getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, 1);
        } else if (kind() == Kind.PIGEON || random.nextInt(4) == 0) playSound(kind() == Kind.PIGEON ? CivContent.COO.get() : CivContent.HONK.get(), 0.45F, 0.9F + random.nextFloat() * 0.2F);
    }

    /** Semienka: celý kŕdeľ okolo príde a prestane sa báť. */
    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        ItemStack stack = p.getItemInHand(hand);
        if (!stack.is(Items.WHEAT_SEEDS) || act() == Act.FLY) return super.mobInteract(p, hand);
        if (level() instanceof ServerLevel level) {
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.WHEAT_SEEDS), getX(), getY() + 0.3, getZ(), 10, 0.3, 0.1, 0.3, 0.05);
            for (BirdEntity b : level.getEntitiesOfClass(BirdEntity.class, getBoundingBox().inflate(12), b -> b.act() != Act.FLY)) {
                b.fed = b.tickCount + FED;
                b.feeder = p;
                b.next = b.tickCount + random.nextInt(12);
            }
            stack.consume(1, p);
        }
        return InteractionResult.SUCCESS;
    }

    public boolean fed() { return tickCount < fed; }

    /** Úder vtáka nezraní, len odplaší. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, amount);
        Vec3 from = source.getSourcePosition();
        if (from != null) leave(from);
        return false;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) { return false; }

    @Override
    public boolean isPushable() { return false; }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() { return null; }

    // ------------------------------------------------------------------ pohyb

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("stoj"), WALK = RawAnimation.begin().thenLoop("chod"), PECKING = RawAnimation.begin().thenLoop("zobe"),
            FLYING = RawAnimation.begin().thenLoop("let"), HISSING = RawAnimation.begin().thenLoop("syci");
    private final AnimatableInstanceCache moves = GeckoLibUtil.createInstanceCache(this);

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return moves; }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<BirdEntity>("pohyb", 3, test -> {
            float speed = walkAnimation.speed();
            RawAnimation a = switch (act()) {
                case FLY -> FLYING;
                case PECK -> PECKING;
                case HISS -> kind() == Kind.GOOSE ? HISSING : IDLE;
                case GROUND -> speed > 0.04F ? WALK : IDLE;
            };
            test.setControllerSpeed(a == WALK ? Mth.clamp(speed * 4, 0.6F, 1.6F) : 1);
            return test.setAndContinue(a);
        }));
    }
}
