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
import sk.realms.religion.core.God;
import sk.realms.religion.world.CultService;

/** Podoba člena kultu v krypte. Pravda je v {@link sk.realms.religion.core.Cult}; telo sa neukladá a objaví sa, keď je niekto blízko. */
public class Cultist extends Mob {
    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(Cultist.class, EntityDataSerializers.INT);
    /** Komu slúži, poradie v {@link God}. */
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(Cultist.class, EntityDataSerializers.INT);
    /** Kľačí, lebo je v krypte jeho boh. */
    private static final EntityDataAccessor<Boolean> KNEEL = SynchedEntityData.defineId(Cultist.class, EntityDataSerializers.BOOLEAN);
    /** Práve sa rodí: kŕdeľ sa zlieta a skladá telo. */
    private static final EntityDataAccessor<Boolean> BIRTH = SynchedEntityData.defineId(Cultist.class, EntityDataSerializers.BOOLEAN);
    /** Zdraví boha, ktorý ide okolo. */
    private static final EntityDataAccessor<Boolean> BOW = SynchedEntityData.defineId(Cultist.class, EntityDataSerializers.BOOLEAN);
    /** Koľko sekúnd úklon ešte trvá a či už tohto príchodu pozdravil. */
    private int bow;
    private boolean met;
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
        b.define(KIND, 0);
        b.define(KNEEL, false);
        b.define(BIRTH, false);
        b.define(BOW, false);
    }

    /** Poradie v {@link sk.realms.religion.core.Cult.Rank}. */
    public int role() { return entityData.get(ROLE); }

    public void role(int role) { entityData.set(ROLE, role); }

    public God kind() { return God.values()[Math.clamp(entityData.get(KIND), 0, God.values().length - 1)]; }

    public void kind(God god) { entityData.set(KIND, god.ordinal()); }

    public boolean kneels() { return entityData.get(KNEEL); }

    public void kneel(boolean on) { entityData.set(KNEEL, on); }

    public boolean bows() { return entityData.get(BOW); }

    /** Raz za sekundu: ukloní sa, keď je boh blízko, a znova až vtedy, keď sa boh medzitým vzdialil. */
    public void greet(double far) {
        if (far > 7) met = false;
        else if (far < 4.5 && !met && !kneels()) {
            met = true;
            bow = 3;
        }
        entityData.set(BOW, bow > 0 && !kneels());
        if (bow > 0) bow--;
    }

    public boolean birth() { return entityData.get(BIRTH); }

    public void birth(boolean on) { entityData.set(BIRTH, on); }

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
