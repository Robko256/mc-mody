package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;

/** Pracovisko v hotovej budove: koľko ľudí v ňom má robiť, jeho pozemky, várky v sudoch a čo sa urobilo. */
public final class Workplace {
    /** Prečo sa pracuje alebo stojí. Neukladá sa, počíta sa každú sekundu. */
    public enum Status {
        WORKING, GROWING, FERMENTING, ENOUGH, REST, TEACHING, HEALING, WAITING, PATROL, REPAIRING, UPKEPT, NO_ORE, NO_PUPILS, NO_PATIENTS, NO_STAFF, NO_ZONE, NO_SOIL, NO_INPUT, NO_FUEL, NO_FEEDER, NO_ANIMALS, NO_FEED, NO_STORE, STORE_FULL, OPEN_HOUSE, SHUT_HOUSE, SERVING, SHUT_LAB, MISHAP, NO_DRINKS, NO_ACCOUNT, NO_DEALS, TRADING, FISHING, SERVICE, LECTURE, CLERKS, NO_WATER, NO_FISH, BATHING, COLD, TRAINING, GAMES;

        public String translationKey() { return "realms_civilization.work." + name().toLowerCase(Locale.ROOT); }
        public boolean trouble() { return ordinal() >= NO_STAFF.ordinal() && this != OPEN_HOUSE && this != SHUT_HOUSE && this != SERVING && this != TRADING && this != FISHING && this != SERVICE && this != LECTURE && this != CLERKS && this != NO_FISH && this != BATHING && this != TRAINING && this != GAMES; }
    }

