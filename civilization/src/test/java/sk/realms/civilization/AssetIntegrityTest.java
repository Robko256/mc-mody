package sk.realms.civilization;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import sk.realms.civilization.core.Migration;
import sk.realms.civilization.core.Role;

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
        for (String p : new String[]{"no_town_hall", "no_warehouse", "homeless", "hungry", "no_food", "low_food", "warehouse_full", "no_builder", "no_material"}) {
            assertTrue(skLang.has("realms_civilization.problem." + p));
        }
        for (Migration.Status st : Migration.Status.values()) {
            assertTrue(json(ASSETS.resolve("lang/sk_sk.json")).has(st.translationKey()), "Chýba preklad " + st.translationKey());
        }
        for (var v : sk.realms.civilization.core.Material.values()) assertTrue(skLang.has(v.translationKey()), v.translationKey());
        for (var v : sk.realms.civilization.core.Focus.values()) assertTrue(skLang.has(v.translationKey()), v.translationKey());
        for (var v : sk.realms.civilization.core.Stock.Reason.values()) assertTrue(skLang.has(v.translationKey()), v.translationKey());
        for (var v : sk.realms.civilization.core.Site.Status.values()) assertTrue(skLang.has(v.translationKey()), v.translationKey());
        for (var v : sk.realms.civilization.core.Workplace.Status.values()) assertTrue(skLang.has(v.translationKey()), v.translationKey());
        for (var v : sk.realms.civilization.core.Problem.values()) assertTrue(skLang.has(v.translationKey()), v.translationKey());
        for (var v : sk.realms.civilization.core.MigrationMode.values()) assertTrue(skLang.has(v.translationKey()), v.translationKey());
        for (var v : sk.realms.civilization.core.Drink.values()) assertTrue(skLang.has(v.translationKey()), v.translationKey());
        for (var v : sk.realms.civilization.core.ZoneUse.values()) {
            assertTrue(skLang.has(v.translationKey()) && skLang.has("realms_civilization.land.about." + v.name().toLowerCase(java.util.Locale.ROOT)), v.translationKey());
        }
        for (var v : sk.realms.civilization.core.Job.values()) {
            assertTrue(skLang.has(v.translationKey(true)) && skLang.has(v.translationKey(false)) && skLang.has("realms_civilization.job.title." + v.key()), v.key());
        }
        for (String k : new String[]{"house", "large_house", "builder", "warehouse", "town_hall", "forester", "farm", "kitchen", "tavern", "brewery"}) {
            assertTrue(skLang.has("realms_civilization.building." + k) && skLang.has("realms_civilization.about." + k), k);
        }
        for (Role r : Role.values()) {
            assertTrue(json(ASSETS.resolve("lang/sk_sk.json")).has(r.translationKey(true)) && json(ASSETS.resolve("lang/sk_sk.json")).has(r.translationKey(false)));
        }
    }

    @Test
    void modelsAndTexturesExist() {
        for (String b : new String[]{"town_hall", "warehouse", "drafting_table", "storage_shelf", "home_book", "sawhorse", "granary", "stove", "tap", "brew_vat", "feeder", "scarecrow"}) {
            assertTrue(Files.isRegularFile(ASSETS.resolve("blockstates/" + b + ".json")));
            assertTrue(Files.isRegularFile(ASSETS.resolve("models/block/" + b + ".json")));
            assertTrue(Files.isRegularFile(ASSETS.resolve("textures/block/" + b + ".png")));
            assertTrue(Files.isRegularFile(ASSETS.resolve("items/" + b + ".json")));
        }
        for (String i : new String[]{"chronicle", "building_plan", "grapes", "beer", "wine", "brandy"}) assertTrue(Files.isRegularFile(ASSETS.resolve("textures/item/" + i + ".png")), i);
        List<String> layers = new java.util.ArrayList<>(List.of("skin", "age", "eyes", "iris", "nose_0", "nose_1", "nose_2", "mouth_0", "mouth_1", "mouth_2", "mouth_3", "lashes", "brow_0", "brow_1", "brow_2", "freckles", "patches", "scar", "glasses", "pants", "boots", "beard_1", "beard_2", "beard_3"));
        for (String who : List.of("m", "f")) {
            for (int i = 0; i < sk.realms.economy.people.Look.STYLES; i++) layers.add("hair_" + who + i);
            for (int i = 0; i < sk.realms.economy.people.Look.CUTS; i++) layers.addAll(List.of("cloth_" + who + i, "belt_" + who + i));
        }
        for (var j : sk.realms.civilization.core.Job.values()) if (j != sk.realms.civilization.core.Job.NONE && j != sk.realms.civilization.core.Job.HOST) layers.add("job_" + j.key());
        for (String who : List.of("m", "f")) layers.addAll(List.of("job_host_" + who, "job_dancer_" + who));
        layers.addAll(List.of("props", "cloak", "gear", "straps", "scarf", "plaincap", "plainhat"));
        // Vrstvy ľudí sú spoločné pre všetky mody a ležia v Economy.
        Path people = ROOT.resolve("../economy/src/main/resources/assets/realms_economy/textures/entity/person");
        for (String layer : layers) {
            assertTrue(Files.isRegularFile(people.resolve(layer + ".png")), "Chýba vrstva vzhľadu " + layer);
        }
    }

    /** Palác: každý pohyb má animáciu, ktorá hýbe len kosťami modelu, a každá možnosť má text. */
    @Test
    void palaceIsComplete() throws IOException {
        JsonObject lang = json(ASSETS.resolve("lang/sk_sk.json"));
        java.util.Set<String> bones = new java.util.HashSet<>();
        for (var b : json(ASSETS.resolve("geckolib/models/entity/dancer.geo.json")).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) bones.add(b.getAsJsonObject().get("name").getAsString());
        JsonObject moves = json(ASSETS.resolve("geckolib/animations/entity/dancer.animation.json")).getAsJsonObject("animations");
        for (var a : sk.realms.civilization.core.Act.values()) {
            if (a == sk.realms.civilization.core.Act.NONE) continue;
            assertTrue(moves.has(a.key()), "Chýba pohyb " + a.key());
            for (String bone : moves.getAsJsonObject(a.key()).getAsJsonObject("bones").keySet()) assertTrue(bones.contains(bone), a.key() + " hýbe neznámou kosťou " + bone);
        }
        List<String> keys = new java.util.ArrayList<>();
        for (var p : sk.realms.civilization.core.House.Post.values()) keys.addAll(List.of(p.translationKey(true), p.translationKey(false), "realms_civilization.post." + p.name().toLowerCase(java.util.Locale.ROOT) + ".short"));
        for (var t : sk.realms.civilization.core.House.Terms.values()) keys.add(t.translationKey());
        for (var a : sk.realms.civilization.core.House.Answer.values()) keys.add(a.translationKey());
        for (var f : sk.realms.civilization.core.House.Fate.values()) keys.add("realms_civilization.den.fate." + f.name().toLowerCase(java.util.Locale.ROOT));
        for (var m : sk.realms.civilization.core.House.Meeting.Kind.values()) {
            keys.addAll(List.of(m.translationKey(), m.translationKey() + ".text"));
            for (int i = 0; i < 3; i++) keys.addAll(List.of(m.translationKey() + "." + i, m.translationKey() + "." + i + ".about"));
        }
        for (var k : sk.realms.civilization.core.Secret.Kind.values()) keys.addAll(List.of(k.translationKey(), k.translationKey() + ".about", "realms_civilization.letter." + k.name().toLowerCase(java.util.Locale.ROOT)));
        for (var g : sk.realms.civilization.core.Secret.Stage.values()) keys.add(g.translationKey());
        for (var l : sk.realms.civilization.core.Admin.Law.values()) keys.addAll(List.of("realms_civilization.law." + l.name().toLowerCase(java.util.Locale.ROOT), "realms_civilization.law." + l.name().toLowerCase(java.util.Locale.ROOT) + ".about"));
        for (int i = 0; i < sk.realms.civilization.core.House.STORIES; i++) keys.add("realms_civilization.story." + i);
        for (int i = 0; i < 4; i++) keys.add("realms_civilization.den.signs." + i);
        for (String k : keys) assertTrue(lang.has(k), "Chýba text " + k);
    }

    /** Podsvetie: každá stránka, možnosť, blok aj predmet má text a obrázok; čo je v kóde ako skladaný kľúč, sa overí tu. */
    @Test
    void realmIsComplete() throws IOException {
        JsonObject lang = json(ASSETS.resolve("lang/sk_sk.json"));
        List<String> keys = new java.util.ArrayList<>();
        Matcher m = Pattern.compile("(?:text|tr|row|need)\\((?:g, )?\"([a-z_.0-9]+)\"").matcher(Files.readString(ROOT.resolve("src/main/java/sk/realms/civilization/client/RealmPages.java")));
        while (m.find()) if (!m.group(1).endsWith(".") && !m.group(1).startsWith("realms_civilization.")) keys.add("realms_civilization." + m.group(1));
        m = Pattern.compile("\"(realms_civilization\\.[a-z_.]+)\"").matcher(Files.readString(ROOT.resolve("src/main/java/sk/realms/civilization/world/RealmService.java")) + Files.readString(ROOT.resolve("src/main/java/sk/realms/civilization/world/CivilizationService.java")));
        while (m.find()) if (!m.group(1).endsWith(".")) keys.add(m.group(1));
        for (var v : sk.realms.civilization.core.SettlementKind.values()) keys.addAll(List.of(v.translationKey(), v.translationKey() + ".about"));
        for (var v : sk.realms.civilization.core.LifeEvent.Kind.values()) keys.addAll(List.of(v.translationKey(), "realms_civilization.event.title." + v.name().toLowerCase(java.util.Locale.ROOT)));
        for (var v : sk.realms.civilization.core.Stock.Reason.values()) keys.add(v.translationKey());
        for (int i = 0; i < 8; i++) keys.add("realms_civilization.compass." + i);
        for (String k : keys) assertTrue(lang.has(k), "Chýba text " + k);
    }

    @Test
    void ringIsComplete() throws IOException {
        JsonObject lang = json(ASSETS.resolve("lang/sk_sk.json"));
        List<String> keys = new java.util.ArrayList<>();
        Matcher m = Pattern.compile("(?:text|tr|number|meter)\\((?:g, )?(?:\\d+, )?\"([a-z_.0-9]+)\"").matcher(Files.readString(ROOT.resolve("src/main/java/sk/realms/civilization/client/RingPages.java")));
        while (m.find()) if (!m.group(1).endsWith(".")) keys.add("realms_civilization." + m.group(1));
        m = Pattern.compile("\"(ring\\.[a-z_]+)\"").matcher(Files.readString(ROOT.resolve("src/main/java/sk/realms/civilization/world/RingService.java")));
        while (m.find()) keys.add("realms_civilization." + m.group(1));
        for (var v : sk.realms.civilization.core.Substance.values()) {
            keys.addAll(List.of(v.translationKey(), v.translationKey() + ".about"));
            for (String part : List.of("lab.meter.", "lab.control.", "lab.tip.")) keys.add("realms_civilization." + part + v.name().toLowerCase(java.util.Locale.ROOT));
        }
        for (var v : sk.realms.civilization.core.Substance.Grade.values()) keys.add(v.translationKey());
        for (var v : sk.realms.civilization.core.Lab.Stage.values()) keys.add(v.translationKey());
        for (var v : sk.realms.civilization.core.Lab.Mishap.values()) if (v != sk.realms.civilization.core.Lab.Mishap.NONE) keys.add("realms_civilization.lab.mishap." + v.name().toLowerCase(java.util.Locale.ROOT));
        for (var v : sk.realms.civilization.core.Ring.Rival.values()) keys.addAll(List.of(v.translationKey(), v.translationKey() + ".about"));
        for (var v : sk.realms.civilization.core.Ring.WarStage.values()) keys.add(v.translationKey());
        for (var v : sk.realms.civilization.core.Ring.Answer.values()) keys.addAll(List.of(v.translationKey(), v.translationKey() + ".about", "realms_civilization.raid.done." + v.name().toLowerCase(java.util.Locale.ROOT)));
        for (var v : sk.realms.civilization.core.Admin.Law.values()) for (String group : List.of("", "alcohol.", "substances.")) keys.add("realms_civilization.law." + group + v.name().toLowerCase(java.util.Locale.ROOT) + ".note");
        for (var v : sk.realms.civilization.core.Mood.Reason.values()) keys.add(v.translationKey());
        for (var v : sk.realms.civilization.core.Budget.Flow.values()) keys.add(v.translationKey());
        for (int i = 0; i < 4; i++) for (String part : List.of("district.", "lab.signs.", "ring.legend.", "rehab.stage.")) keys.add("realms_civilization." + part + i);
        for (int i = 1; i <= 3; i++) keys.add("realms_civilization.rehab.day." + i);
        for (int i = 0; i < 3; i++) keys.addAll(List.of("realms_civilization.debtor." + i, "realms_civilization.debtor." + i + ".about"));
        for (String t : List.of("lab", "streets", "rivals", "holdings", "debtors", "rehab", "raid")) keys.add("realms_civilization.tab." + t);
        for (String h : List.of("palace", "brewery", "herbary", "lab", "dealers", "smugglers", "protection", "state.open", "state.closed", "state.empty")) keys.add("realms_civilization.holding." + h);
        for (String t : List.of("herbs", "substances", "dealers", "protection", "smuggling", "bribe", "vent", "book", "black", "extortion", "peace", "rehab", "house_tab")) keys.add("realms_civilization.tx." + t);
        for (String b : List.of("herb_counter", "drying_rack", "spark_mill", "copper_kettle", "seal_table", "vent_shaft", "hidden_bed", "night_hive", "spark_fungus")) {
            keys.add("block.realms_civilization." + b);
            assertTrue(Files.isRegularFile(ASSETS.resolve("blockstates/" + b + ".json")) && Files.isRegularFile(ASSETS.resolve("items/" + b + ".json")), b);
        }
        for (String i : List.of("mist_leaf", "spark_cap", "night_honey", "mist", "spark", "black_honey")) {
            keys.add("item.realms_civilization." + i);
            assertTrue(Files.isRegularFile(ASSETS.resolve("items/" + i + ".json")) && Files.isRegularFile(ASSETS.resolve("textures/item/" + i + ".png")), i);
        }
        for (String k : keys) assertTrue(lang.has(k), "Chýba text " + k);
    }

    /** Prvky modelov musia byť v povolenom rozsahu −16..32 (inak sa model nenačíta). */
    @Test
    void modelElementsWithinBounds() throws IOException {
        for (String b : new String[]{"town_hall", "warehouse", "drafting_table", "storage_shelf", "home_book", "sawhorse", "granary", "stove", "tap", "brew_vat", "feeder", "scarecrow"}) {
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
