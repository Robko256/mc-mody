package sk.realms.economy.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Každé gesto v kóde má animáciu v súprave a naopak. */
class MotionTest {
    @Test
    void every_gesture_has_its_animation() throws Exception {
        String json = Files.readString(Path.of(System.getProperty("realms.projectDir", "."), "src/main/resources/assets/realms_economy/player_animations/gesta.json"));
        assertEquals(Arrays.stream(Gesture.values()).map(g -> g.id.getPath()).collect(Collectors.toCollection(TreeSet::new)), new TreeSet<>(JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("animations").keySet()));
    }
}
