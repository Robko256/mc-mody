package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

/**
 * Nevestinec ako podnik: ľudia domu, dlžné zmluvy, ceny, večer, tajomstvá a schôdzky v pivnici. Predáva sa vstup, nápoj,
 * tanec, lóža a rozhovor. Všetci v dome sú dospelí, kontroluje to {@link #hire} aj každý večer. Peniaze tu nie sú,
 * večer len povie, kto má komu koľko zaplatiť.
 */
public final class House {
    public static final int SEATS = 24, MAX_SECRETS = 24, STAFF = 14;
    /** Do domu smie len človek, ktorý má osemnásť: zamestnanec aj hosť. Prísnejšie než dospelosť v osade (16). */
    public static final int MIN_AGE = 18;

    public static boolean mayEnter(Citizen c) { return c != null && !c.child() && c.years >= MIN_AGE; }

    /** Miesto človeka v dome. */
    public enum Post {
        DANCER, COMPANION, BARTENDER, MUSICIAN, BOUNCER, MANAGER;

        public String translationKey(boolean female) { return "realms_civilization.post." + name().toLowerCase(Locale.ROOT) + (female ? ".f" : ".m"); }
    }

    /** Ako dom zaobchádza s dlhom človeka. */
    public enum Terms {
        /** Pripočítava izbu a stravu, dlh nikdy neklesne. */ GROW,
        /** Dlh stojí. */ FROZEN,
        /** Dostáva mzdu a polovicou z nej spláca. */ WAGE;

        public String translationKey() { return "realms_civilization.terms." + name().toLowerCase(Locale.ROOT); }
    }

