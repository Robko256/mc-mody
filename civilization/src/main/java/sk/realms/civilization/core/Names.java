package sk.realms.civilization.core;

import java.util.List;
import java.util.Random;
import java.util.stream.Stream;
import sk.realms.economy.people.Calendar;
import sk.realms.economy.people.Surnames;

/**
 * Mená obyvateľov (krstné z {@link Calendar}, priezviská z {@link Surnames}). Ženské priezvisko sa tvorí slovenskou
 * prechyľovacou koncovkou. Rovnaké pre SK aj EN – mená sa neprekladajú.
 */
public final class Names {
    /** Zriedkavé mená slovenského kalendára (spoločné pre všetky mody) a zopár mien rodín z ďalekých krajov. */
    static final List<String> MALE = with(Calendar.MEN, "Amir", "Kofi", "Mehmed", "Tariq", "Wei", "Yusuf");
    static final List<String> FEMALE = with(Calendar.WOMEN, "Aisha", "Ama", "Leila", "Mei", "Yasmin", "Zara");
    /** Priezviská prisťahovaných rodín zvonka majú jeden tvar pre všetkých. */
    private static final List<String> SAME = List.of("Haddad", "Kaya", "Lindgren", "Mensah", "Moreau", "Okafor", "Rossi", "Silva", "Weber", "Wang", "Zamani");
    /** Priezvisko v mužskom tvare; ženský tvar podľa {@link #feminine}. */
    static final List<String> SURNAMES = with(Surnames.ALL, SAME.toArray(String[]::new));
    /** Priezviská zo starších svetov: už sa nerozdávajú, ale rodiny s nimi žijú ďalej. */
    private static final List<String> KNOWN = with(SURNAMES, "Mlynár", "Tesár", "Kolár", "Hrnčiar", "Sedlár", "Rybár", "Bednár", "Pekár", "Debnár", "Šuster", "Richter",
            "Lipa", "Breza", "Javor", "Sokol", "Holub", "Vrana", "Kameník", "Zlatník", "Malý", "Biely", "Dlhý", "Strnisko");

    /** Mená nových sídiel (vymyslené, neprekladajú sa). */
    static final List<String> PLACES = List.of("Lipovec", "Jasenov", "Vrbina", "Kamenná", "Podhradie", "Javorina", "Brezolúka", "Borovník", "Studienka", "Zlatník", "Dubová",
            "Hrabina", "Medvedie", "Sokolec", "Rakytník", "Železník");

    private Names() {
    }

    private static List<String> with(List<String> calendar, String... far) { return Stream.concat(calendar.stream(), Stream.of(far)).toList(); }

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
        for (String s : KNOWN) if (feminine(s).equals(surname)) base = s;
        if (!female) return base;
        return base.endsWith("ová") || base.endsWith("á") ? base : feminine(base);
    }

    /** Kováč → Kováčová, Malý → Malá, Lipa → Lipová, Strnisko → Strnisková. */
    public static String feminine(String surname) {
        if (SAME.contains(surname)) return surname;
        return Surnames.feminine(surname);
    }
}
