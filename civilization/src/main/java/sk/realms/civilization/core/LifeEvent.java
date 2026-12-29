package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Locale;

/** Udalosť v kronike osady: kto, s kým (alebo čí), a vek pri úmrtí. */
public record LifeEvent(long day, Kind kind, String who, String other, int years) {
    public enum Kind {
        WEDDING, BIRTH, ADOPTION, ADULT, DEATH, LEFT, ARRIVED, MOVED_IN, MOVED_OUT, EXPEDITION,
        /** Len zhromaždenie pri pokladnici, do kroniky sa nezapisuje. */ PAYDAY,
        /** Len zhromaždenia: omša, spoveď, svadobná hostina. */ MASS, CONFESSION, FEAST,
        /** Vlastné životy: rozchod, odchod do sveta, návrat, majster remesla. */ SPLIT, WENT, BACK, MASTER;

        public String translationKey() { return "realms_civilization.event." + name().toLowerCase(Locale.ROOT); }
    }

    public static final Codec<LifeEvent> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("day").forGetter(LifeEvent::day),
            Codec.STRING.xmap(Kind::valueOf, Kind::name).fieldOf("kind").forGetter(LifeEvent::kind),
            Codec.STRING.fieldOf("who").forGetter(LifeEvent::who),
            Codec.STRING.optionalFieldOf("other", "").forGetter(LifeEvent::other),
            Codec.INT.optionalFieldOf("years", 0).forGetter(LifeEvent::years)).apply(i, LifeEvent::new));
}
