package sk.realms.governance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import sk.realms.governance.core.Choice;
import sk.realms.governance.core.Corps;
import sk.realms.governance.core.Form;
import sk.realms.governance.core.Holder;
import sk.realms.governance.core.Law;
import sk.realms.governance.core.Model;
import sk.realms.governance.core.Motion;
import sk.realms.governance.core.Power;
import sk.realms.governance.core.Province;
import sk.realms.governance.core.Realm;
import sk.realms.governance.core.Regime;
import sk.realms.governance.core.Seating;
import sk.realms.governance.core.Suffrage;
import sk.realms.governance.core.Terrain;
import sk.realms.governance.core.War;
import sk.realms.governance.net.GovNetwork;

/** Kontrola aktív: SK = EN, každý použitý kľúč má text, bloky majú model, textúru, recept a korisť. */
class AssetIntegrityTest {
    private static final Path ROOT = Path.of(System.getProperty("realms.projectDir", "."));
    private static final Path RES = ROOT.resolve("src/main/resources"), ASSETS = RES.resolve("assets/realms_governance"), DATA = RES.resolve("data/realms_governance");
    private static final String G = "realms_governance.";

    private static JsonObject json(Path p) throws IOException { return JsonParser.parseString(Files.readString(p)).getAsJsonObject(); }

