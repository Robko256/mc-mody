package sk.realms.world.folk;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Človek, strážca alebo vládca národa. Druh sa pozná podľa typu bytosti; nezmizne, keď hráč odíde. */
public class Folk extends PathfinderMob implements GeoEntity {
    /** Značka strážcov v dungeonoch: útočia na každého, kto vojde. Strážcovia miest sa len bránia. */
    public static final String HOSTILE = "realms_dungeon";
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("stoj"), WALK = RawAnimation.begin().thenLoop("chod"), HIT = RawAnimation.begin().thenPlay("utok");
    private final AnimatableInstanceCache moves = GeckoLibUtil.createInstanceCache(this);
    private final @Nullable ServerBossEvent bar;
    private int strike;

    public Folk(EntityType<? extends Folk> type, Level level) {
        super(type, level);
        bar = kind().boss() ? new ServerBossEvent(getUUID(), getDisplayName(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_6) : null;
        setPersistenceRequired();
    }

    public final Folks.Kind kind() { return Folks.kind(getType()); }

    @Override
    protected void registerGoals() {
        boolean boss = Folks.kind(getType()).boss();
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, boss ? 1.25 : 1.1, true));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false, (e, l) -> boss || entityTags().contains(HOSTILE)));
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (bar != null) bar.setProgress(getHealth() / getMaxHealth());
    }

    @Override
    public void startSeenByPlayer(ServerPlayer p) {
        super.startSeenByPlayer(p);
        if (bar != null && !isNoAi()) bar.addPlayer(p);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer p) {
        super.stopSeenByPlayer(p);
        if (bar != null) bar.removePlayer(p);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<Folk>("pohyb", 6, t -> t.setAndContinue(walkAnimation.speed() > 0.05F ? WALK : IDLE)),
                new AnimationController<Folk>("utok", 3, t -> {
                    if (swinging && swingTime <= 1 && tickCount >= strike) {
                        t.controller().reset();
                        strike = tickCount + 16;
                    }
                    return tickCount < strike ? t.setAndContinue(HIT) : PlayState.STOP;
                }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return moves; }
}
