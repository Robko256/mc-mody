package sk.realms.elite.phantom;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Falošná armáda: jediná entita, z ktorej klient nakreslí 24 vojakov. Kde ktorý stojí, vypočítajú server aj klient rovnako
 * z času a zo zeme pod nimi, takže sa po sieti posiela len to, ktorí sa už rozplynuli.
 */
public class FalseArmy extends Entity {
    public static final int FIGURES = 24, ROW = 6, MARCH = 80;
    private static final double SPEED = 0.09;
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(FalseArmy.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> GONE = SynchedEntityData.defineId(FalseArmy.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SEED = SynchedEntityData.defineId(FalseArmy.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> FACING = SynchedEntityData.defineId(FalseArmy.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> SINCE = SynchedEntityData.defineId(FalseArmy.class, EntityDataSerializers.LONG);
    int until = Integer.MAX_VALUE;
    /** Zem pod vojakmi teraz a o tik skôr; NaN = tam sa postaviť nedá. */
    private final double[] ground = new double[FIGURES], before = new double[FIGURES];
    private boolean settled;

    public FalseArmy(EntityType<? extends FalseArmy> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(OWNER, 0);
        builder.define(GONE, 0);
        builder.define(SEED, 0);
        builder.define(FACING, 0F);
        builder.define(SINCE, 0L);
    }

    void of(ServerPlayer owner) {
        entityData.set(OWNER, owner.getId());
        entityData.set(SEED, owner.getRandom().nextInt(1 << 20));
        entityData.set(FACING, owner.getYRot());
        entityData.set(SINCE, level().getGameTime());
    }

    public int owner() { return entityData.get(OWNER); }

    public int seed() { return entityData.get(SEED); }

    public float facing() { return entityData.get(FACING); }

    public boolean stands(int i) { return (entityData.get(GONE) & 1 << i) == 0; }

    public double age(float partial) { return Math.max(0, level().getGameTime() - entityData.get(SINCE) + partial); }

    public boolean marching(float partial) { return age(partial) < MARCH; }

    /** Miesto vojaka bez výšky. Rad má šesť mužov, medzera v druhom rade patrí Prízrakovi. */
    private Vec3 flat(int i, double age) {
        int row = i / ROW, col = i % ROW;
        int s = seed() * 31 + i * 7919;
        double side = (col - 2.5) * 1.45 + (Math.floorMod(s, 21) - 10) * 0.012, ahead = (1.5 - row) * 1.7 + (Math.floorMod(s / 21, 21) - 10) * 0.02 + Math.min(age, MARCH) * SPEED;
        double a = Math.toRadians(facing()), fx = -Math.sin(a), fz = Math.cos(a);
        return new Vec3(getX() + fx * ahead - fz * side, 0, getZ() + fz * ahead + fx * side);
    }

    /** Kde vojak stojí, alebo {@code null}, keď tam niet miesta. */
    public @org.jspecify.annotations.Nullable Vec3 figure(int i, float partial) {
        if (!stands(i) || !settled || Double.isNaN(ground[i])) return null;
        Vec3 f = flat(i, age(partial));
        return new Vec3(f.x, Double.isNaN(before[i]) ? ground[i] : Mth.lerp(partial, before[i], ground[i]), f.z);
    }

    private double floor(Vec3 at, double from) {
        for (int y = Mth.floor(from) + 2; y >= Mth.floor(from) - 4; y--) {
            BlockPos p = BlockPos.containing(at.x, y, at.z);
            var shape = level().getBlockState(p).getCollisionShape(level(), p);
            if (shape.isEmpty()) continue;
            double top = y + shape.max(net.minecraft.core.Direction.Axis.Y);
            AABB body = new AABB(at.x - 0.25, top + 0.05, at.z - 0.25, at.x + 0.25, top + 1.7, at.z + 0.25);
            return level().noBlockCollision(null, body) ? top : Double.NaN;
        }
        return Double.NaN;
    }

    @Override
    public void tick() {
        super.tick();
        for (int i = 0; i < FIGURES; i++) {
            if (!stands(i) || settled && age(0) > MARCH + 2 && tickCount % 20 != 0) continue;
            before[i] = settled ? ground[i] : Double.NaN;
            ground[i] = floor(flat(i, age(0)), !settled || Double.isNaN(ground[i]) ? getY() : ground[i]);
        }
        settled = true;
        if (!(level() instanceof ServerLevel level)) return;
        if (level.getServer().getTickCount() >= until || !(level.getEntity(owner()) instanceof ServerPlayer owner)) {
            disband();
            return;
        }
        if (tickCount % 2 == 0) touched(level, owner);
        if (tickCount % 10 == 0) Guile.scare(level, owner, this);
    }

    /** Kto do vojaka vrazí alebo ho trafí, zistí, že je z dymu. */
    private void touched(ServerLevel level, ServerPlayer owner) {
        for (Entity e : level.getEntities(this, new AABB(position(), position()).inflate(20, 8, 20), x -> x != owner && (x instanceof LivingEntity || x instanceof Projectile) && !(x instanceof Figment) && !x.isSpectator())) {
            for (int i = 0; i < FIGURES; i++) {
                Vec3 at = figure(i, 0);
                if (at == null || !e.getBoundingBox().intersects(new AABB(at.x - 0.3, at.y, at.z - 0.3, at.x + 0.3, at.y + 1.8, at.z + 0.3))) continue;
                entityData.set(GONE, entityData.get(GONE) | 1 << i);
                PhantomNetwork.around(level, at, PhantomNetwork.Fx.at(PhantomNetwork.Effect.PUFF, at, 24));
                Guile.whisper(level, at);
                Guile.learned(e instanceof Projectile p && p.getOwner() != null ? p.getOwner() : e);
                PhantomService.fooled(level.getServer());
            }
        }
    }

    void disband() {
        if (isRemoved() || !(level() instanceof ServerLevel level)) return;
        for (int i = 0; i < FIGURES; i++) {
            Vec3 at = figure(i, 0);
            if (at != null) PhantomNetwork.around(level, at, PhantomNetwork.Fx.at(PhantomNetwork.Effect.PUFF, at, 20 + i % 7 * 2));
        }
        Guile.whisper(level, position());
        discard();
    }

    @Override public boolean broadcastToPlayer(ServerPlayer player) { return PhantomService.deceived(player); }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }
    @Override protected void readAdditionalSaveData(ValueInput input) { }
    @Override protected void addAdditionalSaveData(ValueOutput output) { }
}
