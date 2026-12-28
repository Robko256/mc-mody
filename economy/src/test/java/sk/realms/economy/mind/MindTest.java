package sk.realms.economy.mind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MindTest {
    private static final String ME = "00000000-0000-0000-0000-0000000000aa";

    private static UUID id(int n) { return new UUID(n * 7919L, n * 104729L); }

    @Test
    void natureComesFromIdAndCanBeRewritten() {
        Mind m = new Mind();
        assertEquals(Mind.born(id(1), Trait.WIT), m.trait(id(1), Trait.WIT));
        int sum = 0;
        for (int i = 0; i < 2_000; i++) sum += Mind.born(id(i), Trait.COURAGE);
        assertEquals(50, sum / 2_000.0, 2);
        m.setTrait(Trait.WIT, 120);
        assertEquals(100, m.trait(id(1), Trait.WIT));
    }

    @Test
    void feelingsFadeByThemselves() {
        Mind m = new Mind();
        m.feel(Emotion.ANGER, 80, "", "", "x", 10);
        assertEquals(80, m.level(Emotion.ANGER, 10));
        assertEquals(40, m.level(Emotion.ANGER, 10 + Emotion.ANGER.half));
        assertEquals(0, m.level(Emotion.ANGER, 60));
        assertTrue(m.prune(60));
    }

    @Test
    void imposedFeelingHoldsThenFadesAndZeroSuppresses() {
        Mind m = new Mind();
        m.feel(Emotion.FEAR, 60, "", "", "x", 0);
        m.impose(Emotion.FEAR, 0, "", "", 5, 0);
        assertEquals(0, m.level(Emotion.FEAR, 3));
        assertTrue(m.felt(3).isEmpty());
        assertTrue(m.level(Emotion.FEAR, 5) > 20, "po uplynutí sa vráti prirodzený strach");
        m.impose(Emotion.LOYALTY, 90, ME, "Pán", -1, 0);
        assertEquals(90, m.level(Emotion.LOYALTY, 5_000));
        m.release(Emotion.LOYALTY);
        assertEquals(0, m.level(Emotion.LOYALTY, 0));
    }

    @Test
    void storeStaysBounded() {
        Mind m = new Mind();
        for (int i = 0; i < 300; i++) {
            m.happen(id(1), Happening.values()[i % Happening.values().length], id(i).toString(), "Človek " + i, i);
        }
        assertTrue(m.feelings.size() <= Mind.FEELINGS && m.memories.size() <= Mind.MEMORIES && m.ties.size() <= Mind.TIES);
        assertTrue(new Gson().toJson(m).length() < 7_000);
        Mind back = new Gson().fromJson(new Gson().toJson(m), Mind.class);
        assertEquals(m.memories.size(), back.memories.size());
        assertEquals(m.level(Emotion.FEAR, 300), back.level(Emotion.FEAR, 300));
    }

    @Test
    void imposedEmotionsAlwaysWinConsent() {
        Offer offer = new Offer(ME, "Pán", 50, 80);
        int plain = 0;
        for (int i = 0; i < 500; i++) {
            Mind m = new Mind();
            if (offer.weigh(id(i), m, 0).verdict() == Offer.Verdict.ACCEPT) plain++;
            assertEquals(offer.weigh(id(i), m, 0), offer.weigh(id(i), m, 0));
            m.impose(Emotion.LOYALTY, 100, ME, "Pán", 3, 0);
            assertEquals(Offer.Verdict.ACCEPT, offer.weigh(id(i), m, 0).verdict());
        }
        assertTrue(plain < 50, "cudzincovi sa na riskantnú ponuku chytí málokto: " + plain);
    }

    @Test
    void sufferingMakesOffersTempting() {
        Offer offer = new Offer(ME, "Pán", 70, 40);
        int calm = 0, hurt = 0, refused = 0, between = 0;
        for (int i = 0; i < 500; i++) {
            Mind m = new Mind();
            var a = offer.weigh(id(i), m, 0).verdict();
            if (a == Offer.Verdict.ACCEPT) calm++;
            if (a == Offer.Verdict.REFUSE) refused++;
            if (a == Offer.Verdict.BARGAIN || a == Offer.Verdict.HESITATE) between++;
            m.feel(Emotion.REVENGE, 80, "", "", "x", 0);
            if (offer.weigh(id(i), m, 0).verdict() == Offer.Verdict.ACCEPT) hurt++;
        }
        assertTrue(hurt > calm * 2 && hurt > 150, calm + " → " + hurt);
        assertTrue(refused > 50 && between > 50, refused + " / " + between);
    }

    @Test
    void boundPersonNeverRefusesAndMemoriesCanBeRewritten() {
        Mind m = new Mind();
        m.grip = new Mind.Grip();
        m.grip.master = ME;
        m.feel(Emotion.ANGER, 100, ME, "Pán", "x", 0);
        assertEquals(Offer.Verdict.ACCEPT, new Offer(ME, "Pán", 0, 100).weigh(id(3), m, 0).verdict());
        m.happen(id(3), Happening.QUARREL, "a", "Ján", 1);
        assertTrue(m.memories.getFirst().under);
        assertTrue(m.alter(m.memories.getFirst().id, Happening.FRIEND.key(), "Ján", "a", 20));
        assertTrue(m.memories.getFirst().altered);
        assertTrue(m.forget(0));
        assertFalse(m.forget(0));
    }

    @Test
    void naturalMoodIsSmallAndForcedIsStrong() {
        Mind m = new Mind();
        for (int d = 0; d < 20; d++) m.happen(id(4), Happening.LOSS, "", "", d);
        assertTrue(m.wellbeing(20) >= -5 && m.wellbeing(20) < 0);
        assertNotEquals(0, m.wellbeing(20));
        m.impose(Emotion.SADNESS, 100, "", "", -1, 20);
        assertTrue(m.wellbeing(20) <= -20);
        assertTrue(m.drive(20) <= -20);
    }

    /** Každá podoba vety, klebety a zážitku má preklad v oboch jazykoch. */
    @org.junit.jupiter.api.Test
    void everySentenceHasText() throws java.io.IOException {
        java.util.List<String> keys = new java.util.ArrayList<>();
        Say.COUNT.forEach((k, n) -> {
            for (int i = 0; i < n; i++) keys.add("realms_economy.mind.say." + k + "." + i);
        });
        for (Rumor.Topic t : Rumor.Topic.values()) {
            String base = "realms_economy.mind.rumor." + t.name().toLowerCase(java.util.Locale.ROOT) + ".";
            for (int i = 1; i <= Rumor.STAGES; i++) keys.add(base + i);
            keys.add(base + "you");
        }
        for (Happening h : Happening.values()) keys.add(h.key());
        for (String lang : java.util.List.of("sk_sk", "en_us")) {
            var o = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of(System.getProperty("realms.projectDir", "."), "src/main/resources/assets/realms_economy/lang/" + lang + ".json"))).getAsJsonObject();
            for (String k : keys) org.junit.jupiter.api.Assertions.assertTrue(o.has(k), lang + " chýba " + k);
        }
    }
}
