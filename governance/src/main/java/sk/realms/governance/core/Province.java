package sk.realms.governance.core;

/** Časť štátu mimo jeho stredu: má miestodržiteľa, vlastnú mieru samosprávy a vernosť. */
public final class Province {
    public static final int MAX_NAME = 24;

    public enum Rule {
        /** Všetko riadi vláda. */
        CENTRAL(0, 0),
        /** Samospráva si nechá časť daní. */
        LOCAL(10, 12),
        /** Autonómia: veľa si rozhoduje sama a nechá si štvrtinu daní. */
        AUTONOMY(25, 24);

        /** Koľko % daní ostane v provincii a o koľko bodov je preto vernejšia. */
        public final int keep, loyalty;

        Rule(int keep, int loyalty) {
            this.keep = keep;
            this.loyalty = loyalty;
        }
    }

    public int id;
    public String name = "";
    public Person governor = new Person();
    public Rule rule = Rule.CENTRAL;
    public int loyalty = 60;
    public long since, governorSince;
    /** Dobytá provincia: komu patrila a koľko bodov odporu ešte ostáva. */
    public String from = "";
    public int resist;
    /** Koľko dní je vernosť príliš nízka. */
    public int angry;
}
