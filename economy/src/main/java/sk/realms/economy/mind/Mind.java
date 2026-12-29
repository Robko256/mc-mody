package sk.realms.economy.mind;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Vnútro jedného človeka: povaha, emócie, spomienky, vzťahy a nadprirodzené puto. Čistý výpočet bez sveta. Emócie slabnú samy
 * podľa dňa, keď sa na ne niekto spýta, takže spiaca myseľ nestojí žiadny výkon.
 */
public final class Mind {
    public static final int FEELINGS = 14, MEMORIES = 12, TIES = 12;
    /** Slabšia emócia ako toto sa už neráta. */
    static final int FAINT = 4;
    /** Drobná spomienka vybledne za rok, silná ostáva. */
    static final int FADE = 56, STRONG = 40;

    public static final class Feeling {
        public Emotion emotion = Emotion.CONTENT;
        /** Sila v deň {@code day}. */
        public double level;
        public long day;
        /** Voči komu (ID človeka alebo hráča, prázdne = všeobecne), jeho meno, a kľúč spomienky, ktorá ju spôsobila. */
        public String about = "", who = "", cause = "";
        /** Vnútená moc: drží sa bez zmeny do dňa {@code until} (−1 = kým ju niekto nezruší), potom slabne ako prirodzená. */
        public boolean imposed;
        public long until = -1;

        public boolean held(long now) { return imposed && (until < 0 || now < until); }

        public double at(long now) {
            if (held(now)) return level;
            long from = imposed ? until : day;
            return level * Math.pow(.5, Math.max(0, now - from) / (double) emotion.half);
        }
    }

    public static final class Memory {
        public int id;
        public long day;
        /** Celý kľúč prekladu a koho sa to týkalo. */
        public String key = "", who = "", about = "";
        public int weight;
        /** Vznikla počas ovládnutia; niekto ju pozmenil. */
        public boolean under, altered;
    }

    /** Vzťah k človeku alebo hráčovi, dôvera a náklonnosť −100 až 100. */
    public static final class Tie {
        public String who = "";
        public int trust, affection;
        public long day;
    }

    /** Nadprirodzené puto: kto človeka ovláda, akú má identitu a koľko vlastnej vôle mu ostala (0 = absolútna poslušnosť). */
    public static final class Grip {
        public String master = "", power = "";
        public long since;
        public int freedom;
        /** Posledný príkaz pána a jeho údaj (význam určuje mod, ktorý ho vykoná); prázdny = žiadny. */
        public String order = "", detail = "";
        public long ordered;
        /** Je v magickej podobe: jeho obyčajné telo vo svete nie je, má ho mod svojho pána. */
        public boolean away;
    }

    public @Nullable Map<Trait, Integer> traits;
    public List<Feeling> feelings = new ArrayList<>();
    public List<Memory> memories = new ArrayList<>();
    public Map<String, Tie> ties = new java.util.LinkedHashMap<>();
    /** Čo o kom počul alebo videl ({@link Rumor}). */
    public List<Rumor> heard = new ArrayList<>();
    public int nextMemory = 1;
    public @Nullable Grip grip;
    /** Hráč → deň posledného rozhovoru. */
    public Map<String, Long> talked = new java.util.HashMap<>();

    // ------------------------------------------------------------------ povaha

    public int trait(UUID id, Trait t) {
        Integer own = traits == null ? null : traits.get(t);
        return own != null ? own : born(id, t);
    }

    /** Vrodená povaha: rovnaká vo všetkých modoch, lebo ju určuje len ID človeka. */
    public static int born(UUID id, Trait t) {
        long seed = id.getMostSignificantBits() * 31 + id.getLeastSignificantBits() + t.ordinal() * 0x9E3779B97F4A7C15L;
        return clamp((int) Math.round(50 + new SplittableRandom(seed).nextGaussian() * 20), 5, 95);
    }

    public void setTrait(Trait t, int percent) {
        if (traits == null) traits = new EnumMap<>(Trait.class);
        traits.put(t, clamp(percent, 0, 100));
    }

