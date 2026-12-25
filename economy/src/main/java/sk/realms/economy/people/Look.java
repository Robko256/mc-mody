package sk.realms.economy.people;

import java.util.Random;

/**
 * Vzhľad človeka REALMS (obyvateľ osady, úradník, návštevník) v jednom čísle: bit 0 žena, potom po poliach odtieň pleti, farba vlasov, účes, farba odevu, oči, fúzy a strih.
 * Vzhľad nemá vplyv na schopnosti. Dieťa dedí pleť, vlasy a oči po rodičoch.
 */
public final class Look {
    public static final int TONES = 8, HAIRS = 8, STYLES = 8, CLOTHS = 16, EYES = 4, BEARDS = 4, CUTS = 4;
    /** Účes s hustými drobnými kučerami (má väčší objem). */
    public static final int COILS = 7;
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

    /** Postava a doplnky sa odvodzujú zo vzhľadu, neukladajú sa: ten istý človek vyzerá vždy rovnako. */
    private static int mix(int look, int salt) {
        int h = (look & 0xFFFFF) * 0x9E3779B1 + salt * 0x85EBCA6B;
        h ^= h >>> 15;
        h *= 0x2C1B3C6D;
        h ^= h >>> 12;
        return h & 0x7FFFFFFF;
    }

    public static final int SLIM = 0, NORMAL = 1, BROAD = 2, STOUT = 3;

    /** Postava: štíhla, bežná, plecnatá alebo tučná. */
    public static int build(int look) {
        int r = mix(look, 1) % 20;
        return r < 5 ? SLIM : r < 12 ? NORMAL : r < 16 ? BROAD : STOUT;
    }

    /** Výška dospelého v % bežnej postavy (86 až 109); muži sú v priemere o kúsok vyšší. */
    public static int height(int look) { return 86 + mix(look, 2) % 19 + (female(look) ? 0 : 5); }

    /** Hod kockou s {@code n} stenami, pre toho istého človeka vždy rovnaký. */
    public static int roll(int look, int salt, int n) { return mix(look, salt) % n; }

    /** Vlastnosť, ktorú má jeden z {@code oneIn} ľudí (plášť, kapsa, šatka). */
    public static boolean trait(int look, int salt, int oneIn) { return mix(look, salt) % oneIn == 0; }

    /** Nohavice s tunikou namiesto sukne nosí štvrtina žien. */
    public static boolean trousers(int look) { return female(look) && trait(look, 11, 4); }

    /** Tvár sa odvodzuje zo vzhľadu ako postava: tvar nosa, ústa, obočie. */
    public static int nose(int look) { return roll(look, 12, 3); }
    public static int mouth(int look) { return roll(look, 13, 4); }
    public static int brow(int look) { return roll(look, 14, 3); }
    /** Pehy má tretina ľudí so svetlejšou pleťou, ryšaví častejšie. */
    public static boolean freckles(int look) { return tone(look) < 4 && trait(look, 15, hair(look) == 7 ? 2 : 4); }
    public static boolean patches(int look) { return trait(look, 16, 45); }
    public static boolean scar(int look) { return trait(look, 17, 24); }
    /** Okuliare: v dospelosti zriedka, v starobe tretina ľudí. */
    public static boolean glasses(int look, int stage) { return stage > 0 && trait(look, 18, stage == 3 ? 3 : 11); }

    public static int of(boolean female, int tone, int hair, int style, int cloth, int eyes, int beard, int cut) {
        return (female ? 1 : 0) | tone << TONE | hair << HAIR | style << STYLE | cloth << CLOTH | eyes << EYE | beard << BEARD | cut << CUT;
    }

    public static int random(Random rng, boolean female) {
        int tone = rng.nextInt(TONES);
        // K tmavšej pleti častejšie tmavé vlasy, výnimky ostávajú.
        int hair = tone >= 4 && rng.nextInt(5) > 0 ? rng.nextInt(3) : rng.nextInt(HAIRS);
        int style = tone >= 5 && rng.nextInt(5) < 2 ? COILS : rng.nextInt(STYLES);
        return of(female, tone, hair, style, rng.nextInt(CLOTHS), rng.nextInt(EYES), rng.nextInt(BEARDS), rng.nextInt(CUTS));
    }

    /** Dieťa dvoch rodičov: pleť medzi nimi, vlasy a oči po jednom z nich. */
    public static int child(Random rng, boolean female, int a, int b) {
        int lo = Math.min(tone(a), tone(b)), hi = Math.max(tone(a), tone(b));
        return of(female, lo + rng.nextInt(hi - lo + 1), hair(rng.nextBoolean() ? a : b), rng.nextInt(STYLES), rng.nextInt(CLOTHS), eyes(rng.nextBoolean() ? a : b), rng.nextInt(BEARDS), rng.nextInt(CUTS));
    }
}
