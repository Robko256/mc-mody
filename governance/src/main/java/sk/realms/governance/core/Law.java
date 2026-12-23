package sk.realms.governance.core;

import java.util.EnumMap;
import java.util.Map;

/**
 * Politické zákony. Každý má niekoľko znení; {@code order} hovorí, ako veľmi znenie patrí k pevnej ruke (0 = sloboda, 100 = pevná ruka).
 * Všetky menia pravidlá politiky hneď; dane a hospodárske zákony prídu s G3.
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
    BALLOT(20, 85);

    /** Strop výdavkov strany na jednu kampaň v €, ak ho zákon určuje. */
    public static final int CAP = 500;

    public final int[] order;

    Law(int... order) { this.order = order; }

    public static Map<Law, Integer> defaults(Form form) {
        Map<Law, Integer> m = new EnumMap<>(Law.class);
        for (Law l : values()) m.put(l, 0);
        // Kde drží všetko hlava štátu, tam sa začína prísnejšie.
        if (Constitution.of(form).headPowers() >= 5) {
            m.put(PRESS, 1);
            m.put(PETITION, 2);
        }
        if (form == Form.DICTATORSHIP) {
            m.put(PRESS, 2);
            m.put(PARTIES, 2);
        }
        return m;
    }
}
