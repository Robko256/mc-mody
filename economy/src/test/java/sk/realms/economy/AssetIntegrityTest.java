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
                    // od 26.1 môže byť textúra aj objekt {sprite, force_translucent}
                    String ref = entry.getValue().isJsonObject() ? entry.getValue().getAsJsonObject().get("sprite").getAsString() : entry.getValue().getAsString();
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

    /** Minecraft odmietne model s kockou mimo -16..32 – v hre by bola fialovo-čierna kocka. */
    @Test
    void modelElementsStayInsideAllowedRange() throws IOException {
        try (Stream<Path> models = Files.walk(ASSETS.resolve("models"))) {
            for (Path model : models.filter(p -> p.toString().endsWith(".json")).toList()) {
                JsonObject json = JsonParser.parseString(Files.readString(model)).getAsJsonObject();
                if (!json.has("elements")) continue;
                for (var el : json.getAsJsonArray("elements")) {
                    for (String key : new String[]{"from", "to"}) {
                        for (var v : el.getAsJsonObject().getAsJsonArray(key)) {
                            float f = v.getAsFloat();
                            org.junit.jupiter.api.Assertions.assertTrue(f >= -16 && f <= 32, model + ": súradnica " + f + " mimo -16..32");
                        }
                    }
                }
            }
        }
    }

    @Test
    void slovakAndEnglishTranslationsHaveSameKeys() throws IOException {
        JsonObject sk = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/sk_sk.json"))).getAsJsonObject();
        JsonObject en = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/en_us.json"))).getAsJsonObject();
        assertEquals(sk.keySet(), en.keySet(), "sk_sk a en_us majú rozdielne kľúče");
    }

    @Test
    void everyItemDefinitionPointsToExistingModel() throws IOException {
        try (Stream<Path> items = Files.list(ASSETS.resolve("items"))) {
            for (Path item : items.toList()) {
                java.util.List<String> models = new java.util.ArrayList<>();
                collectModels(JsonParser.parseString(Files.readString(item)).getAsJsonObject().getAsJsonObject("model"), models);
                assertTrue(!models.isEmpty(), item + " nemá žiadny model");
                for (String model : models) {
                    assertTrue(model.startsWith("realms_economy:"), item + " -> " + model);
                    Path json = ASSETS.resolve("models").resolve(model.substring("realms_economy:".length()) + ".json");
                    assertTrue(Files.exists(json), item + " -> chýba " + json);
                }
            }
        }
    }

    /** Prejde aj vetvy „select“ (napr. farby karty) a pozbiera všetky odkazy na modely. */
    private static void collectModels(com.google.gson.JsonElement node, java.util.List<String> out) {
        if (node == null) return;
        if (node.isJsonArray()) {
            for (var e : node.getAsJsonArray()) collectModels(e, out);
        } else if (node.isJsonObject()) {
            JsonObject o = node.getAsJsonObject();
            if (o.has("type") && "minecraft:model".equals(o.get("type").getAsString())) out.add(o.get("model").getAsString());
            for (var e : o.entrySet()) if (e.getValue().isJsonObject() || e.getValue().isJsonArray()) collectModels(e.getValue(), out);
        }
    }
}
