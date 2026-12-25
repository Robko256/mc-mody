package sk.realms.elite.world;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.content.EliteContent;
import sk.realms.elite.core.Order;

/**
 * Mora alebo motýľ. Divý lieta sám (mora v noci za svetlom, motýľ cez deň nad kvetmi) a občas si sadne.
 * Premenený patrí zakladateľovi: je fialový (mora) alebo ružový (motýľ), tvar a kresba druhu mu ostanú, drží sa pri ňom a dá sa preniesť v palici.
 */
public class InsectEntity extends AmbientCreature {
    private static final EntityDataAccessor<Boolean> OWNED = SynchedEntityData.defineId(InsectEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> RESTING = SynchedEntityData.defineId(InsectEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> SPECIES = SynchedEntityData.defineId(InsectEntity.class, EntityDataSerializers.INT);
    private @Nullable UUID owner;
    private @Nullable BlockPos target;
    private int restFor;

    public InsectEntity(EntityType<? extends InsectEntity> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder attributes() { return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 2); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OWNED, false);
        builder.define(RESTING, false);
        builder.define(SPECIES, 0);
    }

    public int kind() { return getType() == EliteContent.MOTH.get() ? Order.MOTH : Order.BUTTERFLY; }

    public int species() { return Math.floorMod(entityData.get(SPECIES), Order.SPECIES); }

    /** Divý kus daného druhu. */
    public void species(int species) { entityData.set(SPECIES, Math.floorMod(species, Order.SPECIES)); }

    /** Druh aj vyšľachtené vlastnosti podľa čísla kusu. */
    public void bred(int piece) { entityData.set(SPECIES, Order.species(piece) + Order.SPECIES * Math.floorDiv(piece, Order.KINDS)); }

    /** Číslo, pod ktorým kus nesie palica. */
    public int piece() { return Order.piece(kind(), species()) + Order.KINDS * Math.floorDiv(entityData.get(SPECIES), Order.SPECIES); }

    /** Každý druh má vlastné meno. */
    @Override
    protected Component getTypeName() { return Component.translatable(getType().getDescriptionId() + "." + species()); }

    /** Druh podľa náhody; polovica kusov sa prispôsobí krajine (Ľadovka v mraze, Plamienka a Perovka v horúčave, Lístkovec a Plášťovka v lese). */
    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData group) {
        int pick = random.nextInt(Order.SPECIES);
        if (random.nextBoolean()) {
            var biome = level.getBiome(blockPosition());
            float warm = biome.value().getBaseTemperature();
            boolean moth = kind() == Order.MOTH;
            if (warm < 0.2F && !moth) pick = 5;
            else if (warm > 1.2F) pick = moth ? 3 : 4;
            else if (biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_JUNGLE)) pick = moth ? 2 : 1;
        }
        species(pick);
        return super.finalizeSpawn(level, difficulty, reason, group);
    }

    public boolean owned() { return entityData.get(OWNED); }

    public boolean resting() { return entityData.get(RESTING); }

    public @Nullable UUID owner() { return owner; }

    /** Zakladateľ ho premenil na svoj. */
    public void claim(UUID who) {
        owner = who;
        entityData.set(OWNED, true);
        entityData.set(RESTING, false);
        setPersistenceRequired();
    }

    /** Divá mora sa rodí len v noci pod holým nebom, divý motýľ cez deň na tráve. */
    public static boolean canSpawn(EntityType<InsectEntity> type, ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random) {
        if (!level.canSeeSky(pos) || pos.getY() < level.getSeaLevel() - 2) return false;
        boolean moth = type == EliteContent.MOTH.get();
        if (moth) return level.getLevel().isDarkOutside();
        return level.getLevel().isBrightOutside() && level.getBlockState(pos.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON);
    }

    @Override
    public void tick() {
        super.tick();
        if (resting()) setDeltaMovement(Vec3.ZERO);
        else setDeltaMovement(getDeltaMovement().multiply(1, 0.6, 1));
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (owned()) {
            Player p = owner == null ? null : level.getPlayerByUUID(owner);
            if (p != null) {
                if (distanceToSqr(p) > 24 * 24) {
                    snapTo(p.getX(), p.getY() + 1.5, p.getZ(), getYRot(), 0);
                    target = null;
                }
                if (target == null || random.nextInt(25) == 0 || target.closerToCenterThan(position(), 1.2))
                    target = BlockPos.containing(p.getX() + random.nextInt(5) - 2, p.getY() + 1 + random.nextInt(2), p.getZ() + random.nextInt(5) - 2);
            } else if (target == null || random.nextInt(30) == 0) target = wander();
            fly(0.35);
            return;
        }
        if (resting()) {
            // Sediaci hmyz sa dá ľahko chytiť; odletí sám alebo keď zmizne podklad.
            if (--restFor <= 0 || level.isEmptyBlock(blockPosition().below())) entityData.set(RESTING, false);
            return;
        }
        if (target != null && !level.isEmptyBlock(target)) target = null;
        if (target == null || random.nextInt(30) == 0 || target.closerToCenterThan(position(), 1.5)) target = lure(level);
        fly(0.25);
        if (random.nextInt(140) == 0 && onGround()) {
            entityData.set(RESTING, true);
            restFor = 80 + random.nextInt(160);
        }
    }

    private BlockPos wander() { return BlockPos.containing(getX() + random.nextInt(7) - random.nextInt(7), getY() + random.nextInt(4) - 1.5, getZ() + random.nextInt(7) - random.nextInt(7)); }

    /** Z niekoľkých náhodných miest vyberie to, ktoré druh láka: mora svetlo, motýľ kvet. Nízko nad zemou, aby sa dal chytiť. */
    private BlockPos lure(ServerLevel level) {
        BlockPos best = wander();
        int bestScore = -1;
        boolean moth = kind() == Order.MOTH;
        for (int i = 0; i < 5; i++) {
            BlockPos p = wander();
            if (!level.isLoaded(p) || !level.isEmptyBlock(p)) continue;
            int score = moth ? level.getBrightness(LightLayer.BLOCK, p) : flower(level, p) ? 15 : 0;
            int height = 0;
            while (height < 5 && level.isEmptyBlock(p.below(height + 1))) height++;
            score -= height;
            if (score > bestScore) {
                bestScore = score;
                best = p;
            }
        }
        return best;
    }

    private static boolean flower(ServerLevel level, BlockPos p) {
        BlockState below = level.getBlockState(p.below());
        return below.is(BlockTags.FLOWERS);
    }

    private void fly(double speed) {
        if (target == null) return;
        double dx = target.getX() + 0.5 - getX(), dy = target.getY() + 0.3 - getY(), dz = target.getZ() + 0.5 - getZ();
        Vec3 m = getDeltaMovement();
        Vec3 n = m.add((Math.signum(dx) * speed - m.x) * 0.1, (Math.signum(dy) * 0.5 - m.y) * 0.1, (Math.signum(dz) * speed - m.z) * 0.1);
        setDeltaMovement(n);
        float yaw = (float) (Mth.atan2(n.z, n.x) * Mth.RAD_TO_DEG) - 90;
        zza = 0.5F;
        setYRot(getYRot() + Mth.wrapDegrees(yaw - getYRot()));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) return EliteService.touch(sp, this) ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Owned", owned());
        output.putInt("Species", entityData.get(SPECIES));
        if (owner != null) output.putString("Owner", owner.toString());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        String o = input.getStringOr("Owner", "");
        try {
            owner = o.isEmpty() ? null : UUID.fromString(o);
        } catch (IllegalArgumentException bad) {
            owner = null;
        }
        species(input.getIntOr("Species", 0));
        entityData.set(OWNED, input.getBooleanOr("Owned", false) && owner != null);
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) { return !owned(); }

    @Override
    public boolean isPushable() { return false; }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity entity) {
    }

    @Override
    protected void pushEntities() {
    }

    @Override
    protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos) {
    }

    @Override
    public boolean isIgnoringBlockTriggers() { return true; }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) { return false; }
}
