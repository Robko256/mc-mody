package sk.realms.civilization.core;

import java.util.Random;

/**
 * Vzhľad obyvateľa v jednom čísle: bit 0 žena, potom po poliach odtieň pleti, farba vlasov, účes, farba odevu, oči, fúzy a strih.
 * Vzhľad nemá vplyv na schopnosti. Dieťa dedí pleť, vlasy a oči po rodičoch.
 */
public final class Look {
    public static final int TONES = 8, HAIRS = 8, STYLES = 6, CLOTHS = 16, EYES = 4, BEARDS = 4, CUTS = 4;
    private static final int TONE = 1, HAIR = 4, STYLE = 7, CLOTH = 10, EYE = 14, BEARD = 16, CUT = 18;

    private Look() {
    }

    public static boolean female(int look) { return (look & 1) == 1; }
    public static int tone(int look) { return look >> TONE & 7; }
    public static int hair(int look) { return look >> HAIR & 7; }
    public static int style(int look) { return (look >> STYLE & 7) % STYLES; }
    public static int cloth(int look) { return look >> CLOTH & 15; }
    public static int eyes(int look) { return look >> EYE & 3; }
    public static int beard(int look) { return look >> BEARD & 3; }
    public static int cut(int look) { return look >> CUT & 3; }

    public static int of(boolean female, int tone, int hair, int style, int cloth, int eyes, int beard, int cut) {
        return (female ? 1 : 0) | tone << TONE | hair << HAIR | style << STYLE | cloth << CLOTH | eyes << EYE | beard << BEARD | cut << CUT;
    }

    public static int random(Random rng, boolean female) {
        int tone = rng.nextInt(TONES);
        // K tmavšej pleti častejšie tmavé vlasy, výnimky ostávajú.
        int hair = tone >= 4 && rng.nextInt(5) > 0 ? rng.nextInt(3) : rng.nextInt(HAIRS);
        return of(female, tone, hair, rng.nextInt(STYLES), rng.nextInt(CLOTHS), rng.nextInt(EYES), rng.nextInt(BEARDS), rng.nextInt(CUTS));
    }

    /** Dieťa dvoch rodičov: pleť medzi nimi, vlasy a oči po jednom z nich. */
    public static int child(Random rng, boolean female, int a, int b) {
        int lo = Math.min(tone(a), tone(b)), hi = Math.max(tone(a), tone(b));
        return of(female, lo + rng.nextInt(hi - lo + 1), hair(rng.nextBoolean() ? a : b), rng.nextInt(STYLES), rng.nextInt(CLOTHS), eyes(rng.nextBoolean() ? a : b), rng.nextInt(BEARDS), rng.nextInt(CUTS));
    }
}
