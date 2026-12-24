package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Random;

/**
 * Dielňa látok pod bylinkárňou. Herná mechanika, nie návod: každá látka má jeden ukazovateľ, ktorý treba držať na uzde. Hmlovka
 * vlhkosť, iskrík tlak iskier, čierny med pokoj včiel. Kvalita závisí len od obsluhy, stupňa dielne a zručnosti majstra.
 */
public final class Lab {
    public static final int MAX_LEVEL = 3, STEPS = 10, SEALS = 6, SHUT_DAYS = 3;
    /** Práca na jeden kus suroviny v jednotlivých krokoch (100 = človek jednu sekundu). */
    private static final int GATHER = 1000, PROCESS = 1200, REFINE = 400, PACK = 300;
    /** Práca na jednu misku liečivých bylín, teda na poctivý tovar krytia. */
    public static final int HERB = 2200;

    public enum Stage {
        GATHER, PROCESS, REFINE, PACK;

        public String translationKey() { return "realms_civilization.lab.stage." + name().toLowerCase(Locale.ROOT); }
    }

    /** Čo sa pri práci pokazilo. */
    public enum Mishap { NONE, MOULD, BLAST, SWARM }

    /** Balíčky jedného druhu v skrýši. */
    public record Lot(Substance what, Substance.Grade grade, int dilution, int seal, int count) {
        static final Codec<Lot> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.xmap(Substance::valueOf, Substance::name).fieldOf("what").forGetter(Lot::what),
                Codec.STRING.xmap(Substance.Grade::valueOf, Substance.Grade::name).fieldOf("grade").forGetter(Lot::grade),
                Codec.INT.fieldOf("dilution").forGetter(Lot::dilution),
                Codec.INT.fieldOf("seal").forGetter(Lot::seal),
                Codec.INT.fieldOf("count").forGetter(Lot::count)).apply(i, Lot::new));

        boolean same(Lot o) { return what == o.what && grade == o.grade && dilution == o.dilution && seal == o.seal; }
        public Lot count(int n) { return new Lot(what, grade, dilution, seal, n); }
    }

    /** Várka v chode. Kusy z nej vzniknú až zabalením, preto ju uloženie uprostred nezdvojí. */
    public static final class Batch {
        static final Codec<Batch> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.xmap(Substance::valueOf, Substance::name).fieldOf("what").forGetter(b -> b.what),
                Codec.INT.fieldOf("raw").forGetter(b -> b.raw),
                Codec.LONG.fieldOf("seed").forGetter(b -> b.seed),
                Codec.STRING.xmap(Stage::valueOf, Stage::name).fieldOf("stage").forGetter(b -> b.stage),
                Codec.INT.fieldOf("done").forGetter(b -> b.done),
                Codec.INT.fieldOf("meter").forGetter(b -> b.meter),
                Codec.INT.fieldOf("score").forGetter(b -> b.score),
                Codec.INT.fieldOf("steps").forGetter(b -> b.steps),
                Codec.INT.fieldOf("push").forGetter(b -> b.push)).apply(i, Batch::new));

        public final Substance what;
        public final int raw;
        public final long seed;
        public Stage stage;
        /** Odpracované v tomto kroku; ukazovateľ 0 až 100; súčty známok a nastavenia za kroky spracovania. */
        public int done, meter, score, steps, push;

        private Batch(Substance what, int raw, long seed, Stage stage, int done, int meter, int score, int steps, int push) {
            this.what = what;
            this.raw = raw;
            this.seed = seed;
            this.stage = stage;
            this.done = done;
            this.meter = meter;
            this.score = score;
            this.steps = steps;
            this.push = push;
        }

        public int need() {
            return raw * switch (stage) {
                case GATHER -> Lab.GATHER;
                case PROCESS -> Lab.PROCESS;
                case REFINE -> Lab.REFINE;
                case PACK -> Lab.PACK;
            };
        }

        /** Hotová časť celej várky v %. */
        public int percent() { return Math.min(100, (stage.ordinal() * 100 + done * 100 / Math.max(1, need())) / Stage.values().length); }
        public int quality() { return steps == 0 ? 0 : score / steps; }
    }

    public static final Codec<Lab> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.xmap(Substance::valueOf, Substance::name).optionalFieldOf("what").forGetter(l -> Optional.ofNullable(l.what)),
            Codec.INT.optionalFieldOf("cover", 50).forGetter(l -> l.cover),
            Codec.INT.optionalFieldOf("level", 1).forGetter(l -> l.level),
            Codec.INT.optionalFieldOf("made", 0).forGetter(l -> l.made),
            Codec.INT.optionalFieldOf("control", 50).forGetter(l -> l.control),
            Codec.BOOL.optionalFieldOf("master", true).forGetter(l -> l.master),
            Codec.INT.optionalFieldOf("dilution", 0).forGetter(l -> l.dilution),
            Codec.INT.optionalFieldOf("seal", 0).forGetter(l -> l.seal),
            Codec.INT.optionalFieldOf("name", 30).forGetter(l -> l.name),
            Codec.INT.optionalFieldOf("heat", 0).forGetter(l -> l.heat),
            Batch.CODEC.optionalFieldOf("batch").forGetter(l -> Optional.ofNullable(l.batch)),
            Lot.CODEC.listOf().optionalFieldOf("stash", List.of()).forGetter(l -> l.stash),
            Codec.LONG.optionalFieldOf("shut", -1L).forGetter(l -> l.shut),
            Codec.LONG.optionalFieldOf("idle", -1L).forGetter(l -> l.idle),
            Codec.INT.listOf().optionalFieldOf("herbs", List.of()).forGetter(l -> List.of(l.herbs, l.herbWork, l.herbsYesterday)),
            Codec.BOOL.optionalFieldOf("vent", false).forGetter(l -> l.vent)
    ).apply(i, (what, cover, level, made, control, master, dilution, seal, name, heat, batch, stash, shut, idle, herbs, vent) -> {
        Lab l = new Lab();
        l.what = what.orElse(null);
        l.cover = cover;
        l.level = level;
        l.made = made;
        l.control = control;
        l.master = master;
        l.dilution = dilution;
        l.seal = seal;
        l.name = name;
        l.heat = heat;
        l.batch = batch.orElse(null);
        l.stash.addAll(stash);
        l.shut = shut;
        l.idle = idle;
        if (herbs.size() == 3) {
            l.herbs = herbs.get(0);
            l.herbWork = herbs.get(1);
            l.herbsYesterday = herbs.get(2);
        }
        l.vent = vent;
        return l;
    }));

    /** Čo sa vyrába; {@code null} = len poctivé byliny. */
    public Substance what;
    /** Koľko % práce ide na poctivé byliny: to je krytie, ktoré musí naozaj fungovať. */
    public int cover = 50;
    public int level = 1;
    /** Koľko kusov dielňa kedy zabalila. */
    public int made;
    /** Okenice, tempo alebo kŕmenie v %, podľa látky; {@code master} = nastavuje ho majster. */
    public int control = 50;
    public boolean master = true;
    public int dilution, seal;
    /** Meno pečate medzi zákazníkmi v %. */
    public int name = 30;
    /** Pozornosť stráže 0 až 100; hráč vidí len znaky. */
    public int heat;
    public Batch batch;
    public final List<Lot> stash = new ArrayList<>();
    /** Do ktorého dňa stojí po razii a do ktorého po nehode. */
    public long shut = -1, idle = -1;
    /** Byliny hotové dnes, rozrobené a predané včera. */
    public int herbs, herbWork, herbsYesterday;
    /** Vetracia šachta odvedie zápach inam. */
    public boolean vent;

    /** Najviac suroviny v jednej várke. */
    public int size() { return 8 << (level - 1); }
    /** Strop kvality podľa stupňa dielne. */
    public int cap() { return level == 1 ? 60 : level == 2 ? 85 : 100; }
    /** Koľko kusov treba zabaliť na ďalší stupeň. */
    public int practice() { return level == 1 ? 40 : 200; }
    /** Cena knihy postupov v denných mzdách. */
    public int book() { return level == 1 ? 15 : 45; }

    public int count() {
        int n = 0;
        for (Lot l : stash) n += l.count;
        return n;
    }

    public void put(Lot lot) {
        if (lot.count <= 0) return;
        for (int i = 0; i < stash.size(); i++) if (stash.get(i).same(lot)) {
            stash.set(i, stash.get(i).count(stash.get(i).count + lot.count));
            return;
        }
        stash.add(lot);
    }

    /** Vezme najviac {@code n} kusov, najprv najlepšie; vráti, čo naozaj vzal. */
    public List<Lot> take(int n) {
        List<Lot> out = new ArrayList<>();
        stash.sort(java.util.Comparator.comparing(Lot::grade).reversed());
        while (n > 0 && !stash.isEmpty()) {
            Lot l = stash.getFirst();
            int got = Math.min(n, l.count);
            out.add(l.count(got));
            if (got == l.count) stash.removeFirst();
            else stash.set(0, l.count(l.count - got));
            n -= got;
        }
        return out;
    }

    /** Začne várku; {@code raw} je surovina zo skladu, ktorá už je odobratá (0 = zberač ju ešte len prinesie). */
    public void start(int raw, long seed) {
        batch = new Batch(what, raw > 0 ? raw : size(), seed, raw > 0 ? Stage.PROCESS : Stage.GATHER, 0, what == Substance.HONEY ? 70 : what == Substance.MIST ? 55 : 20, 0, 0, 0);
    }

    /** Najviac kusov z várky: z jednej suroviny jeden, pri riedení o {@code dilution} % viac. */
    public static int most(int raw, int dilution) { return raw * (100 + dilution) / 100; }

    /** Koľko práce dnes minula bylinkáreň na byliny; vráti počet nových misiek. */
    public int grow(int points) {
        herbWork += points;
        int n = herbWork / HERB;
        herbWork %= HERB;
        herbs += n;
        return n;
    }

    /** Odpracuje {@code points} na várke; {@code skill} je zručnosť majstra v %. */
    public Mishap work(int points, int skill) {
        Batch b = batch;
        while (b != null && points > 0) {
            int step = b.stage == Stage.PROCESS ? b.need() / STEPS : b.need(), left = step - b.done % step;
            // Pri mlynčeku tempo skracuje prácu, ostatným látkam nie.
            int speed = b.stage == Stage.PROCESS && b.what == Substance.SPARK ? 60 + control * 80 / 100 : 100, cost = (left * 100 + speed - 1) / speed;
            if (points < cost) {
                b.done += points * speed / 100;
                return Mishap.NONE;
            }
            points -= cost;
            b.done += left;
            if (b.stage == Stage.PROCESS) {
                Mishap m = step(b, skill);
                if (m != Mishap.NONE) {
                    batch = null;
                    return m;
                }
            }
            if (b.done < b.need()) continue;
            b.done = 0;
            if (b.stage != Stage.PACK) b.stage = Stage.values()[b.stage.ordinal() + 1];
            else {
                pack(b, skill);
                batch = b = null;
            }
        }
        return Mishap.NONE;
    }

    /** Ako by majster nastavil okenice, tempo alebo kŕmenie; bez praxe sa mýli. */
    static int hand(Batch b, int skill, int noise) {
        int best = switch (b.what) {
            case MIST -> 50 + (b.meter - 55) * 2;
            case SPARK -> b.meter > 55 ? 20 : 62;
            case HONEY -> b.meter < 55 ? 25 : 55;
        };
        return Math.clamp(best + noise * (100 - skill) / 100, 0, 100);
    }

    /** Jeden krok spracovania: ukazovateľ sa pohne podľa nastavenia a várka dostane známku. */
    private Mishap step(Batch b, int skill) {
        Random r = new Random(b.seed ^ (b.steps + 1) * 0x9E3779B97F4A7C15L);
        r.nextInt();
        if (master) control = hand(b, skill, r.nextInt(81) - 40);
        int mark;
        switch (b.what) {
            case MIST -> {
                // Zavreté okenice vlhkosť dvíhajú, otvorené sušia a púšťajú zápach na ulicu.
                b.meter += (50 - control) / 2 + r.nextInt(17) - 8;
                mark = 100 - 3 * Math.max(0, Math.abs(b.meter - 55) - 6);
                heat += vent ? control / 60 : control / 30;
            }
            case SPARK -> {
                b.meter += (control - 45) / 2 + r.nextInt(9) - 3;
                mark = 100 - Math.abs(control - 45);
                if (control > 70) heat++;
            }
            default -> {
                b.meter += (45 - control) / 3 + r.nextInt(9) - 4;
                mark = Math.min(100, b.meter + 30);
            }
        }
        b.steps++;
        b.push += control;
        b.score += Math.clamp(mark, 0, 100);
        heat = Math.min(100, heat);
        Mishap bad = b.what == Substance.MIST && b.meter >= 95 ? Mishap.MOULD : b.what == Substance.SPARK && b.meter >= 100 ? Mishap.BLAST : b.what == Substance.HONEY && b.meter <= 5 ? Mishap.SWARM : Mishap.NONE;
        b.meter = Math.clamp(b.meter, 0, 100);
        return bad;
    }

    private void pack(Batch b, int skill) {
        int push = b.push / Math.max(1, b.steps);
        // Rýchle tempo a kŕmenie dajú viac, nikdy však viac kusov, než bolo suroviny.
        int base = b.what == Substance.MIST ? b.raw : Math.min(b.raw, b.raw * (70 + push / 2) / 100);
        int quality = Math.min(cap(), b.quality() * (70 + skill * 30 / 100) / 100), n = Math.min(most(base, dilution), most(b.raw, dilution));
        put(new Lot(b.what, Substance.Grade.of(quality), dilution, seal, n));
        made += n;
        // Kto riedi, stráca meno; kto drží kvalitu, získava.
        name = Math.clamp(name + (quality >= 80 ? 4 : quality >= 50 ? 2 : -2) - dilution / 10, 0, 100);
    }

    /** Uzavrie deň bylinkárne: pozornosť klesá, ak krytie naozaj funguje, a rastie, ak je prázdne. */
    public void day(boolean banned) {
        herbsYesterday = herbs;
        herbs = 0;
        boolean busy = batch != null || count() > 0;
        heat = Math.clamp(heat + (banned && busy ? herbsYesterday == 0 ? 8 : herbsYesterday < 4 ? 3 : -3 : -6), 0, 100);
    }

    /** Koľko % zásoby sa dá pri razii schovať za falošnú stenu. */
    public int hiding() { return heat >= 95 ? 0 : 40 + level * 15; }
}
