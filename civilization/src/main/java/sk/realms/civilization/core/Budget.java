package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;

/**
 * Hospodárenie osady: sadzby v percentách, obchod s mestom, vlastníci domov, parcely a denné súhrny. Peniaze tu nie sú,
 * zostatok je len v účtovnej knihe Economy.
 */
public final class Budget {
    /** Koľko dní súhrnov sa pamätá. */
    public static final int DAYS = 14;

    /** Riadok rozpočtu. {@code income} = pre osadu príjem. */
    public enum Flow {
        SALES(true), RENT(true), FOOD(true), TAVERN(true), HOMES(true), PARCELS(true), ESTATE(true), DEPOSIT(true), HOUSE(true), LAB(true), SUBSIDY(true), STATE(true), GAMES(true), FINES(true),
        WAGES(false), SUPPORT(false), CONTRACTS(false), PURCHASES(false), BUYBACK(false), WITHDRAWAL(false), HOUSE_COSTS(false), LAB_COSTS(false), GRANTS(false), TAX(false);

        public final boolean income;

        Flow(boolean income) { this.income = income; }

        public String translationKey() { return "realms_civilization.flow." + name().toLowerCase(Locale.ROOT); }
    }

    /** Sadzby, ktoré hráč mení. Mzda je z bežnej mzdy mesta, ostatné z dennej mzdy osady. */
    public enum Rate {
        WAGE(25, 0, 200), RENT(30, 0, 100), FOOD(35, 0, 100), SUPPORT(70, 0, 100);

        public final int usual, min, max;

        Rate(int usual, int min, int max) {
            this.usual = usual;
            this.min = min;
            this.max = max;
        }

        public String translationKey() { return "realms_civilization.rate." + name().toLowerCase(Locale.ROOT); }

        public static Rate of(String name) {
            for (Rate r : values()) if (r.name().equals(name)) return r;
            return null;
        }
    }

    /** Čo robí obchodník s tovarom, ktorého má v osade ostať {@code keep} kusov. */
    public enum Trade {
        NONE, SELL, BUY, BOTH;

        public static Trade of(String name) {
            for (Trade t : values()) if (t.name().equals(name)) return t;
            return null;
        }

        public boolean sells() { return this == SELL || this == BOTH; }
        public boolean buys() { return this == BUY || this == BOTH; }
        public String translationKey() { return "realms_civilization.trade." + name().toLowerCase(Locale.ROOT); }
    }

