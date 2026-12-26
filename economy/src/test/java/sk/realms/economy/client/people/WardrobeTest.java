package sk.realms.economy.client.people;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import sk.realms.economy.people.Look;

/** Šatník siaha len po dieloch, ktoré existujú, a dav je pestrý. */
class WardrobeTest {
    private static final String[] JOBS = {"", "clerk", "priest", "scholar", "smith", "builder", "mason", "farmer", "cook", "fisher", "forester", "carpenter", "trader", "baker", "brewer", "courier", "guard", "healer", "herbalist", "keeper", "miner", "shipwright", "steward", "teacher", "innkeeper", "bather", "gladiator"};

    @Test
    void every_choice_has_its_mesh() {
        PersonMesh mesh = PersonMesh.get();
        for (String[][] all : new String[][][]{Wardrobe.HAIR_F, Wardrobe.HAIR_M}) for (String[] of : all) for (String h : of) mesh.part("hlava_vlas_" + h);
        for (String[] of : new String[][]{Wardrobe.MEN, Wardrobe.WOMEN, Wardrobe.OLD_MEN, Wardrobe.OLD_WOMEN, Wardrobe.BOYS, Wardrobe.GIRLS}) for (String n : of) mesh.part("odev_" + n);
        for (String pair : Wardrobe.JOBS.values()) for (String n : pair.split("[|,]")) mesh.part("odev_" + n);
        Wardrobe.PROPS.forEach((who, what) -> {
            mesh.part("odev_" + who);
            for (String p : what.split(",")) if (!p.isEmpty()) mesh.part("vec_" + p);
        });
        for (var e : mesh.parts().entrySet()) if (e.getKey().startsWith("odev_")) assertTrue(e.getValue().bones().keySet().containsAll(Set.of("body", "arm_r", "arm_l")), e.getKey());
    }

    @Test
    void every_job_dresses_everyone() {
        Random rng = new Random(4);
        for (String job : JOBS) for (int i = 0; i < 400; i++) Wardrobe.make(Look.random(rng, i % 2 == 0), i % 4, job);
        for (String job : JOBS) if (!job.isEmpty()) assertTrue(Wardrobe.JOBS.containsKey(job), job);
    }

    @Test
    void a_crowd_is_varied_and_stable() {
        Random rng = new Random(9);
        Set<String> outfits = new TreeSet<>(), whole = new TreeSet<>();
        for (int i = 0; i < 200; i++) {
            int look = Look.random(rng, i % 2 == 0);
            Wardrobe.Dress a = Wardrobe.make(look, 1, ""), b = Wardrobe.make(look, 1, "");
            assertEquals(a.outfit().name(), b.outfit().name());
            outfits.add(a.outfit().name());
            whole.add(a.outfit().name() + (a.hair() == null ? "" : a.hair().name()) + a.tints()[1] + a.tints()[2] + a.tints()[3]);
        }
        assertTrue(outfits.size() >= 30, "odevov " + outfits.size());
        assertTrue(whole.size() >= 195, "rôznych ľudí " + whole.size());
    }
}
