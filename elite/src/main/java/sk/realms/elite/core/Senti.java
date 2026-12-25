package sk.realms.elite.core;

import java.util.List;
import sk.realms.economy.mind.Emotion;

/**
 * Pätnásť sentimonštier zakladateľa (docs/elite/08). Každé má cit, z ktorého vzniklo, pravidlo, údel a slabinu; viac ich nebude.
 * Zdravie, sila, rýchlosť v % človeka, rozmery tela v blokoch a zväčšenie modelu v %.
 */
public enum Senti {
    BARAN(160, 14, 150, 2.2F, 2.9F, 135, Emotion.ANGER),
    REBRAK(60, 8, 95, 1.2F, 3.3F, 120, Emotion.FEAR),
    UMIERACIK(90, 6, 60, 1.4F, 3.1F, 120, Emotion.SADNESS),
    NAFUKANEC(80, 6, 70, 1.4F, 2.0F, 110, Emotion.FRUSTRATION),
    ZLODEJKO(40, 5, 150, 0.9F, 1.5F, 105, Emotion.ENVY),
    KORUNAC(60, 6, 95, 0.9F, 2.1F, 100, Emotion.AMBITION),
    UTULNA(200, 0, 55, 3.4F, 5.0F, 160, Emotion.CONTENT),
    NEVINKO(24, 3, 100, 0.8F, 1.7F, 95, Emotion.TRUST),
    STITONOS(140, 8, 95, 1.5F, 2.8F, 120, Emotion.LOYALTY),
    ORLOJ(180, 9, 50, 1.9F, 5.6F, 90, Emotion.REVENGE),
    ZRKADLO(70, 5, 70, 1.6F, 3.2F, 125, Emotion.INJUSTICE),
    VABNIK(80, 5, 45, 1.2F, 2.8F, 115, Emotion.AFFECTION),
    NIKTO(130, 10, 90, 2.2F, 4.4F, 120, Emotion.ENVY, Emotion.SADNESS),
    SLNKO(240, 0, 100, 3F, 3F, 420, Emotion.ANGER, Emotion.FEAR),
    /** Kópia človeka: telo má od svojho modu, vo svete po nej ostáva len kukla s pravým. */
    DVOJNIK(20, 0, 100, 0.6F, 1.95F, 100);

    public final int health, damage, speed, scale;
    public final float width, height;
    public final List<Emotion> feels;

    Senti(int health, int damage, int speed, float width, float height, int scale, Emotion... feels) {
        this.health = health;
        this.damage = damage;
        this.speed = speed;
        this.width = width;
        this.height = height;
        this.scale = scale;
        this.feels = List.of(feels);
    }

    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

    public static Senti of(int i) { return values()[Math.floorMod(i, values().length)]; }

    /** Vie konať, aj keď pri ňom nie je hráč (stačia záznamy ľudí). */
    public boolean distant() { return this != BARAN && this != STITONOS; }

    /** Rozkaz naň potrebuje ukázaného človeka, hráča alebo tvora. */
    public boolean aims() { return this == BARAN || this == ZLODEJKO || this == KORUNAC || this == NEVINKO || this == ZRKADLO || this == NIKTO || this == REBRAK; }
}
