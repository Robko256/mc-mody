package sk.realms.governance.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Všetky štáty na serveri a pravidlá, podľa ktorých sa menia. Bez Minecraftu, aby sa dali testovať samostatne. */
public final class Realm {
    /** Uchádzači o úrady sa menia raz za 7 herných dní; rada podľa volebného obdobia v ústave. */
    public static final int WEEK = 7, CANDIDATES = 3, MOTIONS = 40;
    /** Zmena ústavy potrebuje 60 % hlasov, menovanie nadpolovičnú väčšinu. */
    public static final int AMEND_NEEDS = 60, APPOINT_NEEDS = 51;

    public enum Refusal {
        NONE, NAME, NAME_TAKEN, HAS_STATE, OVERLAP, MONEY, NOT_HEAD, NOT_FOUND, SAME, PENDING, NOT_SOVEREIGN,
        /** Politika (G2). */
        NOT_CITIZEN, TOO_SOON, LAW_FORBIDS, CAP, FULL, UNWILLING, CAMPAIGN_ON, NO_ELECTION, COALITION,
        /** Financie a súd (G3). */
        AMOUNT, BUDGET, BANNED, CHEATS_OFF,
        /** Zákulisie (G4). */
        UNBOUGHT, HONEST, CLEAN,
        /** Svet (G5). */
        LEAGUE, NOT_YET, MARKET,
        /** Krízy, tajná služba, podsvetie a rody (G6). */
        FAILED, PRESTIGE,
        /** Územie, vojsko a vojna (G7). */
        FAR, TAKEN, CORE, MEN, PACT, TRUCE, AT_WAR
    }

    /** Verejná správa pre Economy (nástenka a noviny). {@code friendly} = cenzúra ju pustí. */
    public record News(String type, String who, long amount, boolean friendly) {
    }

    public int schema = 1;
    public long lastDay = -1;
    /** Správy z poslednej dávky; svet ich vyzdvihne a vymaže. */
    public transient Map<State, List<News>> news = new LinkedHashMap<>();
    public List<State> states = new ArrayList<>();
    /** Cudzie krajiny: obchodné mestá z Economy; ďalšie dodá World. */
    public List<Nation> nations = new ArrayList<>(List.of(Nation.port(), Nation.high()));
    public Map<String, Relation> relations = new java.util.HashMap<>();
    public List<Treaty> treaties = new ArrayList<>();
    public List<League> leagues = new ArrayList<>();
    public int nextTreaty = 1, nextLeague = 1, nextWar = 1, nextCorps = 1;
    /** Politická mapa sveta: sektor → komu patrí a kto ho drží. */
    public Map<Long, Sector> land = new java.util.HashMap<>();
    /** Vojsko krajín a vojny; skončená vojna ostane ako záznam. */
    public Map<String, List<Corps>> armies = new java.util.HashMap<>();
    public List<War> wars = new ArrayList<>();
    /** Povrch sektora, ktorý dodá svet; pravidlá z neho čítajú obranu. */
    public transient java.util.function.@Nullable BiFunction<Integer, Integer, Terrain> terrain;

    public @Nullable Nation nation(String key) {
        for (Nation n : nations) if (n.id.equals(key)) return n;
        return null;
    }

    public @Nullable State byId(@Nullable UUID id) {
        for (State s : states) if (s.id.equals(id)) return s;
        return null;
    }

    public @Nullable State ofHead(UUID player) {
        for (State s : states) if (s.isHead(player)) return s;
        return null;
    }

    public @Nullable State at(int x, int z) {
        Sector here = land.get(Sector.key(Sector.of(x), Sector.of(z)));
        if (here != null) return Diplomacy.state(this, here.owner);
        for (State s : states) if (!s.landed && s.contains(x, z)) return s;
        return null;
    }

    private boolean taken(String name, @Nullable State except) {
        return states.stream().anyMatch(s -> s != except && s.name.equalsIgnoreCase(name));
    }

    // ------------------------------------------------------------------ založenie

    /** Dá sa tu štát založiť? Peniaze overí volajúci. */
    public Refusal check(UUID player, String name, int x, int z, int radius) {
        if (Text.clean(name, State.MAX_NAME).length() < 2) return Refusal.NAME;
        if (taken(Text.clean(name, State.MAX_NAME), null)) return Refusal.NAME_TAKEN;
        if (ofHead(player) != null || states.stream().anyMatch(s -> s.founder.equals(player))) return Refusal.HAS_STATE;
        if (states.stream().anyMatch(s -> !s.landed && s.overlaps(x, z, radius)) || Atlas.square(x, z, radius).stream().anyMatch(land::containsKey)) return Refusal.OVERLAP;
        return Refusal.NONE;
    }

    public State found(UUID player, String playerName, String name, Constitution constitution, Flag flag, int x, int y, int z, int radius, int population, long day) {
        return found(UUID.randomUUID(), player, playerName, name, constitution, flag, x, y, z, radius, population, day);
    }

    /** Povahy ľudí v štáte závisia od {@code id}; testy ho zadávajú, aby mali vždy rovnaký výsledok. */
    State found(UUID id, UUID player, String playerName, String name, Constitution constitution, Flag flag, int x, int y, int z, int radius, int population, long day) {
        State s = new State();
        s.id = id;
        s.name = Text.clean(name, State.MAX_NAME);
        s.founder = s.head = player;
        s.founderName = s.headName = playerName;
        s.founded = day;
        s.x = x;
        s.y = y;
        s.z = z;
        s.radius = radius;
        s.flag = flag.clean();
        s.population = population;
        s.constitution = constitution.copy().clean();
        s.constitution.version = 1;
        s.constitution.since = day;
        Random r = new Random(s.id.getMostSignificantBits());
        candidates(s, r, day);
        // Súd je povinný od prvého dňa: prvým sudcom je najpoctivejší z uchádzačov.
        s.judge = s.judges.stream().max(java.util.Comparator.comparingInt(p -> p.honesty)).orElseThrow();
        s.judges.remove(s.judge);
        s.judge.since = day;
        s.laws = Law.defaults(s.constitution.form);
        for (Spend part : Spend.values()) s.budget.put(part, part.start);
        s.electorate = Politics.electorate(s);
        s.electionDay = day + s.constitution.term;
        Citizen first = new Citizen();
        first.name = playerName;
        first.since = day;
        s.citizens.put(player, first);
        Nobles.ensure(s, day);
        s.gangs.addAll(Gang.start());
        s.record(day, "founded", s.name, playerName);
        s.record(day, "judge", s.judge.name);
        renewCouncil(s, r, day);
        news(s).clear();
        states.add(s);
        Atlas.ensure(this);
        return s;
    }

