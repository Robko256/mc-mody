package sk.realms.governance.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Ako NPC hlasujú. Každý hlas je súčet niekoľkých pomenovaných vplyvov podľa povahy hlasujúceho, takže hra vie povedať,
 * prečo návrh prešiel alebo neprešiel. Nad 50 bodov = za. Účasť je vždy 100 %.
 */
public final class Voting {
    /** Vzorka občanov v referende; výsledok sa prepočíta na %. */
    public static final int PEOPLE = 500;

    /** Kúpený hlas; dôvod sa nikdy neukáže. */
    private static final String SOLD = "sold";

    private Voting() {
    }

    public record Tally(int yes, int total, String why, String whyNot) {
        public int percent() { return total == 0 ? 0 : (int) (100L * yes / total); }
    }

    static Map<String, Integer> influences(State s, Motion m, Person v, boolean councillor) {
        Map<String, Integer> out = new LinkedHashMap<>();
        out.put("loyalty", (v.loyalty - 50) / 2);
        if (m.kind == Motion.Kind.AMEND && m.draft != null) {
            Constitution was = s.constitution, now = m.draft;
            int power = now.headPowers() - was.headPowers();
            // Sústredenie moci sa páči len tým, čo chcú pevnú ruku; rozdelenie moci naopak.
            out.put("power", power * (v.order - 60) / 5);
            if (was.regime != now.regime) out.put("regime", now.regime == Regime.SANDBOX ? 16 : (v.order - 80) / 2);
            if (was.model != now.model) out.put("economy", (Math.abs(was.model.market - v.market) - Math.abs(now.model.market - v.market)) / 4);
            if (was.form != now.form) out.put("tradition", -8);
            if (was.council != now.council) out.put("council", now.council ? 12 : councillor ? -45 : -10);
        } else if (m.kind == Motion.Kind.LAW && m.law != null) {
            int was = m.law.order[s.law(m.law)], now = m.law.order[m.option], view = m.law.view(v);
            out.put("law", (Math.abs(was - view) - Math.abs(now - view)) / 2);
            // Kto je spokojný, nechce nič meniť.
            out.put("mood", (50 - s.mood) / 5);
        } else if (m.kind == Motion.Kind.TAX && m.tax != null) {
            int was = s.tax(m.tax), want = m.tax.wanted(v.market);
            out.put("taxes", Politics.clamp((Math.abs(was - want) - Math.abs(m.option - want)) * 2, -40, 40));
            out.put("mood", m.option > was ? (s.mood - 55) / 4 : (55 - s.mood) / 4);
        } else if (m.kind == Motion.Kind.BUDGET && m.budget != null) {
            int gain = 0;
            for (Spend x : Spend.values()) gain += (m.budget.getOrDefault(x, 0) - s.budget(x)) * (x == Spend.ORDER ? v.order - 45 : 55 - Math.abs(x.left - (100 - v.market)));
            out.put("budget", Politics.clamp(gain / 60, -40, 40));
        } else if (m.kind == Motion.Kind.TREATY || m.kind == Motion.Kind.LEAGUE) {
            // Zmluva je dohoda s cudzinou: pomáha dobrý vzťah a vôľa obchodovať, spojenectvo chcú skôr ľudia pevnej ruky.
            boolean end = m.kind == Motion.Kind.TREATY ? m.option != 1 : m.option == Motion.LEAVE;
            int with = m.treaty == Treaty.Kind.ALLIANCE ? (v.order - 45) / 3 : (v.market - 40) / 3, ties = (m.ties - 45) / 2;
            out.put(m.treaty == Treaty.Kind.ALLIANCE ? "order" : "market", end ? -with : with);
            out.put("relation", end ? -ties : ties);
        } else if (m.kind == Motion.Kind.DUTY) {
            out.put("market", Politics.clamp((45 - v.market) * (m.option - s.duty(m.other)) / 25, -40, 40));
            out.put("relation", (50 - m.ties) * Integer.signum(m.option - s.duty(m.other)) / 3);
        } else if (m.kind == Motion.Kind.EMBARGO) {
            int hard = (v.order - v.market) / 3 + (45 - m.ties);
            out.put("relation", m.option == 1 ? hard - 10 : 10 - hard);
        } else if (m.kind == Motion.Kind.WAR) {
            // Vojnu chcú ľudia pevnej ruky a len proti krajine, s ktorou sú vzťahy zlé.
            out.put("order", (v.order - 60) / 2);
            out.put("relation", (35 - m.ties) / 2);
            out.put("mood", (s.mood - 55) / 4);
        } else if (m.kind == Motion.Kind.CONFIDENCE) {
            out.put("government", s.coalition.contains(v.party) ? -22 : 16);
            out.put("mood", (50 - s.mood) / 2);
        } else if (m.person != null) {
            out.put("skill", (m.person.skill - 50) / 2);
            out.put("honesty", (m.person.honesty - 50) / 2);
            out.put("view", 10 - (Math.abs(m.person.order - v.order) + Math.abs(m.person.market - v.market)) / 5);
        }
        if (councillor && v.party > 0) {
            Boolean line = m.lines.get(v.party);
            int party = line != null ? line ? 35 : -35 : 0;
            if (m.party > 0 && m.kind != Motion.Kind.CONFIDENCE) party += v.party == m.party ? 18 : s.coalition.contains(v.party) == s.coalition.contains(m.party) ? 8 : -12;
            if (party != 0) out.put("party", party);
        }
        int lobby = Graft.lobby(s, m);
        if (lobby != 0) out.put("lobby", lobby);
        if (m.sway != 0) out.put("whisper", m.sway);
        Boolean sold = m.bought.get(v.name);
        if (sold != null) out.put(SOLD, sold ? 90 : -90);
        return out;
    }

