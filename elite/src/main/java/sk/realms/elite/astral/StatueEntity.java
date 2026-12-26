package sk.realms.elite.astral;

import com.geckolib.animatable.GeoBlockEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import sk.realms.elite.core.Kind;
import sk.realms.elite.core.Senti;

/** Telo sochy: stojí skamenené v postoji pokoja, po kliknutí raz predvedie svoju moc. */
public final class StatueEntity extends BlockEntity implements GeoBlockEntity {
    /** Koľko tikov trvá, kým sa dá prebudiť znova. */
    private static final int REST = 60;
    private static final RawAnimation STILL = RawAnimation.begin().thenLoop("pokoj"), POWER = RawAnimation.begin().thenPlay("moc");
    private final AnimatableInstanceCache moves = GeckoLibUtil.createInstanceCache(this);
    private long woken = Long.MIN_VALUE / 2;

    public StatueEntity(BlockPos at, BlockState s) { super(AstralContent.STATUE_ENTITY.get(), at, s); }

    public Kind kind() { return StatueBlock.kind(getBlockState()); }

    /** Mesiac nie je z kameňa, visí a krúti sa. */
    public boolean alive() { return kind() == Senti.RED_MOON; }

    boolean wake() {
        if (level == null || level.getGameTime() - woken < REST) return false;
        woken = level.getGameTime();
        level.blockEvent(getBlockPos(), getBlockState().getBlock(), 0, 0);
        return true;
    }

    /** Pohyb sa spúšťa bežnou udalosťou bloku, ktorú dostane každý, kto sochu vidí. */
    @Override
    public boolean triggerEvent(int id, int value) {
        if (level != null && level.isClientSide()) triggerAnim("moc", "moc");
        return true;
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return moves; }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<StatueEntity>("pokoj", 0, test -> test.setAndContinue(STILL)).setAnimationSpeed(alive() ? 1 : 0),
                new AnimationController<StatueEntity>("moc", 6, test -> com.geckolib.animation.object.PlayState.STOP).triggerableAnim("moc", POWER));
    }
}
