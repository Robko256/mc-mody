package sk.realms.civilization.core;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.BlockPos;

/**
 * Bývanie: každá posteľ v území je jedno lôžko. Obyvateľ si posteľ ponechá, kým existuje; kto ju nemá, dostane voľnú
 * posteľ v najbližšej budove, takže domácnosti sa sťahujú spolu. Žiadne „1 obyvateľ za úroveň domu“.
 */
public final class Housing {
    private Housing() {
    }

    public static int assign(Settlement settlement, List<Citizen> citizens) { return assign(settlement, citizens, b -> null); }

    /**
     * Priradí postele. {@code building} povie, v ktorej budove posteľ stojí ({@code null} = mimo stavieb osady).
     * Vráti počet obyvateľov bez postele.
     */
    public static int assign(Settlement settlement, List<Citizen> citizens, Function<BlockPos, Object> building) {
        Set<BlockPos> beds = new HashSet<>(settlement.beds());
        Set<BlockPos> taken = new HashSet<>();
        for (Citizen c : citizens) {
            if (c.home() != null && beds.contains(c.home()) && taken.add(c.home())) continue;
            c.setHome(null);
        }
        Map<BlockPos, Object> where = new HashMap<>();
        Map<Object, Double> near = new HashMap<>();
        for (BlockPos b : beds) {
            Object k = building.apply(b);
            where.put(b, k == null ? "" : k);
            near.merge(where.get(b), b.distSqr(settlement.center()), Math::min);
        }
        List<BlockPos> free = settlement.beds().stream().filter(b -> !taken.contains(b)).distinct()
                .sorted(Comparator.comparingDouble((BlockPos b) -> near.get(where.get(b))).thenComparingDouble(b -> b.distSqr(settlement.center())).thenComparing(BlockPos::asLong))
                .toList();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>(free);
        int homeless = 0;
        for (Citizen c : citizens) {
            if (c.home() != null) continue;
            if (queue.isEmpty()) {
                homeless++;
                continue;
            }
            // Zakladateľský pár býva spolu, ak to ide.
            Object family = c.role() != Role.FOUNDER ? null : citizens.stream().filter(o -> o != c && o.role() == Role.FOUNDER && o.home() != null)
                    .map(o -> where.get(o.home())).findFirst().orElse(null);
            BlockPos bed = family == null ? null : queue.stream().filter(b -> family.equals(where.get(b))).findFirst().orElse(null);
            if (bed == null) bed = queue.removeFirst();
            else queue.remove(bed);
            c.setHome(bed);
        }
        return homeless;
    }

    public static int freeBeds(Settlement settlement, int population) {
        return Math.max(0, settlement.beds().size() - population);
    }
}
