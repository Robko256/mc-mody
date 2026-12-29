package sk.realms.economy.client.people;

import java.util.HashMap;
import java.util.Map;

/** Odevy ľudí REALMS podľa názvu: povolania dedinčanov (úradníci a predavači v budovách) a práce obyvateľov osady. */
public final class Outfits {
    private static final Map<String, Outfit> ALL = new HashMap<>();

    static {
        ALL.put("librarian", Outfit.of("clerk", Outfit.CAP).withPouch());
        ALL.put("cleric", Outfit.of("priest", Outfit.CAP).withRobe().withCloak(0xE8E2D0));
        ALL.put("cartographer", Outfit.of("scholar", Outfit.CAP).withRobe());
        ALL.put("armorer", Outfit.of("smith", Outfit.CAP));
        ALL.put("weaponsmith", Outfit.of("smith", Outfit.CAP));
        ALL.put("toolsmith", Outfit.of("builder", Outfit.CAP));
        ALL.put("mason", Outfit.of("mason", Outfit.CAP));
        ALL.put("farmer", Outfit.of("farmer", Outfit.BRIMMED));
        ALL.put("butcher", Outfit.of("cook", Outfit.TALL));
        ALL.put("fisherman", Outfit.of("fisher", Outfit.CAP).withPack());
        ALL.put("fletcher", Outfit.of("forester", Outfit.CAP));
        ALL.put("leatherworker", Outfit.of("carpenter", Outfit.CAP));
        ALL.put("shepherd", Outfit.of("trader", Outfit.CAP).withCloak(0x6A5238).withPouch());
        // Práce obyvateľov osady; mlynár, pekár a ďalší bez výnimky majú čapicu.
        for (String job : new String[]{"baker", "brewer", "builder", "carpenter", "clerk", "courier", "forester", "guard", "healer", "herbalist", "keeper", "miner", "priest", "scholar", "shipwright", "smith", "steward", "teacher", "trader", "fisher", "bather", "gladiator"}) ALL.put(job, Outfit.of(job, Outfit.CAP));
        // Životné cesty (docs/civilization/40): kto prišiel o všetko a kto zbohatol.
        // Vyššie duchovenstvo katolíckej cirkvi (Religion).
        for (String rank : new String[]{"seminarian", "archbishop", "bishop", "cardinal", "pope", "exorcist", "benedictine", "franciscan", "dominican", "jesuit"}) ALL.put(rank, Outfit.of(rank, Outfit.CAP).withRobe());
        ALL.put("beggar", Outfit.of("beggar", Outfit.BY_PERSON));
        ALL.put("magnate", Outfit.of("magnate", Outfit.BY_PERSON));
        ALL.put("farmer", Outfit.of("farmer", Outfit.BRIMMED));
        ALL.put("cook", Outfit.of("cook", Outfit.TALL));
        ALL.put("innkeeper", Outfit.of("innkeeper", Outfit.BY_PERSON).withPouch());
        for (String job : new String[]{"teacher", "healer", "herbalist"}) ALL.computeIfPresent(job, (k, o) -> o.withRobe());
        for (String job : new String[]{"courier", "miner", "forester", "herbalist", "fisher"}) ALL.computeIfPresent(job, (k, o) -> o.withPack());
        ALL.computeIfPresent("steward", (k, o) -> o.withRobe().withCloak(0x2A4A40).withPouch());
        ALL.computeIfPresent("priest", (k, o) -> o.withRobe());
        ALL.computeIfPresent("scholar", (k, o) -> o.withRobe().withCloak(0x3A3E66));
        ALL.computeIfPresent("guard", (k, o) -> o.withCloak(0x8A2A2E));
        ALL.computeIfPresent("trader", (k, o) -> o.withCloak(0x6A5238).withPouch());
        ALL.computeIfPresent("clerk", (k, o) -> o.withPouch());
        ALL.computeIfPresent("keeper", (k, o) -> o.withCloak(0));
    }

    private Outfits() {
    }

    public static Outfit of(String garb) { return ALL.getOrDefault(garb, Outfit.PLAIN); }
}
