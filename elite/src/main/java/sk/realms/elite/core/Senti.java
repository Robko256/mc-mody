package sk.realms.elite.core;

import java.util.List;
import sk.realms.economy.mind.Emotion;

/**
 * Sedemnásť amokov zakladateľa (docs/elite/12-amoky.md). Každý má cit, z ktorého vznikol, pravidlo, údel a slabinu; viac ich nebude a
 * z každého žije naraz jeden. Zdravie, sila, rýchlosť v % človeka, rozmery tela v blokoch, zväčšenie modelu v % a trvanie pohybu
 * {@code moc} v tikoch.
 */
public enum Senti implements Kind {
    RED_MOON(60, 0, 100, 1.2F, 1.8F, 110, 32, Emotion.ANGER, Emotion.FEAR),
    SENTIDOUBLE(40, 6, 105, 0.6F, 1.95F, 100, 40, Emotion.TRUST),
    DEVOURER(220, 12, 80, 2.4F, 2.4F, 125, 26, Emotion.ENVY),
    MUSE(50, 4, 85, 0.7F, 2.0F, 100, 40, Emotion.ENVY),
    IDOL(60, 5, 90, 0.7F, 2.0F, 100, 60, Emotion.AMBITION),
    SAINT(80, 3, 80, 0.7F, 2.0F, 100, 48, Emotion.CONTENT),
    MIDAS(90, 8, 80, 0.7F, 2.0F, 100, 40, Emotion.AMBITION),
    WIDOW(80, 5, 80, 0.7F, 2.1F, 100, 52, Emotion.SADNESS),
    SLAYER(120, 11, 105, 0.9F, 2.3F, 112, 22, Emotion.ANGER),
    LODGER(60, 5, 90, 0.7F, 2.0F, 100, 60, Emotion.ENVY),
    THEATRE(160, 0, 0, 3.2F, 3.4F, 62, 60, Emotion.LOYALTY),
    BUTLER(70, 7, 100, 0.6F, 2.0F, 100, 52, Emotion.FRUSTRATION),
    DOCTOR(60, 5, 90, 0.7F, 2.0F, 100, 44, Emotion.FEAR),
    DOOMSDAY(200, 0, 0, 4.6F, 5.2F, 122, 80, Emotion.SADNESS, Emotion.FEAR),
    DARE(80, 7, 110, 0.6F, 2.0F, 100, 48, Emotion.AMBITION),
    BEHEMOTH(70, 6, 115, 0.9F, 0.9F, 45, 12, Emotion.FRUSTRATION, Emotion.ANGER),
    RIPPER(110, 12, 130, 0.7F, 2.2F, 100, 60, Emotion.REVENGE);

    public final int health, damage, speed, scale, power;
    public final float width, height;
    public final List<Emotion> feels;

    Senti(int health, int damage, int speed, float width, float height, int scale, int power, Emotion... feels) {
        this.health = health;
        this.damage = damage;
        this.speed = speed;
        this.width = width;
        this.height = height;
        this.scale = scale;
        this.power = power;
        this.feels = List.of(feels);
    }

    @Override public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

    @Override public String tag() { return "realms_elite.senti." + key(); }
    @Override public String model() { return "amok/" + (this == DEVOURER ? "pozierac" : key()); }
    @Override public int health() { return health; }
    @Override public int damage() { return damage; }
    @Override public int speed() { return speed; }
    @Override public int scale() { return scale; }
    @Override public float width() { return width; }
    @Override public float height() { return height; }
    @Override public List<Emotion> feels() { return feels; }

    public static Senti of(int i) { return values()[Math.floorMod(i, values().length)]; }

    /** Stojí alebo sa vznáša na mieste, chodiť nevie. */
    @Override public boolean rooted() { return this == THEATRE || this == DOOMSDAY || this == RED_MOON; }

    /** Vie konať, aj keď pri ňom nie je hráč (stačia záznamy ľudí). */
    @Override public boolean distant() { return this != DEVOURER && this != SLAYER && this != BEHEMOTH; }

    /** Rozkaz naň potrebuje ukázaného človeka, hráča alebo tvora. */
    @Override public boolean aims() { return this == SENTIDOUBLE || this == DEVOURER || this == MUSE || this == MIDAS || this == SLAYER || this == LODGER || this == RIPPER || this == BEHEMOTH || this == RED_MOON; }
}
