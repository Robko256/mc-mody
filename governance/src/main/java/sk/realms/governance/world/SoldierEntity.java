package sk.realms.governance.world;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import sk.realms.governance.core.Corps;

/**
 * Vojak pri hráčovi. Je to len postava jedného muža z oddielu {@link Corps}: neukladá sa, nič nepustí a keď padne, oddiel má o muža menej.
 * Kde a koľko ich stojí, určuje {@link Garrison}.
 */
public class SoldierEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.INT);
    /** Farba krajiny na tunike, štíte a čabrake (0xRRGGBB). */
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ENGINE = SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.BOOLEAN);

    private String owner = "";
    private int corps, slot;
    private BlockPos post = BlockPos.ZERO;
    private float facing;

    public SoldierEntity(EntityType<? extends SoldierEntity> type, Level level) {
        super(type, level);
        for (EquipmentSlot s : EquipmentSlot.values()) setDropChance(s, 0);
    }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 20)
                .add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(KIND, 0);
        builder.define(COLOR, 0x9B2C1F);
        builder.define(ENGINE, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, false) {
            @Override
            public boolean canUse() { return !engine() && super.canUse(); }
        });
        goalSelector.addGoal(2, new PostGoal(this));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 5, 0.01F));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this) {
            @Override
            public boolean canUse() { return !engine() && random.nextInt(8) == 0 && super.canUse(); }
        });
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, true, (t, level) -> !engine() && Garrison.hostile(this, t)));
    }

    /** Priradí postavu k mužovi oddielu. */
    void enlist(String owner, Corps c, int slot, int color, BlockPos post, float facing) {
        this.owner = owner;
        this.slot = slot;
        corps = c.id;
        entityData.set(KIND, c.kind.ordinal());
        entityData.set(COLOR, color);
        // Pri obliehacom oddiele stojí na prvom mieste stroj, ostatní sú obsluha.
        entityData.set(ENGINE, c.kind == Corps.Kind.SIEGE && slot == 0);
        double health = engine() ? 50 : switch (c.kind) {
            case MILITIA, SIEGE -> 14;
            case INFANTRY -> 20;
            case CAVALRY -> 30;
        };
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(c.kind == Corps.Kind.CAVALRY ? 6 : c.kind == Corps.Kind.INFANTRY ? 4 : 3);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(engine() ? 0 : c.kind == Corps.Kind.CAVALRY ? 0.36 : 0.27);
        if (engine()) getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        setHealth((float) health);
        if (!engine()) setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(switch (c.kind) {
            case MILITIA -> Items.STONE_SPEAR;
            case INFANTRY -> Items.IRON_SPEAR;
            case CAVALRY -> Items.IRON_SWORD;
            case SIEGE -> Items.IRON_AXE;
        }));
        refreshDimensions();
        station(post, facing);
    }

    void station(BlockPos post, float facing) {
        this.post = post;
        this.facing = facing;
    }

    public String owner() { return owner; }

    public int corps() { return corps; }

    int slot() { return slot; }

    public Corps.Kind kind() { return Corps.Kind.values()[Math.floorMod(entityData.get(KIND), Corps.Kind.values().length)]; }

    public int color() { return entityData.get(COLOR); }

    public boolean engine() { return entityData.get(ENGINE); }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (KIND.equals(key) || ENGINE.equals(key)) refreshDimensions();
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        if (engine()) return EntityDimensions.fixed(1.8F, 1.6F);
        return kind() == Corps.Kind.CAVALRY ? EntityDimensions.fixed(1.1F, 2.5F).withEyeHeight(2.25F) : super.getDefaultDimensions(pose);
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) { return other instanceof SoldierEntity s ? s.owner.equals(owner) : super.considersEntityAsAlly(other); }

    /** Vlastnú hlavu štátu ani spolubojovníkov vojak neudrie. */
    @Override
    public boolean canAttack(LivingEntity target) { return super.canAttack(target) && !isAlliedTo(target) && !Garrison.commander(this, target); }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel sl) Garrison.fallen(sl.getServer(), this, source.getEntity());
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) { return false; }

    @Override
    public boolean removeWhenFarAway(double distSqr) { return false; }

    /** Návrat na miesto v rade a otočenie tam, kam sa oddiel pozerá. */
    private static final class PostGoal extends Goal {
        private final SoldierEntity mob;

        PostGoal(SoldierEntity mob) {
            this.mob = mob;
            setFlags(java.util.EnumSet.of(Flag.MOVE));
        }

        private boolean away() { return mob.position().distanceToSqr(mob.post.getX() + 0.5, mob.getY(), mob.post.getZ() + 0.5) > 1.2; }

        @Override
        public boolean canUse() { return !mob.engine() && mob.getTarget() == null && !mob.post.equals(BlockPos.ZERO); }

        @Override
        public void tick() {
            if (away()) {
                if (mob.getNavigation().isDone() && mob.tickCount % 10 == 0) mob.getNavigation().moveTo(mob.post.getX() + 0.5, mob.post.getY(), mob.post.getZ() + 0.5, 0.8);
            } else if (mob.getNavigation().isDone()) mob.setYBodyRot(mob.facing);
        }
    }
}
