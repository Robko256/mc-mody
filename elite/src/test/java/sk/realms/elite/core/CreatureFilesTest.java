package sk.realms.elite.core;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Tvor bez modelu alebo pohybu zhodí hráčovi celú hru, preto má každý druh svoje súbory a snímky pohybu idú podľa času. */
class CreatureFilesTest {
    private static JsonObject read(String path) throws Exception {
        try (var in = CreatureFilesTest.class.getResourceAsStream("/assets/realms_elite/" + path)) {
            assertNotNull(in, "chýba " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    void everyCreatureHasItsFiles() throws Exception {
        List<String> models = new ArrayList<>();
        for (Senti k : Senti.values()) models.add(k.model());
        for (Akuma k : Akuma.values()) {
            models.add(k.model());
            if (k.gendered()) models.add(k.model() + "_b");
        }
        for (String m : models) {
            read("geckolib/models/entity/" + m + ".geo.json");
            assertNotNull(CreatureFilesTest.class.getResource("/assets/realms_elite/textures/entity/" + m + ".png"), "chýba textúra " + m);
            JsonObject moves = read("geckolib/animations/entity/" + m + ".animation.json").getAsJsonObject("animations");
            assertTrue(moves.has("pokoj") && moves.has("moc"), m + " nemá pohyb");
            for (Map.Entry<String, JsonElement> move : moves.entrySet()) ordered(m + "/" + move.getKey(), move.getValue().getAsJsonObject());
        }
    }

    private static void ordered(String name, JsonObject move) {
        if (!move.has("bones")) return;
        for (var bone : move.getAsJsonObject("bones").entrySet()) for (var channel : bone.getValue().getAsJsonObject().entrySet()) {
            if (!channel.getValue().isJsonObject()) continue;
            double last = -1;
            for (String key : channel.getValue().getAsJsonObject().keySet()) {
                if (!Character.isDigit(key.charAt(0))) break;
                double at = Double.parseDouble(key);
                assertTrue(at > last, name + ": snímky kosti " + bone.getKey() + " nejdú podľa času");
                last = at;
            }
        }
    }
}