    /** Dlžná zmluva: koľko, prečo vznikla a od kedy ju dom drží. */
    public record Bond(long debt, int story, long since, Terms terms) {
        static final Codec<Bond> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("debt").forGetter(Bond::debt),
                Codec.INT.fieldOf("story").forGetter(Bond::story),
                Codec.LONG.fieldOf("since").forGetter(Bond::since),
                Codec.STRING.xmap(Terms::valueOf, Terms::name).fieldOf("terms").forGetter(Bond::terms)).apply(i, Bond::new));

        public Bond debt(long d) { return new Bond(d, story, since, terms); }
        public Bond terms(Terms t) { return new Bond(debt, story, since, t); }
    }

    /** Koľko rôznych príbehov dlhu existuje (texty {@code realms_civilization.story.N}). */
    public static final int STORIES = 6;

    /** Zamestnanec domu. Zručnosti a trápenie sú 0 až 100. */
    public static final class Worker {
        static final Codec<Worker> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.xmap(Post::valueOf, Post::name).fieldOf("post").forGetter(w -> w.post),
                Codec.INT.fieldOf("dance").forGetter(w -> w.dance),
                Codec.INT.fieldOf("talk").forGetter(w -> w.talk),
                Codec.INT.fieldOf("silence").forGetter(w -> w.silence),
                Codec.INT.fieldOf("loyalty").forGetter(w -> w.loyalty),
                Codec.INT.optionalFieldOf("misery", 0).forGetter(w -> w.misery),
                Bond.CODEC.optionalFieldOf("bond").forGetter(w -> Optional.ofNullable(w.bond))).apply(i, (p, d, t, s, l, m, b) -> {
            Worker w = new Worker(p, d, t, s, l);
            w.misery = m;
            w.bond = b.orElse(null);
            return w;
        }));

        public Post post;
        public int dance, talk, silence, loyalty, misery;
        /** Dlžná zmluva, alebo {@code null}, ak je tu z vlastnej vôle. */
        public Bond bond;

        public Worker(Post post, int dance, int talk, int silence, int loyalty) {
            this.post = post;
            this.dance = dance;
            this.talk = talk;
            this.silence = silence;
            this.loyalty = loyalty;
        }

        /** Drží ho tu dlh a nič za prácu nedostáva. */
        public boolean forced() { return bond != null && bond.terms != Terms.WAGE; }
        /** Čo zo zručnosti naozaj predvedie: strach a trápenie uberajú až polovicu. */
        public int shown(int skill) { return skill * (100 - misery / 2) / 100; }
    }

    /** Ponuka bratov Kolárovcov: človek, ktorého zmluvu predávajú. */
    public record Offer(UUID id, String first, String last, boolean female, int age, int skin, long debt, int story, long until) {
        static final Codec<Offer> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Offer::id),
                Codec.STRING.fieldOf("first").forGetter(Offer::first),
                Codec.STRING.fieldOf("last").forGetter(Offer::last),
                Codec.BOOL.fieldOf("female").forGetter(Offer::female),
                Codec.INT.fieldOf("age").forGetter(Offer::age),
                Codec.INT.fieldOf("skin").forGetter(Offer::skin),
                Codec.LONG.fieldOf("debt").forGetter(Offer::debt),
                Codec.INT.fieldOf("story").forGetter(Offer::story),
                Codec.LONG.fieldOf("until").forGetter(Offer::until)).apply(i, Offer::new));
    }

    /** Ako dopadol večer. Sumy sú v €, {@code hidden} je časť zatajená pred knihou. */
    public record Night(long day, int guests, int drinks, int mood, long entry, long bar, long lodges, long tips, long hidden, int heard) {
        public static final Night NONE = new Night(-1, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        public static final Codec<Night> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("day").forGetter(Night::day),
                Codec.INT.fieldOf("guests").forGetter(Night::guests),
                Codec.INT.fieldOf("drinks").forGetter(Night::drinks),
                Codec.INT.fieldOf("mood").forGetter(Night::mood),
                Codec.LONG.fieldOf("entry").forGetter(Night::entry),
                Codec.LONG.fieldOf("bar").forGetter(Night::bar),
                Codec.LONG.fieldOf("lodges").forGetter(Night::lodges),
                Codec.LONG.fieldOf("tips").forGetter(Night::tips),
                Codec.LONG.fieldOf("hidden").forGetter(Night::hidden),
                Codec.INT.fieldOf("heard").forGetter(Night::heard)).apply(i, Night::new));

        public long takings() { return entry + bar + lodges + tips; }
    }

    public static final Codec<House> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.fieldOf("open").forGetter(h -> h.open),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Worker.CODEC).fieldOf("workers").forGetter(h -> h.workers),
            Codec.INT.fieldOf("price").forGetter(h -> h.price),
            Codec.INT.fieldOf("hide").forGetter(h -> h.hide),
            Codec.INT.fieldOf("fame").forGetter(h -> h.fame),
            Codec.INT.fieldOf("heat").forGetter(h -> h.heat),
            Night.CODEC.listOf().fieldOf("nights").forGetter(h -> h.nights),
            Secret.CODEC.listOf().fieldOf("secrets").forGetter(h -> h.secrets),
            Offer.CODEC.listOf().fieldOf("offers").forGetter(h -> h.offers),
            Meeting.CODEC.optionalFieldOf("meeting").forGetter(h -> Optional.ofNullable(h.meeting)),
            Codec.LONG.optionalFieldOf("shut", -1L).forGetter(h -> h.shut),
            Codec.LONG.optionalFieldOf("last_meeting", -1L).forGetter(h -> h.lastMeeting),
            Codec.LONG.optionalFieldOf("till", 0L).forGetter(h -> h.till),
            Codec.INT.optionalFieldOf("deals", 0).forGetter(h -> h.deals),
            Codec.STRING.listOf().optionalFieldOf("spent", List.of()).forGetter(h -> h.spent),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Debt.CODEC).optionalFieldOf("tabs", Map.of()).forGetter(h -> h.tabs)
    ).apply(i, (open, workers, price, hide, fame, heat, nights, secrets, offers, meeting, shut, last, till, deals, spent, tabs) -> {
        House h = new House();
        h.open = open;
        h.workers.putAll(workers);
        h.price = price;
        h.hide = hide;
        h.fame = fame;
        h.heat = heat;
        h.nights.addAll(nights);
        h.secrets.addAll(secrets);
        h.offers.addAll(offers);
        h.meeting = meeting.orElse(null);
        h.shut = shut;
        h.lastMeeting = last;
        h.till = till;
        h.deals = deals;
        h.spent.addAll(spent);
        h.tabs.putAll(tabs);
        return h;
    }));

    /** Svieti červený lampáš? */
    public boolean open;
    public final Map<UUID, Worker> workers = new LinkedHashMap<>();
    /** Ceny v % bežných cien domu. */
    public int price = 100;
    /** Koľko % tržby sa nezapíše do knihy (druhá kasa). */
    public int hide;
    /** Povesť 0 až 100: koľko hostí príde. */
    public int fame = 25;
    /** Pozornosť stráže 0 až 100. Hráč číslo nevidí, len znaky. */
    public int heat;
    public final List<Night> nights = new ArrayList<>();
    public final List<Secret> secrets = new ArrayList<>();
    public final List<Offer> offers = new ArrayList<>();
    public Meeting meeting;
    /** Do ktorého dňa ho drží zatvorený stráž (−1 = nedrží). */
    public long shut = -1;
    public long lastMeeting = -1;
    /** Koľko sa celkovo zatajilo; stopa nemizne. */
    public long till;
    /** Koľko dohôd a nátlakov má majiteľ na svedomí; niekto pri nich vždy sedel. */
    public int deals;
    /** Fakty, ktoré už dom raz mal a minul: druhýkrát sa z nich tajomstvo nestane. */
    public final List<String> spent = new ArrayList<>();

    /** Kto z osady pije na dlh. */
    public final Map<UUID, Debt> tabs = new LinkedHashMap<>();

    /** Zaplatí za výčapom neskôr; {@code collect} = dom si dlh denne strháva. */
    public record Debt(long sum, long since, boolean collect) {
        static final Codec<Debt> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("sum").forGetter(Debt::sum),
                Codec.LONG.fieldOf("since").forGetter(Debt::since),
                Codec.BOOL.optionalFieldOf("collect", false).forGetter(Debt::collect)).apply(i, Debt::new));
    }

    /** Pripíše hosťovi nápoj na dlh, najviac do {@code limit}. */
    public boolean credit(UUID who, long sum, long limit, long day) {
        Debt d = tabs.get(who);
        long now = d == null ? 0 : d.sum;
        if (now + sum > limit) return false;
        tabs.put(who, new Debt(now + sum, d == null ? day : d.since, d != null && d.collect));
        return true;
    }

    /** Schôdzka v tajnom salóne; vzniká len zo skutočného dôvodu. */
    public record Meeting(UUID id, Kind kind, Secret.Fact fact, long day) {
        public enum Kind {
            /** Úplatok za stavbu. */ BRIBE,
            /** Dražba tajomstva. */ AUCTION,
            /** Dohoda o cene. */ CARTEL,
            /** Druhá kniha domu. */ LEDGER,
            /** Zmluvy bratov Kolárovcov. */ CONTRACTS;

            public String translationKey() { return "realms_civilization.meeting." + name().toLowerCase(Locale.ROOT); }
        }

        static final Codec<Meeting> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Meeting::id),
                Codec.STRING.xmap(Kind::valueOf, Kind::name).fieldOf("kind").forGetter(Meeting::kind),
                Secret.Fact.CODEC.fieldOf("fact").forGetter(Meeting::fact),
                Codec.LONG.fieldOf("day").forGetter(Meeting::day)).apply(i, Meeting::new));
    }

    /**
     * List od niekoho, kto vie niečo na majiteľa osady: do {@code until} zaplatiť, priznať sa, alebo pátrať. {@code from} je
     * účet, na ktorý peniaze pôjdu; prázdny patrí niekomu z mesta.
     */
    public record Letter(UUID id, Secret.Kind about, long demand, long until, boolean traced, String from) {
        public static final Codec<Letter> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Letter::id),
                Codec.STRING.xmap(Secret.Kind::valueOf, Secret.Kind::name).fieldOf("about").forGetter(Letter::about),
                Codec.LONG.fieldOf("demand").forGetter(Letter::demand),
                Codec.LONG.fieldOf("until").forGetter(Letter::until),
                Codec.BOOL.optionalFieldOf("traced", false).forGetter(Letter::traced),
                Codec.STRING.optionalFieldOf("from", "").forGetter(Letter::from)).apply(i, Letter::new));
    }

    // ------------------------------------------------------------------ ľudia

    /** Prijme človeka do domu. Neplnoletého nikdy, nech žiada ktokoľvek. */
    public Worker hire(Citizen c, Post post) {
        if (!mayEnter(c)) return null;
        Worker old = workers.get(c.id());
        if (old != null) {
            old.post = post;
            return old;
        }
        Random r = new Random(c.id().getLeastSignificantBits());
        Worker w = new Worker(post, 20 + r.nextInt(50), 20 + r.nextInt(50), 25 + r.nextInt(50), 40 + r.nextInt(25));
        workers.put(c.id(), w);
        return w;
    }

    public int count(Post p) {
        int n = 0;
        for (Worker w : workers.values()) if (w.post == p) n++;
        return n;
    }

    /** Podiel ľudí, ktorých tu drží dlh bez mzdy, v %. */
    public int forced() {
        int n = 0;
        for (Worker w : workers.values()) if (w.forced()) n++;
        return workers.isEmpty() ? 0 : n * 100 / workers.size();
    }

    private int best(Post p, java.util.function.ToIntFunction<Worker> skill) {
        int sum = 0, n = 0;
        for (Worker w : workers.values()) if (w.post == p) {
            sum += w.shown(skill.applyAsInt(w));
            n++;
        }
        return n == 0 ? 0 : Math.min(100, sum / n + Math.min(3, n - 1) * 8);
    }

    /** Nálada sály 0 až 100: tanec, hudba, obsluha a strach, ktorý hostia cítia. */
    public int mood() {
        int dance = best(Post.DANCER, w -> w.dance), music = best(Post.MUSICIAN, w -> 60), bar = count(Post.BARTENDER) > 0 ? 100 : 30, talk = best(Post.COMPANION, w -> w.talk);
        int base = (dance * 45 + music * 20 + bar * 15 + talk * 20) / 100;
        return Math.clamp(base + 15 - forced() * 22 / 100, 0, 100);
    }

    // ------------------------------------------------------------------ večer

    /** Hosť: meno, koľko môže minúť a či pochádza z osady ({@code resident} je jeho záznam) alebo z mesta. */
    public record Guest(String name, long money, UUID resident) {
    }

    /** Účet jedného hosťa. */
    public record Tab(Guest guest, long pays, int drinks) {
    }

    public record Evening(Night night, List<Tab> tabs) {
    }

    /** Koľko hostí by dnes prišlo podľa povesti a ceny. */
    public int crowd() { return Math.clamp((long) (fame * 100 / Math.max(60, price)) * SEATS / 80, 0, SEATS); }

    /**
     * Jeden večer. {@code guests} sú záujemcovia v poradí, {@code stock} nápoje v sklade a {@code wage} denná mzda mesta,
     * od ktorej sa odvodzujú ceny. Povesť sa po večeri posunie k nálade sály.
     */
    public Evening evening(List<Guest> guests, int stock, long wage, long day, Random r) {
        int mood = mood(), served = 0;
        long entry = Math.max(1, wage * 12 * price / 10_000), drink = Math.max(1, wage * 9 * price / 10_000), lodge = Math.max(1, wage * 45 * price / 10_000), tip = Math.max(1, wage * 8 / 100);
        long sumEntry = 0, sumBar = 0, sumLodge = 0, sumTips = 0;
        List<Tab> tabs = new ArrayList<>();
        int limit = Math.max(1, count(Post.BARTENDER)) * 40;
        for (Guest g : guests) {
            if (tabs.size() >= crowd()) break;
            if (g.money < entry) continue;
            long left = g.money - entry;
            sumEntry += entry;
            int drinks = 0, want = 1 + r.nextInt(3) + mood / 40;
            while (drinks < want && left >= drink && served < stock && served < limit) {
                left -= drink;
                sumBar += drink;
                drinks++;
                served++;
            }
            if (count(Post.COMPANION) > 0 && left >= lodge && r.nextInt(100) < 8 + mood / 6) {
                left -= lodge;
                sumLodge += lodge;
            }
            if (count(Post.DANCER) > 0 && left >= tip && r.nextInt(100) < mood) {
                left -= tip;
                sumTips += tip;
            }
            tabs.add(new Tab(g, g.money - left, drinks));
        }
        long all = sumEntry + sumBar + sumLodge + sumTips, hidden = all * hide / 100;
        till += hidden;
        // Dobrý dom si meno buduje pomaly, zlý ho stráca rovnako.
        fame = Math.clamp(fame + Math.clamp((mood - fame) / 6, -4, 3), 0, 100);
        Night n = new Night(day, tabs.size(), served, mood, sumEntry, sumBar, sumLodge, sumTips, hidden, 0);
        nights.addFirst(n);
        while (nights.size() > 14) nights.removeLast();
        return new Evening(n, tabs);
    }

    /** Čo dom denne stojí človek: mzda, alebo len izba a strava, keď ho drží dlh. {@code wage} je denná mzda mesta. */
    public static long cost(Worker w, long wage) { return Math.max(1, wage * (w.forced() ? 15 : 35) / 100); }
    public static long houseWage(long wage) { return Math.max(1, wage * 35 / 100); }

    // ------------------------------------------------------------------ deň ľudí domu

    /** Čo sa ráno stalo s človekom domu. */
    public enum Fate { FREED, FLED, SPOKE }

    /**
     * Deň v dome: dlh rastie, stojí alebo sa spláca, trápenie sa mení a zúfalí utekajú. Kto utečie alebo prehovorí, je
     * svedok a pritiahne stráž. {@code wage} je plná denná mzda v dome. Vráti, komu sa čo stalo.
     */
    public Map<UUID, Fate> day(long wage, Random r) {
        Map<UUID, Fate> out = new LinkedHashMap<>();
        boolean bouncer = count(Post.BOUNCER) > 0;
        for (var e : List.copyOf(workers.entrySet())) {
            Worker w = e.getValue();
            // Prax zlepšuje, no nešťastný človek sa neučí.
            if (w.misery < 50 && r.nextInt(4) == 0) {
                if (w.post == Post.DANCER) w.dance = Math.min(100, w.dance + 1);
                if (w.post == Post.COMPANION) w.talk = Math.min(100, w.talk + 1);
            }
            if (w.bond == null) {
                w.misery = Math.max(0, w.misery - 3);
                w.loyalty = Math.min(100, w.loyalty + (r.nextInt(3) == 0 ? 1 : 0));
                continue;
            }
            switch (w.bond.terms) {
                case GROW -> {
                    w.bond = w.bond.debt(w.bond.debt + Math.max(1, wage * 5 / 100));
                    w.misery = Math.min(100, w.misery + 3);
                }
                case FROZEN -> w.misery = Math.min(70, w.misery + 1);
                case WAGE -> {
                    w.bond = w.bond.debt(Math.max(0, w.bond.debt - Math.max(1, wage / 2)));
                    w.misery = Math.max(0, w.misery - 2);
                    if (w.bond.debt == 0) {
                        w.bond = null;
                        w.loyalty = Math.min(100, w.loyalty + 25);
                        out.put(e.getKey(), Fate.FREED);
                    }
                }
            }
            if (w.bond == null || !w.forced()) continue;
            w.loyalty = Math.max(0, w.loyalty - 1);
            if (w.misery > 60 && r.nextInt(1000) < (w.misery - 50) * (bouncer ? 1 : 3)) {
                out.put(e.getKey(), Fate.FLED);
                workers.remove(e.getKey());
                heat = Math.min(100, heat + 18);
            } else if (w.misery > 50 && r.nextInt(1000) < w.misery / 5) {
                out.put(e.getKey(), Fate.SPOKE);
                heat = Math.min(100, heat + 10);
            }
        }
        if (forced() > 0) heat = Math.min(100, heat + 1);
        else if (hide == 0) heat = Math.max(0, heat - 1);
        secrets.removeIf(s -> s.stage == Secret.Stage.RUMOUR && nights.size() > 0 && nights.getFirst().day - s.day > Secret.LIFE);
        return out;
    }

    /** Spáli zmluvu: človek je voľný a môže zostať. */
    public boolean free(UUID who) {
        Worker w = workers.get(who);
        if (w == null || w.bond == null) return false;
        w.bond = null;
        w.misery = Math.max(0, w.misery - 30);
        w.loyalty = Math.min(100, w.loyalty + 45);
        return true;
    }

    // ------------------------------------------------------------------ reči

    /**
     * Čo dom za večer začul. {@code facts} sú skutočnosti, ktoré dnes v hre platia a pozná ich niekto z hostí. Prvýkrát je
     * to klebeta, z iných úst overená vec; dôkaz vznikne len v pivnici. Vráti nové alebo posilnené tajomstvá.
     */
    public List<Secret> listen(List<Secret.Fact> facts, List<Tab> tabs, long day, Random r) {
        List<Secret> out = new ArrayList<>();
        int talk = best(Post.COMPANION, w -> w.talk);
        if (talk == 0 || facts.isEmpty()) return out;
        for (Tab t : tabs) {
            // Kto vypil viac, hovorí viac.
            if (t.drinks < 2 || r.nextInt(100) >= talk * t.drinks / 14) continue;
            Secret.Fact f = facts.get(r.nextInt(facts.size()));
            if (spent.contains(f.key())) continue;
            Secret s = secret(f.key());
            if (s == null) {
                if (secrets.size() >= MAX_SECRETS) continue;
                s = new Secret(new UUID(r.nextLong(), r.nextLong()), f, Secret.Stage.RUMOUR, t.guest.name, day, 1, 0);
                secrets.add(s);
                out.add(s);
            } else if (s.stage == Secret.Stage.RUMOUR && !s.source.equals(t.guest.name)) {
                s.stage = Secret.Stage.CHECKED;
                s.source = t.guest.name;
                out.add(s);
            }
            if (out.size() >= 2) break;
        }
        if (!out.isEmpty() && !nights.isEmpty()) {
            Night n = nights.removeFirst();
            nights.addFirst(new Night(n.day, n.guests, n.drinks, n.mood, n.entry, n.bar, n.lodges, n.tips, n.hidden, out.size()));
        }
        return out;
    }

    public Secret secret(String key) {
        for (Secret s : secrets) if (s.fact.key().equals(key)) return s;
        return null;
    }

    public Secret secret(UUID id) {
        for (Secret s : secrets) if (s.id.equals(id)) return s;
        return null;
    }

    /** Tajomstvo je preč (predané viackrát, priznané, spálené) a z toho istého faktu už nevznikne. */
    public void drop(Secret s) {
        secrets.remove(s);
        spent.add(s.fact.key());
        while (spent.size() > 200) spent.removeFirst();
    }

    // ------------------------------------------------------------------ nátlak

    /** Ako obeť odpovie na žiadosť. */
    public enum Answer {
        PAYS, HAGGLES, CONFESSES, REPORTS, STRIKES_BACK;

        public String translationKey() { return "realms_civilization.answer." + name().toLowerCase(Locale.ROOT); }
        public boolean money() { return this == PAYS || this == HAGGLES; }
    }

    /**
     * Žiadosť o peniaze. S každou ďalšou žiadosťou a s výškou sumy šanca na odpor rastie, klebeta takmer nikoho nevydesí.
     * Povaha obete je stála. {@code have} je, koľko naozaj má.
     */
    public Answer press(Secret s, long demand, long have, long wage, Random r) {
        long full = Math.max(1, Secret.full(s.fact, wage));
        int nature = Math.floorMod(s.fact.account().hashCode() * 31, 100);
        int resist = (s.stage == Secret.Stage.PROOF ? 10 : s.stage == Secret.Stage.CHECKED ? 32 : 85) + s.demands * 24 + (int) Math.min(60, demand * 25 / full);
        s.demands++;
        heat = Math.min(100, heat + 3 + s.demands * 2);
        if (r.nextInt(100) >= resist) return demand > have || demand > full ? Answer.HAGGLES : Answer.PAYS;
        return nature < 40 ? Answer.CONFESSES : nature < 75 ? Answer.REPORTS : Answer.STRIKES_BACK;
    }

    // ------------------------------------------------------------------ sála (neukladá sa)

    /** Miesto človeka dnes večer: kde stojí či sedí, kam sa pozerá a čo robí. */
    public record Spot(net.minecraft.core.BlockPos at, net.minecraft.core.BlockPos face, Act act, boolean seat) {
    }

    /** Kto je dnes v sále. */
    /** Obyvatelia osady, ktorí sú dnes medzi hosťami. */
    public final List<UUID> present = new ArrayList<>();
    public final java.util.Map<UUID, Spot> floor = new java.util.HashMap<>();
}
