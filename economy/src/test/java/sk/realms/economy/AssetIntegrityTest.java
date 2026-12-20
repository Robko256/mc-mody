package sk.realms.economy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Overí, že každý blokový model odkazuje na existujúcu PNG textúru so štandardnou hustotou 16 px/blok. */
class AssetIntegrityTest {
    private static final Path ASSETS = Path.of(System.getProperty("realms.projectDir", "."), "src/main/resources/assets/realms_economy");

    @Test
    void modelsReferenceExistingTextures() throws IOException {
        try (Stream<Path> models = Files.walk(ASSETS.resolve("models"))) {
            for (Path model : models.filter(p -> p.toString().endsWith(".json")).toList()) {
                JsonObject json = JsonParser.parseString(Files.readString(model)).getAsJsonObject();
                if (!json.has("textures")) continue;
                int[] size = json.has("texture_size")
                        ? new int[] {json.getAsJsonArray("texture_size").get(0).getAsInt(), json.getAsJsonArray("texture_size").get(1).getAsInt()}
                        : new int[] {16, 16};
                for (var entry : json.getAsJsonObject("textures").entrySet()) {
                    String ref = entry.getValue().getAsString();
                    if (ref.startsWith("#") || !ref.startsWith("realms_economy:")) continue;
                    Path png = ASSETS.resolve("textures").resolve(ref.substring("realms_economy:".length()) + ".png");
                    assertTrue(Files.exists(png), model + " -> chýba " + png);
                    var img = ImageIO.read(png.toFile());
                    assertEquals(size[0], img.getWidth(), "šírka textúry nesedí s texture_size: " + png);
                    assertEquals(size[1], img.getHeight(), "výška textúry nesedí s texture_size: " + png);
                }
            }
        }
    }
}
