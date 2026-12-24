package sk.realms.civilization.core;

import java.util.Locale;

/** Čo postava v sále predvádza. Pohyby sú v {@code geckolib/animations/entity/dancer.animation.json}, názov = {@link #key()}. */
public enum Act {
    NONE,
    // Sólové tance, párové tance a to, čo je medzi nimi.
    DANCE_WAVE, DANCE_SPIN, DANCE_STEP, DANCE_VEIL, PAIR_LEAD, PAIR_FOLLOW, BOW, TIRED,
    // Hudobníci a obsluha.
    LUTE, DRUM, POUR, STAND_GUARD, TALK, WRITE,
    // Publikum.
    CLAP, SWAY, DRINK, LAUGH, WHISPER, CHEER;

    public String key() { return name().toLowerCase(Locale.ROOT); }

    private final com.geckolib.animation.RawAnimation animation = com.geckolib.animation.RawAnimation.begin().then(key(), com.geckolib.animation.object.LoopType.DEFAULT);

    public com.geckolib.animation.RawAnimation animation() { return animation; }

    public boolean dance() { return ordinal() >= DANCE_WAVE.ordinal() && ordinal() <= PAIR_FOLLOW.ordinal(); }

    private static final Act[] SOLO = {DANCE_WAVE, DANCE_SPIN, DANCE_STEP, DANCE_VEIL}, CROWD = {SWAY, CLAP, DRINK, LAUGH, WHISPER, SWAY, CHEER, DRINK};
    /** Dĺžka jedného čísla v sekundách: tanec, úklon, oddych. */
    private static final int NUMBER = 32, BOWING = 4, REST = 8;

    /**
     * Čo má postava s týmto miestom robiť v sekunde {@code time}. {@code salt} posúva začiatok, aby sa nehýbali všetci
     * naraz; {@code mood} je nálada sály a {@code misery} trápenie tanečníka.
     */
    public static Act now(Act duty, long time, int salt, int mood, int misery) {
        if (duty.dance()) {
            long t = Math.floorMod(time + (duty == PAIR_LEAD || duty == PAIR_FOLLOW ? 0 : salt % 40), NUMBER + BOWING + REST);
            if (t >= NUMBER + BOWING) return TIRED;
            if (t >= NUMBER) return BOW;
            if (duty == PAIR_LEAD || duty == PAIR_FOLLOW) return duty;
            if (misery > 70 && t % 10 < 3) return TIRED;
            return SOLO[(int) Math.floorMod((time + salt % 40) / (NUMBER + BOWING + REST) + salt, SOLO.length)];
        }
        if (duty == SWAY) {
            Act a = CROWD[(int) Math.floorMod(time / 7 + salt, CROWD.length)];
            return a == CHEER && mood < 55 || a == CLAP && mood < 30 ? DRINK : a;
        }
        return duty;
    }
}
