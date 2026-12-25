package sk.realms.religion.content;

import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import sk.realms.religion.world.CultService;

/** Podoba člena kultu v krypte. Pravda je v {@link sk.realms.religion.core.Cult}; telo sa neukladá a objaví sa, keď je niekto blízko. */
public class Cultist extends Mob {
    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(Cultist.class, EntityDataSerializers.INT);
    /** Kľačí, lebo je v krypte jeho boh. */
    private static final EntityDataAccessor<Boolean> KNEEL = SynchedEntityData.defineId(Cultist.class, EntityDataSerializers.BOOLEAN);
    /** Kto to je; len na serveri, cudzí hráč pod kapucňou nespozná nikoho. */
    public @Nullable UUID person;

    public Cultist(EntityType<? extends Cultist> type, Level level) {
        super(type, level);
        setNoAi(true);
        setNoGravity(true);
        setSilent(true);
        setInvulnerable(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ROLE, 0);
        b.define(KNEEL, false);
    }

    /** Poradie v {@link sk.realms.religion.core.Cult.Rank}. */
    public int role() { return entityData.get(ROLE); }

    public void role(int role) { entityData.set(ROLE, role); }

    public boolean kneels() { return entityData.get(KNEEL); }

    public void kneel(boolean on) { entityData.set(KNEEL, on); }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) CultService.speak(sp, this);
        return InteractionResult.SUCCESS;
    }

    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean removeWhenFarAway(double distSqr) { return false; }
    @Override public boolean canUsePortal(boolean ignorePassenger) { return false; }
}
