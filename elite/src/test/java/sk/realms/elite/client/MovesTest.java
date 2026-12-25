package sk.realms.elite.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import sk.realms.elite.beast.Beast.Breed;

/** Zhoda kódu s vygenerovanými pohybmi, kostrami a zvukmi. */
class MovesTest {
    private static final Path ASSETS = Path.of(System.getProperty("realms.projectDir", "."), "src/main/resources/assets/realms_elite");

    private static JsonObject read(String path) throws Exception { return JsonParser.parseString(Files.readString(ASSETS.resolve(path))).getAsJsonObject(); }

    @Test
    void every_transformation_has_motion_and_sound() throws Exception {
        Set<String> moves = read("player_animations/elita.json").getAsJsonObject("animations").keySet();
        JsonObject sounds = read("sounds.json");
        for (Metamorph.Style s : Metamorph.Style.values()) {
            assertTrue(moves.contains("premena_" + s.key), "animácia " + s.key);
            assertTrue(sounds.has("premena." + s.key), "zvuk " + s.key);
        }
    }

    @Test
    void every_stance_exists() throws Exception {
        Set<String> moves = read("player_animations/elita.json").getAsJsonObject("animations").keySet();
        Matcher m = Pattern.compile("\"([a-z]+_(?:stoj|ide|bezi|vznasa))\"").matcher(Files.readString(Path.of(System.getProperty("realms.projectDir", "."), "src/main/java/sk/realms/elite/client/Poise.java")));
        int found = 0;
        while (m.find()) {
            found++;
            assertTrue(moves.contains(m.group(1)), m.group(1));
        }
        assertTrue(found > 5, "postoje v Poise");
    }

    /** Tvor má všetky pohyby, ktoré si pýta, a každý z nich hýbe len kosťami, ktoré v kostre naozaj sú. */
    @ParameterizedTest
    @EnumSource(Breed.class)
    void beast_moves_fit_its_skeleton(Breed breed) throws Exception {
        Set<String> bones = new HashSet<>();
        for (JsonElement b : read("geckolib/models/entity/" + breed.key() + ".geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) bones.add(b.getAsJsonObject().get("name").getAsString());
        JsonObject moves = read("geckolib/animations/entity/" + breed.key() + ".animation.json").getAsJsonObject("animations");
        assertEquals(breed.flies ? Set.of("stoj", "chod", "beh", "utok", "poklona", "let") : Set.of("stoj", "chod", "beh", "utok", "poklona"), moves.keySet());
        for (var e : moves.entrySet()) for (String bone : e.getValue().getAsJsonObject().getAsJsonObject("bones").keySet()) assertTrue(bones.contains(bone), breed + " " + e.getKey() + ": " + bone);
        for (String file : new String[]{"", "_glowmask"}) assertTrue(Files.exists(ASSETS.resolve("textures/entity/beast/" + breed.key() + file + ".png")));
    }
}