    /** Hlasy; {@code noise} pridá náladu dňa, odhad sa počíta bez nej. */
    public static Tally count(State s, Motion m, List<Person> voters, boolean councillor, boolean noise) {
        Random r = new Random(s.id.hashCode() * 31L + m.id);
        Map<String, Integer> yes = new LinkedHashMap<>(), no = new LinkedHashMap<>();
        int n = 0;
        for (Person v : voters) {
            Map<String, Integer> f = influences(s, m, v, councillor);
            int score = 52 + f.values().stream().mapToInt(Integer::intValue).sum() + (noise ? r.nextInt(13) - 6 : 0);
            boolean in = score > 50;
            if (in) n++;
            String best = "";
            int weight = 0;
            for (var e : f.entrySet()) {
                int w = in ? e.getValue() : -e.getValue();
                if (w > weight && !e.getKey().equals(SOLD)) {
                    weight = w;
                    best = e.getKey();
                }
            }
            if (!best.isEmpty()) (in ? yes : no).merge(best, 1, Integer::sum);
        }
        return new Tally(n, voters.size(), top(yes), top(no));
    }

    private static String top(Map<String, Integer> m) {
        return m.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("");
    }

    /** Hlasujúci podľa toho, kto rozhoduje. */
    static List<Person> voters(State s, Holder holder) {
        return switch (holder) {
            case COUNCIL -> s.council;
            case GOVERNMENT -> s.chancellor == null ? List.of() : List.of(s.chancellor);
            case PEOPLE -> people(s);
            case HEAD -> s.headPerson == null ? List.of() : List.of(s.headPerson);
        };
    }

    /** Nálady občanov sú pre štát stále rovnaké (jedno semeno), nemenia sa od návrhu k návrhu. */
    static List<Person> people(State s) {
        Random r = new Random(s.id.hashCode());
        List<Person> out = new ArrayList<>();
        for (int i = 0; i < PEOPLE; i++) out.add(Person.random(r, 0));
        return out;
    }
}
