package sk.realms.elite.core;

import java.util.List;
import java.util.Locale;
import sk.realms.economy.mind.Emotion;

/**
 * Dvadsaťosem akumov Argosa (docs/elite/13-akumovia.md). Sedem je z tvorov, ostatní z ľudí a patria ku krivde. Každý ide najprv po
 * tom, kto mu ublížil, potom na mesto; kto nájde jeho slabinu, hostiteľa oslobodí. Čísla: zdravie, sila, rýchlosť v % človeka,
 * rozmery tela v blokoch, zväčšenie modelu v %.
 */
public enum Akuma implements Kind {
    // Na krivdy
    MONTECRISTO(90, 7, 100, 0.7F, 2.3F, 112, true, Emotion.REVENGE, Emotion.INJUSTICE),
    STRINGS(70, 5, 105, 0.8F, 2.4F, 110, true, Emotion.ANGER, Emotion.INJUSTICE),
    FROSTBITE(80, 6, 95, 0.8F, 2.2F, 112, true, Emotion.AFFECTION, Emotion.SADNESS),
    GORGON(100, 8, 100, 1.1F, 2.4F, 110, true, Emotion.INJUSTICE, Emotion.FEAR),
    STITCHED(120, 9, 95, 0.9F, 2.2F, 115, true, Emotion.ENVY, Emotion.SADNESS),
    HYDE(110, 11, 120, 0.9F, 2.2F, 115, true, Emotion.ANGER, Emotion.FRUSTRATION),
    VERBATIM(70, 4, 95, 0.8F, 2.2F, 112, false, Emotion.FRUSTRATION, Emotion.TRUST),
    UNDERTOW(100, 7, 90, 0.9F, 2.3F, 112, true, Emotion.SADNESS, Emotion.FEAR),
    PLUSONE(70, 5, 100, 0.7F, 2.1F, 112, true, Emotion.ENVY, Emotion.SADNESS),
    FREEFALL(80, 7, 110, 0.8F, 2.2F, 112, true, Emotion.AMBITION, Emotion.REVENGE),
    SISYPHUS(160, 10, 75, 1.2F, 2.6F, 110, true, Emotion.FRUSTRATION, Emotion.SADNESS),
    // Ľudia mesta
    GOVERNESS(70, 5, 100, 0.8F, 2.4F, 100, true, Emotion.ANGER, Emotion.AMBITION),
    BRIDE(80, 5, 100, 1.0F, 2.3F, 100, true, Emotion.AFFECTION, Emotion.SADNESS),
    MARTYR(140, 8, 80, 0.9F, 2.5F, 115, true, Emotion.INJUSTICE, Emotion.ANGER),
    MAJORITY(80, 5, 100, 0.7F, 2.1F, 112, true, Emotion.AMBITION, Emotion.INJUSTICE),
    OVERTIME(80, 6, 85, 0.7F, 2.2F, 112, true, Emotion.FRUSTRATION, Emotion.INJUSTICE),
    REMATCH(90, 9, 120, 0.7F, 2.1F, 112, true, Emotion.REVENGE, Emotion.AMBITION),
    FORECAST(80, 6, 105, 0.8F, 2.2F, 112, true, Emotion.FEAR, Emotion.ANGER),
    POSTSCRIPT(70, 5, 130, 0.7F, 2.1F, 112, true, Emotion.SADNESS, Emotion.LOYALTY),
    BLACKOUT(90, 7, 105, 0.7F, 2.6F, 112, true, Emotion.SADNESS, Emotion.FRUSTRATION),
    BLUEPRINT(80, 5, 100, 0.8F, 2.1F, 112, true, Emotion.ENVY, Emotion.INJUSTICE),
    // Tvory
    ELDER("villager", 90, 4, 80, 0.9F, 2.6F, 105, true),
    BASTION("iron_golem", 220, 14, 75, 1.8F, 3.1F, 135, false),
    CERBERUS("wolf", 130, 12, 140, 1.3F, 2.0F, 130, true),
    INSOMNIA("phantom", 80, 7, 130, 1.4F, 0.9F, 115, false),
    ECHO("parrot", 40, 2, 130, 0.7F, 1.4F, 100, true),
    HEIST("fox", 60, 5, 150, 0.9F, 1.1F, 105, true),
    PAV("horse", 120, 9, 130, 1.4F, 2.0F, 150, false);

    /** Naraz ich Argos udrží najviac toľkoto. */
    public static final int LIMIT = 3;

    /** Hra pozná tvora, z ktorého vzniká; prázdne = vzniká z človeka. */
    public final String beast;
    private final int health, damage, speed, scale;
    private final float width, height;
    private final boolean aims;
    private final List<Emotion> feels;

    Akuma(int health, int damage, int speed, float width, float height, int scale, boolean aims, Emotion... feels) { this("", health, damage, speed, width, height, scale, aims, feels); }

    Akuma(String beast, int health, int damage, int speed, float width, float height, int scale, boolean aims, Emotion... feels) {
        this.beast = beast;
        this.health = health;
        this.damage = damage;
        this.speed = speed;
        this.width = width;
        this.height = height;
        this.scale = scale;
        this.aims = aims;
        this.feels = List.of(feels);
    }

    public static Akuma of(int i) { return values()[Math.floorMod(i, values().length)]; }

    /** Akuma, ktorý vznikne z tohto tvora (meno druhu v hre bez priestoru mien); {@code null} = z neho nevznikne nič. */
    public static Akuma from(String beast) {
        for (Akuma k : values()) if (!k.beast.isEmpty() && k.beast.equals(beast)) return k;
        return null;
    }

    public boolean human() { return beast.isEmpty(); }

    /** Jediná tma vyzerá rovnako, nech je pod ňou ktokoľvek; tvory pohlavie neukazujú. */
    public boolean gendered() { return human() && this != BLACKOUT; }

    /** Ako veľmi sa k nemu hodí ten, kto cíti emóciu {@code e} silou {@code level}; hlavná krivda váži viac. */
    public int fit(Emotion e, int level) { return feels.isEmpty() ? 0 : e == feels.get(0) ? level : feels.contains(e) ? level * 7 / 10 : level / 5; }

    /** Čím väčšmi mu moc sadne, tým viac láka a tým menej sa jej bojí. */
    public int gain(int fit) { return 45 + fit * 45 / 100; }

    public int risk(int fit) { return 45 - fit * 20 / 100; }

    @Override public String key() { return name().toLowerCase(Locale.ROOT); }
    @Override public String tag() { return "realms_elite.akuma." + key(); }
    @Override public String model() { return "akuma/" + (this == PAV ? "pav_noc" : key()); }
    @Override public int health() { return health; }
    @Override public int damage() { return damage; }
    @Override public int speed() { return speed; }
    @Override public int scale() { return scale; }
    @Override public float width() { return width; }
    @Override public float height() { return height; }
    @Override public List<Emotion> feels() { return feels; }
    @Override public boolean rooted() { return false; }
    @Override public boolean distant() { return human() || this == ELDER || this == INSOMNIA; }
    @Override public boolean aims() { return aims; }
}
