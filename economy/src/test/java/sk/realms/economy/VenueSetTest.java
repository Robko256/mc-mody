package sk.realms.economy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import sk.realms.economy.content.VenueParts;

/** Vygenerovaná sada podnikov: každý tvar má stav bloku aj model a každý blok má názov v oboch jazykoch. */
class VenueSetTest {
    private static final Path ASSETS = Path.of(System.getProperty("realms.projectDir", "."), "src/main/resources/assets/realms_economy");

    @Test
    void everyPartHasModel() throws IOException {
        assertTrue(VenueParts.all().size() >= 12, "sada je prázdna");
        for (VenueParts.Entry e : VenueParts.all().values()) {
            assertTrue(!e.grids().isEmpty(), e.id() + " nemá žiadny tvar");
            JsonObject variants = JsonParser.parseString(Files.readString(ASSETS.resolve("blockstates/" + e.id() + ".json"))).getAsJsonObject().getAsJsonObject("variants");
            for (String facing : new String[] {"south", "west", "north", "east"}) for (int i = 0; i < e.grids().size(); i++) for (String lit : e.id().equals("biz_lamp") || e.id().equals("biz_glow") ? new String[] {",lit=true", ",lit=false"} : new String[] {""}) {
                String key = "facing=" + facing + ",part=" + i + lit;
                assertTrue(variants.has(key), e.id() + " chýba " + key);
                String model = variants.getAsJsonObject(key).get("model").getAsString();
                assertTrue(Files.exists(ASSETS.resolve("models/" + model.substring("realms_economy:".length()) + ".json")), model);
            }
        }
    }

    @Test
    void everyBlockHasName() throws IOException {
        for (String lang : new String[] {"sk_sk", "en_us"}) {
            JsonObject names = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/" + lang + ".json"))).getAsJsonObject();
            for (String id : VenueParts.all().keySet()) assertTrue(names.has("block.realms_economy." + id), lang + ": " + id);
        }
    }

    @Test
    void collisionGridFitsBlock() {
        for (VenueParts.Entry e : VenueParts.all().values()) for (var g : e.grids()) assertTrue(g.signum() >= 0 && g.bitLength() <= 128, e.id());
        assertEquals("seat", VenueParts.all().get("biz_seat").role());
    }
}
