package sk.realms.religion.content;

import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.religion.core.God;
import sk.realms.religion.menu.CultMenu;
import sk.realms.religion.world.CultService;

/** Mora s listom od pápeža: priletí k svojmu bohu, odovzdá správu, chvíľu počká a odletí. Neukladá sa. */
public class Courier extends Entity {
    /** Ako dlho čaká pri bohovi a za aký čas letu to vzdá (tiky). */
    private static final int WAIT = 300, GIVE_UP = 400, LEAVE = 60;
    public @Nullable UUID god;
    public List<Component> letter = List.of();
    /** Sedí na okne domu so znakom; list nenesie a nikam neletí. */
    private static final EntityDataAccessor<Boolean> PERCHED = SynchedEntityData.defineId(Courier.class, EntityDataSerializers.BOOLEAN);
    /** Čia pošta to je: zakladateľova mora alebo Nekromantov havran. */
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(Courier.class, EntityDataSerializers.INT);
    private int arrived = -1, leaving = -1;

    public Courier(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public God kind() { return God.values()[Math.clamp(entityData.get(KIND), 0, God.values().length - 1)]; }

    public void kind(God god) { entityData.set(KIND, god.ordinal()); }

    public boolean perched() { return entityData.get(PERCHED); }

    public void perch() { entityData.set(PERCHED, true); }

    public boolean delivered() { return arrived >= 0; }

    /** Kde pri bohovi visí: kúsok pred očami, trochu bokom, aby nezavadzala. */
    private static Vec3 spot(ServerPlayer p) {
        Vec3 look = Vec3.directionFromRotation(0, p.getYRot());
        return p.getEyePosition().add(look.scale(2)).add(-look.z * .7, -.45, look.x * .7);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || perched()) return;
        ServerPlayer p = god != null && level.getPlayerByUUID(god) instanceof ServerPlayer sp ? sp : null;
        if (p == null || leaving >= 0 && tickCount - leaving > LEAVE) {
            discard();
            return;
        }
        Vec3 to = leaving >= 0 ? position().add(.3, 1, .2) : spot(p), way = to.subtract(position());
        double pace = leaving >= 0 ? .25 : arrived >= 0 ? .12 : .42;
        if (way.length() > .06) setPos(position().add(way.length() <= pace ? way : way.normalize().scale(Math.min(pace, Math.max(.03, way.length() * .3)))));
        setYRot((float) Math.toDegrees(Math.atan2(getX() - p.getX(), p.getZ() - getZ())));
        if (arrived < 0 && (way.length() < .6 || tickCount > GIVE_UP)) deliver(level, p);
        else if (arrived >= 0 && leaving < 0 && tickCount - arrived > WAIT) leaving = tickCount;
    }

    private void deliver(ServerLevel level, ServerPlayer p) {
        arrived = tickCount;
        level.playSound(null, blockPosition(), CultContent.WINGS.get(), SoundSource.AMBIENT, .7F, 1.3F);
        if (!letter.isEmpty()) p.sendOverlayMessage(letter.getFirst());
        letter.forEach(p::sendSystemMessage);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
        if (player instanceof ServerPlayer sp && sp.getUUID().equals(god) && CultService.god(sp)) {
            if (arrived < 0) deliver(sp.level(), sp);
            leaving = tickCount;
            CultMenu.open(sp);
        }
        return InteractionResult.SUCCESS;
    }

    @Override public boolean isPickable() { return !perched(); }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean canUsePortal(boolean ignorePassenger) { return false; }
    @Override public boolean hurtServer(ServerLevel level, DamageSource source, float damage) { return false; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(PERCHED, false);
        b.define(KIND, 0);
    }
    @Override protected void readAdditionalSaveData(ValueInput in) { }
    @Override protected void addAdditionalSaveData(ValueOutput out) { }
}
