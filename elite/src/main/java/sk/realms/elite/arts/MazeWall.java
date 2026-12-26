package sk.realms.elite.arts;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Úsek múru v bludisku Architekta. Nie je to blok: svet sa nemení, múr len stojí v ceste každému okrem Architekta a sám zmizne. */
public class MazeWall extends Entity {
    public static final float LONG = 3, HIGH = 3, THICK = 0.5F;
    /** Ako dlho rastie a ako dlho padá. */
    public static final int GROW = 14, FALL = 8;
    private static final EntityDataAccessor<Boolean> ALONG_X = SynchedEntityData.defineId(MazeWall.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(MazeWall.class, EntityDataSerializers.INT), DELAY = SynchedEntityData.defineId(MazeWall.class, EntityDataSerializers.INT);
    /** Kedy začal padať (vek entity), −1 = ešte stojí. */
    private static final EntityDataAccessor<Integer> DOWN = SynchedEntityData.defineId(MazeWall.class, EntityDataSerializers.INT);

    public MazeWall(EntityType<? extends MazeWall> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ALONG_X, true);
        builder.define(OWNER, 0);
        builder.define(DELAY, 0);
        builder.define(DOWN, -1);
    }

    void build(ServerPlayer owner, Vec3 at, boolean alongX, int delay) {
        entityData.set(ALONG_X, alongX);
        entityData.set(OWNER, owner.getId());
        entityData.set(DELAY, delay);
        setPos(at);
        setBoundingBox(makeBoundingBox(at));
    }

    public boolean alongX() { return entityData.get(ALONG_X); }

    /** Koľko múru je nad zemou (0–1); vonkajší kruh vyrastie neskôr. */
    public float grown(float partial) {
        float t = Math.clamp((tickCount + partial - entityData.get(DELAY)) / GROW, 0, 1);
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    /** Ako ďaleko je v páde (0–1). */
    public float down(float partial) { return entityData.get(DOWN) < 0 ? 0 : Math.clamp((tickCount + partial - entityData.get(DOWN)) / FALL, 0, 1); }

    void topple() {
        if (entityData.get(DOWN) < 0) entityData.set(DOWN, tickCount);
    }

    @Override
    protected AABB makeBoundingBox(Vec3 at) {
        double x = (alongX() ? LONG : THICK) / 2, z = (alongX() ? THICK : LONG) / 2;
        return new AABB(at.x - x, at.y, at.z - z, at.x + x, at.y + HIGH, at.z + z);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (ALONG_X.equals(data)) setBoundingBox(makeBoundingBox(position()));
    }

    @Override
    public void tick() {
        super.tick();
        // Poistka: múr nikdy neostane stáť, ani keď jeho Architekt zmizne.
        if (level() instanceof ServerLevel level && (tickCount > MindArts.MAZE + 40 || entityData.get(DOWN) >= 0 && tickCount - entityData.get(DOWN) >= FALL || level.getEntity(entityData.get(OWNER)) == null)) discard();
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) { return entityData.get(DOWN) < 0 && (other == null || other.getId() != entityData.get(OWNER)); }

    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }
    @Override protected void readAdditionalSaveData(ValueInput input) { }
    @Override protected void addAdditionalSaveData(ValueOutput output) { }
}