    /** Nový človek s menom, ktoré v zozname ešte nie je; podľa mena sa z neho po vymenovaní vyberá. */
    private static Person fresh(List<Person> pool, Random r, long day) {
        for (int i = 0; ; i++) {
            Person p = Person.random(r, day);
            if (i >= 50 || pool.stream().noneMatch(o -> o.name.equals(p.name))) return Person.cast(p);
        }
    }

    private static void candidates(State s, Random r, long day) {
        s.chancellors = new ArrayList<>();
        s.judges = new ArrayList<>();
        for (int i = 0; i < CANDIDATES; i++) {
            s.chancellors.add(fresh(s.chancellors, r, day));
            s.judges.add(fresh(s.judges, r, day));
        }
        s.candidatesSince = day;
    }

    List<News> news(State s) { return news.computeIfAbsent(s, k -> new ArrayList<>()); }

    private void renewCouncil(State s, Random r, long day) {
        s.council.clear();
        s.coalition.clear();
        s.councilSince = day;
        s.secondCouncil = false;
        Politics.ensureParties(s, r, day);
        if (!s.constitution.council) return;
        if (s.constitution.elected()) {
            Politics.council(s, r, day, news(s));
            return;
        }
        int seats = Seats.forPopulation(s.population);
        for (int i = 0; i < seats; i++) s.council.add(Person.seated(r, s.constitution.seating, day));
    }

    // ------------------------------------------------------------------ hlava štátu

    public Refusal rename(State s, UUID player, String name) {
        if (!s.isHead(player)) return Refusal.NOT_HEAD;
        String t = Text.clean(name, State.MAX_NAME);
        if (t.length() < 2) return Refusal.NAME;
        if (t.equals(s.name)) return Refusal.SAME;
        if (taken(t, s)) return Refusal.NAME_TAKEN;
        s.name = t;
        return Refusal.NONE;
    }

    public Refusal setFlag(State s, UUID player, Flag flag, long day) {
        if (!s.isHead(player)) return Refusal.NOT_HEAD;
        if (flag.clean().code().equals(s.flag.code())) return Refusal.SAME;
        s.flag = flag;
        s.record(day, "flag");
        return Refusal.NONE;
    }

    /** Kto teraz naozaj rozhodne: úrad bez človeka alebo prázdna rada nerozhodujú, zastúpi ich hlava štátu. */
    public static Holder decider(State s, Power p) {
        Holder h = s.constitution.holder(p);
        return Voting.voters(s, h).isEmpty() ? Holder.HEAD : h;
    }

    /** Hráč, ktorý o veci rozhoduje sám: hlava štátu alebo kancelár; {@code null} = rozhodujú NPC alebo hlasovanie. */
    public static @Nullable UUID decidingPlayer(State s, Holder holder) {
        if (holder == Holder.HEAD) return s.headPerson == null ? s.head : null;
        return holder == Holder.GOVERNMENT && s.chancellor != null ? s.chancellor.player : null;
    }

    /** Smie hráč podať návrh? Hlava štátu a kancelár vždy, ostatní podľa zákona o návrhoch. */
    public static Refusal mayPropose(State s, UUID player) {
        if (s.isHead(player) || s.chancellorIs(player)) return Refusal.NONE;
        if (!s.isCitizen(player)) return Refusal.NOT_CITIZEN;
        if (s.citizens.get(player).officeBan > 0) return Refusal.BANNED;
        int law = s.law(Law.PETITION);
        return law == 0 || law == 1 && s.ledBy(player) != null ? Refusal.NONE : Refusal.LAW_FORBIDS;
    }

    /** Návrh zmeny ústavy. Ak navrhovateľ sám rozhoduje, platí hneď; inak sa hlasuje na začiatku ďalšieho dňa. */
    public Refusal amend(State s, UUID player, Constitution draft, long day) {
        Refusal no = mayPropose(s, player);
        if (no != Refusal.NONE) return no;
        Constitution clean = draft.copy().clean();
        if (clean.same(s.constitution)) return Refusal.SAME;
        if (s.open(Motion.Kind.AMEND) != null) return Refusal.PENDING;
        Motion m = new Motion();
        m.kind = Motion.Kind.AMEND;
        m.draft = clean;
        m.needed = AMEND_NEEDS;
        submit(s, m, decider(s, Power.AMEND), player, day);
        return Refusal.NONE;
    }

    public Refusal law(State s, UUID player, Law law, int option, long day) {
        Refusal no = mayPropose(s, player);
        if (no != Refusal.NONE) return no;
        if (option < 0 || option >= law.order.length) return Refusal.NOT_FOUND;
        if (s.law(law) == option) return Refusal.SAME;
        if (s.motions.stream().anyMatch(m -> m.status == Motion.Status.OPEN && m.law == law)) return Refusal.PENDING;
        Motion m = new Motion();
        m.kind = Motion.Kind.LAW;
        m.law = law;
        m.option = option;
        m.needed = APPOINT_NEEDS;
        submit(s, m, decider(s, Power.LAWS), player, day);
        return Refusal.NONE;
    }

    /** Zmena sadzby jednej dane; o každej sa rozhoduje zvlášť. */
    public Refusal tax(State s, UUID player, Tax tax, int rate, long day) {
        Refusal no = mayPropose(s, player);
        if (no != Refusal.NONE) return no;
        if (rate < 0 || rate > Tax.MAX || rate % Tax.STEP != 0) return Refusal.NOT_FOUND;
        if (s.tax(tax) == rate) return Refusal.SAME;
        if (s.motions.stream().anyMatch(m -> m.status == Motion.Status.OPEN && m.tax == tax)) return Refusal.PENDING;
        Motion m = new Motion();
        m.kind = Motion.Kind.TAX;
        m.tax = tax;
        m.option = rate;
        m.needed = APPOINT_NEEDS;
        submit(s, m, decider(s, Power.TAXES), player, day);
        return Refusal.NONE;
    }

