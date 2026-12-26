package sk.realms.economy.content;

import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/** Krátky pohyb človeka v budove (potiahne páku, zatlieska…). Server pošle len udalosť bytosti, pózu kreslí {@code client/people/Gestures}. */
public enum Gesture {
    PULL(26), CHEER(56), SAD(60), DEAL(48), SPIN(34), DRINK(54), CLAP(56), BET(30), TALK(70),
    /** Ulica (docs/civilization/38): zakýva, cúvne s rukami pred sebou, pohrozí päsťou, ukáže prstom, zľakne sa. */
    WAVE(44), COWER(60), FIST(48), POINT(50), GASP(26);

    /** Udalosti bytosti s týmto číslom a vyššie patria gestám; vanilla ich nepoužíva. */
    private static final int EVENT = 100;

    /** Trvanie v tikoch. */
    public final int ticks;

    Gesture(int ticks) { this.ticks = ticks; }

    public void play(LivingEntity who) { who.level().broadcastEntityEvent(who, (byte) (EVENT + ordinal())); }

    public static @Nullable Gesture of(byte event) { return event >= EVENT && event < EVENT + values().length ? values()[event - EVENT] : null; }
}
