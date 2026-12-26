package sk.realms.elite.client;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Pose;
import org.jspecify.annotations.Nullable;
import sk.realms.elite.RealmsElite;
import sk.realms.elite.core.Order;
import sk.realms.elite.reign.client.Visions;

/** Postoj a chôdza členov Elity v ich podobe (animácie tools/art/motion/elita.py). Argos má vlastný postoj len na plášti, pri pávom kolese a v astrálnej podobe; jeho agenti sa hýbu po starom. */
final class Poise {
    /** Koľko tikov musí byť pokoj, aby si postava stala do svojho postoja; pri práci a boji nesmie prekážať. */
    private static final int REST = 16;
    private static final Map<Avatar, Integer> BUSY = new WeakHashMap<>();

    private Poise() {
    }

    static @Nullable Identifier of(Avatar who) {
        int look = Looks.preview >= 0 ? -1 : Looks.of(who.getUUID());
        String argos = argos(who, look);
        if (argos != null) return Identifier.fromNamespaceAndPath(RealmsElite.MODID, argos);
        Metamorph.Style style = Metamorph.style(look);
        if (style == null) return null;
        boolean handsBusy = who.swinging || who.isUsingItem() || who.hurtTime > 0;
        if (handsBusy) BUSY.put(who, who.tickCount);
        if (handsBusy || who.isPassenger() || who.isCrouching() || who.getPose() != Pose.STANDING || who.isInWater() || who.onClimbable()) return null;
        boolean calm = who.tickCount - BUSY.getOrDefault(who, -REST) >= REST || who.tickCount < BUSY.getOrDefault(who, 0);
        float speed = who.walkAnimation.speed();
        boolean moves = speed > 0.12F, runs = who.isSprinting() && moves, air = !who.onGround(), full = !who.getMainHandItem().isEmpty() || !who.getOffhandItem().isEmpty();
        if (!calm) return null;
        String pose = switch (style) {
            case NECRO, TEAL -> moves || air ? null : "necro_stoj";
            case DIMEN -> air ? "dimen_vznasa" : moves || full ? null : "dimen_stoj";
            case PRIZRAK -> air || full ? null : moves ? "prizrak_ide" : "prizrak_stoj";
            case ARCHITEKT -> full ? null : moves || air ? "architekt_ide" : "architekt_stoj";
            case SUDCA -> air || full || runs ? null : moves ? "sudca_ide" : "sudca_stoj";
            case SVORKA -> {
                String name = look == 23 ? "lovec" : "alfa";
                // Lovec drží v rukách, čo chce; vtedy sa hýbe ako každý.
                if (air || look == 23 && full) yield null;
                yield runs ? name + "_bezi" : !moves ? name + "_stoj" : look == 23 ? null : "alfa_ide";
            }
        };
        return pose == null ? null : Identifier.fromNamespaceAndPath(RealmsElite.MODID, pose);
    }

    private static @Nullable String argos(Avatar who, int look) {
        if (Visions.gliding(who.getId())) return "argos_klze";
        if (Visions.wheelLeft(who.getId()) > 0) return "argos_koleso";
        return look < Order.SPIRIT || look >= Order.SPIRIT + 3 ? null : who.walkAnimation.speed() > 0.12F || who.getDeltaMovement().lengthSqr() > 0.01 ? "astral_klze" : "astral_vznasa";
    }
}
