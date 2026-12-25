package sk.realms.governance.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Strany, voliči, voľby, koalície a verejná mienka jedného štátu. Účasť je vždy 100 % oprávnených. */
public final class Politics {
    /** Kampaň trvá posledný týždeň pred voľbami; vtedy sa už nemení program strany. */
    public static final int CAMPAIGN = 7;
    /** Pod touto náladou sa ráta zlý deň; po týždni zlých dní môže zákon vypísať voľby. */
    public static final int ANGRY = 25;
    private static final int KEEP = 12, MOODS = 28;

    private record Start(String name, int color, int order, int market) {
    }

    /** Strany, ktoré v novom štáte vzniknú samy; spolu pokrývajú všetky smery. */
    private static final List<Start> STARTS = List.of(new Start("Ľudový zväz", 3, 62, 40), new Start("Strana práce", 1, 42, 16), new Start("Kupecká únia", 4, 40, 84),
            new Start("Strana poriadku", 2, 86, 60), new Start("Slobodný spolok", 8, 14, 56));

    private Politics() {
    }

    /** Volí sa v tomto štáte vôbec niečo? */
    public static boolean active(State s) { return s.constitution.elected() || s.constitution.choice == Choice.PEOPLE; }

    static void ensureParties(State s, Random r, long day) {
        if (!active(s) || !s.parties.isEmpty()) return;
        for (Start st : STARTS) {
            Party p = new Party();
            p.id = s.nextParty++;
            p.name = st.name;
            p.color = st.color;
            p.order = st.order;
            p.market = st.market;
            p.founded = day;
            p.leader = leader(r, p, day);
            s.parties.add(p);
        }
    }

    /** Predsedom sa stane schopnejší z troch členov. */
    static Person leader(Random r, Party p, long day) {
        Person best = Person.draft(r, p, day);
        for (int i = 0; i < 2; i++) {
            Person o = Person.draft(r, p, day);
            if (o.skill > best.skill) best = o;
        }
        return Person.cast(best);
    }

    // ------------------------------------------------------------------ voliči

    /** Podiel dospelých podľa veku voliča v %. */
    static int adults(int age) { return age <= 16 ? 70 : age <= 18 ? 66 : age <= 21 ? 61 : age <= 25 ? 55 : 48; }

    /** Oprávnení NPC voliči: kto tu žije dosť dlho, má dosť rokov a patrí do okruhu voličov. */
    static int electorate(State s) {
        int people = s.population;
        List<Integer> past = s.populations;
        for (int i = Math.max(0, past.size() - s.constitution.wait); i < past.size(); i++) people = Math.min(people, past.get(i));
        return Math.round(people * adults(s.constitution.age) / 100F * s.constitution.suffrage.share / 100F);
    }

    /** Bohatší volia viac podľa trhu; majetok NPC sa odvodí z povahy, aby nebolo treba ukladať každého obyvateľa. */
    private static int wealth(Person p) { return p.market * 2 + p.skill; }

    /** Vzorka voličov podľa okruhu z ústavy; pri rovnakom okruhu je stále tá istá. */
    static List<Person> voters(State s) {
        List<Person> all = Voting.people(s);
        Suffrage f = s.constitution.suffrage;
        if (f == Suffrage.ALL) return all;
        Comparator<Person> by = f == Suffrage.LEARNED ? Comparator.comparingInt(p -> -p.skill) : Comparator.comparingInt(p -> -wealth(p));
        return all.stream().sorted(by).limit(Voting.PEOPLE * f.share / 100).toList();
    }

    /** Vládnuca strana: v koalícii, alebo vedená hlavou štátu. */
    static boolean ruling(State s, Party p) { return s.coalition.contains(p.id) || p.leader.player != null && s.isHead(p.leader.player); }

    /** Koľko bodov pridá kampaň, 0 až 16; každé ďalšie euro pomôže menej. Sľuby sa pripočítajú. */
    static int campaign(State s, Party p) {
        double value = p.campaign;
        if (s.law(Law.PRESS) == 2 && !ruling(s, p)) value /= 2;
        double half = Math.max(100, s.electorate * 2.0);
        return (int) Math.round(16 * value / (value + half)) + p.promises * Canvass.PROMISE;
    }

    private static int appeal(State s, Person v, Person leader, int order, int market, boolean ruling, int campaign) {
        int score = 100 - Math.abs(order - v.order) - Math.abs(market - v.market) + (leader.skill - 50) / 3 + campaign;
        if (ruling) {
            score += (s.mood - 50) / 2;
            if (s.law(Law.BALLOT) == 1) score += 4 + v.loyalty / 12;
            if (s.law(Law.PRESS) == 2) score += 4;
        }
        return score;
    }

