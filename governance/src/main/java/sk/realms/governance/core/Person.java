package sk.realms.governance.core;

import java.util.Random;

/** NPC v politike: radca, kancelár, sudca alebo uchádzač. Povahy sú v % a rozhodujú o hlasovaní. */
public final class Person {
    private static final String[] MALE = {"Tomáš", "Matej", "Ondrej", "Jakub", "Vavrinec", "Štefan", "Michal", "Blažej", "Gregor", "Imrich", "Kornel", "Dominik", "Alojz", "Félix", "Leopold", "Viktor"};
    private static final String[] FEMALE = {"Anna", "Katarína", "Žofia", "Alžbeta", "Barbora", "Dorota", "Helena", "Klára", "Magdaléna", "Uršula", "Agáta", "Júlia", "Rozália", "Veronika", "Terézia", "Lucia"};
    private static final String[] HOUSE = {"Hronec", "Lipa", "Kremeň", "Vrba", "Dubský", "Sokol", "Jasenský", "Zvonár", "Medveď", "Brezina", "Skala", "Olša", "Kováč", "Mlynár", "Rybár", "Pastier"};
    private static final String[] HOUSE_F = {"Hroncová", "Lipová", "Kremeňová", "Vrbová", "Dubská", "Sokolová", "Jasenská", "Zvonárová", "Medveďová", "Brezinová", "Skalová", "Olšová", "Kováčová", "Mlynárová", "Rybárová", "Pastierová"};

    public String name = "";
    public boolean female;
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

    private static int bell(Random r, int mid, int spread) { return (int) Math.max(5, Math.min(98, Math.round(mid + r.nextGaussian() * spread))); }
}
