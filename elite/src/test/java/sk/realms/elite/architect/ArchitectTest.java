package sk.realms.elite.architect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Happening;
import sk.realms.economy.mind.Mind;
import sk.realms.elite.architect.Architect.Refusal;

class ArchitectTest {
    private static final UUID WHO = UUID.fromString("00000000-0000-0000-0000-000000000007");
    private static final String ID = WHO.toString();

    /** Zadanie zakladateľa: najmenej 10 000 naozaj rôznych snov, v oboch jazykoch. */
    @Test
    void everyDreamReadsDifferently() throws Exception {
        for (String lang : new String[]{"sk_sk", "en_us"}) {
            JsonObject texts;
            try (var in = new InputStreamReader(ArchitectTest.class.getResourceAsStream("/assets/realms_elite/lang/" + lang + ".json"), StandardCharsets.UTF_8)) {
                texts = new Gson().fromJson(in, JsonObject.class);
            }
            Set<String> seen = new HashSet<>();
            for (int i = 0; i < Dream.ALL; i++) {
                Dream d = Dream.of(i);
                assertEquals(i, d.number());
                StringBuilder s = new StringBuilder();
                for (Dream.Part p : Dream.Part.values()) s.append(texts.get("realms_elite.architect.dream." + p.key() + "." + d.get(p)).getAsString()).append(' ');
                seen.add(s.toString());
            }
            assertEquals(19200, seen.size());
        }
    }

    @Test
    void naturalDreamIsAlwaysTheSame() {
        Mind m = new Mind();
        assertEquals(Dream.natural(WHO, m, 12), Dream.natural(WHO, m, 12));
        Set<Dream> week = new HashSet<>();
        for (int d = 0; d < 30; d++) week.add(Dream.natural(WHO, m, d));
        assertTrue(week.size() > 25);
        m.feel(Emotion.SADNESS, 80, "", "", "", 3);
        assertEquals(Emotion.SADNESS, Dream.touches(Dream.natural(WHO, m, 3).motif()));
    }

    @Test
    void closeMotifHurtsMore() {
        Mind m = new Mind();
        Dream d = new Dream(16, 0, 1, 5);
        int plain = d.force(m, 0);
        m.feel(Emotion.SADNESS, 50, "", "", "", 0);
        assertTrue(d.close(m, 0) && d.force(m, 0) > plain);
        Architect.wake(m, d, "good", "bad", 0);
        assertTrue(m.level(Emotion.FEAR, 0) >= plain);
        assertEquals("bad", m.memories.getFirst().key);
    }

    @Test
    void resistanceFollowsMood() {
        Mind m = new Mind();
        int calm = Architect.resistance(WHO, m, 0, false, false);
        assertTrue(Architect.resistance(WHO, m, 0, true, false) < calm);
        assertTrue(Architect.resistance(WHO, m, 0, false, true) > calm);
        m.feel(Emotion.FEAR, 90, "", "", "", 0);
        assertTrue(Architect.resistance(WHO, m, 0, false, false) < calm);
        assertEquals(0, Architect.holds(20, Architect.FIRM));
        assertEquals(400, Architect.holds(20, 30));
        assertTrue(Architect.holds(20, 60) < 400);
    }

    @Test
    void tuningNeverTouchesImposedFeelings() {
        Mind m = new Mind();
        m.feel(Emotion.ANGER, 40, "", "", "", 0);
        m.impose(Emotion.FEAR, 90, "", "", 5, 0);
        assertTrue(Architect.tune(m, Emotion.ANGER, true, 0));
        assertEquals(65, m.level(Emotion.ANGER, 0));
        assertFalse(Architect.tune(m, Emotion.FEAR, false, 0));
        assertFalse(Architect.tune(m, Emotion.AFFECTION, true, 0));
        assertEquals(90, m.level(Emotion.FEAR, 0));
    }

    @Test
    void mindReturnsToWhatItWas() {
        Architect a = new Architect();
        Mind m = new Mind();
        m.happen(WHO, Happening.QUARREL, "x", "Emil", 0);
        int trust = m.tie("x").trust, id = m.memories.getFirst().id, anger = m.level(Emotion.ANGER, 0);
        assertEquals(Refusal.NONE, a.lock(ID, m, id, 0));
        assertTrue(m.memories.isEmpty() && m.level(Emotion.ANGER, 0) < anger);
        assertEquals(Refusal.FULL, a.lock(ID, m, id, 0));
        assertEquals(Refusal.SAME, a.plant(ID, m, Happening.FRIEND, ID, "sám", 0));
        assertEquals(Refusal.NONE, a.plant(ID, m, Happening.OATH_KEPT, "x", "Emil", 0));
        assertNotEquals(trust, m.tie("x").trust);
        assertEquals(Refusal.SAME, a.sane().lock("iný", m, m.memories.getFirst().id, 0));
        a.undo(a.trace(ID, false), m, 7);
        a.undo(a.trace(ID, true), m, 7);
        assertEquals(trust, m.tie("x").trust);
        assertEquals(id, m.memories.getFirst().id);
        assertNull(a.trace(ID, true));
    }

    @Test
    void oldestMindLeavesFirst() {
        Architect a = new Architect();
        for (int i = 0; i < 10; i++) a.enter("m" + i);
        assertEquals(Architect.MINDS, a.minds.size());
        assertEquals("m9", a.chosen);
        assertFalse(a.minds.contains("m0"));
        a.gone("m9");
        assertEquals("m8", a.chosen);
    }
}
