package sk.realms.economy.client.motion;

import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.animation.Animation;
import com.zigythebird.playeranimcore.animation.RawAnimation;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.enums.PlayState;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.motion.Motion;

/**
 * Jediné miesto, ktoré pozná knižnicu Player Animation Library. Postava má dve vrstvy: postoj (dýchanie, chôdza, vznášanie; vyberá ho
 * modul cez {@link Stance}) a nad ním gesto (raz prehrané). Medzi nimi sa vždy prelína, takže nič neskočí.
 */
public final class Motions {
    private static final Identifier STANCE = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "stance"), GESTURE = Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "gesture");
    private static final int BLEND = 7, GESTURE_IN = 3, GESTURE_OUT = 6;
    private static final List<Stance> STANCES = new ArrayList<>();
    private static final Map<Avatar, Now> NOW = new WeakHashMap<>();

    /** Ktorý postoj má postava práve mať, {@code null} = bežný pohyb hry. */
    @FunctionalInterface
    public interface Stance {
        @Nullable Identifier of(Avatar who);
    }

    private static final class Now {
        @Nullable Identifier stance;
        int gesture;
    }

    private Motions() {
    }

    public static void init() {
        Motion.onPlay = (entity, gesture) -> {
            if (Minecraft.getInstance().level != null && Minecraft.getInstance().level.getEntity(entity) instanceof Avatar who) play(who, gesture);
        };
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(STANCE, 900, who -> new PlayerAnimationController(who, (controller, state, setter) -> PlayState.STOP));
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(GESTURE, 1100, who -> new PlayerAnimationController(who, (controller, state, setter) -> PlayState.STOP));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
    }

    /** Prvý modul, ktorý pre postavu vráti postoj, vyhráva. */
    public static void stance(Stance stance) { STANCES.add(stance); }

    /** Prehrá gesto hneď; server ho posiela cez {@link Motion#play}. */
    public static void play(Avatar who, Identifier gesture) {
        PlayerAnimationController c = layer(who, GESTURE);
        Animation a = PlayerAnimResources.getAnimation(gesture);
        if (c == null || a == null) return;
        c.replaceAnimationWithFade(fade(GESTURE_IN), RawAnimation.begin().thenPlayAndHold(a), true);
        NOW.computeIfAbsent(who, k -> new Now()).gesture = Math.max(1, Math.round(a.length()) - GESTURE_OUT);
    }

    /** Či postava práve robí gesto. */
    public static boolean busy(Avatar who) { return NOW.containsKey(who) && NOW.get(who).gesture > 0; }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        for (Avatar who : mc.level.players()) {
            Identifier want = null;
            for (Stance s : STANCES) if ((want = s.of(who)) != null) break;
            Now now = NOW.get(who);
            if (now == null) {
                if (want == null) continue;
                NOW.put(who, now = new Now());
            }
            if (now.gesture > 0 && --now.gesture == 0) stop(layer(who, GESTURE), GESTURE_OUT);
            if (java.util.Objects.equals(want, now.stance)) continue;
            now.stance = want;
            PlayerAnimationController c = layer(who, STANCE);
            Animation a = want == null ? null : PlayerAnimResources.getAnimation(want);
            if (a == null) stop(c, BLEND);
            else if (c != null) c.replaceAnimationWithFade(fade(BLEND), RawAnimation.begin().thenLoop(a), true);
        }
    }

    private static AbstractFadeModifier fade(int ticks) { return AbstractFadeModifier.standardFadeIn(ticks, EasingType.EASE_IN_OUT_SINE); }

    /** Plynulý návrat k bežnému pohybu: posledná póza sa vytratí. */
    private static void stop(@Nullable PlayerAnimationController c, int ticks) {
        if (c == null) return;
        c.replaceAnimationWithFade(fade(ticks), (RawAnimation) null, true);
        c.stopTriggeredAnimation();
    }

    private static @Nullable PlayerAnimationController layer(Avatar who, Identifier id) { return PlayerAnimationAccess.getPlayerAnimationLayer(who, id) instanceof PlayerAnimationController c ? c : null; }
}
