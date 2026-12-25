package sk.realms.elite.astral;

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
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Telo jedného hniezda chovu. Pravdu má záznam {@link sk.realms.elite.core.Brood}, toto je len jeho podoba a miesto na klik. */
public class BroodEntity extends Entity {
    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(BroodEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PIECE = SynchedEntityData.defineId(BroodEntity.class, EntityDataSerializers.INT);
    int nest = -1;

    public BroodEntity(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        data.define(STAGE, 0);
        data.define(PIECE, 0);
    }

    public int stage() { return entityData.get(STAGE); }

    public int piece() { return entityData.get(PIECE); }

    void show(int stage, int piece) {
        entityData.set(STAGE, stage);
        entityData.set(PIECE, piece);
    }

    @Override public void tick() { }
    @Override public boolean isPickable() { return true; }
    @Override public boolean canBeHitByProjectile() { return false; }
    @Override public boolean skipAttackInteraction(Entity source) { return true; }
    @Override public PushReaction getPistonPushReaction() { return PushReaction.IGNORE; }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) Nursery.use(sp, this);
        return InteractionResult.SUCCESS;
    }

    @Override protected void readAdditionalSaveData(ValueInput input) { }
    @Override protected void addAdditionalSaveData(ValueOutput output) { }
}
