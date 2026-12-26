package sk.realms.elite.phantom;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import sk.realms.elite.world.EliteService;

/**
 * Dvojník: obraz Prízraka, ktorý beží, stojí alebo leží mŕtvy. Vyzerá vždy presne tak ako on práve teraz (kreslí klient), nikoho
 * nezraní, nič nenesie a po dotyku či zásahu sa rozplynie.
 */
public class Figment extends PathfinderMob {
    public static final int RUN = 0, STAND = 1, BODY = 2;
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(Figment.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(Figment.class, EntityDataSerializers.INT);
    public int until = Integer.MAX_VALUE;

    public Figment(EntityType<? extends Figment> type, Level level) { super(type, level); }

    static AttributeSupplier.Builder attributes() { return createMobAttributes().add(Attributes.MAX_HEALTH, 1).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.STEP_HEIGHT, 1); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OWNER, 0);
        builder.define(KIND, RUN);
    }

    public void of(ServerPlayer owner, int kind) {
        entityData.set(OWNER, owner.getId());
        entityData.set(KIND, kind);
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
    }

    public int owner() { return entityData.get(OWNER); }

    public int kind() { return entityData.get(KIND); }

    @Override
    protected void registerGoals() { goalSelector.addGoal(0, new FloatGoal(this)); }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (kind() == RUN && (getNavigation().isDone() || random.nextInt(50) == 0)) {
            Entity o = level.getEntity(owner());
            Vec3 to = o == null || distanceToSqr(o) > 24 * 24 ? DefaultRandomPos.getPos(this, 10, 4) : DefaultRandomPos.getPosAway(this, 14, 5, o.position());
            if (to != null) getNavigation().moveTo(to.x, to.y, to.z, 1.15);
        }
        // Občas mávne rukou, aby nevyzeral ako kulisa.
        if (kind() != BODY && random.nextInt(35) == 0) swing(InteractionHand.MAIN_HAND);
        if (kind() == STAND && tickCount % 10 == 0) {
            LivingEntity near = level.getNearestPlayer(this, 12);
            if (near != null) getLookControl().setLookAt(near);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level && (level.getServer().getTickCount() >= until || level.getEntity(owner()) == null)) vanish();
    }

    /** Rozplynie sa v dyme. */
    void vanish() {
        if (isRemoved() || !(level() instanceof ServerLevel level)) return;
        PhantomNetwork.around(level, position(), PhantomNetwork.Fx.at(PhantomNetwork.Effect.PUFF, position(), 24));
        Guile.whisper(level, position());
        discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.getEntity() == null || source.getEntity().getId() == owner()) return false;
        PhantomService.fooled(level.getServer());
        vanish();
        return true;
    }

    @Override
    public void playerTouch(Player player) {
        if (kind() == BODY || !(player instanceof ServerPlayer sp) || sp.getId() == owner() || sp.isSpectator() || EliteService.founder(sp)) return;
        PhantomService.fooled(sp.level().getServer());
        vanish();
    }

    /** Zakladateľa Prízrak neoklame: preludy uňho vôbec nie sú. */
    @Override
    public boolean broadcastToPlayer(ServerPlayer player) { return PhantomService.deceived(player); }

    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(Entity entity) { }
    @Override public boolean canBeLeashed() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected boolean shouldDropLoot(ServerLevel level) { return false; }
}
