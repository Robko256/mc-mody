package sk.realms.economy.client.people;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import sk.realms.economy.people.Life;
import sk.realms.economy.people.Look;

/** Šatník siaha len po dieloch, ktoré existujú, a dav je pestrý. */
class WardrobeTest {
    private static final String[] JOBS = {"", "clerk", "priest", "scholar", "smith", "builder", "mason", "farmer", "cook", "fisher", "forester", "carpenter", "trader", "baker", "brewer", "courier", "guard", "healer", "herbalist", "keeper", "miner", "shipwright", "steward", "teacher", "innkeeper", "bather", "gladiator"};

    @Test
    void every_choice_has_its_mesh() {
        PersonMesh mesh = PersonMesh.get();
        for (String[][] all : new String[][][]{Wardrobe.HAIR_F, Wardrobe.HAIR_M}) for (String[] of : all) for (String h : of) mesh.part("hlava_vlas_" + h);
        for (String[][] all : new String[][][]{Wardrobe.MEN, Wardrobe.WOMEN}) for (String[] of : all) for (String n : of) mesh.part("odev_" + n);
        for (String pair : Wardrobe.JOBS.values()) for (String n : pair.split("[|,]")) mesh.part("odev_" + n);
        Wardrobe.PROPS.forEach((who, what) -> {
            mesh.part("odev_" + who);
            for (String p : what.split(",")) if (!p.isEmpty()) mesh.part("vec_" + p);
        });
        for (var e : mesh.parts().entrySet()) if (e.getKey().startsWith("odev_")) assertTrue(e.getValue().bones().keySet().containsAll(Set.of("body", "arm_r", "arm_l")), e.getKey());
    }

    /** Zakladateľ podrobné modely ľudí zamietol: odev je zopár veľkých kvádrov, drobnosti patria do textúry. */
    @Test
    void people_stay_simple() {
        for (PersonMesh.Part p : PersonMesh.get().parts().values()) {
            int quads = p.bones().values().stream().mapToInt(PersonMesh.Quads::count).sum();
            assertTrue(quads <= (p.name().startsWith("odev_") ? 110 : 60), p.name() + " má " + quads + " plôch");
        }
    }

    @Test
    void every_job_dresses_everyone() {
        Random rng = new Random(4);
        for (String job : JOBS) for (int i = 0; i < 400; i++) Wardrobe.make(Look.random(rng, i % 2 == 0), i % 100, job);
        for (String job : JOBS) if (!job.isEmpty()) assertTrue(Wardrobe.JOBS.containsKey(job), job);
    }

    @Test
    void a_crowd_is_varied_and_stable() {
        Random rng = new Random(9);
        Set<String> outfits = new TreeSet<>(), whole = new TreeSet<>();
        for (int i = 0; i < 200; i++) {
            int look = Look.random(rng, i % 2 == 0);
            Wardrobe.Dress a = Wardrobe.make(look, 18 + i % 60, ""), b = Wardrobe.make(look, 18 + i % 60, "");
            assertEquals(a.outfit().name(), b.outfit().name());
            outfits.add(a.outfit().name());
            whole.add(a.outfit().name() + (a.hair() == null ? "" : a.hair().name()) + a.tints()[1] + a.tints()[2] + a.tints()[3]);
        }
        assertTrue(outfits.size() >= 30, "odevov " + outfits.size());
        assertTrue(whole.size() >= 195, "rôznych ľudí " + whole.size());
    }

    /** Vek je vidieť: mladý nemá šediny, vrásky ani palicu, starý ich má; dieťa nemá bradu ani odev dospelých. */
    @Test
    void age_shows() {
        Random rng = new Random(11);
        for (int i = 0; i < 600; i++) {
            int look = Look.random(rng, i % 2 == 0);
            for (int age = 0; age <= 100; age++) {
                Wardrobe.Dress d = Wardrobe.make(look, age, "");
                String who = "vek " + age + " vzhľad " + look, prop = d.prop() == null ? "" : d.prop().name();
                boolean lines = d.face().stream().anyMatch(p -> p.name().startsWith("hlava_vrasky"));
                if (age < 36) assertTrue(!lines && !prop.equals("vec_palica") && Life.grey(look, age) == 0, who);
                if (age < 30) assertTrue(Life.bald(look, age) == 0, who);
                if (age < 18) assertTrue(d.face().stream().noneMatch(p -> p.name().matches("hlava_(fuzy|brada.|kozia|bokom|strnisko)")), who);
                if (age >= 75) assertTrue(lines && Life.grey(look, age) > 0.9F, who);
                if (age >= 84) assertTrue(prop.equals("vec_palica"), who);
            }
        }
        for (String[][] all : new String[][][]{Wardrobe.MEN, Wardrobe.WOMEN}) for (int kid = 0; kid < 2; kid++) for (int old = 4; old < 8; old++) {
            Set<String> both = new TreeSet<>(java.util.Arrays.asList(all[kid]));
            both.retainAll(java.util.Arrays.stream(all[old]).filter(n -> !n.equals("kapucniak") && !n.equals("peplos")).toList());
            assertTrue(both.isEmpty(), "dieťa a dospelý v rovnakom: " + both);
        }
    }

    /** Ten istý človek má celý život tú istú pleť a oči, ale účes a odev strieda. */
    @Test
    void one_life_changes_clothes_not_the_person() {
        Random rng = new Random(12);
        int changed = 0;
        for (int i = 0; i < 200; i++) {
            int look = Look.random(rng, i % 2 == 0);
            Set<String> hair = new TreeSet<>(), wear = new TreeSet<>(), skin = new TreeSet<>();
            for (int age : new int[]{3, 9, 15, 24, 38, 52, 68, 82}) {
                Wardrobe.Dress d = Wardrobe.make(look, age, "");
                hair.add(d.hair() == null ? "" : d.hair().name());
                wear.add(d.outfit().name());
                skin.add(d.tints()[PersonMesh.SKIN] + "/" + d.tints()[PersonMesh.IRIS]);
            }
            assertEquals(1, skin.size());
            if (hair.size() >= 4 && wear.size() >= 5) changed++;
        }
        assertTrue(changed >= 170, "za život sa zmenilo len " + changed);
    }
}
