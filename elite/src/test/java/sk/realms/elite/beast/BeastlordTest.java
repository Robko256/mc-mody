package sk.realms.elite.beast;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import sk.realms.elite.beast.Beastlord.Aspect;
import sk.realms.elite.beast.Beastlord.Border;
import sk.realms.elite.beast.Beastlord.Command;
import sk.realms.elite.beast.Beastlord.Friend;
import sk.realms.elite.beast.Beastlord.Power;
import sk.realms.elite.beast.Beastlord.Refusal;

class BeastlordTest {
    private static final UUID WHO = UUID.fromString("00000000-0000-0000-0000-000000000007");

    @Test
    void onlyOneHolder() {
        Beastlord b = new Beastlord();
        assertEquals(Refusal.NONE, b.appoint(WHO));
        assertEquals(Refusal.ALREADY, b.appoint(WHO));
        assertEquals(Refusal.TAKEN, b.appoint(new UUID(0, 1)));
        assertEquals(Refusal.NONE, b.dismiss());
        assertEquals(Refusal.EMPTY, b.dismiss());
    }

    @Test
    void homeFreesPointsButNotPlaces() {
        Beastlord b = new Beastlord();
        for (int i = 0; i < 4; i++) b.join("a", "n" + i, 5, 0);
        assertEquals(20, b.points());
        assertEquals(Refusal.LIMIT, b.room(5));
        assertEquals(Refusal.NONE, b.room(4));
        Friend f = b.pack.getFirst();
        b.home(f, "{}", 40);
        assertEquals(15, b.points());
        b.join("b", "x", 5, 0);
        b.join("b", "y", 4, 0);
        assertEquals(Refusal.LIMIT, b.call(f));
        for (int i = b.pack.size(); i < Beastlord.PACK; i++) b.home(b.join("c", "z", 1, 0), "{}", 100);
        assertEquals(Refusal.PACK, b.room(0));
    }

    /** Po návrate z domu platí len nové telo. */
    @Test
    void oldBodyIsNeverValidAgain() {
        Beastlord b = new Beastlord();
        Friend f = b.join("a", "n", 1, 0);
        int old = f.body;
        assertTrue(b.valid(f.id, old));
        b.home(f, "{}", 100);
        assertFalse(b.valid(f.id, old));
        assertEquals(Refusal.NONE, b.call(f));
        assertFalse(b.valid(f.id, old));
        assertTrue(b.valid(f.id, f.body));
        b.leave(f, true);
        assertFalse(b.valid(f.id, f.body));
        assertNotEquals(f.id, b.join("a", "n", 1, 0).id);
    }

    @Test
    void recordSurvivesSaving() {
        Beastlord b = new Beastlord();
        b.appoint(WHO);
        b.home(b.join("a", "n", 2, 3), "{Health:4f}", 30);
        Beastlord c = new Gson().fromJson(new Gson().toJson(b), Beastlord.class).sane();
        assertTrue(c.is(WHO));
        assertEquals("{Health:4f}", c.pack.getFirst().saved);
        assertNotEquals(c.pack.getFirst().id, c.join("b", "m", 1, 0).id);
    }

    @Test
    void borderEndsWithTimeAndDistance() {
        Border n = new Border();
        n.world = "w";
        n.until = 100;
        assertTrue(n.holds("w", 30, 0, 0, 50));
        assertFalse(n.holds("w", 34, 0, 0, 50));
        assertFalse(n.holds("w", 0, 0, 0, 100));
        assertFalse(n.holds("x", 0, 0, 0, 50));
    }

    /** Každá moc, aspekt, rozkaz a odmietnutie má text v oboch jazykoch a obrázok. */
    @Test
    void everythingHasTextAndIcon() throws Exception {
        for (String lang : new String[]{"sk_sk", "en_us"}) {
            JsonObject t;
            try (var in = new InputStreamReader(getClass().getResourceAsStream("/assets/realms_elite/lang/" + lang + ".json"), StandardCharsets.UTF_8)) {
                t = new Gson().fromJson(in, JsonObject.class);
            }
            for (Power p : Power.values()) for (String s : new String[]{"", ".short", ".text"}) has(t, lang, "power." + p.key() + s);
            for (Aspect a : Aspect.values()) for (String s : new String[]{"", ".text", ".weak"}) has(t, lang, "aspect." + a.key() + s);
            for (Command c : Command.values()) for (String s : new String[]{"", ".short"}) has(t, lang, "command." + c.key() + s);
            for (Refusal r : Refusal.values()) if (r != Refusal.NONE) has(t, lang, "refusal." + r.name().toLowerCase(java.util.Locale.ROOT));
            for (int i = 0; i < 24; i++) has(t, lang, "name." + i);
        }
        for (Power p : Power.values()) icon(p.key());
        for (Aspect a : Aspect.values()) icon(a.key());
        for (Command c : Command.values()) icon(c.key());
    }

    private static void has(JsonObject t, String lang, String key) { assertTrue(t.has("realms_elite.beast." + key), lang + ": chýba " + key); }

    private static void icon(String name) { assertTrue(BeastlordTest.class.getResource("/assets/realms_elite/textures/gui/beast/" + name + ".png") != null, "chýba obrázok " + name); }
}