    // ------------------------------------------------------------------ emócie

    /** Celková sila emócie v %. Vnútená prebije prirodzenú, aj keď je nulová (potlačený strach). */
    public int level(Emotion e, long day) { return level(e, null, day); }

    /** Sila emócie voči jednému cieľu; {@code null} = voči komukoľvek. */
    public int level(Emotion e, @Nullable String about, long day) {
        double natural = 0, imposed = -1;
        for (Feeling f : feelings) {
            if (f.emotion != e || about != null && !f.about.equals(about)) continue;
            if (f.held(day)) imposed = Math.max(imposed, f.level);
            else natural = Math.max(natural, f.at(day));
        }
        double v = imposed >= 0 ? imposed : natural;
        return v < FAINT ? 0 : clamp((int) Math.round(v), 0, 100);
    }

    /** Sila emócie, ktorú človek cíti sám od seba, bez toho, čo drží cudzia moc. */
    public int natural(Emotion e, long day) {
        double v = 0;
        for (Feeling f : feelings) if (f.emotion == e && !f.held(day)) v = Math.max(v, f.at(day));
        return v < FAINT ? 0 : clamp((int) Math.round(v), 0, 100);
    }

    /** Koľko z emócie je práve držané mocou. */
    public int imposed(Emotion e, @Nullable String about, long day) {
        int max = 0;
        for (Feeling f : feelings) if (f.emotion == e && f.held(day) && (about == null || f.about.equals(about))) max = Math.max(max, (int) f.level);
        return max;
    }

    /** Emócie, ktoré človek práve cíti, najsilnejšia prvá; prirodzené, ktoré prebila vnútená, medzi nimi nie sú. */
    public List<Feeling> felt(long day) {
        List<Feeling> out = new ArrayList<>();
        for (Feeling f : feelings) {
            if (f.at(day) < FAINT || !f.held(day) && feelings.stream().anyMatch(o -> o.emotion == f.emotion && o.held(day))) continue;
            out.add(f);
        }
        out.sort(Comparator.comparingDouble((Feeling f) -> -f.at(day)));
        return out;
    }

    public @Nullable Feeling strongest(long day) {
        List<Feeling> f = felt(day);
        return f.isEmpty() ? null : f.getFirst();
    }

    public void feel(Emotion e, double add, String about, String who, String cause, long day) {
        if (add <= 0) return;
        for (Feeling f : feelings) {
            if (f.emotion != e || f.held(day) || !f.about.equals(about)) continue;
            double now = f.at(day);
            // Rovnaký zážitok dokola už človekom nehne tak ako prvýkrát.
            f.level = Math.min(100, Math.max(now, add) + Math.min(now, add) / 3);
            f.day = day;
            f.imposed = false;
            f.until = -1;
            f.cause = cause;
            f.who = who;
            return;
        }
        Feeling f = new Feeling();
        f.emotion = e;
        f.level = Math.min(100, add);
        f.day = day;
        f.about = about;
        f.who = who;
        f.cause = cause;
        feelings.add(f);
        while (feelings.size() > FEELINGS) {
            Feeling weak = feelings.stream().filter(x -> !x.held(day)).min(Comparator.comparingDouble(x -> x.at(day))).orElse(null);
            if (weak == null) break;
            feelings.remove(weak);
        }
    }

    /** Vnúti emóciu danej sily; nula ju potlačí. {@code until} = deň, keď povolí (−1 = až na zrušenie). */
    public void impose(Emotion e, int level, String about, String who, long until, long day) {
        feelings.removeIf(f -> f.emotion == e && f.imposed && f.about.equals(about));
        Feeling f = new Feeling();
        f.emotion = e;
        f.level = clamp(level, 0, 100);
        f.day = day;
        f.about = about;
        f.who = who;
        f.imposed = true;
        f.until = until;
        feelings.add(f);
    }