    /** Strany na hlasovacom lístku; pri jedinej strane len najsilnejšia vládna. */
    static List<Party> ballot(State s) {
        if (s.law(Law.PARTIES) < 2 || s.parties.isEmpty()) return s.parties;
        Party one = s.parties.stream().filter(p -> p.leader.player != null && s.isHead(p.leader.player)).findFirst()
                .or(() -> s.coalition.stream().map(s::party).filter(java.util.Objects::nonNull).findFirst())
                .orElseGet(() -> s.parties.stream().max(Comparator.comparingInt(p -> s.seats(p.id))).orElseThrow());
        return List.of(one);
    }

    /** Uchádzač o hlavu štátu: predseda strany, alebo terajšia hlava bez strany (0). */
    public record Runner(int party, String name, int color, Person person, int order, int market) {
    }

    /** Kto má zákaz úradu, nesmie kandidovať na hlavu štátu. */
    private static boolean banned(State s, Person p) { return p.player != null && s.citizens.containsKey(p.player) && s.citizens.get(p.player).officeBan > 0; }

    static Person headAs(State s) { return s.headPerson != null ? s.headPerson : Person.of(s.head, s.headName, s.founded); }

    public static List<Runner> runners(State s) {
        List<Runner> out = new ArrayList<>();
        Person now = headAs(s);
        boolean leads = false;
        for (Party p : ballot(s)) {
            if (banned(s, p.leader)) continue;
            out.add(new Runner(p.id, p.leader.name, p.color, p.leader, p.order, p.market));
            leads |= p.leader.name.equals(now.name);
        }
        if (!leads && (!banned(s, now) || out.isEmpty())) out.add(0, new Runner(0, now.name, 0, now, now.order, now.market));
        return out;
    }

    /** Hlasy vzorky; {@code noise} pridá náladu dňa, prieskum sa počíta bez nej. */
    private static Map<Integer, Integer> sample(State s, List<Runner> field, boolean head, @Nullable Random noise) {
        Map<Integer, Integer> votes = new LinkedHashMap<>();
        for (Runner f : field) votes.put(f.party, 0);
        if (field.isEmpty()) return votes;
        boolean council = head && s.constitution.choice == Choice.COUNCIL;
        int[] lead = new int[field.size()];
        boolean[] rules = new boolean[field.size()];
        for (int i = 0; i < field.size(); i++) {
            Party p = s.party(field.get(i).party);
            lead[i] = p == null ? 0 : campaign(s, p) - p.smear;
            // Hlava štátu obhajuje svoje vládnutie, aj keď kandiduje bez strany.
            rules[i] = head ? field.get(i).name.equals(s.headName) : p != null && ruling(s, p);
        }
        for (Person v : council ? s.council : voters(s)) {
            int best = 0, top = Integer.MIN_VALUE;
            for (int i = 0; i < field.size(); i++) {
                Runner f = field.get(i);
                int score = appeal(s, v, f.person, f.order, f.market, rules[i], council ? 0 : lead[i]) + (noise == null ? 0 : noise.nextInt(17) - 8);
                if (council && f.party != 0 && f.party == v.party) score += 40;
                if (council && f.party != 0 && s.coalition.contains(f.party) && s.coalition.contains(v.party)) score += 25;
                if (score > top) {
                    top = score;
                    best = i;
                }
            }
            votes.merge(field.get(best).party, 1, Integer::sum);
        }
        return votes;
    }

    /** Rozdelí {@code total} celých kusov podľa váh metódou najväčších zvyškov. */
    static Map<Integer, Integer> scale(Map<Integer, Integer> weights, int total) {
        long sum = weights.values().stream().mapToLong(Integer::longValue).sum();
        Map<Integer, Integer> out = new LinkedHashMap<>();
        if (sum == 0) return out;
        int used = 0;
        for (var e : weights.entrySet()) {
            int v = (int) ((long) e.getValue() * total / sum);
            out.put(e.getKey(), v);
            used += v;
        }
        List<Integer> rest = new ArrayList<>(weights.keySet());
        rest.sort(Comparator.comparingLong(k -> -((long) weights.get(k) * total % sum)));
        for (int i = 0; used < total; i++, used++) out.merge(rest.get(i % rest.size()), 1, Integer::sum);
        return out;
    }

