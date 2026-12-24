package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

/** Podsvetie jednej osady: vplyv v štvrtiach mesta, priekupníci, čierna kasa, úplatky, razia a vojna gangov. Peniaze sú v knihe. */
public final class Ring {
    /** Štvrte mesta, v ktorých sa predáva. */
    public static final int DISTRICTS = 4, MAX_DEALERS = 3, PER_DEALER = 6, WAR_DAYS = 7, RAID_SECONDS = 60, LOG = 8;

    public enum Rival {
        MAGDA, KOLAR, HAVRAN;

        public String translationKey() { return "realms_civilization.rival." + name().toLowerCase(Locale.ROOT); }
    }

    /** Štvrť: vplyv hráča a súperov v % (spolu 100), nasýtenie a priekupníci hráča. */
    public static final class District {
        static final Codec<District> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.listOf().fieldOf("share").forGetter(d -> Arrays.stream(d.share).boxed().toList()),
                Codec.INT.fieldOf("full").forGetter(d -> d.full),
                Codec.INT.fieldOf("dealers").forGetter(d -> d.dealers)).apply(i, (share, full, dealers) -> {
            District d = new District();
            for (int k = 0; k < Math.min(4, share.size()); k++) d.share[k] = share.get(k);
            d.full = full;
            d.dealers = dealers;
            return d;
        }));

        public final int[] share = new int[4];
        public int full, dealers;
        public int mine() { return share[0]; }
        public int of(Rival r) { return share[r.ordinal() + 1]; }

        /** Presunie najviac {@code n} % vplyvu; záporné berie hráčovi. */
        int shift(Rival r, int n) {
            int k = r.ordinal() + 1;
            n = Math.clamp(n, -share[0], share[k]);
            share[0] += n;
            share[k] -= n;
            return n;
        }

        /** Stráž súpera zatlačí: polovicu uvoľneného miesta dostane hráč, polovicu ďalší súper. */
        public void report(Rival r) {
            int k = r.ordinal() + 1, n = Math.min(8, share[k]);
            share[k] -= n;
            if (dealers > 0) share[0] += n / 2;
            share[k % 3 + 1] += n - (dealers > 0 ? n / 2 : 0);
        }

        Rival strongest() {
            Rival best = Rival.MAGDA;
            for (Rival r : Rival.values()) if (of(r) > of(best)) best = r;
            return best;
        }
    }

    public enum WarStage {
        CALM, TENSION, EXTORTION, WAR;

        public String translationKey() { return "realms_civilization.war." + name().toLowerCase(Locale.ROOT); }
    }

    /** Vojna so súperom. {@code cap} je strop mŕtvych z osady, určený pri vypuknutí. */
    public record War(Rival rival, long since, int dead, int fallen, int cap) {
        static final Codec<War> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.xmap(Rival::valueOf, Rival::name).fieldOf("rival").forGetter(War::rival),
                Codec.LONG.fieldOf("since").forGetter(War::since),
                Codec.INT.fieldOf("dead").forGetter(War::dead),
                Codec.INT.fieldOf("fallen").forGetter(War::fallen),
                Codec.INT.fieldOf("cap").forGetter(War::cap)).apply(i, War::new));

        /** Strop mŕtvych: jeden na 25 obyvateľov, najmenej jeden, najviac osem. */
        public static int cap(int people) { return Math.clamp(people / 25, 1, 8); }
    }

    /** Stráž búcha na dvere; {@code left} sekúnd na rozhodnutie. */
    public record Raid(UUID site, int left) {
        static final Codec<Raid> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("site").forGetter(Raid::site),
                Codec.INT.fieldOf("left").forGetter(Raid::left)).apply(i, Raid::new));
    }

    /** Čo robiť, keď stráž búcha. */
    public enum Answer {
        HIDE, BURN, PAY, OPEN;

        public String translationKey() { return "realms_civilization.raid." + name().toLowerCase(Locale.ROOT); }
    }

    /** Riadok denníka podsvetia: kľúč textu a najviac dva údaje. */
    public record Entry(long day, String key, String a, String b) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("day").forGetter(Entry::day),
                Codec.STRING.fieldOf("key").forGetter(Entry::key),
                Codec.STRING.fieldOf("a").forGetter(Entry::a),
                Codec.STRING.fieldOf("b").forGetter(Entry::b)).apply(i, Entry::new));
    }

    public static final Codec<Ring> CODEC = RecordCodecBuilder.create(i -> i.group(
            District.CODEC.listOf().fieldOf("districts").forGetter(r -> List.of(r.districts)),
            Codec.INT.optionalFieldOf("bulk", 0).forGetter(r -> r.bulk),
            Codec.BOOL.optionalFieldOf("house", true).forGetter(r -> r.house),
            Codec.INT.optionalFieldOf("wash", 100).forGetter(r -> r.wash),
            Codec.LONG.optionalFieldOf("dirt", 0L).forGetter(r -> r.dirt),
            Codec.BOOL.optionalFieldOf("protect", false).forGetter(r -> r.protect),
            Codec.BOOL.optionalFieldOf("smuggle", false).forGetter(r -> r.smuggle),
            Codec.INT.optionalFieldOf("bribe", 0).forGetter(r -> r.bribe),
            Codec.INT.optionalFieldOf("rehab", Habits.HARD).forGetter(r -> r.rehab),
            Codec.INT.listOf().optionalFieldOf("anger", List.of()).forGetter(r -> Arrays.stream(r.anger).boxed().toList()),
            War.CODEC.optionalFieldOf("war").forGetter(r -> Optional.ofNullable(r.war)),
            Raid.CODEC.optionalFieldOf("raid").forGetter(r -> Optional.ofNullable(r.raid)),
            Codec.LONG.optionalFieldOf("warned", -1L).forGetter(r -> r.warned),
            Entry.CODEC.listOf().optionalFieldOf("log", List.of()).forGetter(r -> r.log),
            Codec.unboundedMap(Codec.STRING.xmap(Substance::valueOf, Substance::name), Codec.INT).optionalFieldOf("sold", Map.of()).forGetter(r -> r.sold),
            Codec.LONG.listOf().optionalFieldOf("income", List.of()).forGetter(r -> List.of(r.income, r.washed, r.cart))
    ).apply(i, (districts, bulk, house, wash, dirt, protect, smuggle, bribe, rehab, anger, war, raid, warned, log, sold, income) -> {
        Ring r = new Ring();
        for (int k = 0; k < Math.min(DISTRICTS, districts.size()); k++) r.districts[k] = districts.get(k);
        r.bulk = bulk;
        r.house = house;
        r.wash = wash;
        r.dirt = dirt;
        r.protect = protect;
        r.smuggle = smuggle;
        r.bribe = bribe;
        r.rehab = rehab;
        for (int k = 0; k < Math.min(3, anger.size()); k++) r.anger[k] = anger.get(k);
        r.war = war.orElse(null);
        r.raid = raid.orElse(null);
        r.warned = warned;
        r.log.addAll(log);
        r.sold.putAll(sold);
        if (income.size() == 3) {
            r.income = income.get(0);
            r.washed = income.get(1);
            r.cart = income.get(2);
        }
        return r;
    }));

    public final District[] districts = new District[DISTRICTS];
    /** Koľko % výroby kúpi naraz Havran, lacnejšie a bez rizika. */
    public int bulk;
    /** Predáva aj palác svojim hosťom? */
    public boolean house = true;
    /** Koľko % tržby krytia sa denne pripíše z čiernej kasy; nad 100 % ostáva stopa. */
    public int wash = 100;
    /** Peniaze uložené bez krytia; stopa nemizne. */
    public long dirt;
    /** Výpalné od obchodníkov a vozy mimo cla. */
    public boolean protect, smuggle;
    /** Podplatený strážnik: 0 = žiadny, inak koľko % dennej mzdy berie. Postupne chce viac. */
    public int bribe;
    /** Od koľkých % návyku posiela osada ľudí na odvykačku (101 = nikoho). */
    public int rehab = Habits.HARD;
    /** Hnev súperov 0 až 100. */
    public final int[] anger = new int[3];
    public War war;
    public Raid raid;
    /** Deň, na ktorý podplatený strážnik ohlásil raziu. */
    public long warned = -1;
    public final List<Entry> log = new ArrayList<>();
    /** Čo sa včera predalo priamo ľuďom. */
    public final Map<Substance, Integer> sold = new java.util.EnumMap<>(Substance.class);
    /** Včerajšia tržba, prepraná suma a hodnota vozov na ceste. */
    public long income, washed, cart;

    public Ring() {
        int[][] start = {{0, 40, 30, 30}, {0, 20, 55, 25}, {0, 25, 25, 50}, {0, 45, 35, 20}};
        for (int k = 0; k < DISTRICTS; k++) {
            districts[k] = new District();
            System.arraycopy(start[k], 0, districts[k].share, 0, 4);
        }
    }

    public void write(long day, String key, Object a, Object b) {
        log.addFirst(new Entry(day, key, String.valueOf(a), String.valueOf(b)));
        while (log.size() > LOG) log.removeLast();
    }

    public int dealers() {
        int n = 0;
        for (District d : districts) n += d.dealers;
        return n;
    }

    /** Priemerný vplyv hráča v meste v %. */
    public int influence() {
        int n = 0;
        for (District d : districts) n += d.mine();
        return n / DISTRICTS;
    }

    public int influence(Rival r) {
        int n = 0;
        for (District d : districts) n += d.of(r);
        return n / DISTRICTS;
    }

    /** Koľko kusov dnes štvrť kúpi: podľa priekupníkov, vplyvu, mena pečate a nasýtenia. */
    public int demand(District d, int name) {
        if (d.dealers == 0) return 0;
        int most = d.dealers * PER_DEALER, open = Math.max(0, 100 - d.full);
        return most * open / 100 * (50 + d.mine() / 2 + name / 4) / 100;
    }

    /** Predané kusy štvrť nasýtia a rozšíria vplyv na úkor najsilnejšieho súpera, ktorý si to zapamätá. */
    public void sell(District d, int pieces, int name) {
        d.full = Math.min(100, d.full + pieces * 2);
        if (pieces == 0) return;
        Rival r = d.strongest();
        int got = d.shift(r, 1 + name / 40);
        if (got > 0) anger(r, got * 2);
    }

    public void anger(Rival r, int n) { anger[r.ordinal()] = Math.clamp(anger[r.ordinal()] + n, 0, 100); }

    public WarStage stage(Rival r) {
        if (war != null && war.rival == r) return WarStage.WAR;
        int a = anger[r.ordinal()];
        return a >= 60 ? WarStage.EXTORTION : a >= 30 ? WarStage.TENSION : WarStage.CALM;
    }

    /** Čo priniesol deň medzi gangmi. */
    public static final class Day {
        /** Kto padol z osady; vždy dospelý a nikdy viac, než dovolí strop. */
        public final List<Citizen> dead = new ArrayList<>(), hurt = new ArrayList<>();
        /** Kto pýta výpalné. */
        public Rival extortion;
        public Rival started, ended;
        public boolean won;
    }

    /**
     * Deň v štvrtiach. {@code fighters} sú vyhadzovači a strážnici, {@code passers} dospelí okoloidúci; deti volajúci neposiela
     * a tu sa vyradia ešte raz. Bez smrti v nastavení sú namiesto mŕtvych len zranení.
     */
    public Day day(long day, List<Citizen> fighters, List<Citizen> passers, int people, boolean death, Random r) {
        Day out = new Day();
        for (District d : districts) {
            d.full = Math.max(0, d.full - 12);
            // Kde hráč nepredáva, jeho vplyv sa rozplynie.
            if (d.dealers == 0 && d.mine() > 0) d.shift(d.strongest(), -1);
        }
        if (war == null) {
            for (Rival v : Rival.values()) {
                if (dealers() == 0) anger(v, -3);
                WarStage st = stage(v);
                if (st == WarStage.EXTORTION && out.extortion == null && r.nextInt(100) < 45) out.extortion = v;
                if (anger[v.ordinal()] < 85 || r.nextInt(100) >= 35 || war != null) continue;
                war = new War(v, day, 0, 0, War.cap(people));
                out.started = v;
            }
            return out;
        }
        War w = war;
        int dead = w.dead, fallen = w.fallen + (r.nextInt(100) < 35 + fighters.size() * 8 ? 1 : 0);
        if (dead < w.cap && r.nextInt(100) < 40) {
            List<Citizen> from = !fighters.isEmpty() && r.nextInt(100) < 80 ? fighters : passers;
            List<Citizen> can = from.stream().filter(c -> House.mayEnter(c) && c.role() != Role.FOUNDER).toList();
            if (!can.isEmpty()) {
                (death ? out.dead : out.hurt).add(can.get(r.nextInt(can.size())));
                dead++;
            }
        }
        int push = fallen - dead >= 2 ? 3 : dead > fallen ? -3 : 0;
        for (District d : districts) if (d.mine() > 0) d.shift(w.rival, push);
        war = new War(w.rival, w.since, dead, fallen, w.cap);
        if (day - w.since < WAR_DAYS && fallen < 5) return out;
        out.won = fallen > dead;
        end(out.won);
        out.ended = w.rival;
        return out;
    }

    /** Koniec vojny: hnev opadne; víťaz si vezme kus štvrtí. */
    public void end(boolean won) {
        if (war == null) return;
        for (District d : districts) if (d.mine() > 0 || won) d.shift(war.rival, won ? 6 : -6);
        anger[war.rival.ordinal()] = 10;
        war = null;
    }

    /** Hrozí razia? Podplatený strážnik ju len ohlási, nezastaví. */
    public static boolean raids(int heat, Random r) { return heat >= 60 && r.nextInt(100) < heat - 50; }
}
