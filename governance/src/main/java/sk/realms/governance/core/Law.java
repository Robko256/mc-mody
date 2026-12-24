package sk.realms.governance.core;

import java.util.EnumMap;
import java.util.Map;

/**
 * Politické zákony. Každý má niekoľko znení; {@code order} hovorí, ako veľmi znenie patrí k pevnej ruke (0 = sloboda, 100 = pevná ruka).
 * {@link #SCALE}, {@link #FOOD} a {@link #LOBBY} sú hospodárske: {@code order} pri nich hovorí, ako veľmi znenie patrí k voľnému trhu.
 */
public enum Law {
    /** Tlač: slobodná, pod dohľadom, cenzúra. */
    PRESS(10, 50, 90),
    /** Strany: slobodné, žiadne nové, jediná strana. */
    PARTIES(15, 60, 95),
    /** Kampaň: bez limitu, so stropom, zakázaná. */
    CAMPAIGN(25, 50, 80),
    /** Kto smie podať návrh: každý občan, predsedovia strán, len hlava štátu a kancelár. */
    PETITION(15, 45, 85),
    /** Predčasné voľby: po páde vlády, aj pri zlej nálade ľudí, nikdy. */
    EARLY(35, 10, 80),
    /** Hlasovanie: tajné, verejné. */
    BALLOT(20, 85),
    /** Daň z príjmu: rovnaká pre všetkých, alebo progresívna (chudobní polovicu, bohatí o polovicu viac). */
    SCALE(75, 25),
    /** Jedlo: zdanené ako ostatný tovar, alebo oslobodené od dane z predaja. */
    FOOD(60, 30),
    /** Vyšetrovanie: nezávislé, pod vládou, žiadne. */
    WATCH(20, 60, 85),
    /** Lobing: voľný, s verejným registrom, zakázaný. */
    LOBBY(75, 45, 20),
    /** Šľachta: žiadna, čestné tituly, výsady (bohatí platia polovičnú daň z príjmu). */
    NOBILITY(15, 50, 85),
    /** Vojenská služba: dobrovoľníci, odvody, všeobecná povinnosť. */
    SERVICE(25, 60, 88);

    /** Strop výdavkov strany na jednu kampaň v €, ak ho zákon určuje. */
    public static final int CAP = 500;

    /** Koľko % obyvateľov smie byť vo vojsku podľa zákona o vojenskej službe. */
    public static final int[] MEN = {3, 8, 15};

    public final int[] order;

    Law(int... order) { this.order = order; }

    /** Hospodársky zákon súdia ľudia podľa vzťahu k trhu, politický podľa vzťahu k pevnej ruke. */
    public boolean economic() { return this == SCALE || this == FOOD || this == LOBBY; }

    /** Zákony, ktoré ukazuje okno Politika; ostatné majú miesto vo Financiách a v Zákulisí. */
    public boolean political() { return ordinal() < SCALE.ordinal(); }

    int view(Person p) { return economic() ? p.market : p.order; }

    int view(Party p) { return economic() ? p.market : p.order; }

    public static Map<Law, Integer> defaults(Form form) {
        Map<Law, Integer> m = new EnumMap<>(Law.class);
        for (Law l : values()) m.put(l, 0);
        // Kde drží všetko hlava štátu, tam sa začína prísnejšie.
        if (Constitution.of(form).headPowers() >= 5) {
            m.put(PRESS, 1);
            m.put(PETITION, 2);
        }
        m.put(NOBILITY, switch (form) { case ABSOLUTE_MONARCHY, ARISTOCRACY -> 2; case CONSTITUTIONAL_MONARCHY, THEOCRACY, CHURCH_STATE, NECROCRACY -> 1; default -> 0; });
        if (form == Form.DICTATORSHIP) {
            m.put(PRESS, 2);
            m.put(PARTIES, 2);
        }
        return m;
    }
}