    @Test
    void languagesMatchAndCoverCode() throws IOException {
        JsonObject sk = json(ASSETS.resolve("lang/sk_sk.json")), en = json(ASSETS.resolve("lang/en_us.json"));
        assertEquals(sk.keySet(), en.keySet());
        for (String k : sk.keySet()) assertEquals(places(sk.get(k).getAsString()), places(en.get(k).getAsString()), "Iný počet údajov: " + k);
        List<String> used = new ArrayList<>();
        Pattern full = Pattern.compile("\"(realms_governance\\.[a-z_.]+)\""), shortKey = Pattern.compile("\\b(?:tr|text)\\(\"([a-z_.]+)\"[,)]");
        try (Stream<Path> files = Files.walk(ROOT.resolve("src/main/java"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String code = Files.readString(f);
                for (Matcher m = full.matcher(code); m.find(); ) if (!m.group(1).endsWith(".")) used.add(m.group(1));
                if (f.getFileName().toString().endsWith("Screen.java")) for (Matcher m = shortKey.matcher(code); m.find(); ) used.add(G + m.group(1));
            }
        }
        assertTrue(used.size() > 100, "Kľúče sa z kódu nenačítali: " + used.size());
        for (Form v : Form.values()) for (String p : new String[]{"form.%s", "form.%s.text", "form.short.%s", "title.%s", "assembly.%s"}) used.add(G + p.formatted(name(v)));
        for (Power v : Power.values()) for (String p : new String[]{"power.%s", "power.%s.text"}) used.add(G + p.formatted(name(v)));
        for (Holder v : Holder.values()) for (String p : new String[]{"holder.%s", "holder.%s.text", "record.amended.%s"}) used.add(G + p.formatted(name(v)));
        for (Choice v : Choice.values()) for (String p : new String[]{"choice.%s", "choice.%s.text"}) used.add(G + p.formatted(name(v)));
        for (Model v : Model.values()) for (String p : new String[]{"model.%s", "model.%s.text"}) used.add(G + p.formatted(name(v)));
        for (Regime v : Regime.values()) for (String p : new String[]{"regime.%s", "regime.%s.text"}) used.add(G + p.formatted(name(v)));
        for (Motion.Kind v : Motion.Kind.values()) for (String p : new String[]{"motion.%s", "record.motion.%s"}) used.add(G + p.formatted(name(v)));
        for (Motion.Status v : Motion.Status.values()) used.add(G + "status." + name(v));
        for (Motion.Status v : Motion.Status.values()) if (v != Motion.Status.OPEN) used.add(G + "status." + name(v) + ".text");
        for (Realm.Refusal v : Realm.Refusal.values()) if (v != Realm.Refusal.NONE) used.add(G + "refusal." + name(v));
        for (GovNetwork.Action v : GovNetwork.Action.values()) used.add(G + "done." + (v == GovNetwork.Action.FOUND ? "founded" : name(v)));
        for (Seating v : Seating.values()) for (String p : new String[]{"seating.%s", "seating.%s.text"}) used.add(G + p.formatted(name(v)));
        for (Suffrage v : Suffrage.values()) for (String p : new String[]{"suffrage.%s", "suffrage.%s.text"}) used.add(G + p.formatted(name(v)));
        for (Law v : Law.values()) {
            used.add(G + "law." + name(v));
            used.add(G + "law." + name(v) + ".text");
            for (int o = 0; o < v.order.length; o++) for (String p : new String[]{"law.%s.%s", "law.%s.%s.text"}) used.add(G + p.formatted(name(v), o));
        }
        for (String k : new String[]{"wait", "age", "term", "threshold"}) used.add(G + k + ".text");
        for (String k : new String[]{"law", "mood", "government", "party"}) used.add(G + "reason." + k);
        for (String k : new String[]{"supply", "jobs", "laws", "government", "power", "distrust"}) used.add(G + "mood." + k);
        for (String k : new String[]{"election", "head", "government", "crisis", "campaign"}) used.add(G + "notice." + k);
        for (String k : new String[]{"law", "second_round", "election", "head", "head_stays", "government", "fallen", "early", "citizen", "party", "party_leader", "coalition_in", "coalition_out"}) used.add(G + "record." + k);
        for (String k : new String[]{"loyalty", "power", "regime", "economy", "tradition", "council", "skill", "honesty", "view"}) used.add(G + "reason." + k);
        for (String k : new String[]{"founded", "judge", "chancellor", "flag", "court", "council", "rejected", "amended.forced"}) used.add(G + "record." + k);
        for (String k : new String[]{"skill", "honesty", "loyalty", "order", "market_view"}) used.add(G + "trait." + k);
        for (War.Aim v : War.Aim.values()) for (String p : new String[]{"aim.%s", "aim.%s.text"}) used.add(G + p.formatted(name(v)));
        for (War.Peace v : War.Peace.values()) for (String p : new String[]{"peace.%s", "peace.%s.text", "peace.in.%s", "record.peace.%s", "record.peace.offer.%s", "record.peace.offered.%s"}) used.add(G + p.formatted(name(v)));
        for (Corps.Kind v : Corps.Kind.values()) for (String p : new String[]{"corps.%s", "corps.%s.text"}) used.add(G + p.formatted(name(v)));
        for (Terrain v : Terrain.values()) used.add(G + "ground." + name(v));
        for (Province.Rule v : Province.Rule.values()) for (String p : new String[]{"rule.%s", "record.province.%s"}) used.add(G + p.formatted(name(v)));
        for (String k : new String[]{"war", "peace", "threat", "offer", "province", "secede"}) used.add(G + "notice." + k);
        for (String k : new String[]{"claim", "province", "province.governor", "secede", "recruit", "disband", "unpaid", "war", "war.threat", "war.calm", "battle.won", "battle.lost", "tribute.in", "tribute.out", "peace.refused"}) used.add(G + "record." + k);
        for (String k : used) assertTrue(sk.has(k), "Chýba text " + k);
    }

    private static String name(Enum<?> e) { return e.name().toLowerCase(Locale.ROOT); }

    private static long places(String s) { return Pattern.compile("%(\\d\\$)?s").matcher(s).results().count(); }

    @Test
    void blocksAreComplete() throws IOException {
        for (String b : new String[]{"state_desk", "judge_bench", "charter_stand", "ballot_box", "treasury", "archive", "globe", "alarm_bell", "map_table", "state_flag"}) {
            for (Path p : new Path[]{ASSETS.resolve("blockstates/" + b + ".json"), ASSETS.resolve("textures/block/" + b + ".png"), ASSETS.resolve("items/" + b + ".json"),
                    ASSETS.resolve("models/item/" + b + ".json"), DATA.resolve("loot_table/blocks/" + b + ".json"), DATA.resolve("recipe/" + b + ".json")}) assertTrue(Files.isRegularFile(p), p.toString());
            for (var el : json(ASSETS.resolve("models/block/" + b + ".json")).getAsJsonArray("elements")) {
                for (String end : new String[]{"from", "to"}) for (var c : el.getAsJsonObject().getAsJsonArray(end)) assertTrue(c.getAsDouble() >= -16 && c.getAsDouble() <= 32, b);
            }
        }
        assertTrue(Files.isRegularFile(ASSETS.resolve("textures/item/state_seal.png")) && Files.isRegularFile(DATA.resolve("recipe/state_seal.json")));
    }
}
