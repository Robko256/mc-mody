package sk.realms.economy.content;

import net.minecraft.core.BlockPos;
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

/** Neviditeľné miesto na lavici: vznikne pri sadnutí a zanikne, keď hráč vstane. Neukladá sa. */
public class CentralSeat extends Entity {
    public CentralSeat(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Posadí hráča na lavicu; obsadené miesto nechá tak. */
    public static boolean sit(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.level();
        if (p.isPassenger() || !level.getEntitiesOfClass(CentralSeat.class, new AABB(pos).inflate(-.1)).isEmpty()) return false;
        CentralSeat seat = new CentralSeat(CentralBankContent.SEAT.get(), level);
        seat.setPos(pos.getX() + .5, pos.getY() + .3, pos.getZ() + .5);
        return level.addFreshEntity(seat) && p.startRiding(seat, true, true);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && !isVehicle()) discard();
    }

    @Override public boolean shouldBeSaved() { return false; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder data) {}
    @Override protected void readAdditionalSaveData(ValueInput input) {}
    @Override protected void addAdditionalSaveData(ValueOutput output) {}
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }
}
