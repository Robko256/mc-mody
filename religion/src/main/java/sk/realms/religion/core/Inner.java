package sk.realms.religion.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.religion.core.Cult.Member;
import sk.realms.religion.core.Cult.Power;
import sk.realms.religion.core.Cult.Rank;
import sk.realms.religion.core.Cult.Refusal;

/**
 * Vnútorný poriadok kultu zakladateľa (docs/religion/07): kukly a symbionti, vysviacky, päť stupňov človeka, súd nad zradcom, nočná
 * nálada mesta a proroctvo. Len pravidlá, bez sveta; nič nie je náhoda. Kulty ostatných bohov ho nemajú.
 */
public final class Inner {
    /** Koľko kukiel naraz unesie krypta, koľko nocí dozrievajú a koľko dní nový symbiont zrastá s človekom. */
    public static final int COCOONS = 4, NIGHTS = 7, FUSE = 3;
    /** Koľko nocí trvá súd, za koľko nocí farár vylieči človeka a za koľko, keď zákon drží kardinál. */
    public static final int TRIAL = 3, HEAL = 3, SILENCE = 7;
    /** Päť stupňov: Rana, Prijatie, Tajomstvo, Odlúčenie, Nové meno. Od tretieho človek vie priveľa a odchod je zrada. */
    public static final int DEEPEST = 5, SECRET = 3;
    /** Váha toho, koho boh sám stvoril alebo vysvätil. */
    private static final int MADE = 10;
    public static final int PROPHECY = 7, SILENT = 14, FAITH = 10;
    /** Pocity, ktorými môže nočný obrad naladiť mesto. */
    public static final List<Emotion> MOODS = List.of(Emotion.FEAR, Emotion.ANGER, Emotion.ENVY, Emotion.CONTENT);

    /** Mŕtvy v kukle. {@code lives} = v koľkých ľuďoch už symbiont bol; {@code kin} = kto za mŕtvym smúti. */
    public static final class Cocoon extends Cult.Human {
        public long since;
        public int lives;
        public List<String> kin = new ArrayList<>();

        public boolean ripe(long day) { return day - since >= NIGHTS; }

        public int nights(long day) { return (int) Math.max(0, since + NIGHTS - day); }
    }

    /** Zradca pred súdom: každú noc jedno meno, tretiu noc rozsudok. */
    public static final class Trial extends Cult.Human {
        public long since;
        public int nights;
    }

    /** Čo má pápež predpovedať: niekto zomrie, cirkev sa zahanbí, jej veriaci príde k nám. */
    public enum Omen {
        DEATH, SHAME, FAITH;

        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

        public static Omen of(int i) { return values()[Math.floorMod(i, values().length)]; }
    }

    /** Čo sa stalo od rána a má sa prejaviť vo svete. */
    public static final class Night {
        /** Kto odišiel k cirkvi, koho zachránil exorcista a kto súd neprežil. */
        public List<Cult.Human> healed = new ArrayList<>(), saved = new ArrayList<>(), dead = new ArrayList<>();
        /** Koľko mien zradca povedal. */
        public int names;
        /** Kult je silnejší než cirkev a jeden jej veriaci stráca vieru. */
        public boolean broken, week;
    }

    public List<Cocoon> cocoons = new ArrayList<>();
    public @Nullable Trial trial;
    public @Nullable Omen omen;
    public long omenDay = -100, weekly = -100, moodDay = -100;
    public @Nullable Emotion mood;
    /** Povesť cirkvi vo chvíli proroctva. */
    public int repute;
    /** Čo kult dnes vie o cirkvi: má v meste farára, exorcistu a akú má váhu. */
    public boolean parson, exorcist;
    public int church;
    /** Koľko symbiontov si odniesli zakuklení. */
    public int hatched;

    Inner sane() {
        if (cocoons == null) cocoons = new ArrayList<>();
        cocoons.forEach(x -> { if (x.kin == null) x.kin = new ArrayList<>(); });
        return this;
    }

    // ------------------------------------------------------------------ hodnosti

    /** Koľko kardinálov môže byť: každý drží jednu moc. */
    public static int seats(int level) { return level > 4 ? 4 : level > 3 ? 2 : 0; }

    /** Najnižší a najvyšší stupeň hodnosti. */
    static int floor(Rank r) { return r.compareTo(Rank.BISHOP) <= 0 ? 5 : r == Rank.PRIEST ? 4 : r == Rank.FANATIC ? 2 : 1; }

    static int cap(Rank r) { return r == Rank.BELIEVER ? 3 : r == Rank.FANATIC ? 4 : DEEPEST; }