    /** Obchod s jedným tovarom; posledný deň: kusy a suma (kladné = predaj, záporné = nákup). */
    public record Deal(Trade trade, int keep, int units, long money) {
        public static final Deal NONE = new Deal(Trade.NONE, 64, 0, 0);
        static final Codec<Deal> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.xmap(Trade::valueOf, Trade::name).fieldOf("trade").forGetter(Deal::trade),
                Codec.INT.fieldOf("keep").forGetter(Deal::keep),
                Codec.INT.optionalFieldOf("units", 0).forGetter(Deal::units),
                Codec.LONG.optionalFieldOf("money", 0L).forGetter(Deal::money)).apply(i, Deal::new));

        public Deal done(int units, long money) { return new Deal(trade, keep, units, money); }
    }

    /** Dom vo vlastníctve obyvateľa. */
    public record Deed(UUID owner, String name, long price, long day) {
        static final Codec<Deed> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Deed::owner),
                Codec.STRING.fieldOf("name").forGetter(Deed::name),
                Codec.LONG.fieldOf("price").forGetter(Deed::price),
                Codec.LONG.fieldOf("day").forGetter(Deed::day)).apply(i, Deed::new));
    }

    /** Súhrn dňa: sumy podľa {@link Flow} a zostatok na jeho konci. */
    public static final class Day {
        static final Codec<Day> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("day").forGetter(d -> d.day),
                Codec.unboundedMap(Codec.STRING.xmap(Flow::valueOf, Flow::name), Codec.LONG).fieldOf("sums").forGetter(d -> d.sums),
                Codec.LONG.fieldOf("balance").forGetter(d -> d.balance)).apply(i, (day, sums, balance) -> {
            Day d = new Day(day);
            d.sums.putAll(sums);
            d.balance = balance;
            return d;
        }));

        public final long day;
        public final Map<Flow, Long> sums = new EnumMap<>(Flow.class);
        public long balance;

        Day(long day) { this.day = day; }

        public long of(Flow f) { return sums.getOrDefault(f, 0L); }

        public long total(boolean income) {
            long sum = 0;
            for (var e : sums.entrySet()) if (e.getKey().income == income) sum += e.getValue();
            return sum;
        }
    }

    public static final Codec<Budget> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.fieldOf("open").forGetter(b -> b.open),
            Codec.LONG.optionalFieldOf("last_day", -1L).forGetter(b -> b.lastDay),
            Codec.unboundedMap(Codec.STRING.xmap(Rate::valueOf, Rate::name), Codec.INT).optionalFieldOf("rates", Map.of()).forGetter(b -> b.rates),
            Codec.unboundedMap(Codec.STRING.xmap(Job::of, Job::name), Codec.INT).optionalFieldOf("pay", Map.of()).forGetter(b -> b.pay),
            Codec.unboundedMap(Codec.STRING, Deal.CODEC).optionalFieldOf("deals", Map.of()).forGetter(b -> b.deals),
            Codec.BOOL.optionalFieldOf("sell_homes", false).forGetter(b -> b.sellHomes),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Deed.CODEC).optionalFieldOf("deeds", Map.of()).forGetter(b -> b.deeds),
            Parcel.CODEC.listOf().optionalFieldOf("parcels", List.of()).forGetter(b -> b.parcels),
            Day.CODEC.listOf().optionalFieldOf("days", List.of()).forGetter(b -> b.days)
    ).apply(i, (open, last, rates, pay, deals, sell, deeds, parcels, days) -> {
        Budget b = new Budget();
        b.open = open;
        b.lastDay = last;
        b.rates.putAll(rates);
        b.pay.putAll(pay);
        b.deals.putAll(deals);
        b.sellHomes = sell;
        b.deeds.putAll(deeds);
        b.parcels.addAll(parcels);
        b.days.addAll(days);
        return b;
    }));

    /** Má osada účet? Bez neho žijú ľudia z naturálií ako dovtedy. */
    public boolean open;
    /** Posledný vyplatený deň. */
    public long lastDay = -1;
    private final Map<Rate, Integer> rates = new EnumMap<>(Rate.class);
    private final Map<Job, Integer> pay = new EnumMap<>(Job.class);
    public final Map<String, Deal> deals = new LinkedHashMap<>();
    /** Smú si rodiny kúpiť dom, v ktorom bývajú? */
    public boolean sellHomes;
    public final Map<UUID, Deed> deeds = new LinkedHashMap<>();
    public final List<Parcel> parcels = new ArrayList<>();
    public final List<Day> days = new ArrayList<>();

    public int rate(Rate r) { return rates.getOrDefault(r, r.usual); }
    public void setRate(Rate r, int percent) { rates.put(r, Math.max(r.min, Math.min(r.max, percent))); }

    /** Mzda povolania v percentách mzdy osady. */
    public int pay(Job j) { return pay.getOrDefault(j, 100); }
    public void setPay(Job j, int percent) { pay.put(j, Math.max(0, Math.min(300, percent))); }

    public Deal deal(String good) { return deals.getOrDefault(good, Deal.NONE); }

    /** Denná mzda osady pred úpravou podľa povolania: podiel z bežnej mzdy mesta. */
    public long wage(long cityWage) { return cityWage * rate(Rate.WAGE) / 100; }
    public long rent(long cityWage) { return wage(cityWage) * rate(Rate.RENT) / 100; }
    public long food(long cityWage) { return wage(cityWage) * rate(Rate.FOOD) / 100; }
    public long support(long cityWage) { return wage(cityWage) * rate(Rate.SUPPORT) / 100; }

    /** Mzda jedného človeka: majster dostane o štvrtinu viac než začiatočník, chorý polovicu. */
    public long wage(long cityWage, Citizen c) {
        long full = cityWage * rate(Rate.WAGE) * pay(c.job()) * (400 + c.skill(c.job())) / (100L * 100 * 400);
        return c.sick > 0 ? full / 2 : full;
    }

    /** Cena domu: nájom všetkých lôžok za 20 dní. */
    public long homePrice(long cityWage, int beds) { return Math.max(1, rent(cityWage)) * beds * 20; }

    public Parcel parcel(UUID id) {
        for (Parcel p : parcels) if (p.id.equals(id)) return p;
        return null;
    }

    public Parcel parcelAt(int x, int z) {
        for (Parcel p : parcels) if (p.contains(x, z)) return p;
        return null;
    }

    public Day day(long day) {
        for (Day d : days) if (d.day == day) return d;
        Day d = new Day(day);
        days.add(d);
        while (days.size() > DAYS) days.removeFirst();
        return d;
    }

    public void book(long day, Flow f, long amount) {
        if (amount > 0) day(day).sums.merge(f, amount, Long::sum);
    }
}
