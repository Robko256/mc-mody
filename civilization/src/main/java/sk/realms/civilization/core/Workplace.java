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
        WORKING, GROWING, FERMENTING, ENOUGH, REST, TEACHING, HEALING, NO_PUPILS, NO_PATIENTS, NO_STAFF, NO_ZONE, NO_SOIL, NO_INPUT, NO_FUEL, NO_FEEDER, NO_ANIMALS, NO_FEED, NO_STORE, STORE_FULL, SERVING, NO_DRINKS;

        public String translationKey() { return "realms_civilization.work." + name().toLowerCase(Locale.ROOT); }
        public boolean trouble() { return ordinal() >= NO_STAFF.ordinal() && this != SERVING; }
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
            Codec.INT.optionalFieldOf("fuel", 0).forGetter(w -> w.fuel)
    ).apply(i, (wanted, zones, drink, batches, points, today, yesterday, fuel) -> {
        Workplace w = new Workplace();
        w.wanted = wanted;
        w.zones.addAll(zones);
        w.drink = drink;
        w.batches.addAll(batches);
        w.points = points;
        w.today = today;
        w.yesterday = yesterday;
        w.fuel = fuel;
        return w;
    }));

    /** Koľko ľudí tu má robiť; −1 = plný počet miest. */
    public int wanted = -1;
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