    /** Odhad výsledku v %, ako prieskum v novinách. */
    public static Map<Integer, Integer> poll(State s, boolean head) {
        List<Runner> field = head ? runners(s) : parties(s);
        return scale(sample(s, field, head, null), 100);
    }

    /** Očakávané hlasy NPC bez nálady dňa; základ pre {@link Canvass#forecast}. */
    static Map<Integer, Integer> expected(State s, boolean head) {
        Map<Integer, Integer> votes = sample(s, head ? runners(s) : parties(s), head, null);
        return head && s.constitution.choice == Choice.COUNCIL ? votes : scale(votes, Math.max(1, s.electorate));
    }

    private static List<Runner> parties(State s) { return ballot(s).stream().map(p -> new Runner(p.id, p.name, p.color, p.leader, p.order, p.market)).toList(); }

    // ------------------------------------------------------------------ voľby

    /** Jedno kolo: hlasy NPC podľa počtu voličov a hlasy hráčov, ktorí sú občanmi. */
    private static Election round(State s, List<Runner> field, boolean head, int round, Random r, long day) {
        Election e = new Election();
        e.day = day;
        e.head = head;
        e.round = round;
        boolean council = head && s.constitution.choice == Choice.COUNCIL;
        Map<Integer, Integer> sample = sample(s, field, head, r);
        Map<Integer, Integer> votes = council ? sample : scale(sample, Math.max(1, s.electorate));
        if (!council) Canvass.apply(s, votes, s.acts);
        if (!council) for (Citizen c : s.citizens.values()) {
            if (!c.citizen()) continue;
            int choice = head ? c.headVote : c.vote;
            if (choice < 0 || !votes.containsKey(choice)) choice = c.party;
            // Hráč bez strany, ktorý si nevybral, sa medzi voličov neráta; účasť tak ostáva 100 %.
            if (votes.containsKey(choice) && (choice > 0 || head && c.headVote == 0)) votes.merge(choice, 1, Integer::sum);
        }
        e.electorate = votes.values().stream().mapToInt(Integer::intValue).sum();
        for (Runner f : field) e.lines.add(new Election.Line(f.party, f.name, f.color, votes.getOrDefault(f.party, 0), 0));
        e.lines.sort(Comparator.comparingInt((Election.Line l) -> -l.votes()).thenComparingInt(Election.Line::party));
        s.elections.add(e);
        if (s.elections.size() > KEEP) s.elections.removeFirst();
        return e;
    }

    /** Kreslá podľa D'Hondta. Vráti {@code null}, ak o posledné kreslo súperia strany s rovnakým počtom hlasov. */
    static @Nullable Map<Integer, Integer> seats(List<Election.Line> lines, int electorate, int seats, int threshold) {
        List<Election.Line> in = lines.stream().filter(l -> l.votes() > 0 && 100L * l.votes() >= (long) threshold * electorate).toList();
        if (in.isEmpty()) in = lines.stream().filter(l -> l.votes() > 0).toList();
        Map<Integer, Integer> out = new HashMap<>();
        if (in.isEmpty()) return out;
        for (int i = 0; i < seats; i++) {
            Election.Line best = null;
            boolean tie = false;
            for (Election.Line l : in) {
                if (best == null) {
                    best = l;
                    continue;
                }
                long a = (long) l.votes() * (out.getOrDefault(best.party(), 0) + 1), b = (long) best.votes() * (out.getOrDefault(l.party(), 0) + 1);
                if (a > b || a == b && l.votes() > best.votes()) {
                    best = l;
                    tie = false;
                } else if (a == b && l.votes() == best.votes()) tie = true;
            }
            if (tie && i == seats - 1) return null;
            out.merge(best.party(), 1, Integer::sum);
        }
        return out;
    }

