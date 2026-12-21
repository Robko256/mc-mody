package sk.realms.civilization.core;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;

/**
 * Bývanie: každá posteľ v území je jedno lôžko. Obyvateľ si posteľ ponechá, kým existuje; kto ju nemá,
 * dostane voľnú posteľ najbližšie k radnici. Žiadne „1 obyvateľ za úroveň domu“.
 */
public final class Housing {
    private Housing() {
    }

    /** Priradí postele. Vráti počet obyvateľov bez postele. */
    public static int assign(Settlement settlement, List<Citizen> citizens) {
        Set<BlockPos> beds = new HashSet<>(settlement.beds());
        Set<BlockPos> taken = new HashSet<>();
        for (Citizen c : citizens) {
            if (c.home() != null && beds.contains(c.home()) && taken.add(c.home())) continue;
            c.setHome(null);
        }
        List<BlockPos> free = settlement.beds().stream().filter(b -> !taken.contains(b))
                .sorted(Comparator.comparingDouble((BlockPos b) -> b.distSqr(settlement.center())).thenComparing(BlockPos::asLong))
                .toList();
        int next = 0;
        int homeless = 0;
        for (Citizen c : citizens) {
            if (c.home() != null) continue;
            if (next < free.size()) c.setHome(free.get(next++));
            else homeless++;
        }
        return homeless;
    }

    public static int freeBeds(Settlement settlement, int population) {
        return Math.max(0, settlement.beds().size() - population);
    }
}
