package sk.realms.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Vygenerované súbory sedia so zoznamami, z ktorých hra registruje bloky a postavy. */
class WorldDataTest {
    private static JsonObject json(String path) {
        var in = WorldDataTest.class.getResourceAsStream(path);
        assertNotNull(in, path);
        return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static boolean has(String path) { return WorldDataTest.class.getResource(path) != null; }

    @Test
    void everyBlockHasLookNameAndDrop() {
        JsonObject sk = json("/assets/realms_world/lang/sk_sk.json"), en = json("/assets/realms_world/lang/en_us.json");
        List<String> wrong = new ArrayList<>();
        for (String line : RealmsWorld.list("bloky.txt")) {
            String[] a = line.split(" ");
            if (!has("/assets/realms_world/blockstates/" + a[1] + ".json") || !has("/assets/realms_world/items/" + a[1] + ".json")) wrong.add("vzhľad " + a[1]);
            if (!sk.has("block.realms_world." + a[1]) || !en.has("block.realms_world." + a[1])) wrong.add("meno " + a[1]);
            if (!a[0].equals("leaves") && !a[0].equals("plant") && !has("/data/realms_world/loot_table/blocks/" + a[1] + ".json")) wrong.add("korisť " + a[1]);
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void everyPersonHasModelMovesAndName() {
        JsonObject sk = json("/assets/realms_world/lang/sk_sk.json");
        List<String> all = RealmsWorld.list("postavy.txt");
        assertEquals(36, all.size());
        for (String line : all) {
            String key = line.split(" ")[0];
            assertTrue(has("/assets/realms_world/geckolib/models/entity/" + key + ".geo.json") && has("/assets/realms_world/textures/entity/" + key + ".png"), key);
            JsonObject moves = json("/assets/realms_world/geckolib/animations/entity/" + key + ".animation.json").getAsJsonObject("animations");
            for (String m : List.of("stoj", "chod", "utok")) assertTrue(moves.has(m), key + " " + m);
            assertTrue(sk.has("entity.realms_world." + key), key);
        }
    }

    @Test
    void everyNationHasLandCityAndDungeon() {
        for (String n : List.of("dwarf", "elf", "dusk", "hill", "drake", "orc", "goblin", "sea", "giant", "bird", "fox", "dune")) {
            json("/data/realms_world/worldgen/biome/" + n + ".json");
            json("/data/realms_world/loot_table/chests/" + n + ".json");
            for (String place : List.of("city", "dungeon")) {
                json("/data/realms_world/worldgen/structure/" + n + "_" + place + ".json");
                String folder = place.equals("city") ? "mesto" : "dungeon";
                assertTrue(has("/data/realms_world/structure/" + folder + "/" + n + "_1_1.nbt"), n + " " + place);
            }
        }
    }
}