    /** Voľby do rady. Pri remíze o posledné kreslo sa ďalší deň volí znova; druhá remíza patrí staršej strane. */
    static void council(State s, Random r, long day, List<Realm.News> news) {
        ensureParties(s, r, day);
        int round = s.secondCouncil ? 2 : 1, seats = Seats.forPopulation(s.population);
        Election e = round(s, parties(s), false, round, r, day);
        rig(s, e);
        Map<Integer, Integer> won = seats(e.lines, e.electorate, seats, s.constitution.threshold);
        if (won == null && round == 1 && !s.council.isEmpty()) {
            e.open = true;
            s.secondCouncil = true;
            s.record(day, "second_round");
            return;
        }
        if (won == null) {
            // Rovnosť aj po druhom kole: staršia strana dostane o jeden hlas prednosť len pre rozdelenie kresiel.
            List<Election.Line> favoured = new ArrayList<>();
            for (int i = 0; i < e.lines.size(); i++) {
                Election.Line l = e.lines.get(i);
                favoured.add(new Election.Line(l.party(), l.name(), l.color(), l.votes() * 100 + e.lines.size() - i, 0));
            }
            won = seats(favoured, e.electorate * 100, seats, s.constitution.threshold);
        }
        s.secondCouncil = false;
        s.council.clear();
        s.councilSince = day;
        s.electionDay = day + s.constitution.term;
        for (int i = 0; i < e.lines.size(); i++) {
            Election.Line l = e.lines.get(i);
            int n = won == null ? 0 : won.getOrDefault(l.party(), 0);
            e.lines.set(i, new Election.Line(l.party(), l.name(), l.color(), l.votes(), n));
            Party p = s.party(l.party());
            for (int k = 0; k < n && p != null; k++) s.council.add(k == 0 ? p.leader : Person.member(r, p, day));
        }
        for (Party p : s.parties) p.leader.party = p.id;
        finishCampaign(s);
        Election.Line first = e.lines.getFirst();
        s.record(day, "election", first.name(), Integer.toString(e.percent(first)));
        news.add(new Realm.News("state_election", first.name(), e.percent(first), ruling(s, s.party(first.party()))));
        s.badDays = 0;
        govern(s, day, news, 0);
        Canvass.after(s);
    }

    /** Political Imperator určil víťaza: dostane 55 % hlasov, ostatným sa pomerne uberie. */
    private static void rig(State s, Election e) {
        Imperator i = s.imperator;
        int w = i.on ? i.winner : 0;
        i.winner = 0;
        if (e.lines.stream().noneMatch(l -> l.party() == w)) return;
        int total = e.electorate, mine = Math.max(1, (total * 55 + 99) / 100), rest = e.lines.stream().filter(l -> l.party() != w).mapToInt(Election.Line::votes).sum(), left = total - mine;
        if (e.lines.stream().anyMatch(l -> l.party() == w && l.votes() >= mine)) return;
        List<Election.Line> all = new ArrayList<>();
        int given = 0;
        for (Election.Line l : e.lines) {
            int v = l.party() == w ? mine : rest == 0 ? 0 : (int) ((long) left * l.votes() / rest);
            given += v;
            all.add(new Election.Line(l.party(), l.name(), l.color(), v, l.seats()));
        }
        int spare = total - given;
        all.replaceAll(l -> l.party() == w ? new Election.Line(l.party(), l.name(), l.color(), l.votes() + spare, l.seats()) : l);
        all.sort(Comparator.comparingInt((Election.Line l) -> -l.votes()));
        e.lines.clear();
        e.lines.addAll(all);
    }

    private static void finishCampaign(State s) {
        for (Party p : s.parties) p.campaign = p.paid = 0;
        s.acts.clear();
        for (Citizen c : s.citizens.values()) c.vote = c.headVote = -1;
    }

    /** Voľba hlavy štátu: nadpolovičná väčšina, inak druhé kolo ďalší deň medzi dvomi najsilnejšími. */
    static void head(State s, Random r, long day, List<Realm.News> news) {
        List<Runner> field = runners(s);
        int round = 1;
        if (s.secondHead) {
            Election before = s.elections.stream().filter(x -> x.head && x.open).reduce((a, b) -> b).orElse(null);
            if (before != null) {
                List<Integer> two = before.lines.stream().limit(2).map(Election.Line::party).toList();
                List<Runner> left = field.stream().filter(f -> two.contains(f.party)).toList();
                if (left.size() == 2) {
                    field = left;
                    round = 2;
                }
            }
        }
        Election e = round(s, field, true, round, r, day);
        Election.Line first = e.lines.getFirst();
        boolean clear = 2 * first.votes() > e.electorate;
        if (!clear && round == 1 && field.size() > 1) {
            e.open = true;
            s.secondHead = true;
            s.record(day, "second_round");
            return;
        }
        s.secondHead = false;
        if (!s.constitution.elected()) {
            s.electionDay = day + s.constitution.term;
            finishCampaign(s);
        }
        for (Citizen c : s.citizens.values()) c.headVote = -1;
        Runner won = field.stream().filter(f -> f.party == first.party()).findFirst().orElseThrow();
        boolean same = won.name.equals(s.headName);
        if (!same) {
            s.headName = won.name;
            if (won.person.player != null) {
                s.head = won.person.player;
                s.headPerson = null;
            } else {
                s.head = new UUID(0, s.id.getLeastSignificantBits());
                s.headPerson = won.person;
            }
        }
        Party own = s.headPerson == null || s.chancellor == null ? null : s.party(s.chancellor.party);
        if (own != null && s.constitution.parliamentary() && s.chancellor.name.equals(s.headName)) {
            s.chancellor = deputy(s, own);
            s.record(day, "government", s.chancellor.name, own.name);
        }
        s.record(day, same ? "head_stays" : "head", won.name, Integer.toString(e.percent(first)));
        news.add(new Realm.News("state_head", won.name, e.percent(first), true));
    }

