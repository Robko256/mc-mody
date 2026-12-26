package sk.realms.religion.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import sk.realms.religion.content.Cultist;
import sk.realms.religion.core.God;

/** Každá hodnosť každého boha má model, textúru so svetlom a všetky pohyby, a pohyby hýbu len kosťami, ktoré v kostre naozaj sú. */
class PeopleModelTest {
    private static final Path ASSETS = Path.of(System.getProperty("realms.projectDir", "."), "src/main/resources/assets/realms_religion");

    private static JsonObject read(String path) throws Exception { return JsonParser.parseString(Files.readString(ASSETS.resolve(path))).getAsJsonObject(); }

    @ParameterizedTest
    @EnumSource(God.class)
    void every_rank_has_body_and_moves(God god) throws Exception {
        for (String rank : CultistRenderer.RANK) {
            String n = god.art(rank);
            Set<String> bones = new HashSet<>();
            int faces = 0;
            for (JsonElement e : read("mesh/" + n + ".json").getAsJsonArray("bones")) {
                JsonObject b = e.getAsJsonObject();
                bones.add(b.get("name").getAsString());
                if (b.has("quads")) {
                    assertEquals(0, b.getAsJsonArray("quads").size() % 23, n);
                    faces += b.getAsJsonArray("quads").size() / 23;
                }
            }
            assertTrue(faces > 200 && faces < 4000, n + ": " + faces + " plôch");
            JsonObject moves = read("geckolib/animations/entity/cult/" + n + ".animation.json").getAsJsonObject("animations");
            assertEquals(Set.of("stoj", "gesto", "chod", "klak", "uklon", "zrod"), moves.keySet(), n);
            assertEquals(Cultist.GESTURE_TICKS, moves.getAsJsonObject("gesto").get("animation_length").getAsFloat() * 20, 0.01F, n);
            for (var move : moves.entrySet()) for (String bone : move.getValue().getAsJsonObject().getAsJsonObject("bones").keySet()) assertTrue(bones.contains(bone), n + " " + move.getKey() + ": " + bone);
            for (String file : new String[]{"entity/cult/" + n, "entity/cult/" + n + "_glowmask", "gui/" + n}) assertTrue(Files.exists(ASSETS.resolve("textures/" + file + ".png")), file);
        }
    }
}
