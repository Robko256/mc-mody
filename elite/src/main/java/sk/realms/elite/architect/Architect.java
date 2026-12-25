package sk.realms.elite.architect;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Happening;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Trait;

/** Architekt mysle ako dátový záznam: kto ním je, mysle, ktoré pozná, a čo v nich zmenil. Čistá logika bez Minecraftu. */
public final class Architect {
    /** Koľko myslí pozná naraz a koľko dní vydrží falošná spomienka alebo zámok. */
    public static final int MINDS = 8, HOLD = 7;
    /** Od akého odporu sa človek nepodvolí. */
    public static final int FIRM = 70;
    /** Koľko dní čaká sen celého mesta a koľko ľudí ho naraz sníva. */
    public static final int CITY_DAYS = 7, CITY = 60;
    /** Čo sa dá človeku vložiť ako spomienka: vždy na niekoho, a len bežné veci. */
    public static final Happening[] FALSE = {Happening.FRIEND, Happening.QUARREL, Happening.OATH_KEPT, Happening.OATH_BROKEN};

    public enum Refusal { NONE, ALREADY, TAKEN, EMPTY, NOT_YOURS, COOLDOWN, NO_TARGET, NO_MIND, PLAYER, FOUNDER, FIRM, OWNED, FAR, TODAY, FULL, SAME, UNKNOWN }

    /** Moci v poradí kolesa; čakanie a trvanie v sekundách, dosah v blokoch (docs/magic/elite/architect-1.md). */
    public enum Power {
        HEAD(60, 0, 8), ORDER(90, 20, 16), STRIKE(45, 4, 8), SLEEP(300, 30, 12), SHIELD(120, 60, 10), DREAM(20, 0, 12);

        public final int wait, lasts, reach;

        Power(int wait, int lasts, int reach) {
            this.wait = wait;
            this.lasts = lasts;
            this.reach = reach;
        }

        public String key() { return name().toLowerCase(Locale.ROOT); }

