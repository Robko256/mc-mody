package sk.realms.religion.content;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import sk.realms.economy.content.VenueVisitor;

/**
 * Duchovný vo svojom kostole. Vzhľad má ako ľudia mesta, hodnosť spoznáš podľa rúcha a pokrývky hlavy.
 * Neukladá sa a nedá sa zraniť; riadi ho {@link sk.realms.religion.church.ChurchLife}.
 */
public class Cleric extends VenueVisitor {
    public static final int BISHOP = 0, CARDINAL = 1, POPE = 2, PRIEST = 3, ARCHBISHOP = 4, SEMINARIAN = 5;
    private static final String[] GARB = {"bishop", "cardinal", "pope", "priest", "archbishop", "seminarian"};
    private int years = 45;
    private static final EntityDataAccessor<Integer> RANK = SynchedEntityData.defineId(Cleric.class, EntityDataSerializers.INT);
    /** Mesto, ktorého kostol to je. */
    public java.util.UUID town;

    public Cleric(EntityType<? extends Villager> type, Level level) {
        super(type, level);
        setInvulnerable(true);
        setSilent(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(RANK, BISHOP);
    }

    public void rank(int rank) { entityData.set(RANK, Math.clamp(rank, BISHOP, SEMINARIAN)); }

    public int rank() { return entityData.get(RANK); }

    @Override public String garb() { return GARB[rank()]; }

    @Override public int age() { return years; }

    public void years(int years) { this.years = years; }

    @Override
    protected void registerGoals() {
    }

    /** Stojí pri oltári a pozerá na toho, kto príde. */
    @Override
    protected void customServerAiStep(ServerLevel level) {
        Player near = level.getNearestPlayer(this, 8);
        if (near == null) return;
        Vec3 d = near.getEyePosition().subtract(getEyePosition());
        float yaw = (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
        setYRot(yaw);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp && town != null) sk.realms.religion.church.ChurchMenu.open(sp, town);
        return InteractionResult.SUCCESS;
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }
}
