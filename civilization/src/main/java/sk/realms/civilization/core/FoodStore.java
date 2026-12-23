package sk.realms.civilization.core;

import java.util.List;

/**
 * Denná spotreba jedla zo skladu. Hodnota jedla = výživa podľa vanilla (chlieb 5, pečené mäso 8…).
 * Berie sa od najmenej výživného jedla, aby sa lepšie jedlo šetrilo; nikdy sa nevezme viac kusov, než leží v sklade.
 */
public final class FoodStore {
    private FoodStore() {
    }

    /** Jeden slot skladu s jedlom: výživa jedného kusu a počet kusov. {@code taken} vyplní {@link #consume}. */
    public static final class Slot {
        final int nutrition;
        final int count;
        int taken;

        public Slot(int nutrition, int count) {
            this.nutrition = Math.max(0, nutrition);
            this.count = Math.max(0, count);
        }

        public int taken() {
            return taken;
        }
    }

    public static long total(List<Slot> slots) {
        long sum = 0;
        for (Slot s : slots) sum += (long) s.nutrition * s.count;
        return sum;
    }

    /**
     * Odoberie výživu {@code need}. Vráti skutočne zjedenú výživu (môže byť o niečo viac kvôli celým kusom,
     * alebo menej, ak jedlo nestačí). Počty kusov na odobratie sú v {@link Slot#taken()}.
     */
    public static long consume(List<Slot> slots, long need) {
        long eaten = 0;
        List<Slot> order = slots.stream().filter(s -> s.nutrition > 0 && s.count > 0)
                .sorted((a, b) -> Integer.compare(a.nutrition, b.nutrition)).toList();
        for (Slot s : order) {
            while (eaten < need && s.taken < s.count) {
                s.taken++;
                eaten += s.nutrition;
            }
            if (eaten >= need) break;
        }
        return eaten;
    }

    /** Na koľko celých dní stačí jedlo pre daný počet obyvateľov (desatiny dňa ×10). */
    public static long daysTenths(long nutrition, int population, int perCitizen) {
        if (population <= 0 || perCitizen <= 0) return -1;
        return nutrition * 10 / ((long) population * perCitizen);
    }
}
