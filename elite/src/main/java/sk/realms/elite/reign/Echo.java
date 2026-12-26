package sk.realms.elite.reign;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Podoba človeka, ktorého má v moci amok: zlatá socha, prízrak, väzeň na mesiaci alebo herec. Pravdu má záznam, zásah ani smrť nepozná. */
public class Echo extends FormEntity {
    /** Obyčajný, zlatý, prízrak, šialený. */
    public static final int PLAIN = 0, GOLD = 1, GHOST = 2, MAD = 3, STONE = 4, ICE = 5, PUPIL = 6, PUPPET = 7;
    private static final EntityDataAccessor<Integer> TONE = SynchedEntityData.defineId(Echo.class, EntityDataSerializers.INT), YEARS = SynchedEntityData.defineId(Echo.class, EntityDataSerializers.INT);
    /** Amok, ktorému patrí, a človek, ktorého ukazuje. */
    int owner;
    String person = "";

    public Echo(EntityType<? extends FormEntity> type, Level level) {
        super(type, level);
        setNoAi(true);
        setSilent(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TONE, PLAIN);
        builder.define(YEARS, 0);
    }

    @Override protected void registerGoals() { }

    /** Skutočný vek človeka: odev aj účes sa podľa neho vyberajú, inak by v moci amoka vyzeral ako niekto iný. */
    @Override public int age() { return entityData.get(YEARS) > 0 ? entityData.get(YEARS) : super.age(); }

    void age(int years) { entityData.set(YEARS, years); }

    public int tone() { return entityData.get(TONE); }

    void tone(int t) {
        entityData.set(TONE, t);
        setNoGravity(t == GHOST || t == PUPPET);
        // Žiak je zase dieťa v lavici.
        if (t == PUPIL) getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE).setBaseValue(0.55);
    }

    /** Kto stráca rozum, trhá sa a obzerá; ostatní sú tichí. */
    @Override
    public void tick() {
        super.tick();
        updateSwingTime();
        if (level().isClientSide() || tone() != MAD || tickCount % 7 != 0) return;
        setYHeadRot(yBodyRot + getRandom().nextInt(140) - 70);
        setXRot(getRandom().nextInt(60) - 30);
        if (getRandom().nextInt(6) == 0) swing(InteractionHand.MAIN_HAND, true);
    }

    @Override public boolean isPushable() { return false; }

    /** Hra sa pri útoku pýta sem skôr než na ranu. */
    @Override
    public boolean skipAttackInteraction(Entity source) {
        if (source instanceof ServerPlayer sp) Sentis.struck(sp, this);
        return true;
    }

    @Override public boolean hurtServer(net.minecraft.server.level.ServerLevel level, DamageSource source, float damage) { return false; }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) Sentis.echo(sp, this);
        return InteractionResult.SUCCESS;
    }
}
