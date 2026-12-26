package sk.realms.elite.core;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Herný test bez dátového súboru sa nikdy nespustí a nikto si to nevšimne; toto to stráži. */
class GameTestFilesTest {
    @Test
    void everyGameTestHasItsInstance() throws IOException {
        // Testy bežia z priečinka v build, zdroje sú o pár úrovní vyššie.
        Path root = Path.of("").toAbsolutePath();
        while (!Files.exists(root.resolve("src/main/java/sk/realms/elite"))) root = root.getParent();
        Path main = root.resolve("src/main");
        Pattern name = Pattern.compile("TESTS\\.register\\(\"(\\w+)\"");
        int n = 0;
        List<Path> sources;
        try (var all = Files.walk(main.resolve("java"))) { sources = all.filter(p -> p.toString().endsWith("Tests.java")).toList(); }
        for (Path p : sources) {
            var m = name.matcher(Files.readString(p));
            while (m.find()) {
                n++;
                assertTrue(Files.exists(main.resolve("resources/data/realms_elite/test_instance/" + m.group(1) + ".json")), "test sa nikdy nespustí: " + m.group(1));
            }
        }
        assertTrue(n > 60, "našlo sa len " + n + " testov");
    }
}
