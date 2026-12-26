package sk.realms.elite.astral;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import sk.realms.economy.people.Person;

/** Obraz človeka, za ktorým zakladateľ vošiel ({@link Meeting}). Telo človeka ostáva vo svete, sem príde len jeho myseľ. */
public class EchoEntity extends Villager implements Person {
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(EchoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(EchoEntity.class, EntityDataSerializers.INT);

    public EchoEntity(EntityType<? extends Villager> type, Level level) {
        super(type, level);
        setInvulnerable(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOOK, 0);
        builder.define(STAGE, 1);
    }

    void as(int look, int stage) {
        entityData.set(LOOK, look);
        entityData.set(STAGE, stage);
        setNoAi(true);
        setSilent(true);
    }

    @Override public int look() { return entityData.get(LOOK); }
    @Override public int stage() { return entityData.get(STAGE); }
    @Override public int age() { return sk.realms.economy.people.Life.typical(stage()); }
    @Override public boolean isPushable() { return false; }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp) MeetingMenu.open(sp);
        return InteractionResult.SUCCESS;
    }
}