    /** Tých boh stvoril alebo do nich vložil symbionta: nestíchnu, nezradia a cirkev ich nevylieči. */
    static boolean sworn(Member m) { return m.rank.compareTo(Rank.CARDINAL) <= 0; }

    public @Nullable Cocoon cocoon(String id) { return cocoons.stream().filter(x -> x.id.equals(id)).findFirst().orElse(null); }

    /** Symbiont, ktorý je na rade: najprv ten, ktorý už v niekom žil, potom najstarší. */
    public @Nullable Cocoon next(long day) {
        return cocoons.stream().filter(x -> x.ripe(day)).min(Comparator.comparingInt((Cocoon x) -> -x.lives).thenComparingLong(x -> x.since)).orElse(null);
    }

    /** Vysviacka: boh vloží symbionta z kukly do kňaza alebo biskupa a dá mu jednu moc. */
    public Refusal ordain(Cult c, String id, Power p, long day) {
        Member m = c.member(id);
        if (m == null) return Refusal.NOBODY;
        if (seats(c.level) == 0) return Refusal.MAX;
        if (m.rank != Rank.BISHOP && m.rank != Rank.PRIEST) return Refusal.LOW;
        if (c.cardinal(p) != null) return Refusal.HELD;
        if (c.count(Rank.CARDINAL) >= seats(c.level)) return Refusal.FULL;
        Cocoon x = next(day);
        if (x == null) return Refusal.NO_COCOON;
        cocoons.remove(x);
        m.rank = Rank.CARDINAL;
        m.power = p;
        m.lives = x.lives + 1;
        m.fused = day + (x.lives > 0 ? 0 : FUSE);
        m.depth = DEEPEST;
        m.silent = false;
        m.healed = -1;
        c.sort();
        c.report(day, "ordained", m.name, "#realms_religion.power." + p.key());
        return Refusal.NONE;
    }

