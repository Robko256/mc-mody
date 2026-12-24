package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

/**
 * Evidencia zásob osady: jediná pravda o tovare v sklade. Pulty a regály sú len prístup, kapacita a obraz evidencie,
 * preto osada pracuje aj vtedy, keď je hráč ďaleko, a tovar sa nedá zdvojiť. Každý pohyb sa zapíše.
 */
public final class Stock {
    public static final int MAX_MOVES = 60;

    /** Dôvod pohybu (text v obrazovke skladu). */
    public enum Reason {
        PLAYER, EATEN, BUILDING, CLEARED, RAZED, FARMED, FELLED, COOKED, BREWED, SERVED, FEED, FUEL, GUEST, CRAFTED, MINED, TOOL, SOLD, BOUGHT, STOLEN, LAB, SENT, RECEIVED, EXPEDITION, CAUGHT, GIFT;

        public String translationKey() {
            return "realms_civilization.move." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Riadok evidencie; {@code item} má vždy počet 1. */
    public record Line(ItemStackTemplate item, long count) {
        static final Codec<Line> CODEC = RecordCodecBuilder.create(i -> i.group(
                ItemStackTemplate.CODEC.fieldOf("item").forGetter(Line::item),
                Codec.LONG.fieldOf("count").forGetter(Line::count)).apply(i, Line::new));
    }

    /** Pohyb: kladný počet = príjem, záporný = výdaj. */
    public record Move(long day, Reason reason, ItemStackTemplate item, long count) {
        static final Codec<Move> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("day").forGetter(Move::day),
                Codec.STRING.xmap(Reason::valueOf, Reason::name).fieldOf("reason").forGetter(Move::reason),
                ItemStackTemplate.CODEC.fieldOf("item").forGetter(Move::item),
                Codec.LONG.fieldOf("count").forGetter(Move::count)).apply(i, Move::new));
    }

    public static final Codec<Stock> CODEC = RecordCodecBuilder.create(i -> i.group(
            Line.CODEC.listOf().fieldOf("items").forGetter(Stock::lines),
            Codec.unboundedMap(Codec.STRING.xmap(Material::valueOf, Material::name), Codec.INT).optionalFieldOf("open", Map.of()).forGetter(s -> s.open),
            Move.CODEC.listOf().optionalFieldOf("moves", List.of()).forGetter(s -> List.copyOf(s.moves))
    ).apply(i, (items, open, moves) -> {
        Stock s = new Stock();
        for (Line l : items) if (l.count > 0) s.items.merge(l.item.withCount(1), l.count, Long::sum);
        s.open.putAll(open);
        s.moves.addAll(moves);
        return s;
    }));

    private final Map<ItemStackTemplate, Long> items = new LinkedHashMap<>();
    /** Načaté suroviny v dieloch (z polena ostali tri dosky). */
    private final Map<Material, Integer> open = new EnumMap<>(Material.class);
    private final List<Move> moves = new ArrayList<>();
    private int version;

    public int version() { return version; }
    public List<Move> moves() { return Collections.unmodifiableList(moves); }

    /** Všetky zásoby, najväčšie prvé. */
    public List<Line> lines() {
        List<Line> out = new ArrayList<>();
        items.forEach((k, v) -> out.add(new Line(k, v)));
        out.sort((a, b) -> Long.compare(b.count, a.count));
        return out;
    }

    public long count(ItemStackTemplate item) {
        return items.getOrDefault(item.withCount(1), 0L);
    }

    /** Miesta, ktoré zásoby zaberajú (miesto = jeden štós predmetu). */
    public int slotsUsed() {
        long n = 0;
        for (Map.Entry<ItemStackTemplate, Long> e : items.entrySet()) n += slots(e.getKey(), e.getValue());
        return (int) Math.min(Integer.MAX_VALUE, n);
    }

    public static long slots(ItemStackTemplate item, long count) {
        int max = Math.max(1, item.create().getMaxStackSize());
        return (count + max - 1) / max;
    }

    /** Koľko kusov predmetu sa ešte zmestí pri danej kapacite. */
    public long room(ItemStack stack, int capacity) {
        int max = Math.max(1, stack.getMaxStackSize());
        long have = count(ItemStackTemplate.fromNonEmptyStack(stack));
        long own = (have + max - 1) / max;
        return Math.max(0, (capacity - slotsUsed() + own) * max - have);
    }

    public void add(ItemStackTemplate item, long count, Reason reason, long day) {
        if (count <= 0) return;
        ItemStackTemplate one = item.withCount(1);
        items.merge(one, count, Long::sum);
        moved(day, reason, one, count);
    }

    public void add(ItemStack stack, Reason reason, long day) {
        if (!stack.isEmpty()) add(ItemStackTemplate.fromNonEmptyStack(stack), stack.getCount(), reason, day);
    }

    /** Vezme najviac {@code count} kusov; vráti, koľko naozaj. */
    public long take(ItemStackTemplate item, long count, Reason reason, long day) {
        ItemStackTemplate one = item.withCount(1);
        long have = items.getOrDefault(one, 0L), got = Math.min(have, count);
        if (got <= 0) return 0;
        if (got == have) items.remove(one);
        else items.put(one, have - got);
        moved(day, reason, one, -got);
        return got;
    }

    /** Dostupné diely suroviny vrátane načatých. */
    public long units(Material m) {
        long n = open.getOrDefault(m, 0);
        for (Map.Entry<ItemStackTemplate, Long> e : items.entrySet()) if (m.accepts(e.getKey())) n += e.getValue() * Material.UNITS;
        return n;
    }

    /** Spotrebuje diely suroviny; pri nedostatku nevezme nič. */
    public boolean takeUnits(Material m, int units, long day) {
        int have = open.getOrDefault(m, 0);
        if (have < units) {
            int pieces = Material.pieces(units - have);
            if (units(m) < units) return false;
            for (Line l : lines()) {
                if (pieces <= 0) break;
                if (!m.accepts(l.item)) continue;
                long got = take(l.item, pieces, Reason.BUILDING, day);
                pieces -= (int) got;
                have += (int) got * Material.UNITS;
            }
        }
        open.put(m, have - units);
        version++;
        return true;
    }

    /** Vráti diely zo zbúranej stavby; celé kusy pribudnú do zásob. */
    public void giveUnits(Material m, int units, long day) {
        int have = open.getOrDefault(m, 0) + units;
        if (have >= Material.UNITS) add(new ItemStackTemplate(m.item()), have / Material.UNITS, Reason.RAZED, day);
        open.put(m, have % Material.UNITS);
        version++;
    }

    /** Rovnaké pohyby v jeden deň sa spoja do jedného riadku, inak by stavba zaplnila celý zoznam. */
    private void moved(long day, Reason reason, ItemStackTemplate item, long count) {
        version++;
        for (int i = moves.size() - 1; i >= 0; i--) {
            Move m = moves.get(i);
            if (m.day != day) break;
            if (m.reason == reason && m.item.equals(item) && m.count > 0 == count > 0) {
                moves.remove(i);
                count += m.count;
                break;
            }
        }
        moves.add(new Move(day, reason, item, count));
        if (moves.size() > MAX_MOVES) moves.removeFirst();
    }
}
