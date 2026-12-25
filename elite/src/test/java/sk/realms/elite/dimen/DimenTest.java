package sk.realms.elite.dimen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import sk.realms.elite.dimen.Dimen.Access;
import sk.realms.elite.dimen.Dimen.End;
import sk.realms.elite.dimen.Dimen.Refusal;

class DimenTest {
    private static final String NETHER = "minecraft:the_nether";

    private static End end(String world, int x) { return new End(world, x, 64, 0, 0, 0); }

    private static Dimen.Gate pair(Dimen d, String to) {
        d.build(end(Dimen.OVERWORLD, 0));
        return d.build(end(to, 100));
    }

    @Test
    void onlyOneHolder() {
        Dimen d = new Dimen();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        assertEquals(Refusal.NONE, d.appoint(a));
        assertEquals(Refusal.ALREADY, d.appoint(a));
        assertEquals(Refusal.TAKEN, d.appoint(b));
        assertEquals(Refusal.NONE, d.dismiss());
        assertEquals(Refusal.EMPTY, d.dismiss());
        assertEquals(Refusal.NONE, d.appoint(b));
    }

    @Test
    void secondUseJoinsTheSameGate() {
        Dimen d = new Dimen();
        Dimen.Gate first = d.build(end(Dimen.OVERWORLD, 0));
        assertFalse(first.works());
        assertEquals(first, d.build(end(NETHER, 50)));
        assertTrue(first.works() && first.across());
        assertEquals(2, first.cost());
        assertNull(d.pending());
    }

    @Test
    void strengthIsNeverExceeded() {
        Dimen d = new Dimen();
        for (int i = 0; i < 4; i++) assertNotNull(pair(d, NETHER));
        assertNotNull(pair(d, Dimen.OVERWORLD));
        assertEquals(9, d.load());
        // Základ sa ešte zmestí, spojenie do iného sveta už nie; do toho istého áno.
        assertNotNull(d.build(end(Dimen.OVERWORLD, 0)));
        assertNull(d.build(end(NETHER, 5)));
        assertNotNull(d.build(end(Dimen.OVERWORLD, 100)));
        assertEquals(Dimen.STRENGTH, d.load());
        assertNull(d.build(end(Dimen.OVERWORLD, 0)));
        assertEquals(Refusal.STRENGTH, d.access(d.gates.getFirst().id, Access.PUBLIC));
        assertEquals(Refusal.NONE, d.access(d.gates.getFirst().id, Access.ELITE));
        assertEquals(Dimen.STRENGTH, d.load());
    }

    @Test
    void anchorReachesSixteenBlocksInItsWorldOnly() {
        Dimen d = new Dimen();
        d.anchors.add(Dimen.spot(NETHER, -10, 70, 5));
        assertTrue(d.anchored(NETHER, 5, 70, 5.5));
        assertFalse(d.anchored(NETHER, 7, 70, 5.5));
        assertFalse(d.anchored(Dimen.OVERWORLD, -10, 70, 5));
    }

    @Test
    void savedAndLoaded() {
        Dimen d = new Dimen();
        UUID who = UUID.randomUUID();
        d.appoint(who);
        Dimen.Gate g = pair(d, NETHER);
        d.toll(g.id, 99_999_999);
        d.rename(g.id, " §4Prístav, ktorý má priveľmi dlhé meno ");
        d.visit(who, NETHER);
        Gson gson = new Gson();
        Dimen back = gson.fromJson(gson.toJson(d), Dimen.class).sane();
        assertTrue(back.is(who) && back.knows(who, NETHER) && !back.knows(who, "minecraft:the_end"));
        assertEquals(Dimen.MAX_TOLL, back.gates.getFirst().toll);
        assertEquals(Dimen.NAME, back.gates.getFirst().name.length());
        assertFalse(back.gates.getFirst().name.contains("§"));
        assertTrue(back.build(end(NETHER, 1)).id > g.id);
    }

    @Test
    void tollIsNeverNegative() {
        Dimen d = new Dimen();
        Dimen.Gate g = pair(d, NETHER);
        d.toll(g.id, -5);
        assertEquals(0, g.toll);
        assertEquals(Refusal.EMPTY, d.toll(999, 5));
    }
}
