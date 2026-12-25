package sk.realms.civilization.core;

import java.util.List;
import java.util.Random;

/**
 * Mená obyvateľov (stredoeurópsky stredovek/renesancia a rodiny z ďalekých krajov, vlastný zoznam). Ženské priezvisko sa tvorí slovenskou
 * prechyľovacou koncovkou. Rovnaké pre SK aj EN – mená sa neprekladajú.
 */
public final class Names {
    static final List<String> MALE = List.of("Adam", "Benedikt", "Ctibor", "Dobroslav", "Eliáš", "Filip", "Gregor", "Henrich",
            "Imrich", "Jakub", "Kliment", "Ladislav", "Matej", "Mikuláš", "Ondrej", "Pavol", "Radoslav", "Samuel", "Šimon",
            "Tomáš", "Urban", "Václav", "Vavrinec", "Vojtech", "Zoltán",
            "Amir", "Bálint", "Emil", "Kofi", "Leo", "Luca", "Mateo", "Mehmed", "Rafael", "Tariq", "Wei", "Yusuf");
    static final List<String> FEMALE = List.of("Agáta", "Barbora", "Cecília", "Dorota", "Eva", "Františka", "Hedviga", "Ilona",
            "Johana", "Katarína", "Ľudmila", "Magdaléna", "Margita", "Mária", "Nora", "Otília", "Rozália", "Sabína", "Terézia",
            "Uršuľa", "Veronika", "Vilma", "Zuzana", "Žofia", "Alžbeta",
            "Aisha", "Ama", "Chiara", "Elena", "Ester", "Iris", "Leila", "Mei", "Noemi", "Sofia", "Zara", "Yasmin");
    /** Priezvisko v mužskom tvare; ženský tvar podľa {@link #feminine}. */
    static final List<String> SURNAMES = List.of("Kováč", "Mlynár", "Tesár", "Kolár", "Hrnčiar", "Sedlár", "Rybár", "Bednár",
            "Krajčír", "Pekár", "Debnár", "Šuster", "Richter", "Novák", "Horváth", "Lipa", "Breza", "Javor", "Sokol",
            "Holub", "Vrana", "Kameník", "Zlatník", "Kollár", "Tkáč", "Malý", "Biely", "Dlhý", "Strnisko", "Polák",
            "Haddad", "Kaya", "Lindgren", "Mensah", "Moreau", "Nagy", "Okafor", "Rossi", "Silva", "Weber", "Wang", "Zamani");
    /** Priezviská prisťahovaných rodín zvonka majú jeden tvar pre všetkých. */
    private static final List<String> SAME = List.of("Haddad", "Kaya", "Lindgren", "Mensah", "Moreau", "Nagy", "Okafor", "Rossi", "Silva", "Weber", "Wang", "Zamani");

    /** Mená nových sídiel (vymyslené, neprekladajú sa). */
    static final List<String> PLACES = List.of("Lipovec", "Jasenov", "Vrbina", "Kamenná", "Podhradie", "Javorina", "Brezolúka", "Borovník", "Studienka", "Zlatník", "Dubová",
            "Hrabina", "Medvedie", "Sokolec", "Rakytník", "Železník");

    private Names() {
    }

    /** Meno sídla, ktoré hráč ešte nemá. */
    public static String place(Random rng, List<String> taken) {
        List<String> free = PLACES.stream().filter(p -> !taken.contains(p)).toList();
        return free.isEmpty() ? PLACES.getFirst() : free.get(rng.nextInt(free.size()));
    }

    public static String first(Random rng, boolean female) {
        List<String> list = female ? FEMALE : MALE;
        return list.get(rng.nextInt(list.size()));
    }

    public static String surname(Random rng, boolean female) {
        String base = SURNAMES.get(rng.nextInt(SURNAMES.size()));
        return female ? feminine(base) : base;
    }

    /** Priezvisko rodiny v tvare podľa pohlavia, nech je zapísané akokoľvek. */
    public static String family(String surname, boolean female) {
        String base = surname;
        for (String s : SURNAMES) if (feminine(s).equals(surname)) base = s;
        if (!female) return base;
        return base.endsWith("ová") || base.endsWith("á") ? base : feminine(base);
    }

    /** Kováč → Kováčová, Malý → Malá, Lipa → Lipová, Strnisko → Strnisková. */
    public static String feminine(String surname) {
        if (SAME.contains(surname)) return surname;
        if (surname.endsWith("ý")) return surname.substring(0, surname.length() - 1) + "á";
        if (surname.endsWith("a") || surname.endsWith("o")) return surname.substring(0, surname.length() - 1) + "ová";
        return surname + "ová";
    }
}
