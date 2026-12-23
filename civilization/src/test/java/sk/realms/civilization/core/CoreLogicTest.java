package sk.realms.civilization.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class CoreLogicTest {
    private static Settlement settlement() {
        return new Settlement(UUID.randomUUID(), "", UUID.randomUUID(), "Simon", new BlockPos(0, 64, 0), 48, 0);
    }

    private static Citizen citizen(Settlement s, boolean female) {
        return new Citizen(UUID.randomUUID(), s.id(), "Anna", "Kováčová", female, 1, 25, 0, Role.FOUNDER);
    }

    @Test
    void territoryIsSquareAroundTownHall() {
        Settlement s = settlement();
        assertTrue(s.contains(new BlockPos(48, -20, -48)));
        assertFalse(s.contains(new BlockPos(49, 64, 0)));
        assertTrue(s.overlaps(new BlockPos(96, 64, 0), 48));
        assertFalse(s.overlaps(new BlockPos(97, 64, 0), 48));
    }

    @Test
    void namesAreSanitized() {
        assertEquals("Nové Mesto", Settlement.sanitizeName("  Nové §cMesto\n "));
        assertEquals(Settlement.MAX_NAME, Settlement.sanitizeName("x".repeat(100)).length());
        assertEquals("Kováčová", Names.feminine("Kováč"));
        assertEquals("Malá", Names.feminine("Malý"));
        assertEquals("Lipová", Names.feminine("Lipa"));
        assertEquals("Strnisková", Names.feminine("Strnisko"));
    }

    @Test
    void housingKeepsBedsAndPrefersBedsNearTownHall() {
        Settlement s = settlement();
        Citizen a = citizen(s, true), b = citizen(s, false), c = citizen(s, true);
        BlockPos far = new BlockPos(40, 64, 40), near = new BlockPos(2, 64, 0), mid = new BlockPos(10, 64, 0);
        s.beds().addAll(List.of(far, near));
        a.setHome(far);
        int homeless = Housing.assign(s, List.of(a, b, c));
        assertEquals(far, a.home(), "Obyvateľ prišiel o svoju posteľ");
        assertEquals(near, b.home());
        assertNull(c.home());
        assertEquals(1, homeless);
        s.beds().remove(far);
        s.beds().add(mid);
        Housing.assign(s, List.of(a, b, c));
        assertEquals(mid, a.home());
        assertNull(c.home());
        assertNotEquals(a.home(), b.home());
    }

    @Test
    void foundersMoveIntoOneBuildingTogether() {
        Settlement s = settlement();
        Citizen a = citizen(s, true), b = citizen(s, false);
        BlockPos single = new BlockPos(2, 64, 0), h1 = new BlockPos(20, 64, 0), h2 = new BlockPos(30, 64, 0);
        s.beds().addAll(List.of(single, h1, h2));
        a.setHome(h1);
        Housing.assign(s, List.of(a, b), p -> p.equals(single) ? "A" : "B");
        assertEquals(h2, b.home(), "Pár nebýva v jednom dome");
    }

    @Test
    void siteQueueMovesOnlyWithinOneSettlement() {
        CivilizationState state = new CivilizationState();
        Settlement s = settlement();
        Site a = new Site(UUID.randomUUID(), s.id(), "x", BlockPos.ZERO, net.minecraft.core.Direction.SOUTH), other = new Site(UUID.randomUUID(), UUID.randomUUID(), "x", BlockPos.ZERO, net.minecraft.core.Direction.SOUTH),
                b = new Site(UUID.randomUUID(), s.id(), "x", BlockPos.ZERO, net.minecraft.core.Direction.SOUTH);
        state.sites().addAll(List.of(a, other, b));
        assertTrue(state.moveSite(b, -1));
        assertEquals(List.of(b, a), state.sitesOf(s.id()));
        assertFalse(state.moveSite(b, -1));
        assertEquals(other, state.sites().get(1));
    }

    @Test
    void foodIsEatenCheapestFirstAndNeverOverdrawn() {
        FoodStore.Slot bread = new FoodStore.Slot(5, 3), beef = new FoodStore.Slot(8, 2), apple = new FoodStore.Slot(4, 1);
        List<FoodStore.Slot> slots = List.of(beef, bread, apple);
        assertEquals(35, FoodStore.total(slots));
        long eaten = FoodStore.consume(slots, 12);
        assertEquals(14, eaten);
        assertEquals(1, apple.taken());
        assertEquals(2, bread.taken());
        assertEquals(0, beef.taken());
        FoodStore.Slot few = new FoodStore.Slot(5, 1);
        assertEquals(5, FoodStore.consume(List.of(few), 100));
        assertEquals(1, few.taken());
        assertEquals(25, FoodStore.daysTenths(15, 1, 6));
        assertEquals(-1, FoodStore.daysTenths(15, 0, 6));
    }

    @Test
    void migrationNeedsOpenBedWarehouseAndFood() {
        Settlement s = settlement();
        s.setLastArrivalDay(0);
        assertEquals(Migration.Status.NO_FREE_BED, Migration.decide(s, 2, 1000, 1, 6, 2, 200));
        s.beds().addAll(List.of(new BlockPos(1, 64, 0), new BlockPos(2, 64, 0), new BlockPos(3, 64, 0)));
        assertEquals(Migration.Status.NO_WAREHOUSE, Migration.decide(s, 2, 1000, 1, 6, 2, 200));
        s.warehouses().add(new BlockPos(4, 64, 0));
        assertEquals(Migration.Status.NOT_ENOUGH_FOOD, Migration.decide(s, 2, 35, 1, 6, 2, 200));
        assertEquals(Migration.Status.ARRIVES, Migration.decide(s, 2, 36, 1, 6, 2, 200));
        assertEquals(Migration.Status.ALREADY_TODAY, Migration.decide(s, 2, 36, 0, 6, 2, 200));
        assertEquals(Migration.Status.POPULATION_CAP, Migration.decide(s, 2, 36, 1, 6, 2, 2));
        s.setMigrationOpen(false);
        assertEquals(Migration.Status.CLOSED, Migration.decide(s, 2, 36, 1, 6, 2, 200));
        s.setTownHall(false);
        assertEquals(Migration.Status.NO_TOWN_HALL, Migration.decide(s, 2, 36, 1, 6, 2, 200));
    }

    @Test
    void ageGrowsHalfYearPerDay() {
        Citizen c = citizen(settlement(), false);
        assertEquals(25, c.age(0));
        assertEquals(25, c.age(47_999));
        assertEquals(26, c.age(48_000));
        assertEquals(25 + 3, c.age(72_000 * 2)); // 2 h hrania = 3 roky
    }

    @Test
    void problemsExplainWhatIsWrong() {
        Settlement s = settlement();
        List<Problem.Entry> p = Problem.collect(s, 2, 0, -1, 0, 2);
        assertTrue(p.contains(new Problem.Entry(Problem.NO_WAREHOUSE, 0)));
        assertTrue(p.contains(new Problem.Entry(Problem.HOMELESS, 2)));
        s.warehouses().add(new BlockPos(1, 64, 1));
        p = Problem.collect(s, 0, 0, 15, 10, 2);
        assertEquals(List.of(new Problem.Entry(Problem.LOW_FOOD, 1)), p);
        assertEquals(List.of(new Problem.Entry(Problem.NO_FOOD, 0)), Problem.collect(s, 0, 0, 0, 10, 2));
        p = Problem.collect(s, 0, 3, 0, 0, 2);
        assertTrue(p.contains(new Problem.Entry(Problem.HUNGRY, 3)) && p.contains(new Problem.Entry(Problem.WAREHOUSE_FULL, 0)));
    }

    @Test
    void stateRoundTripsThroughCodecAndRepairs() {
        CivilizationState state = new CivilizationState();
        Settlement s = settlement();
        s.setName("Lipová");
        s.beds().add(new BlockPos(3, 64, 3));
        state.addSettlement(s);
        Citizen a = citizen(s, true);
        a.setHome(new BlockPos(3, 64, 3));
        a.setBody(UUID.randomUUID());
        a.setHungry(true);
        state.addCitizen(a);
        state.addCitizen(citizen(s, false));
        assertThrows(IllegalStateException.class, () -> state.addCitizen(a));
        state.setLastProcessedDay(7);
        var json = CivilizationState.CODEC.encodeStart(JsonOps.INSTANCE, state).getOrThrow();
        CivilizationState back = CivilizationState.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(7, back.lastProcessedDay());
        Settlement r = back.settlement(s.id());
        assertNotNull(r);
        assertEquals("Lipová", r.name());
        assertEquals(2, back.citizensOf(r).size());
        Citizen ra = back.citizen(a.id());
        assertEquals(a.home(), ra.home());
        assertEquals(a.body(), ra.body());
        assertTrue(ra.hungry());
        // obyvateľ bez osady sa pri načítaní zahodí
        json.getAsJsonObject().getAsJsonArray("settlements").remove(0);
        assertEquals(0, CivilizationState.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().citizenCount());
    }

    @Test
    void zoneGrowsRipensAndStartsAgain() {
        Zone z = new Zone(UUID.randomUUID(), ZoneUse.WHEAT, 9, 9, 0, 2);
        assertEquals(80, z.area());
        assertEquals(24_000 * ZoneUse.WHEAT.days(), z.full(100));
        assertEquals(z.full(100) / 2, z.full(200));
        assertTrue(z.overlaps(9, 9, 20, 20));
        assertFalse(z.overlaps(10, 2, 20, 9));
        z.cells = 80;
        z.startGrowing();
        z.growth = z.full(100) / 4;
        assertEquals(25, z.percent(100));
        z.show();
        z.ripen();
        assertTrue(z.stale() && z.working && z.ripe == 80);
        z.cursor = 40;
        assertEquals(50, z.percent(100));
        z.show();
        assertFalse(z.stale());
    }

    @Test
    void outputGrowsWithPracticeAndDropsWithHunger() {
        Citizen c = citizen(settlement(), true);
        c.setJob(Job.FARMER);
        assertEquals(75, c.output());
        c.setSkill(Job.FARMER, 100);
        assertEquals(125, c.output());
        c.setCheer(true);
        assertEquals(137, c.output());
        c.setCheer(false);
        c.setHungry(true);
        assertEquals(62, c.output());
        c.setJob(Job.COOK);
        c.setHungry(false);
        assertEquals(75, c.output());
    }

    @Test
    void biggerTownAttractsMorePeople() {
        assertEquals(1, Migration.arrivals(0));
        assertEquals(3, Migration.arrivals(50));
        assertEquals(10, Migration.arrivals(1000));
    }
}