    /** Boh si symbionta vezme späť: telo zomrie, symbiont sa vráti do kukly aj s tým, čo vie. */
    public Refusal recall(Cult c, String id, long day) {
        Member m = c.member(id);
        if (m == null) return Refusal.NOBODY;
        if (m.rank != Rank.CARDINAL) return Refusal.MAX;
        if (cocoons.size() >= COCOONS) return Refusal.COCOONS;
        c.members.remove(m);
        wrap(m, m.lives, List.of(), day);
        c.report(day, "recalled", m.name);
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ kukly

    /** Uloží mŕtveho do kukly; {@code false} = kult ešte kukly nemá alebo nie je miesto. */
    public boolean bury(Cult c, String id, String name, List<String> kin, long day) {
        if (c.level < 2 || c.site == null || c.site.built < 2 || cocoons.size() >= COCOONS || cocoon(id) != null) return false;
        Cult.Human h = new Cult.Human();
        h.id = id;
        h.name = name;
        wrap(h, 0, kin, day);
        c.report(day, "wrapped", name);
        return true;
    }

    private void wrap(Cult.Human h, int lives, List<String> kin, long day) {
        Cocoon x = new Cocoon();
        x.id = h.id;
        x.name = h.name;
        x.lives = lives;
        x.since = day;
        x.kin = new ArrayList<>(kin);
        cocoons.add(x);
    }

    /** Oheň: rodina sa upokojí a pripúta ku kultu, vplyv stúpne o 5 %. */
    public Refusal burn(Cult c, String id, long day) {
        Cocoon x = cocoon(id);
        if (x == null) return Refusal.NOBODY;
        if (!x.ripe(day)) return Refusal.NOT_READY;
        cocoons.remove(x);
        c.influence = Math.min(Cult.FULL, c.influence + 5);
        c.report(day, "burned", x.name, Integer.toString(x.kin.size()));
        return Refusal.NONE;
    }

    /** Zrod: symbiont vyjde z kukly a odíde k zakukleným. */
    public @Nullable Cocoon hatch(Cult c, long day) {
        Cocoon x = next(day);
        if (x == null) return null;
        cocoons.remove(x);
        hatched++;
        c.report(day, "hatched", x.name);
        return x;
    }

    // ------------------------------------------------------------------ päť stupňov a boj s cirkvou

    /** Váha kultu: každý človek toľko, na akom je stupni; slabší vplyv ju zníži. */
    public int weight(Cult c) { return c.members.stream().filter(m -> !m.silent).mapToInt(m -> sworn(m) ? MADE : m.depth).sum() * c.influence / Cult.FULL; }

    /** Koľko nocí má farár na to, aby človeka vyliečil. */
    public int patience(Cult c) { return c.holds(Power.LAW) ? SILENCE : HEAL; }

    /** Koho cirkev práve lieči. */
    public @Nullable Member patient(Cult c) { return c.members.stream().filter(m -> m.healed >= 0).findFirst().orElse(null); }

    /** Farár lieči prvé tri stupne, exorcista posledné dva; vždy toho, kto je v kulte najplytšie. */
    private void heal(Cult c, long day) {
        if (c.level < 2 || patient(c) != null) return;
        c.members.stream().filter(m -> !sworn(m) && (m.depth <= SECRET ? parson : exorcist)).min(Comparator.comparingInt((Member m) -> m.depth).thenComparingLong(m -> -m.since).thenComparing(m -> m.id)).ifPresent(m -> {
            m.healed = day;
            c.report(day, "healing", m.name, Integer.toString(patience(c)));
        });
    }

    /** Všetci o stupeň hlbšie alebo plytšie, v medziach svojej hodnosti. */
    private static void sink(Cult c, int by) { for (Member m : c.members) if (!sworn(m) && !m.silent) m.depth = Math.clamp(m.depth + by, floor(m.rank), cap(m.rank)); }

    void dawn(Cult c, long day, Night n) {
        Trial t = trial;
        if (t != null && day > t.since + t.nights) {
            t.nights++;
            if (t.nights >= TRIAL && rescue(c)) {
                trial = null;
                n.saved.add(t);
                c.report(day, "saved", t.name);
            } else {
                n.names++;
                if (t.nights >= TRIAL) {
                    trial = null;
                    n.dead.add(t);
                    c.report(day, "judged", t.name);
                }
            }
        }
        for (Member m : List.copyOf(c.members)) {
            if (m.healed < 0 || day - m.healed < patience(c)) continue;
            c.members.remove(m);
            if (m.depth < SECRET || trial != null) {
                n.healed.add(m);
                c.report(day, "healed", m.name);
                continue;
            }
            // Vie priveľa: vyspovedal sa a kult ho dostihol skôr, než prešiel prah kostola.
            trial = new Trial();
            trial.id = m.id;
            trial.name = m.name;
            trial.since = day;
            c.influence = Math.max(Cult.FLOOR, c.influence - Cult.FADE);
            c.report(day, "betrayed", m.name);
        }
        if (day - weekly >= Cult.WEEK) {
            weekly = day;
            n.week = true;
            sink(c, 1);
            boolean heavier = weight(c) >= church;
            n.broken = heavier && parson;
            // Silnejší kult si cirkev trúfne ohroziť len každý druhý týždeň.
            if (!heavier || day / Cult.WEEK % 2 == 0) heal(c, day);
        }
        if (omen != null && day - omenDay >= PROPHECY) {
            c.report(day, "omen.failed");
            omen = null;
            sink(c, -1);
            c.influence = Math.max(Cult.FLOOR, c.influence - FAITH);
        }
    }

    /** Príde po zradcu exorcista? Len keď kult od týždňa pred zradou nemal nočný obrad. */
    public boolean rescue(Cult c) { return trial != null && exorcist && c.rite < trial.since - Cult.WEEK; }

    /** Boh zradcu pustí; vráti ho svetu. */
    public @Nullable Trial mercy(Cult c, long day) {
        Trial t = trial;
        if (t == null) return null;
        trial = null;
        c.report(day, "mercy", t.name);
        return t;
    }

    // ------------------------------------------------------------------ nočný obrad a proroctvo

    /** Obrad naladí mesto na týždeň a vytrhne z rúk cirkvi toho, koho lieči. */
    void rite(Cult c, @Nullable Emotion e, long day) {
        c.members.forEach(m -> m.healed = -1);
        if (e == null) return;
        mood = e;
        moodDay = day;
    }

    /** Sila pocitu, ktorý mesto po obrade dostane; Rozdúchavači ju zväčšia. */
    public int strength(Cult c) { return (c.holds(Power.POLITICS) ? 70 : 45) * c.influence / Cult.FULL; }

    /** Koľko ľudí obrad zasiahne: za každý bod váhy dvoch. */
    public int reach(Cult c) { return 2 * weight(c); }

    public int omenWait(long day) { return (int) Math.max(0, omenDay + SILENT - day); }

    public Refusal prophesy(Cult c, Omen o, long day) {
        if (c.level < 3) return Refusal.YOUNG;
        if (omen != null) return Refusal.ALREADY;
        if (omenWait(day) > 0) return Refusal.OMEN;
        omen = o;
        omenDay = day;
        c.report(day, "omen." + o.key());
        return Refusal.NONE;
    }

    /** Stalo sa, čo bolo predpovedané: všetci uveria o stupeň viac. */
    public boolean happened(Cult c, Omen o, long day) {
        if (omen != o) return false;
        omen = null;
        sink(c, 1);
        c.influence = Math.min(Cult.FULL, c.influence + FAITH);
        c.report(day, "omen.true");
        return true;
    }
}
