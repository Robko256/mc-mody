package sk.realms.governance.core;

import java.util.Random;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;

/** NPC v politike: radca, kancelár, sudca alebo uchádzač. Povahy sú v % a rozhodujú o hlasovaní. */
public final class Person {
    private static final String[] MALE = {"Tomáš", "Matej", "Ondrej", "Jakub", "Vavrinec", "Štefan", "Michal", "Blažej", "Gregor", "Imrich", "Kornel", "Dominik", "Alojz", "Félix", "Leopold", "Viktor"};
    private static final String[] FEMALE = {"Anna", "Katarína", "Žofia", "Alžbeta", "Barbora", "Dorota", "Helena", "Klára", "Magdaléna", "Uršula", "Agáta", "Júlia", "Rozália", "Veronika", "Terézia", "Lucia"};
    private static final String[] HOUSE = {"Hronec", "Lipa", "Kremeň", "Vrba", "Dubský", "Sokol", "Jasenský", "Zvonár", "Medveď", "Brezina", "Skala", "Olša", "Kováč", "Mlynár", "Rybár", "Pastier"};
    private static final String[] HOUSE_F = {"Hroncová", "Lipová", "Kremeňová", "Vrbová", "Dubská", "Sokolová", "Jasenská", "Zvonárová", "Medveďová", "Brezinová", "Skalová", "Olšová", "Kováčová", "Mlynárová", "Rybárová", "Pastierová"};

    private static final String[] FAMILY = {"Hroncovci", "Lipovci", "Kremeňovci", "Vrbovci", "Dubskí", "Sokolovci", "Jasenskí", "Zvonárovci", "Medveďovci", "Brezinovci", "Skalovci", "Olšovci", "Kováčovci", "Mlynárovci", "Rybárovci", "Pastierovci"};

    public String name = "";
    public boolean female;
    /** Kto to je v adresári ľudí ({@code economy.mind.Folk}); {@code real} = skutočný obyvateľ osady alebo mešťan, nielen úradník. */
    public @Nullable UUID id;
    public boolean real;
    /** O koľko mu dnes emócie posunuli oddanosť, poctivosť a pevnú ruku; pri ďalšom prepočte sa najprv vráti späť. */
    public int swayLoyalty, swayHonesty, swayOrder;
    /** Schopnosť a poctivosť. */
    public int skill, honesty;
    /** 0 = sloboda, 100 = pevná ruka. */
    public int order;
    /** 0 = štát riadi hospodárstvo, 100 = voľný trh. */
    public int market;
    /** Oddanosť hlave štátu. */
    public int loyalty;
    /** Od ktorého dňa je vo funkcii. */
    public long since;
    /** Strana, 0 = žiadna. */
    public int party;
    /** Vyplnené, ak je to hráč. */
    public @Nullable UUID player;

    /** Hráč v politike; povahu mu hra neprisudzuje, preto má stredné hodnoty. */
    public static Person of(UUID player, String name, long day) {
        Person p = new Person();
        p.player = player;
        p.name = name;
        p.skill = 65;
        p.honesty = p.order = p.market = p.loyalty = 50;
        p.since = day;
        return p;
    }

    /** Kto obsadí nové miesto skutočným človekom; nastavuje ho len svet počas dávky, inak ostávajú vymyslení. */
    private static @Nullable UnaryOperator<Person> casting;

    public static void casting(@Nullable UnaryOperator<Person> c) { casting = c; }

    static Person cast(Person p) { return casting == null ? p : casting.apply(p); }

    static Person member(Random r, Party party, long day) { return cast(draft(r, party, day)); }

    /** Človek s názormi blízko programu strany. */
    static Person draft(Random r, Party party, long day) {
        Person p = random(r, day);
        p.party = party.id;
        p.order = bell(r, party.order, 10);
        p.market = bell(r, party.market, 10);
        return p;
    }

    /** Rada, ktorá sa nevolí, sa skladá z ľudí podľa toho, kto do nej patrí. */
    static Person seated(Random r, Seating by, long day) {
        Person p = random(r, day);
        switch (by) {
            case HEAD -> p.loyalty = Math.min(98, p.loyalty + 20);
            case BIRTH -> p.order = Math.min(98, p.order + 15);
            case WEALTH -> p.market = Math.min(98, p.market + 22);
            case MERIT -> p.skill = Math.min(98, p.skill + 20);
            case FAITH -> {
                p.order = Math.min(98, p.order + 15);
                p.honesty = Math.min(98, p.honesty + 10);
            }
            case ELECTION -> {
            }
        }
        return cast(p);
    }

    public static Person random(Random r, long day) {
        Person p = new Person();
        p.female = r.nextBoolean();
        int house = r.nextInt(HOUSE.length);
        p.name = p.female ? FEMALE[r.nextInt(FEMALE.length)] + " " + HOUSE_F[house] : MALE[r.nextInt(MALE.length)] + " " + HOUSE[house];
        p.skill = bell(r, 60, 18);
        p.honesty = bell(r, 62, 20);
        p.order = bell(r, 48, 22);
        p.market = bell(r, 52, 24);
        p.loyalty = bell(r, 55, 18);
        p.since = day;
        return p;
    }

    static int families() { return FAMILY.length; }

    static String family(int root) { return FAMILY[root]; }

    /** Člen rodu s daným priezviskom. */
    static Person ofHouse(Random r, int root, long day) {
        Person p = random(r, day);
        p.name = p.name.substring(0, p.name.indexOf(' ') + 1) + (p.female ? HOUSE_F : HOUSE)[root];
        return p;
    }

    private static int bell(Random r, int mid, int spread) { return (int) Math.max(5, Math.min(98, Math.round(mid + r.nextGaussian() * spread))); }
}