    /** Várka v kvasnom sude; hotová je v hernom čase {@code ready}. */
    public record Batch(Drink drink, int count, long ready) {
        static final Codec<Batch> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.xmap(Drink::valueOf, Drink::name).fieldOf("drink").forGetter(Batch::drink),
                Codec.INT.fieldOf("count").forGetter(Batch::count),
                Codec.LONG.fieldOf("ready").forGetter(Batch::ready)).apply(i, Batch::new));
    }

    public static final Codec<Workplace> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("wanted", -1).forGetter(w -> w.wanted),
            Zone.CODEC.listOf().optionalFieldOf("zones", List.of()).forGetter(w -> w.zones),
            Codec.STRING.xmap(Drink::valueOf, Drink::name).optionalFieldOf("drink", Drink.BEER).forGetter(w -> w.drink),
            Batch.CODEC.listOf().optionalFieldOf("batches", List.of()).forGetter(w -> w.batches),
            Codec.INT.optionalFieldOf("points", 0).forGetter(w -> w.points),
            Codec.INT.optionalFieldOf("today", 0).forGetter(w -> w.today),
            Codec.INT.optionalFieldOf("yesterday", 0).forGetter(w -> w.yesterday),
            Codec.INT.optionalFieldOf("fuel", 0).forGetter(w -> w.fuel),
            Craft.CODEC.optionalFieldOf("craft").forGetter(w -> java.util.Optional.of(new Craft(w.priority, java.util.Map.copyOf(w.goals), w.level, w.digging, java.util.Map.copyOf(w.mined), List.copyOf(w.outbox), List.copyOf(w.shipments), w.water))),
            Codec.STRING.optionalFieldOf("company", "").forGetter(w -> w.company),
            House.CODEC.optionalFieldOf("house").forGetter(w -> java.util.Optional.ofNullable(w.house)),
            Lab.CODEC.optionalFieldOf("lab").forGetter(w -> java.util.Optional.ofNullable(w.lab))
    ).apply(i, (wanted, zones, drink, batches, points, today, yesterday, fuel, craft, company, house, lab) -> {
        Workplace w = new Workplace();
        w.wanted = wanted;
        w.zones.addAll(zones);
        w.drink = drink;
        w.batches.addAll(batches);
        w.points = points;
        w.today = today;
        w.yesterday = yesterday;
        w.fuel = fuel;
        w.company = company;
        w.house = house.orElse(null);
        w.lab = lab.orElse(null);
        craft.ifPresent(c -> {
            w.priority = c.priority;
            w.goals.putAll(c.goals);
            w.level = c.level;
            w.digging = c.digging;
            w.mined.putAll(c.mined);
            w.outbox.addAll(c.outbox);
            w.shipments.addAll(c.shipments);
            w.water = c.water;
        });
        return w;
    }));

    /** Tovar pripravený na odvoz do skladu. */
    public record Parcel(net.minecraft.world.item.ItemStackTemplate item, int count, Stock.Reason reason) {
        static final Codec<Parcel> CODEC = RecordCodecBuilder.create(i -> i.group(
                net.minecraft.world.item.ItemStackTemplate.CODEC.fieldOf("item").forGetter(Parcel::item),
                Codec.INT.fieldOf("count").forGetter(Parcel::count),
                Codec.STRING.xmap(Stock.Reason::valueOf, Stock.Reason::name).fieldOf("reason").forGetter(Parcel::reason)).apply(i, Parcel::new));
    }

    /** Údaje od míľnika C5: dôležitosť, cieľové zásoby, baňa a doprava. */
    private record Craft(Priority priority, java.util.Map<Recipe, Integer> goals, int level, int digging, java.util.Map<Recipe, Integer> mined, List<Parcel> outbox, List<Shipment> shipments, int water) {
        private static final Codec<java.util.Map<Recipe, Integer>> COUNTS = Codec.unboundedMap(Codec.STRING.xmap(Recipe::valueOf, Recipe::name), Codec.INT);
        static final Codec<Craft> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.xmap(Priority::valueOf, Priority::name).optionalFieldOf("priority", Priority.NORMAL).forGetter(Craft::priority),
                COUNTS.optionalFieldOf("goals", java.util.Map.of()).forGetter(Craft::goals),
                Codec.INT.optionalFieldOf("level", 1).forGetter(Craft::level),
                Codec.INT.optionalFieldOf("digging", 0).forGetter(Craft::digging),
                COUNTS.optionalFieldOf("mined", java.util.Map.of()).forGetter(Craft::mined),
                Parcel.CODEC.listOf().optionalFieldOf("outbox", List.of()).forGetter(Craft::outbox),
                Shipment.CODEC.listOf().optionalFieldOf("shipments", List.of()).forGetter(Craft::shipments),
                Codec.INT.optionalFieldOf("water", -1).forGetter(Craft::water)).apply(i, Craft::new));
    }

    public Priority priority = Priority.NORMAL;
    /** Cieľové zásoby, ktoré zmenil hráč; ostatné sú predvolené. */
    public final java.util.Map<Recipe, Integer> goals = new java.util.EnumMap<>(Recipe.class);
    /** Štôlne bane a práca, ktorá ešte chýba na ďalšiu (0 = nerazí sa). */
    public int level = 1, digging;
    /** Dnes vyťažené kusy. */
    public final java.util.Map<Recipe, Integer> mined = new java.util.EnumMap<>(Recipe.class);
    /** Len prístav: koľko % okolia je voda; −1 = ešte sa nemeralo. */
    public int water = -1;
    public final List<Parcel> outbox = new ArrayList<>();
    /** Zásielky kuriérov tohto skladu. */
    public final List<Shipment> shipments = new ArrayList<>();

    /** Koľko kusov má osada držať. Chleba a zemiakov aspoň tri na obyvateľa. */
    public int goal(Recipe r, int people) { return goals.getOrDefault(r, r.job == Job.BAKER ? Math.max(r.target, people * 3) : r.target); }

    public int waiting() {
        int n = 0;
        for (Parcel p : outbox) n += p.count;
        return n;
    }

    /** Koľko ľudí tu má robiť; −1 = plný počet miest. */
    public int wanted = -1;
    /** Firma z registra Economy, ktorej pracovisko patrí a ktorá platí mzdy; prázdne = osada. */
    public String company = "";
    /** Len kamenný palác: ľudia, večery a tajomstvá domu. */
    public House house;

    /** Len bylinkáreň: dielňa v jej pivnici. */
    public Lab lab;

    public Lab lab() { return lab == null ? lab = new Lab() : lab; }
    public House house() { return house == null ? house = new House() : house; }
    public final List<Zone> zones = new ArrayList<>();
    /** Čo pivovar varí. */
    public Drink drink = Drink.BEER;
    public final List<Batch> batches = new ArrayList<>();
    /** Odpracované a ešte nespotrebované body (100 = jeden človek jednu sekundu). */
    public int points;
    /** Kusy vyrobené (v krčme podané) dnes a včera. */
    public int today, yesterday;
    /** Koľko jedál ešte vystačí naložené drevo či uhlie. */
    public int fuel;

    // Neukladá sa:
    public Status status = Status.REST;
    public final List<Citizen> staff = new ArrayList<>();
    /** Miesta posledných úkonov: sem chodia pracovníci. */
    public final List<BlockPos> spots = new ArrayList<>();
    public long worked = -1000;

    public void spot(BlockPos p, long time) {
        spots.addFirst(p);
        while (spots.size() > 24) spots.removeLast();
        worked = time;
    }
}
