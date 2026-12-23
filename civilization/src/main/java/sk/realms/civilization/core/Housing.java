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
            // Rodina býva spolu, ak to ide.
            Object family = null;
            if (c.partner != null || !c.parents.isEmpty() || c.role() == Role.FOUNDER) for (Citizen o : citizens) if (o != c && o.home() != null && close(c, o)) {
                family = where.get(o.home());
                if (queue.stream().map(where::get).anyMatch(family::equals)) break;
            }
            Object at = family;
            BlockPos bed = family == null ? null : queue.stream().filter(b -> at.equals(where.get(b))).findFirst().orElse(null);
            if (bed == null) bed = queue.removeFirst();
            else queue.remove(bed);
            c.setHome(bed);
        }
        return homeless;
    }

    /** Partner, rodič alebo nedospelé dieťa; zakladatelia sa rátajú ako rodina vždy. */
    static boolean close(Citizen a, Citizen b) {
        if (b.id().equals(a.partner) || a.role() == Role.FOUNDER && b.role() == Role.FOUNDER) return true;
        return a.child() && a.parents.contains(b.id()) || b.child() && b.parents.contains(a.id());
    }

    /**
     * Presťahuje partnerov a nedospelé deti pod jednu strechu: na voľnú posteľ, inak výmenou s niekým, kto tam nikoho blízkeho nemá.
     */
    public static void reunite(Settlement settlement, List<Citizen> citizens, Function<BlockPos, Object> building) {
        Map<BlockPos, Citizen> sleeper = new HashMap<>();
        Map<Object, List<Citizen>> living = new HashMap<>();
        Map<Object, List<BlockPos>> bedsOf = new HashMap<>();
        for (BlockPos b : settlement.beds()) if (building.apply(b) != null) bedsOf.computeIfAbsent(building.apply(b), k -> new java.util.ArrayList<>()).add(b);
        Map<java.util.UUID, Citizen> byId = new HashMap<>();
        for (Citizen c : citizens) {
            byId.put(c.id(), c);
            if (c.home() == null) continue;
            sleeper.put(c.home(), c);
            if (building.apply(c.home()) != null) living.computeIfAbsent(building.apply(c.home()), k -> new java.util.ArrayList<>()).add(c);
        }
        for (Citizen c : citizens) {
            Citizen to = c.partner != null && c.id().compareTo(c.partner) < 0 ? byId.get(c.partner) : null;
            if (c.child()) for (java.util.UUID p : c.parents) if (byId.get(p) != null) to = byId.get(p);
            if (to == null || c.home() == null || to.home() == null) continue;
            Object from = building.apply(c.home()), goal = building.apply(to.home());
            if (goal == null || goal.equals(from)) continue;
            if (move(c, goal, bedsOf, living, sleeper, building) || c.child() || from == null) continue;
            move(to, from, bedsOf, living, sleeper, building);
        }
    }

    private static boolean move(Citizen c, Object goal, Map<Object, List<BlockPos>> bedsOf, Map<Object, List<Citizen>> living, Map<BlockPos, Citizen> sleeper, Function<BlockPos, Object> building) {
        BlockPos old = c.home();
        Object from = building.apply(old);
        for (BlockPos b : bedsOf.getOrDefault(goal, List.of())) if (!sleeper.containsKey(b)) {
            sleeper.remove(old);
            sleeper.put(b, c);
            c.setHome(b);
            if (from != null) living.get(from).remove(c);
            living.computeIfAbsent(goal, k -> new java.util.ArrayList<>()).add(c);
            return true;
        }
        for (Citizen o : living.getOrDefault(goal, List.of())) {
            if (living.get(goal).stream().anyMatch(x -> x != o && close(o, x)) || close(o, c)) continue;
            BlockPos b = o.home();
            o.setHome(old);
            c.setHome(b);
            sleeper.put(old, o);
            sleeper.put(b, c);
            living.get(goal).remove(o);
            living.get(goal).add(c);
            if (from != null) {
                living.get(from).remove(c);
                living.get(from).add(o);
            }
            return true;
        }
        return false;
    }

    public static int freeBeds(Settlement settlement, int population) {
        return Math.max(0, settlement.beds().size() - population);
    }
}