    /** Nové rozdelenie výdavkov v % denného príjmu; spolu najviac 100 %. */
    public Refusal budget(State s, UUID player, Map<Spend, Integer> parts, long day) {
        Refusal no = mayPropose(s, player);
        if (no != Refusal.NONE) return no;
        Map<Spend, Integer> clean = new java.util.EnumMap<>(Spend.class);
        int sum = 0;
        for (Spend x : Spend.values()) {
            int v = parts.get(x) == null ? 0 : parts.get(x);
            if (v < 0 || v > 100 || v % Spend.STEP != 0) return Refusal.NOT_FOUND;
            clean.put(x, v);
            sum += v;
        }
        if (sum > 100) return Refusal.BUDGET;
        if (java.util.Arrays.stream(Spend.values()).allMatch(x -> clean.get(x) == s.budget(x))) return Refusal.SAME;
        if (s.open(Motion.Kind.BUDGET) != null) return Refusal.PENDING;
        Motion m = new Motion();
        m.kind = Motion.Kind.BUDGET;
        m.budget = clean;
        m.needed = APPOINT_NEEDS;
        submit(s, m, decider(s, Power.BUDGET), player, day);
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ zahraničie (G5)

    private Refusal abroad(State s, UUID player, Motion m, Power about, long day) {
        Refusal no = mayPropose(s, player);
        if (no != Refusal.NONE) return no;
        if (!m.other.isEmpty() && !Diplomacy.others(this, s).contains(m.other)) return Refusal.NOT_FOUND;
        if (s.motions.stream().anyMatch(o -> o.status == Motion.Status.OPEN && o.kind == m.kind && o.treaty == m.treaty && o.other.equals(m.other))) return Refusal.PENDING;
        if (!m.other.isEmpty()) m.ties = Diplomacy.relation(this, Diplomacy.key(s), m.other).value;
        m.needed = APPOINT_NEEDS;
        submit(s, m, decider(s, about), player, day);
        return Refusal.NONE;
    }

    /** Zmluva: {@code option} 1 = ponúknuť, 0 = vypovedať, 2 = zrušiť hneď. */
    public Refusal treaty(State s, UUID player, String other, Treaty.Kind kind, int option, long day) {
        String me = Diplomacy.key(s);
        Treaty now = Diplomacy.active(this, me, other, kind);
        if (option < 0 || option > 2) return Refusal.NOT_FOUND;
        if (option == 1 && now != null) return Refusal.SAME;
        if (option != 1 && now == null) return Refusal.NOT_FOUND;
        if (option == 0 && now.ends >= 0 || option == 1 && Diplomacy.offered(this, me, other, kind) != null) return Refusal.PENDING;
        Motion m = new Motion();
        m.kind = Motion.Kind.TREATY;
        m.treaty = kind;
        m.other = other;
        m.option = option;
        return abroad(s, player, m, Power.TREATIES, day);
    }

    public Refusal duty(State s, UUID player, String other, int rate, long day) {
        if (nation(other) == null || rate < 0 || rate > Diplomacy.DUTY || rate % Diplomacy.STEP != 0) return Refusal.NOT_FOUND;
        if (s.duty(other) == rate) return Refusal.SAME;
        Motion m = new Motion();
        m.kind = Motion.Kind.DUTY;
        m.other = other;
        m.option = rate;
        return abroad(s, player, m, Power.TAXES, day);
    }

    public Refusal embargo(State s, UUID player, String other, boolean on, long day) {
        if (s.embargo.contains(other) == on) return Refusal.SAME;
        Motion m = new Motion();
        m.kind = Motion.Kind.EMBARGO;
        m.other = other;
        m.option = on ? 1 : 0;
        return abroad(s, player, m, Power.TREATIES, day);
    }

    /** Spolok: založiť, pozvať, odísť alebo zmeniť pravidlá (hodnoty v {@link Motion}). */
    public Refusal league(State s, UUID player, int option, String text, long day) {
        League own = Diplomacy.league(this, Diplomacy.key(s));
        Motion m = new Motion();
        m.kind = Motion.Kind.LEAGUE;
        m.option = option;
        if (option == Motion.FOUND) {
            if (own != null) return Refusal.LEAGUE;
            m.text = Text.clean(text, League.MAX_NAME);
            if (m.text.length() < 2) return Refusal.NAME;
            if (leagues.stream().anyMatch(l -> l.name.equalsIgnoreCase(m.text))) return Refusal.NAME_TAKEN;
        } else {
            if (own == null) return Refusal.NOT_FOUND;
            m.text = own.name;
            if (option == Motion.INVITE) {
                m.other = text;
                if (text.isEmpty() || Diplomacy.league(this, text) != null) return Refusal.LEAGUE;
                if (own.invited.contains(text)) return Refusal.PENDING;
            } else if (option >= Motion.RULES) {
                int level = (option - Motion.RULES) / 100, fee = (option - Motion.RULES) % 100;
                if (level >= League.LEVELS || fee > League.FEE) return Refusal.NOT_FOUND;
                if (level == own.level && (fee == own.fee || level == League.TRADE)) return Refusal.SAME;
            } else if (option != Motion.LEAVE) return Refusal.NOT_FOUND;
        }
        return abroad(s, player, m, Power.TREATIES, day);
    }

    public Refusal gift(State s, UUID player, String other, long amount, Fiscal.Env e) { return Diplomacy.gift(this, s, player, other, amount, e); }

    /** Znárodnenie: čím nižšia náhrada, tým viac sa hnevajú ľudia aj krajiny, ktoré majú rady voľný trh. */
    public void seized(State s, String firm, int percent, long day) {
        int harm = (100 - percent) / 10 + 2;
        s.distrust = Math.min(30, s.distrust + harm);
        for (Nation n : nations) Diplomacy.relation(this, Diplomacy.key(s), n.id).grudge += harm * n.market / 50;
        s.record(day, "seized", firm, Integer.toString(percent));
        news(s).add(new News("state_nationalised", firm, percent, false));
    }

    /** Denná dávka medzi štátmi; beží raz po dávkach jednotlivých štátov. */
    public void worldDay(long day, java.util.function.@Nullable Function<State, Fiscal.Env> envs) {
        Atlas.ensure(this);
        Diplomacy.day(this, day, envs);
        Warfare.day(this, day, envs);
        for (State s : states) Atlas.day(this, s, envs == null ? null : envs.apply(s), new Random(s.id.getLeastSignificantBits() ^ day * 104_729), day);
    }

    /** Štáty, ktoré vznikli pred mapou, dostanú svoje územie hneď po načítaní. */
    public void prepare() { Atlas.ensure(this); }

    // ------------------------------------------------------------------ územie, vojsko a vojna (G7)

    public Refusal claim(State s, UUID player, int x, int z, Fiscal.Env e) { return Atlas.claim(this, s, player, x, z, e); }

    public Refusal province(State s, UUID player, String name, int x, int z, long day) { return Atlas.create(this, s, player, name, x, z, day); }

    public Refusal assign(State s, UUID player, int province, int x, int z) { return Atlas.assign(this, s, player, province, x, z); }

    public Refusal rule(State s, UUID player, int province, Province.Rule rule, long day) { return Atlas.rule(s, player, province, rule, day); }

    public Refusal governor(State s, UUID player, int province, long day) { return Atlas.governor(s, player, province, day); }

    public Refusal recruit(State s, UUID player, Corps.Kind kind, int men, Fiscal.Env e) { return Warfare.recruit(this, s, player, kind, men, e); }

    public Refusal march(State s, UUID player, int corps, int x, int z) { return Warfare.march(this, s, player, corps, x, z); }

    public Refusal disband(State s, UUID player, int corps, long day) { return Warfare.disband(this, s, player, corps, day); }

    /** Vyhlásenie vojny je rozhodnutie o zahraničí, takže prejde tým, kto rozhoduje o zmluvách. */
    public Refusal war(State s, UUID player, String other, War.Aim aim, long day) {
        Refusal no = Warfare.barred(this, Diplomacy.key(s), other, day);
        if (no != Refusal.NONE) return no;
        Motion m = new Motion();
        m.kind = Motion.Kind.WAR;
        m.other = other;
        m.aim = aim;
        return abroad(s, player, m, Power.TREATIES, day);
    }

    public Refusal peace(State s, UUID player, int war, War.Peace terms, Fiscal.Env e) { return Warfare.offer(this, s, player, war, terms, e); }

    public Refusal answerPeace(State s, UUID player, int war, boolean yes, Fiscal.Env e) { return Warfare.answer(this, s, player, war, yes, e); }

    /** Jednorazová výplata z pokladnice; smie ju len hráč, ktorý o rozpočte rozhoduje sám. */
    public Refusal grant(State s, UUID player, Spend to, long amount, Fiscal.Env e) {
        if (!player.equals(decidingPlayer(s, decider(s, Power.BUDGET)))) return Refusal.NOT_HEAD;
        if (amount <= 0 || amount > e.balance(s.account())) return Refusal.AMOUNT;
        long done = Fiscal.give(s, e, Fiscal.today(s, e.day()), to, amount);
        if (done <= 0) return Refusal.NOT_FOUND;
        s.record(e.day(), "grant", Long.toString(done));
        return Refusal.NONE;
    }

    public Refusal sue(State s, UUID player, UUID against, long claim, Fiscal.Env e) { return Court.sue(s, e, player, against, claim); }

    public Refusal answer(State s, UUID player, int suit, boolean admit) { return Court.answer(s, player, suit, admit); }

    // ------------------------------------------------------------------ zákulisie (G4)

    public Refusal lobby(State s, UUID player, int motion, boolean yes, long amount, Fiscal.Env e) { return Graft.lobby(s, e, player, motion, yes, amount); }

    public Refusal bribe(State s, UUID player, int motion, boolean yes, int votes, Fiscal.Env e) { return Graft.bribe(s, e, player, motion, yes, votes); }

    public Refusal bribeJudge(State s, UUID player, int suit, Fiscal.Env e) { return Graft.bribeJudge(s, e, player, suit); }

    public Refusal contract(State s, UUID player, String company, long worth, int markup, Fiscal.Env e) { return Graft.contract(s, e, player, company, worth, markup); }

    public Refusal skim(State s, UUID player, long amount, Fiscal.Env e) { return Graft.skim(s, e, player, amount); }

    public Refusal cover(State s, UUID player, int deal, Fiscal.Env e) { return Graft.cover(s, e, player, deal); }

    public Refusal confess(State s, UUID player, int deal, Fiscal.Env e) { return Graft.confess(s, e, player, deal); }

    public Refusal probe(State s, UUID player, Fiscal.Env e) { return Graft.probe(s, e, player); }

    // ------------------------------------------------------------------ krízy, služba, podsvetie a rody (G6)

    /** Štát splní, čo kríza žiada. Ak o tom hlava štátu nerozhoduje, podá návrh a kríza počká na hlasovanie. */
    public Refusal accept(State s, UUID player, long day) {
        Crisis c = Unrest.open(s);
        if (!Unrest.rules(s, player)) return Refusal.NOT_HEAD;
        if (c == null) return Refusal.NOT_FOUND;
        if (c.motion != 0) return Refusal.PENDING;
        concede(s, c, player, day);
        return Refusal.NONE;
    }

    void concede(State s, Crisis c, @Nullable UUID player, long day) {
        if (c.want == Crisis.Want.POWER) {
            topple(s, c, day, news(s));
            return;
        }
        if (c.want == Crisis.Want.ELECTION) {
            if (Politics.active(s)) s.electionDay = Math.min(s.electionDay, day + WEEK);
            else if (s.chancellor != null) fall(s, day);
            Unrest.finish(s, c, Crisis.Status.SETTLED, day, news(s));
            return;
        }
        Motion m = new Motion();
        m.needed = APPOINT_NEEDS;
        m.by = s.headName;
        Power about = Power.LAWS;
        switch (c.want) {
            case TAX -> {
                m.kind = Motion.Kind.TAX;
                m.tax = c.tax;
                m.option = c.option;
                about = Power.TAXES;
            }
            case BUDGET -> {
                m.kind = Motion.Kind.BUDGET;
                m.budget = welfare(s, c.option);
                about = Power.BUDGET;
            }
            default -> {
                m.kind = Motion.Kind.LAW;
                m.law = c.law;
                m.option = c.option;
            }
        }
        submit(s, m, decider(s, about), player, day);
        if (Unrest.met(s, c)) Unrest.finish(s, c, Crisis.Status.SETTLED, day, news(s));
        else c.motion = m.id;
    }

    /** Rozpočet s vyššími dávkami; ostatné výdavky ustúpia od najväčšieho. */
    private static Map<Spend, Integer> welfare(State s, int want) {
        Map<Spend, Integer> out = new java.util.EnumMap<>(Spend.class);
        for (Spend x : Spend.values()) out.put(x, x == Spend.WELFARE ? want : s.budget(x));
        while (out.values().stream().mapToInt(Integer::intValue).sum() > 100) {
            Spend big = java.util.Arrays.stream(Spend.values()).filter(x -> x != Spend.WELFARE).max(java.util.Comparator.comparingInt(out::get)).orElseThrow();
            out.merge(big, -Spend.STEP, Integer::sum);
        }
        return out;
    }

    /** Kríza vyhrala: nový vládca a ústava. Kde sa vládca zosadiť nedá, padne vláda a ostane nedôvera. */
    void topple(State s, Crisis c, long day, List<News> news) {
        boolean coup = c.kind == Crisis.Kind.COUP;
        c.status = Crisis.Status.WON;
        c.ended = day;
        s.unrest = 35;
        s.mood = Math.max(s.mood, 45);
        s.badDays = 0;
        if (!s.vulnerable()) {
            if (s.chancellor != null) fall(s, day);
            s.distrust = Math.min(30, s.distrust + 12);
            s.record(day, "survived", s.headName);
            news.add(new News("state_calm", s.headName, 0, true));
            return;
        }
        House h = s.house(c.house);
        Person next = null;
        if (c.leaderId.isEmpty() && h != null) next = h.leader;
        if (!c.leaderId.isEmpty()) next = Person.of(UUID.fromString(c.leaderId), c.leader, day);
        if (next == null) next = s.parties.stream().filter(p -> !s.coalition.contains(p.id) && !p.leader.name.equals(s.headName)).max(java.util.Comparator.comparingInt(p -> s.seats(p.id))).map(p -> p.leader)
                .orElseGet(() -> Person.random(new Random(day * 31 + s.id.hashCode()), day));
        String old = s.headName;
        s.headPerson = next.player == null ? next : null;
        if (next.player != null) s.head = next.player;
        s.headName = next.name;
        s.reign = coup && h != null ? h.id : 0;
        s.chancellor = null;
        s.coalition.clear();
        Constitution was = s.constitution, now = Constitution.of(coup ? Form.DICTATORSHIP : Form.PARLIAMENTARY_REPUBLIC);
        now.model = was.model;
        now.regime = was.regime;
        now.wait = was.wait;
        now.age = was.age;
        now.term = was.term;
        now.initiative = was.initiative;
        now.version = was.version + 1;
        now.since = day;
        s.past.add(was);
        s.constitution = now.clean();
        for (Motion m : s.motions) if (m.status == Motion.Status.OPEN) m.status = Motion.Status.WITHDRAWN;
        s.electorate = Politics.electorate(s);
        renewCouncil(s, new Random(s.id.getLeastSignificantBits() + day), day);
        s.electionDay = coup ? day + now.term : day + WEEK;
        s.record(day, coup ? "toppled.coup" : "toppled.revolt", s.headName, old);
        news.add(new News("state_toppled", s.headName, 0, true));
    }

    public Refusal talk(State s, UUID player, long day) { return Unrest.talk(s, player, day, news(s)); }

    public Refusal appease(State s, UUID player, Fiscal.Env e) { return Unrest.pay(s, player, e, news(s)); }

    public Refusal crush(State s, UUID player, long day) { return Unrest.crush(s, player, day, news(s)); }

    public Refusal rally(State s, UUID player, long amount, Fiscal.Env e) { return Unrest.rally(s, player, amount, e); }

    public Refusal launch(State s, UUID player, long day) { return Unrest.launch(s, player, day, news(s)); }

    public Refusal arrest(State s, UUID player, int plot, long day) { return Unrest.arrest(s, player, plot, day); }

    public Refusal agency(State s, UUID player, int percent, Fiscal.Env e) { return Agents.fund(s, player, percent, e); }

    public Refusal mission(State s, UUID player, Agency.Mission m, String target, Fiscal.Env e) { return Agents.send(this, s, player, m, target, e); }

    public Refusal raid(State s, UUID player, int gang, Fiscal.Env e) { return Mob.raid(s, player, gang, e, news(s)); }

    public Refusal patron(State s, UUID player, int gang, Fiscal.Env e) { return Mob.patron(s, player, gang, e); }

    public Refusal title(State s, UUID player, int house, boolean up, long day) { return Nobles.title(s, player, house, up, day); }

    public Refusal foundHouse(State s, UUID player, String name, Fiscal.Env e) { return Nobles.found(s, player, name, e); }

    public Refusal feast(State s, UUID player, long amount, Fiscal.Env e) { return Nobles.feast(s, player, amount, e); }

    public Refusal wed(State s, UUID player, int house, long day) { return Nobles.wed(s, player, house, day); }

    public Refusal handOver(State s, UUID player, long day) { return Nobles.handOver(s, player, day); }

    /** Milosť hlavy štátu: zruší zákazy a dlhy voči štátu, nie dlhy voči iným ľuďom. */
    public Refusal pardon(State s, UUID player, UUID whom, long day) {
        if (!s.isHead(player)) return Refusal.NOT_HEAD;
        Citizen c = s.citizens.get(whom);
        if (c == null) return Refusal.NOT_FOUND;
        boolean any = s.debts.removeIf(d -> d.who.equals(whom.toString()) && d.to.equals(s.account())) | c.officeBan > 0 | c.businessBan > 0;
        if (!any) return Refusal.SAME;
        c.officeBan = c.businessBan = 0;
        s.record(day, "pardon", c.name);
        return Refusal.NONE;
    }

    /** Čo dokáže Political Imperator; peniaze pridáva svet, lebo ich vydáva centrálna banka. */
    public enum Cheat { ON, OFF, GUARD, INSTANT, WINNER, MOOD }

    public Refusal cheat(State s, UUID player, Cheat what, int value, long day) {
        if (!s.founder.equals(player)) return Refusal.NOT_HEAD;
        Imperator i = s.imperator;
        if (what != Cheat.ON && !i.on) return Refusal.CHEATS_OFF;
        switch (what) {
            case ON, OFF -> {
                if (i.on == (what == Cheat.ON)) return Refusal.SAME;
                s.imperator = i = new Imperator();
                i.on = what == Cheat.ON;
            }
            case GUARD -> {
                i.guard = !i.guard;
                if (i.guard && !s.isHead(player)) {
                    s.head = player;
                    s.headPerson = null;
                    s.headName = s.founderName;
                    s.secondHead = false;
                }
            }
            case INSTANT -> i.instant = !i.instant;
            case WINNER -> {
                if (value != 0 && s.party(value) == null) return Refusal.NOT_FOUND;
                i.winner = i.winner == value ? 0 : value;
            }
            case MOOD -> {
                if (value < 0 || value > 100) return Refusal.AMOUNT;
                s.mood = value;
                s.badDays = 0;
            }
        }
        s.record(day, "cheat." + what.name().toLowerCase(java.util.Locale.ROOT));
        return Refusal.NONE;
    }

    /** Menovanie kancelára alebo sudcu z uchádzačov. Kancelára vo volenom parlamente určuje koalícia. */
    public Refusal appoint(State s, UUID player, Motion.Kind office, int candidate, long day) {
        if (!s.isHead(player) && !(office == Motion.Kind.JUDGE && s.chancellorIs(player))) return Refusal.NOT_HEAD;
        if (office == Motion.Kind.CHANCELLOR && s.constitution.parliamentary() && !s.council.isEmpty()) return Refusal.COALITION;
        List<Person> pool = office == Motion.Kind.JUDGE ? s.judges : s.chancellors;
        if (office != Motion.Kind.JUDGE && office != Motion.Kind.CHANCELLOR || candidate < 0 || candidate >= pool.size()) return Refusal.NOT_FOUND;
        if (s.open(office) != null) return Refusal.PENDING;
        submit(s, nomination(office, pool.get(candidate)), appointer(s, office), player, day);
        return Refusal.NONE;
    }

    private static Motion nomination(Motion.Kind office, Person person) {
        Motion m = new Motion();
        m.kind = office;
        m.person = person;
        m.needed = APPOINT_NEEDS;
        return m;
    }

    /** Kancelár nerozhoduje o svojom nástupcovi; toho vyberie rada, alebo hlava štátu. */
    public static Holder appointer(State s, Motion.Kind office) {
        Holder h = decider(s, Power.APPOINT);
        return office == Motion.Kind.CHANCELLOR && h == Holder.GOVERNMENT ? s.council.isEmpty() ? Holder.HEAD : Holder.COUNCIL : h;
    }

    void submit(State s, Motion m, Holder holder, @Nullable UUID player, long day) {
        m.id = s.nextMotion++;
        m.day = day;
        m.holder = holder;
        if (player != null) {
            Citizen c = s.citizens.get(player);
            m.by = s.isHead(player) ? s.headName : c != null ? c.name : m.by;
            m.party = c == null ? 0 : c.party;
        }
        s.motions.add(m);
        if (s.motions.size() > MOTIONS) s.motions.removeFirst();
        boolean instant = s.imperator.on && s.imperator.instant && s.founder.equals(player);
        if (player != null && (instant || player.equals(decidingPlayer(s, holder)))) finish(s, m, Motion.Status.PASSED, day);
        else s.record(day, "motion." + m.kind.name().toLowerCase(java.util.Locale.ROOT), m.person != null ? m.person.name : m.by);
    }

    public Refusal withdraw(State s, UUID player, int motion) {
        Motion m = s.motion(motion);
        if (m == null || m.status != Motion.Status.OPEN) return Refusal.NOT_FOUND;
        Citizen c = s.citizens.get(player);
        if (!s.isHead(player) && (c == null || !c.name.equals(m.by))) return Refusal.NOT_HEAD;
        m.status = Motion.Status.WITHDRAWN;
        return Refusal.NONE;
    }

    /** Suverénny režim: zakladateľ presadí čakajúci alebo práve zamietnutý návrh. V kronike to ostane. */
    public Refusal force(State s, UUID player, int motion, long day) {
        Motion m = s.motion(motion);
        if (!s.founder.equals(player)) return Refusal.NOT_HEAD;
        if (s.constitution.regime != Regime.SOVEREIGN) return Refusal.NOT_SOVEREIGN;
        if (m == null || !s.forceable(m)) return Refusal.NOT_FOUND;
        finish(s, m, Motion.Status.FORCED, day);
        // Ľudia si presadenie proti pravidlám pamätajú.
        s.distrust = Math.min(30, s.distrust + 10);
        return Refusal.NONE;
    }

    private void finish(State s, Motion m, Motion.Status status, long day) {
        m.status = status;
        m.decided = day;
        String how = status == Motion.Status.FORCED ? "forced" : m.holder.name().toLowerCase(java.util.Locale.ROOT);
        if (status == Motion.Status.REJECTED) {
            s.record(day, "rejected", Integer.toString(m.percent()));
            Diplomacy.refused(this, s, m, day);
            return;
        }
        if (m.kind == Motion.Kind.AMEND && m.draft != null) {
            boolean council = s.constitution.council;
            Seating seating = s.constitution.seating;
            s.past.add(s.constitution);
            Constitution next = m.draft.copy();
            next.version = s.constitution.version + 1;
            next.since = day;
            s.constitution = next;
            s.electorate = Politics.electorate(s);
            if (s.electionDay > day + next.term) s.electionDay = day + next.term;
            if (council != next.council || next.council && seating != next.seating) renewCouncil(s, new Random(s.id.getLeastSignificantBits() + day), day);
            s.record(day, "amended." + how, Integer.toString(next.version));
            news(s).add(new News("state_constitution", "", 0, true));
        } else if (m.kind == Motion.Kind.LAW && m.law != null) {
            s.laws.put(m.law, m.option);
            s.record(day, "law." + m.law.name().toLowerCase(java.util.Locale.ROOT) + "." + m.option);
            news(s).add(new News("state_law", "", 100L * m.yes / Math.max(1, m.total), true));
        } else if (m.kind == Motion.Kind.TAX && m.tax != null) {
            boolean up = m.option > s.tax(m.tax);
            s.taxes.put(m.tax, m.option);
            s.record(day, "tax." + m.tax.name().toLowerCase(java.util.Locale.ROOT), Integer.toString(m.option));
            news(s).add(new News(up ? "state_tax_up" : "state_tax_down", m.tax.name().toLowerCase(java.util.Locale.ROOT), m.option, !up));
        } else if (m.kind == Motion.Kind.BUDGET && m.budget != null) {
            s.budget = new java.util.EnumMap<>(Spend.class);
            s.budget.putAll(m.budget);
            s.record(day, "budget", Integer.toString(m.budget.values().stream().mapToInt(Integer::intValue).sum()));
        } else if (m.kind.ordinal() >= Motion.Kind.TREATY.ordinal()) {
            Diplomacy.done(this, s, m, day, news(s));
        } else if (m.kind == Motion.Kind.CONFIDENCE) {
            fall(s, day);
        } else if (m.person != null) {
            boolean judge = m.kind == Motion.Kind.JUDGE;
            (judge ? s.judges : s.chancellors).removeIf(p -> p.name.equals(m.person.name));
            m.person.since = day;
            if (judge) s.judge = m.person;
            else s.chancellor = m.person;
            s.record(day, judge ? "judge" : "chancellor", m.person.name);
        }
    }

    /** Odhad hlasovania bez nálady dňa. */
    public static Voting.Tally estimate(State s, Motion m) {
        return Voting.count(s, m, Voting.voters(s, m.holder), m.holder == Holder.COUNCIL, false);
    }

    /** Vláda padla: podľa zákona predčasné voľby, inak skúsi vládu zostaviť iná strana. */
    private void fall(State s, long day) {
        int fallen = s.coalition.isEmpty() ? 0 : s.coalition.getFirst();
        s.record(day, "fallen", s.chancellor == null ? s.headName : s.chancellor.name);
        news(s).add(new News("state_crisis", s.chancellor == null ? "" : s.chancellor.name, 0, false));
        s.chancellor = null;
        if (s.law(Law.EARLY) < 2) {
            s.coalition.clear();
            s.electionDay = Math.min(s.electionDay, day + WEEK);
        } else Politics.govern(s, day, news(s), fallen);
    }

    // ------------------------------------------------------------------ občania a strany

    /** Občianstvo po dňoch pobytu z ústavy; hlava štátu nečaká. */
    public Refusal citizenship(State s, UUID player, String name, long day) {
        Citizen c = s.citizens.computeIfAbsent(player, k -> new Citizen());
        c.name = name;
        if (c.citizen()) return Refusal.SAME;
        if (c.days < s.constitution.wait && !s.isHead(player)) return Refusal.TOO_SOON;
        c.since = day;
        s.record(day, "citizen", name);
        return Refusal.NONE;
    }

    /** Deň pobytu na území. */
    public void resident(State s, UUID player, String name) {
        Citizen c = s.citizens.computeIfAbsent(player, k -> new Citizen());
        c.name = name;
        if (!c.citizen()) c.days++;
    }

    public Refusal foundParty(State s, UUID player, String name, int color, int order, int market, long day) {
        if (!s.isCitizen(player)) return Refusal.NOT_CITIZEN;
        String t = Text.clean(name, Party.MAX_NAME);
        if (t.length() < 2) return Refusal.NAME;
        if (s.parties.stream().anyMatch(p -> p.name.equalsIgnoreCase(t))) return Refusal.NAME_TAKEN;
        if (s.law(Law.PARTIES) > 0) return Refusal.LAW_FORBIDS;
        if (s.parties.size() >= Party.MAX) return Refusal.FULL;
        leaveParty(s, player, day);
        Party p = new Party();
        p.id = s.nextParty++;
        p.name = t;
        p.color = Math.floorMod(color, Flag.COLORS.length);
        p.order = Politics.clamp(order, 0, 100);
        p.market = Politics.clamp(market, 0, 100);
        p.founded = day;
        Citizen c = s.citizens.get(player);
        c.party = p.id;
        c.vote = -1;
        p.leader = Person.of(player, c.name, day);
        p.leader.party = p.id;
        p.leader.order = p.order;
        p.leader.market = p.market;
        s.parties.add(p);
        s.record(day, "party", p.name, c.name);
        return Refusal.NONE;
    }

    public Refusal joinParty(State s, UUID player, int party, long day) {
        if (!s.isCitizen(player)) return Refusal.NOT_CITIZEN;
        Citizen c = s.citizens.get(player);
        if (s.party(party) == null) return Refusal.NOT_FOUND;
        if (c.party == party) return Refusal.SAME;
        leaveParty(s, player, day);
        c.party = party;
        c.vote = -1;
        return Refusal.NONE;
    }

    /** Odchod zo strany. Po predsedovi stranu vedie jej ďalší hráč, inak NPC. Úrad kancelára mu ostáva do pádu vlády. */
    public Refusal leaveParty(State s, UUID player, long day) {
        Citizen c = s.citizens.get(player);
        Party p = c == null ? null : s.party(c.party);
        if (p == null) return Refusal.NOT_FOUND;
        c.party = 0;
        c.vote = -1;
        if (!player.equals(p.leader.player)) return Refusal.NONE;
        Person old = p.leader;
        Person next = null;
        for (var e : s.citizens.entrySet()) if (e.getValue().party == p.id) next = Person.of(e.getKey(), e.getValue().name, day);
        if (next == null) next = Politics.leader(new Random(s.id.getLeastSignificantBits() ^ day ^ p.id), p, day);
        next.party = p.id;
        p.leader = next;
        for (int i = 0; i < s.council.size(); i++) {
            if (s.council.get(i).party != p.id || !s.council.get(i).name.equals(old.name)) continue;
            s.council.set(i, next);
            break;
        }
        s.record(day, "party_leader", p.name, next.name);
        return Refusal.NONE;
    }

    /** Predseda zmení program; v poslednom týždni pred voľbami už nie. */
    public Refusal program(State s, UUID player, int order, int market, long day) {
        Party p = s.ledBy(player);
        if (p == null) return Refusal.NOT_HEAD;
        if (Politics.active(s) && s.electionDay - day <= Politics.CAMPAIGN) return Refusal.CAMPAIGN_ON;
        int o = Politics.clamp(order, 0, 100), m = Politics.clamp(market, 0, 100);
        if (o == p.order && m == p.market) return Refusal.SAME;
        p.order = p.leader.order = o;
        p.market = p.leader.market = m;
        return Refusal.NONE;
    }

    /** Smie hráč zaplatiť túto sumu na kampaň svojej strany? Peniaze presúva volajúci. */
    public Refusal mayCampaign(State s, UUID player, long amount, long day) {
        Citizen c = s.citizens.get(player);
        Party p = c == null ? null : s.party(c.party);
        if (p == null || amount <= 0) return Refusal.NOT_FOUND;
        if (!Politics.active(s)) return Refusal.NO_ELECTION;
        if (s.law(Law.CAMPAIGN) == 2) return Refusal.LAW_FORBIDS;
        return s.law(Law.CAMPAIGN) == 1 && p.paid + amount > Law.CAP ? Refusal.CAP : Refusal.NONE;
    }

    public void campaign(State s, UUID player, long amount) {
        Party p = s.party(s.citizens.get(player).party);
        p.campaign += amount;
        p.paid += amount;
    }

    public Refusal vote(State s, UUID player, int party, boolean head) {
        if (!s.isCitizen(player)) return Refusal.NOT_CITIZEN;
        boolean ok = head ? s.constitution.choice == Choice.PEOPLE && s.headContested() && Politics.runners(s).stream().anyMatch(r -> r.party() == party)
                : s.constitution.elected() && Politics.ballot(s).stream().anyMatch(p -> p.id == party);
        if (!ok) return Refusal.NO_ELECTION;
        Citizen c = s.citizens.get(player);
        if (head) c.headVote = party;
        else c.vote = party;
        return Refusal.NONE;
    }

    /** Pokyn hráča: predseda strany určí líniu svojim ľuďom v rade, rozhodujúca hlava alebo kancelár rozhodne hneď. */
    public Refusal line(State s, UUID player, int motion, boolean yes, long day) {
        Motion m = s.motion(motion);
        if (m == null || m.status != Motion.Status.OPEN) return Refusal.NOT_FOUND;
        if (player.equals(decidingPlayer(s, m.holder))) {
            m.total = 1;
            m.yes = yes ? 1 : 0;
            finish(s, m, yes ? Motion.Status.PASSED : Motion.Status.REJECTED, day);
            return Refusal.NONE;
        }
        Party p = s.ledBy(player);
        if (p == null || m.holder != Holder.COUNCIL || s.seats(p.id) == 0) return Refusal.NOT_HEAD;
        m.lines.put(p.id, yes);
        return Refusal.NONE;
    }

    /** Návrh na vyslovenie nedôvery vláde. */
    public Refusal confidence(State s, UUID player, long day) {
        Party p = s.ledBy(player);
        if (p == null || s.seats(p.id) == 0) return Refusal.NOT_HEAD;
        return distrust(s, p, day);
    }

    private Refusal distrust(State s, Party by, long day) {
        if (!s.constitution.parliamentary() || s.chancellor == null || s.coalition.isEmpty()) return Refusal.NOT_FOUND;
        if (s.open(Motion.Kind.CONFIDENCE) != null) return Refusal.PENDING;
        Motion m = new Motion();
        m.kind = Motion.Kind.CONFIDENCE;
        m.needed = APPOINT_NEEDS;
        m.by = by.leader.name;
        m.party = by.id;
        m.lines.put(by.id, true);
        submit(s, m, Holder.COUNCIL, null, day);
        return Refusal.NONE;
    }

    /** Kancelár prizve stranu do vlády alebo s ňou skončí. */
    public Refusal coalition(State s, UUID player, int party, long day) {
        Party own = s.ledBy(player), p = s.party(party);
        if (own == null || !s.chancellorIs(player) || s.coalition.isEmpty() || s.coalition.getFirst() != own.id) return Refusal.NOT_HEAD;
        if (p == null || p == own || s.seats(party) == 0) return Refusal.NOT_FOUND;
        if (s.coalition.contains(party)) {
            s.coalition.remove(Integer.valueOf(party));
            s.record(day, "coalition_out", p.name);
            return Refusal.NONE;
        }
        if (Politics.will(s, p, own) < 50) return Refusal.UNWILLING;
        s.coalition.add(party);
        s.record(day, "coalition_in", p.name);
        return Refusal.NONE;
    }

    /** Hlava štátu vypíše predčasné voľby o týždeň. */
    public Refusal call(State s, UUID player, long day) {
        if (!s.isHead(player)) return Refusal.NOT_HEAD;
        if (!Politics.active(s)) return Refusal.NO_ELECTION;
        if (s.law(Law.EARLY) == 2) return Refusal.LAW_FORBIDS;
        if (s.electionDay - day <= WEEK) return Refusal.SAME;
        s.electionDay = day + WEEK;
        s.record(day, "early");
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ deň

    public void newDay(State s, int population, long day) { newDay(s, population, day, null); }

    /** Denná dávka jedného štátu: návrhy, voľby, nálada, podnety NPC a uchádzači. */
    public void newDay(State s, int population, long day, Politics.@Nullable Pulse pulse) { newDay(s, population, day, pulse, null); }

    /** {@code env} = mesto z Economy, ktoré patrí tomuto štátu; bez neho sa dane nevyberajú. */
    public void newDay(State s, int population, long day, Politics.@Nullable Pulse pulse, Fiscal.@Nullable Env env) {
        s.population = population;
        s.populations.add(population);
        if (s.populations.size() > 112) s.populations.removeFirst();
        s.electorate = Politics.electorate(s);
        Random r = new Random(s.id.getMostSignificantBits() ^ day * 7919);
        Politics.ensureParties(s, r, day);
        for (Motion m : List.copyOf(s.motions)) {
            if (m.status != Motion.Status.OPEN || m.day >= day) continue;
            if (decidingPlayer(s, m.holder) != null) {
                // Čaká na hráča; po týždni bez odpovede návrh padá.
                if (day - m.day >= WEEK) finish(s, m, Motion.Status.REJECTED, day);
                continue;
            }
            List<Person> voters = Voting.voters(s, m.holder);
            if (voters.isEmpty()) {
                m.holder = Holder.HEAD;
                continue;
            }
            Voting.Tally t = Voting.count(s, m, voters, m.holder == Holder.COUNCIL, true);
            m.yes = t.yes();
            m.total = t.total();
            m.why = t.why();
            m.whyNot = t.whyNot();
            finish(s, m, 100L * t.yes() >= (long) m.needed * t.total() ? Motion.Status.PASSED : Motion.Status.REJECTED, day);
        }
        elections(s, r, day);
        if (env != null) {
            Fiscal.day(s, env);
            if (env.ledger().hasAccount(s.account())) {
                Court.day(s, env, r);
                if (Graft.settle(s, r, day, news(s))) fall(s, day);
                Graft.day(s, env, r, news(s));
            }
        }
        Politics.mood(s, pulse);
        Nobles.day(s, r, day, news(s));
        Mob.day(s, env, r, day);
        Agents.day(this, s, env, r, day);
        Unrest.day(this, s, env, r, day, news(s));
        initiative(s, r, day);
        if (day - s.candidatesSince >= WEEK) candidates(s, r, day);
    }

    private void elections(State s, Random r, long day) {
        Constitution c = s.constitution;
        if (Politics.active(s) && s.law(Law.EARLY) == 1 && s.badDays >= WEEK && s.electionDay - day > WEEK) {
            s.electionDay = day + WEEK;
            s.record(day, "early");
        }
        Politics.campaigning(s, r, day);
        // Štáty z G1 ešte nemajú deň volieb; rada, ktorá sa nevolí, sa obnovuje po tom istom čase.
        if (s.electionDay == 0) s.electionDay = s.councilSince + c.term;
        boolean due = day >= s.electionDay, council = s.secondCouncil;
        if (s.secondCouncil) Politics.council(s, r, day, news(s));
        else if (due && c.elected()) Politics.council(s, r, day, news(s));
        else if (due && c.council) {
            renewCouncil(s, r, day);
            s.record(day, "council", Integer.toString(s.council.size()));
        }
        if (s.secondHead ? s.headContested() : due && s.headContested()) Politics.head(s, r, day, news(s));
        else s.secondHead = false;
        // Po odloženej remíze sa druhé kolo koná zajtra, riadny termín sa posunie hneď.
        if (due && !council && s.electionDay <= day) s.electionDay = day + c.term;
    }

    /** NPC strany navrhujú zákony raz za týždeň; opozícia pri zlej nálade skúsi zhodiť vládu. NPC hlava štátu obsadí prázdny úrad. */
    private void initiative(State s, Random r, long day) {
        if (s.headPerson != null && s.chancellor == null && !s.constitution.parliamentary() && !s.chancellors.isEmpty() && s.open(Motion.Kind.CHANCELLOR) == null)
            submit(s, nomination(Motion.Kind.CHANCELLOR, s.chancellors.getFirst()), appointer(s, Motion.Kind.CHANCELLOR), null, day);
        if (!s.constitution.initiative || Math.floorMod(day + s.id.hashCode(), WEEK) != 0) return;
        List<Party> seated = s.parties.stream().filter(p -> p.leader.player == null && s.seats(p.id) > 0).toList();
        if (seated.isEmpty()) return;
        List<Party> opposition = seated.stream().filter(p -> !s.coalition.contains(p.id)).toList();
        if (!opposition.isEmpty() && s.mood < 40 && distrust(s, opposition.get(r.nextInt(opposition.size())), day) == Refusal.NONE) return;
        Party p = seated.get(r.nextInt(seated.size()));
        // Striedajú sa zákony, dane a rozpočet.
        Power about = new Power[]{Power.LAWS, Power.TAXES, Power.BUDGET}[(int) Math.floorMod(Math.floorDiv(day, WEEK), 3)];
        Holder h = decider(s, about);
        if (h == Holder.HEAD && s.headPerson == null || s.open(switch (about) { case TAXES -> Motion.Kind.TAX; case BUDGET -> Motion.Kind.BUDGET; default -> Motion.Kind.LAW; }) != null) return;
        Motion m = switch (about) { case TAXES -> Politics.wishTax(s, p); case BUDGET -> Politics.wishBudget(s, p); default -> Politics.wish(s, p); };
        if (m == null) return;
        m.by = p.leader.name;
        m.party = p.id;
        m.needed = APPOINT_NEEDS;
        submit(s, m, h, null, day);
    }
}