    // ------------------------------------------------------------------ vláda

    /** Ochota strany ísť do vlády s druhou, 0 až 100: blízke programy a dobrá nálada pomáhajú. */
    public static int will(State s, Party a, Party b) { return Math.max(0, Math.min(100, 95 - a.distance(b.order, b.market) * 3 / 2 + (s.mood - 50) / 5)); }

    public static boolean majority(State s) { return 2 * s.council.stream().filter(p -> s.coalition.contains(p.party)).count() > s.council.size(); }

    /** Najsilnejšia strana osloví najbližšie strany, kým nemá väčšinu. {@code except} padla pri nedôvere a vládu nezostavuje. */
    static void govern(State s, long day, List<Realm.News> news, int except) {
        s.coalition.clear();
        if (!s.constitution.elected()) return;
        Party lead = s.parties.stream().filter(p -> p.id != except && s.seats(p.id) > 0).max(Comparator.comparingInt((Party p) -> s.seats(p.id)).thenComparingInt(p -> -p.id)).orElse(null);
        if (lead == null) return;
        s.coalition.add(lead.id);
        List<Party> others = s.parties.stream().filter(p -> p != lead && p.id != except && s.seats(p.id) > 0 && p.leader.player == null).sorted(Comparator.comparingInt(p -> -will(s, p, lead))).toList();
        for (Party p : others) {
            if (majority(s) || will(s, p, lead) < 35) break;
            s.coalition.add(p.id);
        }
        if (!s.constitution.parliamentary()) return;
        s.chancellor = deputy(s, lead);
        s.record(day, "government", s.chancellor.name, lead.name);
        news.add(new Realm.News("state_government", s.chancellor.name, 100 * s.council.stream().filter(p -> s.coalition.contains(p.party)).count() / Math.max(1, s.council.size()), true));
    }

    /** Kancelárom je predseda; ak je NPC a už je hlavou štátu, vládu vedie najschopnejší z jeho ľudí v rade. */
    private static Person deputy(State s, Party lead) {
        if (lead.leader.player != null || !lead.leader.name.equals(s.headName)) return lead.leader;
        return s.council.stream().filter(p -> p.party == lead.id && !p.name.equals(s.headName)).max(Comparator.comparingInt(p -> p.skill)).orElse(lead.leader);
    }

    // ------------------------------------------------------------------ verejná mienka

    /** Hospodárstvo mesta za posledný deň: naplnené potreby a zamestnanosť v %. */
    public record Pulse(int fulfilled, int employed) {
    }

