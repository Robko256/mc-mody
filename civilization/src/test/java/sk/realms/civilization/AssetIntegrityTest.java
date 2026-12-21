package sk.realms.civilization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import sk.realms.civilization.core.Migration;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.world.CivilizationService;

/** Kontrola aktív: preklady SK = EN, každý použitý kľúč existuje, modely a textúry sú na mieste. */
class AssetIntegrityTest {
    private static final Path ROOT = Path.of(System.getProperty("realms.projectDir", "."));
    private static final Path ASSETS = ROOT.resolve("src/main/resources/assets/realms_civilization");

    private static JsonObject json(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    @Test
    void languagesMatchAndCoverCode() throws IOException {
        JsonObject skLang = json(ASSETS.resolve("lang/sk_sk.json"));
        JsonObject en = json(ASSETS.resolve("lang/en_us.json"));
        assertEquals(skLang.keySet(), en.keySet());
        Pattern key = Pattern.compile("\"(realms_civilization\\.[a-z_.]+)\"");
        try (Stream<Path> files = Files.walk(ROOT.resolve("src/main/java"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                Matcher m = key.matcher(Files.readString(f));
                while (m.find()) {
                    String k = m.group(1);
                    if (k.endsWith(".")) continue;
                    assertTrue(skLang.has(k), "Chýba preklad " + k + " (" + f.getFileName() + ")");
                }
            }
        }
        for (String p : new String[]{"no_town_hall", "no_warehouse", "homeless", "hungry", "no_food", "low_food", "warehouse_full"}) {
            assertTrue(skLang.has("realms_civilization.problem." + p));
        }
        for (Migration.Status st : Migration.Status.values()) {
            assertTrue(json(ASSETS.resolve("lang/sk_sk.json")).has(st.translationKey()), "Chýba preklad " + st.translationKey());
        }
        for (Role r : Role.values()) {
            assertTrue(json(ASSETS.resolve("lang/sk_sk.json")).has(r.translationKey(true)) && json(ASSETS.resolve("lang/sk_sk.json")).has(r.translationKey(false)));
        }
    }

    @Test
    void modelsAndTexturesExist() {
        for (String b : new String[]{"town_hall", "warehouse"}) {
            assertTrue(Files.isRegularFile(ASSETS.resolve("blockstates/" + b + ".json")));
            assertTrue(Files.isRegularFile(ASSETS.resolve("models/block/" + b + ".json")));
            assertTrue(Files.isRegularFile(ASSETS.resolve("textures/block/" + b + ".png")));
            assertTrue(Files.isRegularFile(ASSETS.resolve("items/" + b + ".json")));
        }
        assertTrue(Files.isRegularFile(ASSETS.resolve("textures/item/chronicle.png")));
        assertTrue(Files.isRegularFile(ASSETS.resolve("textures/gui/town_hall.png")));
        for (int i = 0; i < CivilizationService.SKINS; i++) {
            assertTrue(Files.isRegularFile(ASSETS.resolve("textures/entity/citizen/citizen_" + i + ".png")), "Chýba textúra obyvateľa " + i);
        }
    }

    /** Prvky modelov musia byť v povolenom rozsahu −16..32 (inak sa model nenačíta). */
    @Test
    void modelElementsWithinBounds() throws IOException {
        for (String b : new String[]{"town_hall", "warehouse"}) {
            for (var el : json(ASSETS.resolve("models/block/" + b + ".json")).getAsJsonArray("elements")) {
                for (String k : new String[]{"from", "to"}) {
                    for (var v : el.getAsJsonObject().getAsJsonArray(k)) {
                        assertTrue(v.getAsDouble() >= -16 && v.getAsDouble() <= 32, b + " mimo rozsahu");
                    }
                }
            }
        }
    }
}