        public static Power of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    public enum Command {
        STOP, CALM, LEAVE;

        public String key() { return name().toLowerCase(Locale.ROOT); }

        public static Command of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    /** Zásah do jednej mysle, ktorý sám pominie. */
    public static final class Trace {
        public String who = "";
        public long until;
        /** Falošná spomienka: jej číslo a o koľko posunula dôveru a náklonnosť k {@code about}. */
        public int memory, trust, affection;
        public String about = "", name = "";
        /** Zamknutá spomienka, ktorú si človek nevie vybaviť. */
        public Mind.@Nullable Memory locked;
    }

    private String holder = "";
    public Power selected = Power.HEAD;
    public Command command = Command.STOP;
    /** ID ľudí, ktorých myseľ pozná; najnovšia prvá. */
    public List<String> minds = new ArrayList<>();
    public String chosen = "";
    public List<Trace> traces = new ArrayList<>();
    /** Človek → číslo sna, ktorý sa mu bude snívať, a deň, keď mu ho vložil. */
    public Map<String, Integer> dreams = new HashMap<>();
    public Map<String, Long> laid = new HashMap<>();
    /** „čo/kto“ → deň; veci, ktoré smie s človekom raz za deň. */
    public Map<String, Long> today = new HashMap<>();
    public int draft = 0;
    public long day = -1, city = -1;
    /** Ktoré moci už použil (bity), koľko myslí navštívil a koľko snov postavil. */
    public int used;
    public long visited, built;
    public boolean changed;

    public Architect sane() {
        if (holder == null) holder = "";
        if (selected == null) selected = Power.HEAD;
        if (command == null) command = Command.STOP;
        if (minds == null) minds = new ArrayList<>();
        if (chosen == null) chosen = "";
        if (traces == null) traces = new ArrayList<>();
        if (dreams == null) dreams = new HashMap<>();
        if (laid == null) laid = new HashMap<>();
        if (today == null) today = new HashMap<>();
        return this;
    }

    public @Nullable UUID id() { return holder.isEmpty() ? null : UUID.fromString(holder); }

    public boolean is(UUID who) { return who.toString().equals(holder); }

    public Refusal appoint(UUID who) {
        if (is(who)) return Refusal.ALREADY;
        if (!holder.isEmpty()) return Refusal.TAKEN;
        holder = who.toString();
        return Refusal.NONE;
    }

    public Refusal dismiss() {
        if (holder.isEmpty()) return Refusal.EMPTY;
        holder = "";
        return Refusal.NONE;
    }

    /** Vstúpi do mysle; najdlhšie nenavštívenú pustí z hlavy. */
    public void enter(String who) {
        if (!minds.remove(who)) visited++;
        minds.addFirst(who);
        while (minds.size() > MINDS) minds.removeLast();
        chosen = who;
    }

    public void gone(String who) {
        minds.remove(who);
        if (chosen.equals(who)) chosen = minds.isEmpty() ? "" : minds.getFirst();
        traces.removeIf(t -> t.who.equals(who));
        dreams.remove(who);
        laid.remove(who);
    }

    /** Smie to s týmto človekom dnes ešte raz? Ak áno, zapíše to. */
    public boolean once(String what, String who, long day) {
        if (today.getOrDefault(what + "/" + who, -1L) >= day) return false;
        today.put(what + "/" + who, day);
        return true;
    }

    // ------------------------------------------------------------------ odpor

    /** Ako veľmi sa myseľ bráni v %. Žiadna náhoda: povaha, nálada, únava a či je pri ňom niekto blízky. */
    public static int resistance(UUID id, Mind m, long day, boolean night, boolean friend) {
        int r = 40 + (m.trait(id, Trait.STUBBORN) - 50) / 2 + (m.trait(id, Trait.COURAGE) - 50) / 4 + (m.trait(id, Trait.WIT) - 50) / 5
                + m.level(Emotion.CONTENT, day) / 5 - m.level(Emotion.FEAR, day) / 3 - m.level(Emotion.SADNESS, day) / 5 + (night ? -15 : 0) + (friend ? 12 : 0);
        return Math.clamp(r, 5, 95);
    }

    /** Koľko tikov účinok vydrží: slabá myseľ celý čas, tvrdšia kratšie, od {@link #FIRM} vôbec. */
    public static int holds(int seconds, int resistance) { return resistance >= FIRM ? 0 : seconds * 20 * Math.min(100, 130 - resistance) / 100; }

    // ------------------------------------------------------------------ zásahy do mysle

    /** Zosilní alebo stíši to, čo človek sám cíti. Novú emóciu nevloží a vnútenú (tú drží Zakladateľ) nezmení. */
    public static boolean tune(Mind m, Emotion e, boolean up, long day) {
        boolean any = false;
        for (Mind.Feeling f : m.feelings) if (f.emotion == e && !f.held(day) && f.at(day) >= 4) {
            double now = f.at(day);
            f.level = up ? Math.max(now, Math.min(85, now * 1.5 + 5)) : now * .5;
            f.day = day;
            f.imposed = false;
            f.until = -1;
            any = true;
        }
        return any;
    }

    public @Nullable Trace trace(String who, boolean locked) {
        for (Trace t : traces) if (t.who.equals(who) && t.locked != null == locked) return t;
        return null;
    }

    /** Zamkne spomienku: človek si ju nevybaví a emócia, ktorú držala, zoslabne. */
    public Refusal lock(String who, Mind m, int memory, long day) {
        if (trace(who, true) != null) return Refusal.FULL;
        for (Mind.Memory x : m.memories) if (x.id == memory) {
            if (x.altered) return Refusal.SAME;
            Trace t = new Trace();
            t.who = who;
            t.until = day + HOLD;
            t.locked = x;
            traces.add(t);
            m.memories.remove(x);
            for (Mind.Feeling f : m.feelings) if (!f.held(day) && f.cause.equals(x.key)) {
                f.level = f.at(day) * .4;
                f.day = day;
                f.imposed = false;
                f.until = -1;
            }
            return Refusal.NONE;
        }
        return Refusal.UNKNOWN;
    }

    /** Vloží falošnú spomienku na niekoho; dôvera sa podľa nej posunie, kým nevybledne. */
    public Refusal plant(String who, Mind m, Happening h, String about, String name, long day) {
        if (trace(who, false) != null) return Refusal.FULL;
        if (about.equals(who)) return Refusal.SAME;
        Mind.Tie before = m.tie(about);
        int trust = before.trust, affection = before.affection;
        m.bond(about, name, h.trust * 2, h.trust, day);
        Mind.Memory x = new Mind.Memory();
        x.id = m.nextMemory++;
        x.key = h.key();
        x.who = name;
        x.about = about;
        x.weight = h.weight;
        x.day = day - 3;
        x.altered = true;
        m.memories.add(x);
        Trace t = new Trace();
        t.who = who;
        t.until = day + HOLD;
        t.memory = x.id;
        t.about = about;
        t.name = name;
        t.trust = m.tie(about).trust - trust;
        t.affection = m.tie(about).affection - affection;
        traces.add(t);
        return Refusal.NONE;
    }

    /** Vráti myseľ do stavu pred zásahom. */
    public void undo(Trace t, Mind m, long day) {
        traces.remove(t);
        if (t.locked != null) {
            m.memories.add(t.locked);
            return;
        }
        m.forget(t.memory);
        if (m.ties.containsKey(t.about)) m.bond(t.about, t.name, -t.trust, -t.affection, day);
    }

    /** Ráno po sne: emócia a drobná spomienka. */
    public static void wake(Mind m, Dream d, String good, String bad, long day) {
        int force = d.force(m, day);
        String key = d.nightmare() ? bad : good;
        m.feel(d.leaves(), force, "", "", key, day);
        m.remember(key, "", "", d.nightmare() ? -22 : 22, day);
    }
}
