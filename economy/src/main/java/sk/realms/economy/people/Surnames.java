package sk.realms.economy.people;

import java.util.List;

/**
 * Priezviská ľudí vo všetkých moduloch (zakladateľ 26. 12.): najčastejšie priezviská na Slovensku a priezviská rómskych rodín.
 * Priezvisko nemá vplyv na povahu, prácu ani majetok; vyberá sa náhodne. Zapísané v mužskom tvare, ženský podľa {@link #feminine}.
 */
public final class Surnames {
    public static final List<String> ALL = List.of(
            "Horváth", "Kováč", "Varga", "Tóth", "Nagy", "Baláž", "Balog", "Molnár", "Lukáč", "Polák", "Szabó", "Novák", "Kollár", "Gajdoš", "Hudák", "Németh",
            "Kováčik", "Oravec", "Farkaš", "Šimko", "Mráz", "Urban", "Bartoš", "Hruška", "Krajčír", "Sloboda", "Švec", "Tkáč", "Zeman", "Ďurica", "Jurík", "Kráľ",
            "Vlček", "Kučera", "Novotný", "Šoltés", "Adamec", "Blaško", "Michalík", "Štefánik",
            "Lakatoš", "Oláh", "Bango", "Gaži", "Berky", "Čonka", "Giňa", "Kaleja", "Mirga", "Pompa", "Badžo", "Rác", "Tulej", "Dunka", "Žiga", "Girga", "Pokuta",
            "Gábor", "Kotlár", "Šarközi", "Šándor", "Ferko", "Makula", "Cibuľa", "Čureja", "Pecha", "Rigo", "Demeter", "Klempár", "Grundza");

    private Surnames() {
    }

    /** Priezvisko podľa poradia; susedné čísla idú z celého zoznamu. */
    public static String at(boolean female, int n) {
        String s = ALL.get(Math.floorMod(n * 37L, ALL.size()));
        return female ? feminine(s) : s;
    }

    /** Kováč → Kováčová, Novotný → Novotná, Varga → Vargová, Šimko → Šimková, Oravec → Oravcová, Vlček → Vlčková. */
    public static String feminine(String s) {
        String stem = s.substring(0, s.length() - 1);
        if (s.endsWith("ý")) return stem + "á";
        if (s.endsWith("a") || s.endsWith("o")) return stem + "ová";
        if (s.equals("Švec")) return "Švecová";
        if (s.endsWith("ec") || s.endsWith("ek")) return s.substring(0, s.length() - 2) + s.charAt(s.length() - 1) + "ová";
        return s + "ová";
    }
}
