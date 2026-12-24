package sk.realms.civilization.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** Rozhodovanie rodín o sťahovaní a čas cesty vozov. */
class MovingTest {
    private static Citizen person(boolean works, boolean home, int mood) {
        Citizen c = new Citizen(UUID.randomUUID(), UUID.randomUUID(), "A", "B", false, 0, 30, 0, Role.SETTLER);
        if (works) c.setJob(Job.BUILDER);
        if (home) c.setHome(BlockPos.ZERO);
        c.mood = mood;
        return c;
    }

    @Test
    void contentFamilyStays() {
        List<Citizen> family = List.of(person(true, true, 60));
        Moving.Offer same = new Moving.Offer(5, 5, 60, 25);
        assertTrue(Moving.there(family, same, 25) - Moving.here(family) < Moving.INERTIA);
    }

    @Test
    void joblessAndHomelessLeave() {
        List<Citizen> family = List.of(person(false, false, 30));
        assertTrue(Moving.there(family, new Moving.Offer(1, 1, 50, 25), 25) - Moving.here(family) >= Moving.INERTIA);
        assertEquals(-1, Moving.there(family, new Moving.Offer(0, 9, 100, 200), 0));
    }

    @Test
    void betterPayAloneIsBounded() {
        List<Citizen> family = List.of(person(true, true, 50));
        assertTrue(Moving.there(family, new Moving.Offer(9, 9, 50, 200), 0) - Moving.here(family) < Moving.INERTIA);
    }

    @Test
    void travelGrowsWithDistanceAndTradePostIsFaster() {
        Settlement a = new Settlement(UUID.randomUUID(), "", UUID.randomUUID(), "", BlockPos.ZERO, 48, 0), b = new Settlement(UUID.randomUUID(), "", a.owner(), "", new BlockPos(1000, 0, 0), 48, 0);
        long far = Haul.travel(a, b);
        assertEquals(16_000, far);
        b.outlook().kind = SettlementKind.TRADE_POST;
        assertTrue(Haul.travel(a, b) < far);
    }
}