    /** Zruší vnútenú emóciu ({@code null} = všetky); prirodzené pod ňou sa vrátia. */
    public boolean release(@Nullable Emotion e) { return feelings.removeIf(f -> f.imposed && (e == null || f.emotion == e)); }

    /** Útecha (omša, spoveď): zlé pocity, ktoré človek cíti sám od seba, zoslabnú o {@code percent}. */
    public void soothe(int percent, long day) {
        for (Feeling f : feelings) if (!f.held(day) && !f.emotion.good) f.level = f.level * (100 - percent) / 100;
    }

    // ------------------------------------------------------------------ zážitky, spomienky, vzťahy

    /** Človeku sa niečo stalo. {@code about} a {@code who} = kto za tým stojí (môže byť prázdne). */
    public void happen(UUID id, Happening h, String about, String who, long day) {
        for (var e : h.feels.entrySet()) feel(e.getKey(), e.getValue() * factor(id, e.getKey()) / 100.0, about, who, h.key(), day);
        // Dobrá správa utíši zlosť a strach, zlá pokazí spokojnosť.
        for (Feeling f : feelings) if (!f.held(day) && f.emotion.good != h.weight > 0 && (f.emotion == Emotion.CONTENT || f.emotion == Emotion.ANGER || f.emotion == Emotion.FEAR || f.emotion == Emotion.FRUSTRATION)) {
            f.level = f.at(day) * (1 - Math.min(80, Math.abs(h.weight)) / 160.0);
            f.day = day;
            f.imposed = false;
            f.until = -1;
        }
        if (!about.isEmpty() && h.trust != 0) bond(about, who, h.trust, h.trust > 0 ? h.trust / 2 : h.trust / 3, day);
        if (Math.abs(h.weight) >= 20) remember(h.key(), who, about, h.weight, day);
        Rumor.Topic t = about.isEmpty() || about.equals(id.toString()) ? null : Rumor.of(h);
        if (t != null) learn(t, about, who, day);
    }

    /** Vie to z prvej ruky a odteraz o tom môže hovoriť. */
    public void learn(Rumor.Topic topic, String about, String who, long day) {
        Rumor x = new Rumor();
        x.topic = topic;
        x.about = about;
        x.who = who;
        x.day = day;
        hear(x);
    }

    void hear(Rumor x) {
        heard.removeIf(y -> y.topic == x.topic && y.about.equals(x.about));
        heard.add(x);
        while (heard.size() > Rumor.KEPT) heard.remove(heard.stream().min(Comparator.comparingDouble(y -> y.stir() + y.day)).orElseThrow());
    }

    /** Ako silno emóciu prežíva táto povaha, v %. */
    private int factor(UUID id, Emotion e) {
        return switch (e) {
            case ANGER, FRUSTRATION -> 50 + trait(id, Trait.TEMPER);
            case FEAR -> 150 - trait(id, Trait.COURAGE);
            case AMBITION, ENVY -> 50 + trait(id, Trait.AMBITION);
            case AFFECTION, SADNESS, CONTENT -> 70 + trait(id, Trait.KINDNESS) * 6 / 10;
            case REVENGE -> 150 - trait(id, Trait.KINDNESS);
            case INJUSTICE, LOYALTY, TRUST -> 60 + trait(id, Trait.HONESTY) * 8 / 10;
        };
    }

    public Memory remember(String key, String who, String about, int weight, long day) {
        for (Memory m : memories) if (m.key.equals(key) && m.about.equals(about) && m.who.equals(who) && day - m.day <= 7) {
            m.day = day;
            return m;
        }
        Memory m = new Memory();
        m.id = nextMemory++;
        m.key = key;
        m.who = who;
        m.about = about;
        m.weight = weight;
        m.day = day;
        m.under = grip != null;
        memories.add(m);
        while (memories.size() > MEMORIES) memories.remove(memories.stream().min(Comparator.comparingDouble(x -> worth(x, day))).orElseThrow());
        return m;
    }

    private static double worth(Memory m, long day) { return Math.abs(m.weight) - Math.min(60, day - m.day) / 2.0; }

