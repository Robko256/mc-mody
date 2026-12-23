package sk.realms.governance.core;

import java.util.ArrayList;
import java.util.List;

/** Vplyvný rod: hlava, dedičia, prestíž, vernosť vládcovi a titul. Majetok vlastní Economy, tu je len postavenie. */
public final class House {
    public static final int YEAR = 56, ADULT = 16, HEIRS = 4, MAX_NAME = 20;

    public enum Title { NONE, KNIGHT, BARON, COUNT, DUKE }

    public static final class Heir {
        public String name = "";
        public boolean female;
        public int age;
    }

    public int id;
    public String name = "";
    /** Poradie priezviska v {@link Person}; −1 = rod hráča s vlastným menom. */
    public int root = -1;
    public Person leader = new Person();
    public int age = 40;
    public List<Heir> heirs = new ArrayList<>();
    public int prestige = 40, loyalty = 50;
    public Title title = Title.NONE;
    /** Rod, s ktorým sa neznáša, a rod, s ktorým ho spája sobáš; 0 = žiadny. */
    public int rival, bond;
    /** UUID hráča, ktorý rod vedie. */
    public String player = "";

    public Heir heir() { return heirs.stream().filter(h -> h.age >= ADULT).findFirst().orElse(null); }
}
