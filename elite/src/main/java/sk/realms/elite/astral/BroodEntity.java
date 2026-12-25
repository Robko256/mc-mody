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

/** Nehybná vec páva alebo mory: vajce, húsenica, kukla, kvet, koruna. Pravdu má záznam ({@link sk.realms.elite.core.Flock}), toto je len jej podoba a miesto na klik. */
public class BroodEntity extends Entity {
    /** Hniezdo, prvé vajce, vajce v hniezde, vetva bez húsenice, húsenica, nakŕmená húsenica, kukla mory, kukla, čo pozná obeť, kvet, koruna, kukla s človekom. */
    public static final int NEST = 0, FIRST = 1, EGG = 2, BRANCH = 3, LARVA = 4, FED = 5, COCOON = 6, SEEKER = 7, FLOWER = 8, CROWN = 9, CELL = 10;
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(BroodEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COUNT = SynchedEntityData.defineId(BroodEntity.class, EntityDataSerializers.INT);
    /** Číslo hniezda alebo kukly, sentimonštrum, ktorému patrí, a človek v ňom. */
    public int nest = -1, servant, fades = -1;
    public String person = "";

    public BroodEntity(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        data.define(KIND, 0);
        data.define(COUNT, 0);
    }

    public int kind() { return entityData.get(KIND); }

    public int count() { return entityData.get(COUNT); }

    public void show(int kind, int count) {
        entityData.set(KIND, kind);
        entityData.set(COUNT, count);
    }

    @Override
    public void tick() {
        if (isPassenger()) rideTick();
        if (!level().isClientSide() && fades >= 0 && fades-- == 0) discard();
        // Koruna bez hlavy nevisí vo vzduchu.
        if (!level().isClientSide() && kind() == CROWN && !isPassenger() && tickCount > 40) discard();
    }

    @Override public boolean isPickable() { return kind() != CROWN; }
    @Override public boolean canBeHitByProjectile() { return false; }
    @Override public PushReaction getPistonPushReaction() { return PushReaction.IGNORE; }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }

    /** Kuklu s človekom môže ktokoľvek rozbiť úderom. */
    @Override
    public boolean skipAttackInteraction(Entity source) {
        if (source instanceof ServerPlayer sp && kind() == CELL) sk.realms.elite.reign.Plumes.strike(sp, this);
        return true;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) {
            if (kind() >= FLOWER) sk.realms.elite.reign.Plumes.touch(sp, this);
            else Nursery.use(sp, this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override protected void readAdditionalSaveData(ValueInput input) { }
    @Override protected void addAdditionalSaveData(ValueOutput output) { }
}