    public Tie tie(String about) { return ties.getOrDefault(about, new Tie()); }

    public void bond(String about, String who, int trust, int affection, long day) {
        Tie t = ties.computeIfAbsent(about, k -> new Tie());
        if (!who.isEmpty() || t.who.isEmpty()) t.who = who;
        t.trust = clamp(t.trust + trust, -100, 100);
        t.affection = clamp(t.affection + affection, -100, 100);
        t.day = day;
        while (ties.size() > TIES) {
            String weak = ties.entrySet().stream().filter(e -> !e.getKey().equals(about)).min(Comparator.comparingInt(e -> Math.abs(e.getValue().trust) + Math.abs(e.getValue().affection))).orElseThrow().getKey();
            ties.remove(weak);
        }
    }

    /** Zabudne spomienku {@code memory}; {@code 0} = všetky z obdobia ovládnutia. */
    public boolean forget(int memory) {
        // Čo si nepamätá, o tom už ani nehovorí.
        for (Memory m : memories) if (memory == 0 ? m.under : m.id == memory) heard.removeIf(x -> x.from.isEmpty() && x.about.equals(m.about));
        return memories.removeIf(m -> memory == 0 ? m.under : m.id == memory);
    }

    /** Prepíše spomienku; človek jej ďalej verí. */
    public boolean alter(int memory, String key, String who, String about, int weight) {
        for (Memory m : memories) if (m.id == memory) {
            m.key = key;
            m.who = who;
            m.about = about;
            m.weight = clamp(weight, -100, 100);
            m.altered = true;
            return true;
        }
        return false;
    }

    /** Vyhodí, čo vybledlo; {@code true} = v mysli už nie je nič na uloženie. */
    boolean prune(long day) {
        feelings.removeIf(f -> !f.held(day) && f.at(day) < FAINT);
        memories.removeIf(m -> Math.abs(m.weight) < STRONG && day - m.day > FADE);
        talked.values().removeIf(d -> day - d > FADE);
        heard.removeIf(x -> day - x.day > Rumor.STALE);
        return heard.isEmpty() && feelings.isEmpty() && memories.isEmpty() && ties.isEmpty() && traits == null && grip == null && talked.isEmpty();
    }

    // ------------------------------------------------------------------ následky

    /** Ako emócie menia celkovú pohodu, −25 až 25. Prirodzené len jemne, lebo ich príčiny už mody počítajú samy. */
    public int wellbeing(long day) {
        double natural = 0, forced = 0;
        for (Emotion e : Emotion.values()) {
            double w = switch (e) {
                case CONTENT -> .30;
                case AFFECTION -> .15;
                case TRUST, LOYALTY -> .10;
                case AMBITION -> 0;
                case FEAR, SADNESS, ANGER -> -.25;
                case FRUSTRATION, INJUSTICE -> -.20;
                case REVENGE, ENVY -> -.12;
            };
            if (imposed(e, null, day) > 0) forced += w * level(e, day);
            else natural += w * level(e, day);
        }
        return clamp((int) Math.round(Math.max(-5, Math.min(5, natural / 5)) + forced), -25, 25);
    }

    /** Zmena výkonu v práci v %, −30 až 20: ctižiadosť ženie, strach a smútok brzdia. Prirodzené emócie najviac ±5, vnútené naplno. */
    public int drive(long day) {
        double natural = 0, forced = 0;
        for (Emotion e : Emotion.values()) {
            double w = switch (e) {
                case AMBITION -> .20;
                case LOYALTY -> .08;
                case FEAR, SADNESS -> -.20;
                case ANGER, FRUSTRATION, REVENGE -> -.10;
                default -> 0;
            };
            int held = imposed(e, null, day);
            if (held > 0) forced += w * held;
            else natural += w * Math.max(0, level(e, day) - 50);
        }
        return clamp((int) Math.round(Math.max(-5, Math.min(5, natural)) + forced), -30, 20);
    }

    static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
}
