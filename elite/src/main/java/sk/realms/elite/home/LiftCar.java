package sk.realms.elite.home;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Kabína výťahu. Riadi ju {@link MotorEntity}; počas jazdy v nej ľudia stoja. Neukladá sa. */
public final class LiftCar extends Entity {
    @Nullable BlockPos motor;
    /** Ide; vystúpiť sa dá až v podlaží. */
    boolean running;
    private final InterpolationHandler smooth = new InterpolationHandler(this, 2);

    public LiftCar(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
        blocksBuilding = false;
    }

    public boolean running() { return running; }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) smooth.interpolate();
        else if (motor == null || !(level().getBlockEntity(motor) instanceof MotorEntity)) discard();
    }

    @Override public InterpolationHandler getInterpolation() { return smooth; }
    @Override public boolean shouldRiderSit() { return false; }
    @Override public boolean isPickable() { return true; }
    @Override protected boolean canAddPassenger(Entity e) { return getPassengers().size() < 9; }

    /** Miesto i-teho cestujúceho: prvý v strede, ďalší okolo. */
    @Override
    protected void positionRider(Entity e, MoveFunction move) {
        int i = getPassengers().indexOf(e);
        double a = i * Math.PI / 4, r = i <= 0 ? 0 : 0.9;
        move.accept(e, getX() + Math.sin(a) * r, getY() + 0.02, getZ() + Math.cos(a) * r);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity e) { return e.position(); }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp && motor != null && level().getBlockEntity(motor) instanceof MotorEntity m && !m.moving()) LiftMenu.open(sp, m);
        return InteractionResult.SUCCESS;
    }

    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder data) { }
    @Override protected void readAdditionalSaveData(ValueInput in) { }
    @Override protected void addAdditionalSaveData(ValueOutput out) { }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }
}