    static void mood(State s, @Nullable Pulse pulse) {
        Map<String, Integer> why = new LinkedHashMap<>();
        if (pulse != null) {
            why.put("supply", clamp((pulse.fulfilled - 80) / 2, -25, 10));
            why.put("jobs", clamp((pulse.employed - 80) / 2, -20, 8));
        }
        List<Person> people = Voting.people(s).subList(0, 100);
        long laws = 0, rule = 0;
        int count = 0;
        for (Party p : s.parties) if (s.coalition.contains(p.id)) count += s.seats(p.id);
        for (Person v : people) {
            for (Law l : Law.values()) laws += Math.abs(l.order[s.law(l)] - l.view(v));
            for (Party p : s.parties) if (count > 0 && s.coalition.contains(p.id)) rule += (long) p.distance(v.order, v.market) * s.seats(p.id);
        }
        // Priemerný odstup od zákonov je pri vyvážených zneniach okolo 33 bodov.
        why.put("laws", clamp((int) (33 - laws / (people.size() * Law.values().length)), -20, 12));
        if (count > 0) why.put("government", clamp((int) (22 - rule / ((long) people.size() * count)), -15, 12));
        why.put("power", clamp(6 - 3 * s.constitution.headPowers(), -12, 6));
        int pain = Fiscal.pain(s), joy = Fiscal.joy(s);
        if (pain > 0) why.put("taxes", -pain);
        if (joy > 0) why.put("services", joy);
        if (s.scandal > 0) why.put("scandal", -Math.min(30, s.scandal));
        if (s.abroad != 0) why.put("abroad", s.abroad);
        if (s.distrust > 0) why.put("distrust", -s.distrust);
        if (s.war != 0) why.put("war", s.war);
        if (s.towns != 0) why.put("towns", s.towns);
        int target = clamp(50 + why.values().stream().mapToInt(Integer::intValue).sum(), 0, 100), gap = target - s.mood;
        s.mood += gap == 0 ? 0 : Math.abs(gap) < 6 ? Integer.signum(gap) : gap / 6;
        s.moodWhy = why;
        s.moods.add(s.mood);
        if (s.moods.size() > MOODS) s.moods.removeFirst();
        s.distrust = Math.max(0, s.distrust - 1);
        s.scandal = Math.max(0, s.scandal - 1);
        for (Party p : s.parties) p.smear = Math.max(0, p.smear - 1);
        s.badDays = s.mood < ANGRY ? s.badDays + 1 : 0;
    }

    static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    /** NPC strany v poslednom týždni agitujú samy; ide o prácu dobrovoľníkov, nie o peniaze. */
    static void campaigning(State s, Random r, long day) {
        if (!active(s) || s.electionDay - day > CAMPAIGN || s.law(Law.CAMPAIGN) == 2) return;
        for (Party p : s.parties) if (p.leader.player == null) p.campaign += r.nextInt(Math.max(2, s.electorate / 4));
    }

    /** Najvhodnejší návrh strany: zákon, ktorého terajšie znenie jej najviac prekáža. */
    static @Nullable Motion wish(State s, Party p) {
        Motion best = null;
        int gain = 14;
        for (Law l : Law.values()) {
            for (int o = 0; o < l.order.length; o++) {
                int g = Math.abs(l.order[s.law(l)] - l.view(p)) - Math.abs(l.order[o] - l.view(p));
                if (g > gain) {
                    gain = g;
                    best = new Motion();
                    best.kind = Motion.Kind.LAW;
                    best.law = l;
                    best.option = o;
                }
            }
        }
        return best;
    }

    /** Daň, ktorá je najďalej od predstavy strany, sa posunie o jeden alebo dva kroky. */
    static @Nullable Motion wishTax(State s, Party p) {
        Tax best = null;
        for (Tax t : Tax.values()) if (best == null || Math.abs(t.wanted(p.market) - s.tax(t)) > Math.abs(best.wanted(p.market) - s.tax(best))) best = t;
        int gap = best.wanted(p.market) - s.tax(best);
        if (Math.abs(gap) < Tax.STEP) return null;
        Motion m = new Motion();
        m.kind = Motion.Kind.TAX;
        m.tax = best;
        m.option = clamp(s.tax(best) + Integer.signum(gap) * (Math.abs(gap) >= 2 * Tax.STEP ? 2 : 1) * Tax.STEP, 0, Tax.MAX);
        return m;
    }

    /** Strana presunie časť výdavkov tam, kam ich chce; bez príjmov nemá čo deliť. */
    static @Nullable Motion wishBudget(State s, Party p) {
        if (Fiscal.daily(s) <= 0) return null;
        Map<Spend, Integer> next = new java.util.EnumMap<>(Spend.class);
        int sum = 0;
        for (Spend x : Spend.values()) {
            next.put(x, s.budget(x));
            sum += s.budget(x);
        }
        Comparator<Spend> near = Comparator.comparingInt(x -> x == Spend.ORDER ? Math.abs(p.order - 95) : Math.abs(x.left - (100 - p.market)));
        Spend like = java.util.Arrays.stream(Spend.values()).filter(x -> s.budget(x) < 50).min(near).orElse(null);
        Spend hate = java.util.Arrays.stream(Spend.values()).filter(x -> x != like && s.budget(x) > 0).max(near).orElse(null);
        if (like == null || sum > 80 && hate == null) return null;
        next.merge(like, sum > 80 ? 10 : 20, Integer::sum);
        if (sum > 80) next.merge(hate, -10, Integer::sum);
        Motion m = new Motion();
        m.kind = Motion.Kind.BUDGET;
        m.budget = next;
        return m;
    }
}
