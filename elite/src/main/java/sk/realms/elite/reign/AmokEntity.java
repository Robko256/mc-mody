package sk.realms.elite.reign;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import sk.realms.elite.core.Senti;

/** Telo amoka s vlastnou kostrou a pohybmi (tools/art/elite/amoky): pokoj, chôdza a jeho moc. Mach ruky spustí pohyb moci. */
public class AmokEntity extends FormEntity implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("pokoj"), WALK = RawAnimation.begin().thenLoop("chod"), POWER = RawAnimation.begin().thenPlay("moc");
    private final AnimatableInstanceCache moves = GeckoLibUtil.createInstanceCache(this);
    public final Senti kind;

    public AmokEntity(EntityType<? extends FormEntity> type, Level level, Senti kind) {
        super(type, level);
        this.kind = kind;
        if (!kind.rooted()) return;
        // Mesiac pláva, javisko a hodiny stoja; nikoho nehľadajú a nedajú sa odtlačiť.
        setNoGravity(true);
        noPhysics = kind == Senti.RED_MOON || kind == Senti.DOOMSDAY;
    }

    private float veil, before, size, sizeBefore;

    @Override protected void registerGoals() { if (kind() == null || !kind().rooted()) super.registerGoals(); }

    /** Konštruktor predka sa pýta skôr, než je druh zapísaný. */
    private Senti kind() { return kind != null ? kind : ReignContent.kind(getType()); }

    /** Meno modelu; Behemoth má v zúrivosti vlastný. */
    public String model() { return kind.model() + (kind == Senti.BEHEMOTH && look() == 1 ? "_zurivy" : ""); }

    @Override
    public void swing(InteractionHand hand, boolean self) {
        super.swing(hand, self);
        // Rozmach príde ku každému ako bežný úder; pohyb si pustí klient sám, bez vlastnej správy.
        if (level().isClientSide()) triggerAnim("moc", "moc");
    }

    @Override public boolean isPushable() { return !kind.rooted() && super.isPushable(); }
    @Override public boolean canBeCollidedWith(net.minecraft.world.entity.@org.jspecify.annotations.Nullable Entity other) { return kind == Senti.THEATRE && look() == 0; }

    /** Počas predstavenia sa cez veľké divadlo dá vyjsť na javisko a udrieť herca. */
    @Override public boolean isPickable() { return (kind() != Senti.THEATRE || look() == 0) && super.isPickable(); }

    /** Len u hráča: akú časť svojej veľkosti práve má. */
    public float grown(float partial) { return size == 0 ? 1 : net.minecraft.util.Mth.lerp(partial, sizeBefore, size) / getScale(); }

    /** Len u hráča: opona divadla od 0 (hore) po 1 (dole). */
    public float veil(float partial) { return net.minecraft.util.Mth.lerp(partial, before, veil); }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            // Nová veľkosť príde naraz; oko ju vidí asi sekundu narastať alebo klesať.
            float now = getScale();
            sizeBefore = size == 0 ? now : size;
            size = size == 0 || Math.abs(now - size) < 0.01F * now ? now : size + (now - size) * 0.18F;
        }
        if (!level().isClientSide() || kind != Senti.THEATRE) return;
        before = veil;
        veil = net.minecraft.util.Mth.clamp(veil + (look() == 2 ? 0.05F : -0.04F), 0, 1);
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return moves; }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<AmokEntity>("pohyb", 5, test -> test.setAndContinue(!kind.rooted() && walkAnimation.speed() > 0.06F && !down() ? WALK : IDLE)),
                new AnimationController<AmokEntity>("moc", 3, test -> com.geckolib.animation.object.PlayState.STOP).triggerableAnim("moc", POWER));
    }
}
